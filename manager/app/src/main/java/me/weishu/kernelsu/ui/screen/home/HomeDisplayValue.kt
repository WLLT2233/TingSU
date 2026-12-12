package me.weishu.kernelsu.ui.screen.home

import me.weishu.kernelsu.ui.screen.appearance.HomeDisplayItem
import androidx.compose.runtime.Composable

@Composable
internal fun homeDisplayValue(
    field: HomeDisplayItem, info: SystemInfo, selinux: String, seccomp: String,
): String = when (field) {
    HomeDisplayItem.ManagerVersion -> managerVersionWithBase(info.managerVersion)
    HomeDisplayItem.KernelVersion -> info.kernelVersion
    HomeDisplayItem.DeviceModel -> info.deviceModel
    HomeDisplayItem.Fingerprint -> info.fingerprint
    HomeDisplayItem.SELinux -> selinux
    HomeDisplayItem.Seccomp -> seccomp
    HomeDisplayItem.ModuleCount -> error("Module count is rendered separately")
}
