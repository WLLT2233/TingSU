package me.weishu.kernelsu.ui.screen.appearance

internal enum class HomePanel { Status, CenterStatus, Warnings, Shortcuts, StackedCounts, Info, CombinedInfo, Readings }

internal data class HomePresetPlan(
    val left: List<HomePanel>,
    val right: List<HomePanel> = emptyList(),
    val below: List<HomePanel> = emptyList(),
)

internal fun homePresetPlan(layout: HomeLayout, widthDp: Float, counts: Boolean, info: Boolean): HomePresetPlan {
    val status = HomePanel.Status
    val warnings = HomePanel.Warnings
    val shortcuts = listOf(HomePanel.Shortcuts).filter { counts }
    val groups = listOf(HomePanel.Info).filter { info }
    val combined = listOf(HomePanel.CombinedInfo).filter { info }
    return when (layout) {
        HomeLayout.TingSu -> HomePresetPlan(listOf(status, warnings) + shortcuts + groups)
        HomeLayout.Circle -> HomePresetPlan(listOf(HomePanel.CenterStatus) + shortcuts + combined + warnings)
        HomeLayout.Grid -> if (widthDp >= 416f && counts) {
            HomePresetPlan(listOf(status), listOf(HomePanel.StackedCounts), listOf(warnings) + groups)
        } else HomePresetPlan(listOf(status, warnings) + shortcuts + groups)
        HomeLayout.Focus -> HomePresetPlan(listOf(status) + combined + HomePanel.Readings + shortcuts + warnings)
        HomeLayout.Dashboard -> {
            val primary = listOf(status) + shortcuts
            if (widthDp >= 620f && info) HomePresetPlan(primary, groups, listOf(warnings))
            else HomePresetPlan(primary + groups + warnings)
        }
        HomeLayout.Stats -> HomePresetPlan(listOf(status, HomePanel.Readings) + shortcuts + combined + warnings)
        HomeLayout.Custom -> error("Custom uses saved widget frames")
    }
}
