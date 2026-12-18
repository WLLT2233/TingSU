package me.weishu.kernelsu.ui.util.module

import me.weishu.kernelsu.ui.util.ManagerApk

data class LatestVersionInfo(
    val versionCode: Int = 0,
    val versionName: String = "",
    val downloadUrl: String = "",
    val changelog: String = "",
    val managerApk: ManagerApk? = null,
)
