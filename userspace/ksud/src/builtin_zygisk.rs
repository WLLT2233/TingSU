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
        if PROVIDER_IDS.contains(&name.as_str())
            || module_prop_id(&path)
                .as_deref()
                .is_some_and(|id| PROVIDER_IDS.contains(&id))
        {
            found.push(name);
        }
    }
    found.sort();
    found
}

/// The standalone NyaZygisk module, if it is installed and active.
fn standalone_nyazygisk() -> Option<String> {
    external_providers()
        .into_iter()
        .find(|name| name == "zygisksu" || name == "nyazygisk")
}

fn builtin_active() -> bool {
    is_enabled() && standalone_nyazygisk().is_none()
}

pub fn enable() -> Result<()> {
    crate::utils::ensure_file_exists(BUILTIN_ZYGISK_FLAG)?;
    info!("Built-in Zygisk has been enabled");
    stage()?;
    apply_sepolicy();
    prepare_work_dir()?;
    // Attach to a running system immediately; the next boot starts it in post-fs-data.
    if let Err(e) = run_stage("late-load") {
        warn!("Starting built-in Zygisk on the running system failed: {e:#}");
    }
    Ok(())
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
        if standalone_nyazygisk().is_none() {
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
pub fn apply_sepolicy() {
    let Ok(files) = crate::assets::nyazygisk_payload() else {
        warn!("No embedded NyaZygisk payload for this architecture");
        return;
    };
    let Some((_, data)) = files.into_iter().find(|(name, _)| name == "sepolicy.rule") else {
        return;
    };
    let rules: String = String::from_utf8_lossy(&data)
        .lines()
        .filter(|line| !line.trim().is_empty() && !line.trim_start().starts_with('#'))
        .collect::<Vec<_>>()
        .join("\n");
    if rules.trim().is_empty() {
        return;
    }
    if let Err(e) = crate::sepolicy::live_patch(&rules) {
        warn!("Failed to apply built-in Zygisk sepolicy: {e}");
    }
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
        warn!("NyaZygisk stage {stage} exited with {status}");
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
        apply_sepolicy();
        prepare_work_dir()?;
        run_stage("post-fs-data")
    })() {
        warn!("Built-in Zygisk post-fs-data failed: {e:#}");
    }
}

/// Called after modules are mounted; arms a zygote that is already running.
pub fn on_post_mount() {
    if !builtin_active() {
        return;
    }
    if let Err(e) = run_stage("post-mount") {
        warn!("Built-in Zygisk post-mount failed: {e:#}");
    }
}

/// Called from the service stage.
pub fn on_services() {
    if !builtin_active() {
        return;
    }
    if let Err(e) = run_stage("service") {
        warn!("Built-in Zygisk service stage failed: {e:#}");
    }
}

/// Restart the NyaZygisk monitor on a running system.
pub fn rearm() -> Result<()> {
    if !builtin_active() {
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

fn daemon_processes() -> Vec<(i32, String)> {
    matching_processes("zygiskd")
        .into_iter()
        .filter(|(pid, _)| monitor_command(*pid) == Some(false))
        .collect()
}

fn runtime_prop() -> String {
    fs::read_to_string(Path::new(BUILTIN_ZYGISK_WORK_DIR).join("module.prop")).unwrap_or_default()
}

fn zygote_states() -> Vec<(String, String)> {
    runtime_prop()
        .lines()
        .filter_map(|line| {
            let (key, value) = line.split_once('=')?;
            (key.starts_with("zygote_") && key.ends_with("_status"))
                .then(|| (key.to_owned(), value.trim().to_owned()))
        })
        .collect()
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
    let builtin = builtin_active();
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
        let states = zygote_states();
        let monitor = monitor_running();
        if monitor && states.iter().any(|(_, state)| state == "injected") {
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

#[cfg(test)]
mod tests {
    use super::is_monitor_argv;

    #[test]
    fn identifies_unified_binary_monitor_without_counting_other_roles() {
        assert!(is_monitor_argv(b"zygiskd64\0monitor\0"));
        assert!(is_monitor_argv(b"zygiskd64\0--workdir\0/path\0monitor\0"));
        assert!(!is_monitor_argv(b"zygiskd64\0stage\0"));
        assert!(!is_monitor_argv(b"zygiskd64\0daemon\0monitor\0"));
        assert!(!is_monitor_argv(b"zygiskd64\0--workdir\0monitor\0"));
    }
}

/// Report the built-in Zygisk state as JSON.
pub fn status_json() -> serde_json::Value {
    let (version, version_code) = version().unwrap_or_default();
    let zygotes: Vec<serde_json::Value> = zygote_states()
        .into_iter()
        .map(|(key, value)| serde_json::json!({ "key": key, "state": value }))
        .collect();
    let daemons: Vec<serde_json::Value> = daemon_processes()
        .into_iter()
        .map(|(pid, name)| serde_json::json!({ "pid": pid, "name": name }))
        .collect();
    serde_json::json!({
        "enabled": is_enabled(),
        "active": builtin_active(),
        "monitor_running": monitor_running(),
        "daemons": daemons,
        "zygotes": zygotes,
        "version": version,
        "version_code": version_code,
        "staged": Path::new(BUILTIN_ZYGISK_DIR).join("bin").is_dir(),
        "standalone_provider": standalone_nyazygisk(),
        "external_providers": external_providers(),
        "work_dir": BUILTIN_ZYGISK_WORK_DIR,
    })
}
