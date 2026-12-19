//! Built-in Zygisk backed by NyaZygisk.
//!
//! The engine is embedded in ksud and staged under `/data/adb/ksu/zygisk`. Its own
//! `stage` commands are driven from the matching kernel boot stages, so it never has
//! to be installed as a module in `/data/adb/modules`. When a standalone Zygisk
//! provider module is installed, the built-in stands down and leaves it in charge.

use crate::defs::{
    BUILTIN_ZYGISK_DIR, BUILTIN_ZYGISK_FLAG, BUILTIN_ZYGISK_WORK_DIR, DISABLE_FILE_NAME,
    MODULE_DIR, REMOVE_FILE_NAME,
};
use crate::restorecon::{lsetfilecon, setsyscon};
use crate::utils::{ensure_dir_exists, switch_cgroups};
use anyhow::{Context, Result, bail};
use log::{info, warn};
use std::fs;
use std::os::unix::fs::{PermissionsExt, lchown};
use std::os::unix::process::CommandExt;
use std::path::{Path, PathBuf};
use std::process::{Command, Stdio};

const LIB_CON: &str = "u:object_r:system_lib_file:s0";
const SYSTEM_CON: &str = "u:object_r:system_file:s0";
/// Module ids of Zygisk providers that may already be installed as modules.
const PROVIDER_IDS: &[&str] = &[
    "zygisksu",
    "rezygisk",
    "zygisknext",
    "neozygisk",
    "nyazygisk",
    "yukizygisk",
    "yukisu",
];

/// Whether the built-in engine is expected to run at boot.
pub fn is_enabled() -> bool {
    Path::new(BUILTIN_ZYGISK_FLAG).exists()
}

fn module_prop_id(dir: &Path) -> Option<String> {
    let content = fs::read_to_string(dir.join("module.prop")).ok()?;
    content.lines().find_map(|line| {
        line.strip_prefix("id=")
            .map(|value| value.trim().to_owned())
    })
}

/// Active standalone Zygisk provider modules. Any of these owns the zygote, so the
/// built-in stays out of the way while one is installed and enabled.
pub fn external_providers() -> Vec<String> {
    let Ok(entries) = fs::read_dir(MODULE_DIR) else {
        return Vec::new();
    };
    let mut found = Vec::new();
    for entry in entries.flatten() {
        let path = entry.path();
        if !path.is_dir()
            || path.join(REMOVE_FILE_NAME).exists()
            || path.join(DISABLE_FILE_NAME).exists()
        {
            continue;
        }
        let Some(name) = entry.file_name().to_str().map(str::to_owned) else {
            continue;
        };
        if is_provider_id(&name) || module_prop_id(&path).is_some_and(|id| is_provider_id(&id)) {
            found.push(name);
        }
    }
    found.sort();
    found
}

// Same directory/declared-ID matching as SukiSU-Nova.
fn is_provider_id(id: &str) -> bool {
    PROVIDER_IDS
        .iter()
        .any(|known| known.eq_ignore_ascii_case(id))
}

fn builtin_active() -> bool {
    is_enabled() && external_providers().is_empty()
}

pub fn enable() -> Result<()> {
    let providers = external_providers();
    if !providers.is_empty() {
        bail!(
            "Standalone Zygisk provider enabled: {}",
            providers.join(", ")
        );
    }
    if crate::utils::is_safe_mode() {
        bail!("Built-in Zygisk cannot start in safe mode");
    }
    stage()?;
    apply_sepolicy()?;
    prepare_work_dir()?;
    crate::utils::ensure_file_exists(BUILTIN_ZYGISK_FLAG)?;
    // Keep the preference for the next boot even if this attempt fails.
    run_stage("late-load").context("Zygisk is enabled for the next boot; startup failed now")
}

pub fn disable() -> Result<()> {
    let flag = Path::new(BUILTIN_ZYGISK_FLAG);
    if flag.exists() {
        fs::remove_file(flag).with_context(|| "Failed to remove builtin zygisk flag")?;
    }
    info!("Built-in Zygisk disabled, its processes stop at the next reboot");
    Ok(())
}

/// Remove staging left behind while the built-in is disabled.
pub fn cleanup_disabled() -> Result<()> {
    if is_enabled() {
        return Ok(());
    }
    let staged = Path::new(BUILTIN_ZYGISK_DIR);
    if staged.exists() {
        // A monitor may still be running from the staged binaries until the next
        // reboot; removing them underneath it would leave init traced by a ghost.
        if monitor_running() {
            return Ok(());
        }
        fs::remove_dir_all(staged).with_context(|| "Remove disabled built-in Zygisk")?;
        if external_providers().is_empty() {
            let _ = fs::remove_dir_all(BUILTIN_ZYGISK_WORK_DIR);
        }
        info!("Removed disabled built-in Zygisk files");
    }
    Ok(())
}

fn set_context(path: &Path, context: &str) {
    if let Err(e) = lsetfilecon(path, context) {
        warn!("Failed to label {}: {e}", path.display());
    }
}

fn write_atomic(path: &Path, data: &[u8], mode: u32) -> Result<()> {
    if let Some(parent) = path.parent() {
        ensure_dir_exists(parent)?;
    }
    let tmp = path.with_extension("new");
    fs::write(&tmp, data).with_context(|| format!("Write {}", tmp.display()))?;
    fs::set_permissions(&tmp, fs::Permissions::from_mode(mode))?;
    fs::rename(&tmp, path).with_context(|| format!("Publish {}", path.display()))?;
    Ok(())
}

/// Extract the embedded NyaZygisk files into the staging directory.
pub fn stage() -> Result<()> {
    let files = crate::assets::nyazygisk_payload()
        .context("NyaZygisk is not embedded for this architecture")?;
    let root = Path::new(BUILTIN_ZYGISK_DIR);
    ensure_dir_exists(root)?;
    for (relative, data) in files {
        let path = root.join(&relative);
        let mode = if relative.starts_with("bin/") {
            0o755
        } else {
            0o644
        };
        write_atomic(&path, &data, mode)?;
        let context = if Path::new(&relative)
            .extension()
            .is_some_and(|extension| extension.eq_ignore_ascii_case("so"))
        {
            LIB_CON
        } else {
            SYSTEM_CON
        };
        set_context(&path, context);
    }
    let _ = lchown(root, Some(0), Some(0));
    set_context(root, SYSTEM_CON);
    Ok(())
}

/// Recreate the NyaZygisk runtime directory the way its installer does.
fn prepare_work_dir() -> Result<()> {
    let work = Path::new(BUILTIN_ZYGISK_WORK_DIR);
    ensure_dir_exists(work)?;
    fs::set_permissions(work, fs::Permissions::from_mode(0o550))?;
    let _ = lchown(work, Some(1000), Some(1000));
    let _ = setsyscon(work);
    for name in ["config.prop", "spoof.prop"] {
        let path = work.join(name);
        if path.is_file() {
            let mode = if name == "config.prop" { 0o644 } else { 0o600 };
            let _ = fs::set_permissions(&path, fs::Permissions::from_mode(mode));
            let owner = if name == "config.prop" {
                (1000, 1000)
            } else {
                (0, 0)
            };
            let _ = lchown(&path, Some(owner.0), Some(owner.1));
            let _ = setsyscon(&path);
        }
    }
    Ok(())
}

/// Apply the embedded NyaZygisk SELinux rules.
pub fn apply_sepolicy() -> Result<()> {
    let (_, data) = crate::assets::nyazygisk_payload()?
        .into_iter()
        .find(|(name, _)| name == "sepolicy.rule")
        .context("The NyaZygisk payload has no sepolicy.rule")?;
    let rules: String = String::from_utf8_lossy(&data)
        .lines()
        .filter(|line| !line.trim().is_empty() && !line.trim_start().starts_with('#'))
        .collect::<Vec<_>>()
        .join("\n");
    crate::sepolicy::live_patch(&rules).context("Apply built-in Zygisk sepolicy")
}

fn stage_binary() -> Option<PathBuf> {
    let dir = Path::new(BUILTIN_ZYGISK_DIR).join("bin");
    let candidates: &[&str] = if cfg!(target_pointer_width = "64") {
        &["zygiskd64", "zygiskd32"]
    } else {
        &["zygiskd32"]
    };
    candidates
        .iter()
        .map(|name| dir.join(name))
        .find(|path| path.is_file())
}

fn run_stage(stage: &str) -> Result<()> {
    if monitor_reachable() && !monitor_running() {
        bail!(
            "A different NyaZygisk monitor still owns the control socket; reboot before switching providers"
        );
    }
    let Some(binary) = stage_binary() else {
        bail!("Built-in Zygisk binaries are not staged");
    };
    let log_path = Path::new(BUILTIN_ZYGISK_DIR).join("zygiskd.log");
    let log = fs::OpenOptions::new()
        .create(true)
        .append(true)
        .open(&log_path)
        .ok();
    let mut command = Command::new(&binary);
    command
        .args(["stage", stage])
        // ksud already dispatches each module stage; NyaZygisk must not repeat it.
        .env("KSU", "true")
        .current_dir(BUILTIN_ZYGISK_DIR)
        .stdin(Stdio::null());
    if let Some(file) = log {
        let err = file.try_clone().ok().map_or_else(Stdio::null, Stdio::from);
        command.stdout(Stdio::from(file));
        command.stderr(err);
    } else {
        command.stdout(Stdio::null());
        command.stderr(Stdio::null());
    }
    unsafe {
        command.pre_exec(|| {
            switch_cgroups();
            Ok(())
        });
    }
    let status = command
        .status()
        .with_context(|| format!("Run NyaZygisk stage {stage}"))?;
    if !status.success() {
        bail!(
            "NyaZygisk stage {stage} exited with {status}; see {} and logcat",
            log_path.display()
        );
    }
    // Like SukiSU-Nova, check the live control socket rather than the socket file.
    // Newer NyaZygisk versions can return success after waiting for a missing monitor.
    if matches!(stage, "post-fs-data" | "late-load") && !monitor_reachable() {
        bail!(
            "NyaZygisk monitor did not answer after {stage}; see {} and logcat",
            log_path.display()
        );
    }
    Ok(())
}

/// Called from post-fs-data before zygote starts.
pub fn on_post_fs_data() {
    if let Err(e) = cleanup_disabled() {
        warn!("Built-in Zygisk cleanup failed: {e:#}");
    }
    if !builtin_active() {
        if is_enabled() {
            info!("Built-in Zygisk stands down for a standalone provider");
        }
        return;
    }
    if let Err(e) = (|| -> Result<()> {
        stage()?;
        apply_sepolicy()?;
        prepare_work_dir()?;
        run_stage("post-fs-data")
    })() {
        warn!("Built-in Zygisk post-fs-data failed: {e:#}");
    }
}

/// Called after modules are mounted. During a regular boot, the monitor handles
/// zygote startup itself; defer recovery of an already-running zygote until boot
/// completion so it cannot race the normal boot path.
pub fn on_post_mount() {
    if !builtin_active() {
        return;
    }
    let result = if crate::utils::getprop("sys.boot_completed").as_deref() == Some("1") {
        ensure_armed()
    } else {
        ensure_monitor()
    };
    if let Err(e) = result {
        warn!("Built-in Zygisk post-mount failed: {e:#}");
    }
}

/// Called from the service stage.
pub fn on_services() {
    if !builtin_active() {
        return;
    }
    if let Err(e) = ensure_monitor().and_then(|()| run_stage("service")) {
        warn!("Built-in Zygisk service stage failed: {e:#}");
    }
}

// SukiSU-Nova rechecks the control socket at later boot stages, in case the
// monitor failed to start during post-fs-data or exited before zygote started.
fn ensure_monitor() -> Result<()> {
    if monitor_running() && monitor_reachable() {
        return Ok(());
    }
    run_stage("post-fs-data")
}

pub fn ensure_armed() -> Result<()> {
    if !builtin_active() || crate::utils::is_safe_mode() || crate::utils::has_magisk() {
        return Ok(());
    }
    if provider_status().injection_state == "injected" {
        Ok(())
    } else {
        run_stage("late-load")
    }
}

/// Restart the NyaZygisk monitor on a running system.
pub fn rearm() -> Result<()> {
    if !builtin_active() || crate::utils::is_safe_mode() {
        bail!("Built-in Zygisk is not active");
    }
    run_stage("late-load")
}

fn read_proc_exe(pid: &str) -> Option<PathBuf> {
    fs::read_link(format!("/proc/{pid}/exe")).ok()
}

fn matching_processes(prefix: &str) -> Vec<(i32, String)> {
    let Ok(entries) = fs::read_dir("/proc") else {
        return Vec::new();
    };
    let mut found = Vec::new();
    for entry in entries.flatten() {
        let Some(pid) = entry
            .file_name()
            .to_str()
            .and_then(|name| name.parse::<i32>().ok())
        else {
            continue;
        };
        let Some(exe) = read_proc_exe(&pid.to_string()) else {
            continue;
        };
        if !exe.starts_with(BUILTIN_ZYGISK_DIR) {
            continue;
        }
        let Some(name) = exe.file_name().and_then(|name| name.to_str()) else {
            continue;
        };
        if name.starts_with(prefix) {
            found.push((pid, name.to_owned()));
        }
    }
    found.sort_unstable();
    found
}

fn is_monitor_argv(cmdline: &[u8]) -> bool {
    let mut args = cmdline.split(|&byte| byte == 0).skip(1);
    match args.next() {
        Some(b"monitor") => true,
        Some(b"--workdir") => args.nth(1) == Some(b"monitor"),
        _ => false,
    }
}

fn monitor_command(pid: i32) -> Option<bool> {
    let cmdline = fs::read(format!("/proc/{pid}/cmdline")).ok()?;
    (!cmdline.is_empty()).then(|| is_monitor_argv(&cmdline))
}

fn monitor_running() -> bool {
    matching_processes("zygisk").iter().any(|(pid, name)| {
        if name.starts_with("zygiskd") {
            monitor_command(*pid) == Some(true)
        } else {
            name.starts_with("zygisk-ptrace")
        }
    })
}

fn monitor_reachable() -> bool {
    std::os::unix::net::UnixDatagram::unbound()
        .and_then(|socket| socket.connect(Path::new(BUILTIN_ZYGISK_WORK_DIR).join("init_monitor")))
        .is_ok()
}

fn daemon_processes() -> Vec<(i32, String)> {
    matching_processes("zygiskd")
        .into_iter()
        .filter(|(pid, _)| {
            fs::read(format!("/proc/{pid}/cmdline")).is_ok_and(|cmdline| is_daemon_argv(&cmdline))
        })
        .collect()
}

fn is_daemon_argv(cmdline: &[u8]) -> bool {
    let mut args = cmdline
        .strip_suffix(&[0])
        .unwrap_or(cmdline)
        .split(|&byte| byte == 0);
    let Some(exe) = args.next() else {
        return false;
    };
    let cmd = exe.rsplit(|&byte| byte == b'/').next();
    if !matches!(cmd, Some(b"zygiskd" | b"zygiskd32" | b"zygiskd64")) {
        return false;
    }
    match args.next() {
        None => true,
        Some(b"--workdir") => {
            args.next().is_some_and(|dir| !dir.is_empty()) && args.next().is_none()
        }
        _ => false,
    }
}

fn runtime_prop() -> String {
    fs::read_to_string(Path::new(BUILTIN_ZYGISK_WORK_DIR).join("module.prop")).unwrap_or_default()
}

fn zygote_states(content: &str) -> Vec<(String, String)> {
    content
        .lines()
        .filter_map(|line| {
            let (key, value) = line.split_once('=')?;
            (key.starts_with("zygote_") && key.ends_with("_status"))
                .then(|| (key.to_owned(), value.trim().to_owned()))
        })
        .collect()
}

// SukiSU-Nova cross-checks the monitor, daemon and injection instead of trusting
// module.prop alone. The unified NyaZygisk binary also reports an "agent" backend.
fn runtime_ready(content: &str, monitor: bool, daemon: bool) -> bool {
    if !monitor || !daemon {
        return false;
    }
    let prop = |key: &str| {
        content
            .lines()
            .filter_map(|line| line.split_once('='))
            .find_map(|(name, value)| (key == name.trim()).then_some(value.trim()))
    };
    matches!(prop("monitor_status"), Some("tracing" | "agent"))
        && ["32", "64"].iter().any(|abi| {
            prop(&format!("zygote_{abi}_status")) == Some("injected")
                && prop(&format!("daemon_{abi}_status")) == Some("running")
        })
}

/// The monitor emits one daemon section per ABI. This is what the daemon has
/// discovered, not proof that any particular module loaded in its target app.
fn reported_modules(content: &str) -> serde_json::Value {
    let mut abis = serde_json::Map::new();
    let mut abi = None;
    for line in content.lines() {
        let Some((key, value)) = line.split_once('=') else {
            continue;
        };
        match (key.trim(), value.trim()) {
            ("daemon_32_status", "running") => abi = Some("32"),
            ("daemon_64_status", "running") => abi = Some("64"),
            ("daemon_32_status" | "daemon_64_status", _) => abi = None,
            ("modules_list", list) => {
                if let (Some(abi), Ok(modules)) =
                    (abi, serde_json::from_str::<Vec<serde_json::Value>>(list))
                {
                    abis.insert(abi.to_owned(), serde_json::Value::Array(modules));
                }
            }
            _ => {}
        }
    }
    serde_json::Value::Object(abis)
}

fn version() -> Option<(String, String)> {
    let content = fs::read_to_string(Path::new(BUILTIN_ZYGISK_DIR).join("module.prop")).ok()?;
    let get = |key: &str| {
        content
            .lines()
            .find_map(|line| line.strip_prefix(key))
            .map(|value| value.trim().to_owned())
    };
    Some((
        get("version=").unwrap_or_default(),
        get("versionCode=").unwrap_or_default(),
    ))
}

/// Status of Zygisk for consumers such as the built-in Sui extension.
pub struct ProviderStatus {
    pub enabled: bool,
    pub engine_available: bool,
    pub injection_state: &'static str,
    pub external_providers: Vec<String>,
    pub enable_blockers: Vec<String>,
    pub startup_blocked: bool,
}

pub fn provider_status() -> ProviderStatus {
    let external = external_providers();
    let builtin = is_enabled() && external.is_empty();
    let enabled = builtin || !external.is_empty();
    let mut blockers = Vec::new();
    if builtin && crate::assets::nyazygisk_payload().is_err() {
        blockers.push("no embedded NyaZygisk payload".to_owned());
    }
    let engine_available = if builtin {
        blockers.is_empty()
    } else {
        !external.is_empty()
    };
    let injection_state = if builtin {
        let monitor = monitor_running() && monitor_reachable();
        if runtime_ready(&runtime_prop(), monitor, !daemon_processes().is_empty()) {
            "injected"
        } else if monitor {
            "starting"
        } else {
            "unverified"
        }
    } else {
        "unverified"
    };
    ProviderStatus {
        enabled,
        engine_available,
        injection_state,
        external_providers: external,
        enable_blockers: blockers,
        startup_blocked: false,
    }
}

/// Report the built-in Zygisk state as JSON.
pub fn status_json() -> serde_json::Value {
    let (version, version_code) = version().unwrap_or_default();
    let runtime = runtime_prop();
    let enabled = is_enabled();
    let external = external_providers();
    let active = enabled && external.is_empty();
    let monitor = monitor_running();
    let responding = active && monitor && monitor_reachable();
    let zygotes: Vec<serde_json::Value> = zygote_states(&runtime)
        .into_iter()
        .map(|(key, value)| {
            let state = if responding {
                value.as_str()
            } else {
                "unknown"
            };
            serde_json::json!({ "key": key, "state": state })
        })
        .collect();
    let daemons: Vec<serde_json::Value> = daemon_processes()
        .into_iter()
        .map(|(pid, name)| serde_json::json!({ "pid": pid, "name": name }))
        .collect();
    serde_json::json!({
        "enabled": enabled,
        "active": active,
        "monitor_running": monitor,
        "runtime_ready": runtime_ready(&runtime, responding, !daemons.is_empty()),
        "modules_by_abi": if responding && !daemons.is_empty() {
            reported_modules(&runtime)
        } else {
            serde_json::json!({})
        },
        "daemons": daemons,
        "zygotes": zygotes,
        "version": version,
        "version_code": version_code,
        "staged": Path::new(BUILTIN_ZYGISK_DIR).join("bin").is_dir(),
        "standalone_provider": external.first(),
        "external_providers": external,
        "work_dir": BUILTIN_ZYGISK_WORK_DIR,
    })
}

#[cfg(test)]
mod tests {
    use super::{is_daemon_argv, is_monitor_argv, is_provider_id, reported_modules, runtime_ready};

    #[test]
    fn identifies_unified_binary_monitor_without_counting_other_roles() {
        assert!(is_monitor_argv(b"zygiskd64\0monitor\0"));
        assert!(is_monitor_argv(b"zygiskd64\0--workdir\0/path\0monitor\0"));
        assert!(!is_monitor_argv(b"zygiskd64\0stage\0"));
        assert!(!is_monitor_argv(b"zygiskd64\0daemon\0monitor\0"));
        assert!(!is_monitor_argv(b"zygiskd64\0--workdir\0monitor\0"));
    }

    #[test]
    fn only_identifies_standalone_daemon_process_roles() {
        assert!(is_daemon_argv(b"/bin/zygiskd64\0"));
        assert!(is_daemon_argv(b"zygiskd32\0--workdir\0/path\0"));
        assert!(!is_daemon_argv(b""));
        assert!(!is_daemon_argv(b"zygiskd64\0stage\0service\0"));
        assert!(!is_daemon_argv(b"zygiskd64-lsposed\0companion\0"));
        assert!(!is_daemon_argv(b"zygiskd64\0--workdir\0/path\0monitor\0"));
    }

    #[test]
    fn runtime_requires_live_processes_and_the_same_abi() {
        let state = "monitor_status=agent\nzygote_64_status=injected\ndaemon_64_status=running\n";
        assert!(runtime_ready(state, true, true));
        assert!(!runtime_ready(state, true, false));
        assert!(!runtime_ready(state, false, true));
        assert!(runtime_ready(
            &state.replace("agent", "tracing"),
            true,
            true
        ));
        assert!(!runtime_ready(
            &state.replace("agent", "stopped"),
            true,
            true
        ));
        assert!(!runtime_ready(
            &state.replace("daemon_64", "daemon_32"),
            true,
            true
        ));
        assert!(is_provider_id("ZygiskNext"));
        assert!(!is_provider_id("some-zygisk-module"));
    }

    #[test]
    fn only_lists_modules_reported_by_running_daemons() {
        let content = concat!(
            "daemon_64_status=running\nmodules_list=[{\"name\":\"lsposed\",\"type\":\"zygisk\"}]\n",
            "daemon_32_status=crashed\nmodules_list=[{\"name\":\"stale\"}]\n",
        );
        assert_eq!(
            reported_modules(content),
            serde_json::json!({"64": [{"name": "lsposed", "type": "zygisk"}]})
        );
        assert_eq!(
            reported_modules("daemon_64_status=running\nmodules_list=[]"),
            serde_json::json!({"64": []})
        );
    }
}
