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
    Stats("stats", R.string.home_layout_stats),
    Custom("custom", R.string.home_layout_custom);

    val showsDeviceStats: Boolean get() = this == Focus || this == Stats

    companion object {
        fun fromToken(token: String?): HomeLayout = entries.firstOrNull { it.token == token } ?: TingSu
    }
}

internal enum class CustomHomeCard(@param:StringRes val label: Int) {
    Status(R.string.home_custom_status),
    Title(R.string.home_custom_title), Counts(R.string.home_custom_counts),
    Readings(R.string.home_custom_readings), System(R.string.home_custom_system),
    Files(R.string.file_workspace_title);

    companion object {
        val defaults = listOf(Title, Status, Counts, System)
        fun restore(saved: String?): List<CustomHomeCard> {
            val cards = saved?.split(',')?.mapNotNull { token ->
                entries.firstOrNull { it.name == token }
            }?.distinct() ?: return defaults
            return if (Status in cards) cards else listOf(Status) + cards
        }
    }
}

internal data class HomeWidgetFrame(
    val card: CustomHomeCard,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
) {
    fun bounded(): HomeWidgetFrame {
        val w = width.coerceIn(MIN_WIDTH, 1f)
        val h = height.coerceIn(MIN_HEIGHT, 1f)
        return copy(x = x.coerceIn(0f, 1f - w), y = y.coerceIn(0f, 1f - h), width = w, height = h)
    }

    fun move(dx: Float, dy: Float) = copy(x = x + dx, y = y + dy).bounded()

    fun resize(dw: Float, dh: Float) = copy(
        width = (width + dw).coerceIn(MIN_WIDTH, (1f - x).coerceAtLeast(MIN_WIDTH)),
        height = (height + dh).coerceIn(MIN_HEIGHT, (1f - y).coerceAtLeast(MIN_HEIGHT)),
    ).bounded()

    companion object {
        private const val MIN_WIDTH = 0.12f
        private const val MIN_HEIGHT = 0.08f
    }
}

internal fun initialHomeFrames(cards: List<CustomHomeCard>, wide: Boolean): List<HomeWidgetFrame> {
    fun weight(card: CustomHomeCard) = when (card) {
        CustomHomeCard.Title, CustomHomeCard.Files -> 1f
        CustomHomeCard.Status -> 3.5f
        CustomHomeCard.Counts -> 1.8f
        CustomHomeCard.Readings -> 3f
        CustomHomeCard.System -> 5f
    }
    val columns = if (wide && cards.size > 1) listOf(cards.take((cards.size + 1) / 2), cards.drop((cards.size + 1) / 2))
        else listOf(cards)
    val width = (1f - 0.02f * (columns.size + 1)) / columns.size
    return columns.flatMapIndexed { column, items ->
        var y = 0.02f
        val extra = 1f - 0.02f * (items.size + 1) - 0.08f * items.size
        val total = items.sumOf { weight(it).toDouble() }.toFloat()
        items.map { card ->
            val height = 0.08f + extra * weight(card) / total
            HomeWidgetFrame(card, 0.02f + column * (width + 0.02f), y, width, height).also { y += height + 0.02f }
        }
    }
}

internal fun List<HomeWidgetFrame>.encodeHomeFrames(): String = joinToString(";") {
    "${it.card.name},${it.x},${it.y},${it.width},${it.height}"
}

internal fun List<HomeWidgetFrame>.raiseHomeWidget(card: CustomHomeCard?): List<HomeWidgetFrame> {
    val frame = firstOrNull { it.card == card } ?: return this
    return if (last() == frame) this else this - frame + frame
}

internal fun decodeHomeFrames(value: String?): List<HomeWidgetFrame>? {
    val frames = value?.split(';')?.mapNotNull { item ->
        val parts = item.split(',')
        if (parts.size != 5) return@mapNotNull null
        val card = CustomHomeCard.entries.firstOrNull { it.name == parts[0] } ?: return@mapNotNull null
        val sizes = parts.drop(1).map { it.toFloatOrNull()?.takeIf(Float::isFinite) ?: return@mapNotNull null }
        HomeWidgetFrame(card, sizes[0], sizes[1], sizes[2], sizes[3]).bounded()
    }?.distinctBy { it.card }
    return frames?.takeIf { it.any { frame -> frame.card == CustomHomeCard.Status } }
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
