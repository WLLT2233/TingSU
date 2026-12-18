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

    fun resize(dx: Float, dy: Float, fromLeft: Boolean = false, fromTop: Boolean = false): HomeWidgetFrame {
        val right = (x + width).coerceAtMost(1f)
        val bottom = (y + height).coerceAtMost(1f)
        val left = if (fromLeft) (x + dx).coerceIn(0f, (right - MIN_WIDTH).coerceAtLeast(0f)) else x
        val top = if (fromTop) (y + dy).coerceIn(0f, (bottom - MIN_HEIGHT).coerceAtLeast(0f)) else y
        val newRight = if (fromLeft) right else (right + dx).coerceIn((x + MIN_WIDTH).coerceAtMost(1f), 1f)
        val newBottom = if (fromTop) bottom else (bottom + dy).coerceIn((y + MIN_HEIGHT).coerceAtMost(1f), 1f)
        return copy(x = left, y = top, width = newRight - left, height = newBottom - top).bounded()
    }

    companion object {
        private const val MIN_WIDTH = 0.12f
        internal const val MIN_HEIGHT = 0.04f
    }
}

internal data class HomeCanvasDefaults(val height: Float, val frames: List<HomeWidgetFrame>)

internal fun initialHomeFrames(cards: List<CustomHomeCard>, wide: Boolean): List<HomeWidgetFrame> =
    homeCanvasDefaults(cards, wide, 560f).frames

internal fun homeCanvasDefaults(
    cards: List<CustomHomeCard>, wide: Boolean, viewportHeight: Float,
    heightOf: (CustomHomeCard) -> Float = ::defaultWidgetHeight,
): HomeCanvasDefaults {
    val gap = 10f
    val columns = if (wide && cards.size > 1) {
        val split = if (cards == CustomHomeCard.defaults) 2 else (cards.size + 1) / 2
        listOf(cards.take(split), cards.drop(split))
    } else listOf(cards)
    val naturalHeight = columns.maxOf { column -> column.fold(gap) { total, card -> total + heightOf(card) + gap } }
    val height = maxOf(viewportHeight, naturalHeight + 24f)
    val width = if (columns.size == 1) 1f else 0.49f
    val frames = columns.flatMapIndexed { column, items ->
        var top = gap / height
        items.map { card ->
            val itemHeight = (heightOf(card) / height).coerceAtLeast(HomeWidgetFrame.MIN_HEIGHT)
            HomeWidgetFrame(card, column * (1f - width), top, width, itemHeight).bounded().also {
                top += itemHeight + gap / height
            }
        }
    }
    return HomeCanvasDefaults(height, frames)
}

internal fun defaultWidgetHeight(card: CustomHomeCard): Float = when (card) {
    CustomHomeCard.Title -> 46f
    CustomHomeCard.Status -> 184f
    CustomHomeCard.Counts -> 86f
    CustomHomeCard.Readings -> 205f
    CustomHomeCard.System -> 306f
    CustomHomeCard.Files -> 46f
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
