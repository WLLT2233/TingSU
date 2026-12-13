package me.weishu.kernelsu.ui.screen.appearance

internal data class WallpaperRatio private constructor(val width: Int, val height: Int) {
    val aspect: Float get() = width.toFloat() / height

    override fun toString(): String = "$width:$height"

    companion object {
        fun create(width: Int, height: Int): WallpaperRatio? {
            if (width !in 1..9999 || height !in 1..9999) return null
            var divisor = width
            var rest = height
            while (rest != 0) {
                val remainder = divisor % rest
                divisor = rest
                rest = remainder
            }
            return WallpaperRatio(width / divisor, height / divisor)
        }
    }
}

internal data class WallpaperFraming(
    val zoom: Float = 1f,
    val x: Float = 0f,
    val y: Float = 0f,
    val ratio: WallpaperRatio? = null,
)

internal data class WallpaperPlacement(val width: Float, val height: Float, val left: Float, val top: Float)

internal fun wallpaperCropViewport(width: Float, height: Float, aspect: Float, fit: Boolean): WallpaperPlacement {
    val scale = if (fit) minOf(width / aspect, height) else maxOf(width / aspect, height)
    val cropWidth = aspect * scale
    return WallpaperPlacement(cropWidth, scale, (width - cropWidth) / 2f, (height - scale) / 2f)
}

internal fun wallpaperPlacement(
    width: Float, height: Float, imageWidth: Int, imageHeight: Int,
    fit: Boolean, frame: WallpaperFraming,
): WallpaperPlacement {
    val fitX = width / imageWidth
    val fitY = height / imageHeight
    val scale = if (fit) minOf(fitX, fitY) else maxOf(fitX, fitY) * frame.zoom
    val drawnWidth = imageWidth * scale
    val drawnHeight = imageHeight * scale
    return WallpaperPlacement(
        drawnWidth, drawnHeight,
        (width - drawnWidth) / 2f - (drawnWidth - width).coerceAtLeast(0f) * frame.x / 2f,
        (height - drawnHeight) / 2f - (drawnHeight - height).coerceAtLeast(0f) * frame.y / 2f,
    )
}

internal fun WallpaperFraming.transform(
    width: Float, height: Float, imageWidth: Int, imageHeight: Int,
    zoomBy: Float, dx: Float, dy: Float,
): WallpaperFraming {
    val next = copy(zoom = (zoom * zoomBy).coerceIn(1f, 4f))
    val placement = wallpaperPlacement(width, height, imageWidth, imageHeight, false, next)
    fun axis(current: Float, delta: Float, travel: Float): Float =
        if (travel <= 0.5f) 0f else (current - 2f * delta / travel).coerceIn(-1f, 1f)
    return next.copy(
        x = axis(next.x, dx, placement.width - width),
        y = axis(next.y, dy, placement.height - height),
    )
}
