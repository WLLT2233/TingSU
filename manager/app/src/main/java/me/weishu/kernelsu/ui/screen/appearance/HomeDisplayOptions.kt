package me.weishu.kernelsu.ui.screen.appearance

import me.weishu.kernelsu.R

internal enum class HomeDisplayItem(val key: String, val title: Int) {
    ManagerVersion("manager_version", R.string.home_manager_version),
    KernelVersion("kernel_version", R.string.home_kernel),
    DeviceModel("device_model", R.string.home_device_model),
    Fingerprint("fingerprint", R.string.home_fingerprint),
    SELinux("selinux", R.string.home_selinux_status),
    Seccomp("seccomp", R.string.home_seccomp_status),
    ModuleCount("module_count", R.string.home_preview_module_count),
}

internal val homeInfoGroups = listOf(
    listOf(HomeDisplayItem.ManagerVersion, HomeDisplayItem.KernelVersion, HomeDisplayItem.DeviceModel, HomeDisplayItem.Fingerprint),
    listOf(HomeDisplayItem.SELinux, HomeDisplayItem.Seccomp),
)

internal fun defaultHomeDisplay(completeStatus: Boolean = true): Set<HomeDisplayItem> =
    HomeDisplayItem.entries.filterTo(mutableSetOf()) {
        completeStatus || it !in listOf(HomeDisplayItem.Fingerprint, HomeDisplayItem.SELinux, HomeDisplayItem.Seccomp)
    }

internal fun readHomeDisplay(keys: Set<String>?, completeStatus: Boolean): Set<HomeDisplayItem> =
    if (keys == null) defaultHomeDisplay(completeStatus)
    else HomeDisplayItem.entries.filterTo(mutableSetOf()) { it.key in keys }

internal fun homeInfoGroupsShown(items: Set<HomeDisplayItem>): List<List<HomeDisplayItem>> =
    homeInfoGroups.map { it.filter(items::contains) }.filter(List<HomeDisplayItem>::isNotEmpty)
