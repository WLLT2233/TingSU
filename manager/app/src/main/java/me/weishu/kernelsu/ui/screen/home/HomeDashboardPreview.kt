package me.weishu.kernelsu.ui.screen.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.materialkolor.dynamiccolor.ColorSpec
import me.weishu.kernelsu.KernelVersion
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.theme.AppSettings
import me.weishu.kernelsu.ui.theme.ColorMode
import me.weishu.kernelsu.ui.theme.KernelSUTheme
import me.weishu.kernelsu.ui.theme.PaletteStyle
import me.weishu.kernelsu.ui.util.module.LatestVersionInfo

@Preview(name = "MIUIX - Working", showBackground = true)
@Composable
private fun PreviewMiuixDashboard() = PreviewDashboard(UiStyle.Miuix, true)

@Preview(name = "Material - Not installed", showBackground = true)
@Composable
private fun PreviewMaterialDashboard() = PreviewDashboard(UiStyle.Material, false)

@Preview(name = "COUI - Working", showBackground = true)
@Composable
private fun PreviewCouiDashboard() = PreviewDashboard(UiStyle.Coui, true)

@Composable
private fun PreviewDashboard(style: UiStyle, working: Boolean) {
    CompositionLocalProvider(LocalUiStyle provides style) {
        val state = previewHomeScreenState(ksuVersion = if (working) 12345 else null, lkmMode = true)
        KernelSUTheme(
            AppSettings(ColorMode.fromValue(0), 0, PaletteStyle.TonalSpot, ColorSpec.SpecVersion.SPEC_2025),
            uiMode = style.compatibilityMode,
        ) {
            HomeDashboard(state.copy(isManager = working), actions = null, modifier = Modifier.padding(12.dp), showTitle = true)
        }
    }
}

private val previewSystemInfo = SystemInfo(
    kernelVersion = "6.12.23-android16-5-g123456789000-abogki123456789-4k",
    managerVersion = "3.0.0 (30000)",
    deviceModel = "Xiaomi 17 Pro Max",
    fingerprint = "Xiaomi/popsicle/popsicle:16/BQ2A.250705.001-BP2A.250605.031.A3/OS3.0.313.0.WPBCNXM:user/release-keys",
    selinuxStatus = "Enforcing",
    seccompStatus = 2
)

private fun previewHomeScreenState(
    ksuVersion: Int?,
    lkmMode: Boolean?,
    isSafeMode: Boolean = false,
    isLateLoadMode: Boolean = false,
    selinuxStatus: String = "Enforcing",
) = HomeUiState(
    kernelVersion = KernelVersion(6, 1, 0),
    ksuVersion = ksuVersion,
    lkmMode = lkmMode,
    isLkmBundled = lkmMode == true,
    isManager = true,
    isManagerPrBuild = false,
    isKernelPrBuild = false,
    requiresNewKernel = false,
    requiresNewManager = false,
    isRootAvailable = ksuVersion != null,
    isSafeMode = isSafeMode,
    isLateLoadMode = isLateLoadMode,
    checkUpdateEnabled = false,
    latestVersionInfo = LatestVersionInfo(),
    currentManagerVersionCode = 10000,
    systemInfo = previewSystemInfo.copy(selinuxStatus = selinuxStatus),
    kernelUAPIVersion = 1,
    managerUAPIVersion = 1,
    grantedAppCount = if (ksuVersion != null) 9 else null,
    previewModuleCount = if (ksuVersion != null) 7 else null,
)
