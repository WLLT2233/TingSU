package me.weishu.kernelsu.ui.screen.appearance

internal enum class WallpaperOrientation(val keySuffix: String) {
    Portrait(""),
    Landscape("_landscape");

    fun cropAspectRatio(width: Int, height: Int): Float {
        val longToShort = if (width > 0 && height > 0) {
            maxOf(width, height).toFloat() / minOf(width, height)
        } else {
            16f / 9f
        }
        return if (this == Landscape) longToShort else 1f / longToShort
    }
}

internal data class WallpaperOptions(
    val filename: String? = null,
    val framing: WallpaperFraming = WallpaperFraming(),
    val fit: Boolean = false,
) {
    fun withImage(filename: String?) = copy(filename = filename, framing = WallpaperFraming())
}

internal fun selectWallpaper(
    orientation: WallpaperOrientation,
    portrait: WallpaperOptions,
    landscape: WallpaperOptions,
): WallpaperOptions =
    if (orientation == WallpaperOrientation.Landscape && landscape.filename != null) landscape else portrait
