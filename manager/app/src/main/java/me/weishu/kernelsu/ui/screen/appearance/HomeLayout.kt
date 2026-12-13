package me.weishu.kernelsu.ui.screen.appearance

import androidx.annotation.StringRes
import me.weishu.kernelsu.R

// The five FinaSU layouts retain their original preference tokens.
// TingSu keeps a separate default so existing installations do not change layout.
internal enum class HomeLayout(val token: String, @param:StringRes val label: Int) {
    TingSu("tingsu", R.string.home_layout_tingsu),
    Circle("circle", R.string.home_layout_circle),
    Grid("kernelsu", R.string.home_layout_grid),
    Focus("focus", R.string.home_layout_focus),
    Dashboard("dashboard_ui", R.string.home_layout_dashboard),
    Stats("stats", R.string.home_layout_stats);

    val showsDeviceStats: Boolean get() = this == Focus || this == Stats

    companion object {
        fun fromToken(token: String?): HomeLayout = entries.firstOrNull { it.token == token } ?: TingSu
    }
}

internal data class HomeTitleImage(
    val filename: String? = null,
    val enabled: Boolean = false,
    val dayOpacity: Float = 1f,
    val nightOpacity: Float = 1f,
    val dim: Float = 0f,
    val offset: Float = 0f,
) {
    fun opacity(dark: Boolean) = if (dark) nightOpacity else dayOpacity
}
