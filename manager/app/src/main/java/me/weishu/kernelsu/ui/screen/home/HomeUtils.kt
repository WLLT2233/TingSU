package me.weishu.kernelsu.ui.screen.home

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.res.stringResource
import androidx.core.content.pm.PackageInfoCompat
import me.weishu.kernelsu.BuildConfig
import me.weishu.kernelsu.R

@Immutable
data class ManagerVersion(
    val versionName: String,
    val versionCode: Long
)

@Immutable
data class SystemInfo(
    val kernelVersion: String,
    val managerVersion: String,
    val deviceModel: String,
    val fingerprint: String,
    val selinuxStatus: String,
    val seccompStatus: Int
)

@Composable
internal fun managerVersionWithBase(managerVersion: String): String {
    val upstreamVersion = stringResource(R.string.about_kernelsu_base_version, BuildConfig.KERNELSU_BASE_VERSION)
    return "$managerVersion\n$upstreamVersion"
}

fun getManagerVersion(context: Context): ManagerVersion {
    val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)!!
    val versionCode = PackageInfoCompat.getLongVersionCode(packageInfo)
    return ManagerVersion(
        versionName = packageInfo.versionName!!,
        versionCode = versionCode
    )
}
