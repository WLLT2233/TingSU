package me.weishu.kernelsu.ui.screen.appearance

import me.weishu.kernelsu.ui.component.bottombar.LandscapeNavPosition

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

@Immutable
internal data class StatusSticker(
    val filename: String,
    val x: Float = 0.65f,
    val y: Float = 0.48f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val cornerPercent: Int = 22,
)

internal class AppearancePreferences private constructor(
    context: Context,
    private val prefs: android.content.SharedPreferences = context.getSharedPreferences("appearance", Context.MODE_PRIVATE),
    private val initial: ThemeValues = ThemeValues(prefs.all),
) {
    val font by lazy { AppearanceFont(context) }
    private val labels = mutableStateMapOf<String, String>().apply {
        initial.all.forEach { (key, value) -> if (key.startsWith("label_") && value is String) put(key, value) }
    }
    var homeDisplay by mutableStateOf(readHomeDisplay(
        initial.getStringSet("home_display_items", null),
        initial.getBoolean("complete_status", true),
    ))
        private set
    private var portraitWallpaper by mutableStateOf(readWallpaper(WallpaperOrientation.Portrait))
    private var landscapeWallpaper by mutableStateOf(readWallpaper(WallpaperOrientation.Landscape))
    var homeBackgroundStrength by mutableStateOf(initial.getInt("home_background_strength", 60).coerceIn(10, 100) / 100f)
        private set
    var wallpaperBlur by mutableStateOf(initial.getInt("wallpaper_blur", 0).coerceIn(0, 40).toFloat())
        private set
    var wallpaperColors by mutableStateOf(WallpaperColorAdjustments(
        brightness = initial.getInt("wallpaper_brightness", 0).coerceIn(-50, 50),
        contrast = initial.getInt("wallpaper_contrast", 100).coerceIn(50, 150),
        saturation = initial.getInt("wallpaper_saturation", 100).coerceIn(0, 200),
    ))
        private set
    var wallpaperTopTint by mutableStateOf(initial.getInt("wallpaper_top_tint", 35).coerceIn(0, 100) / 100f)
        private set
    var wallpaperBottomTint by mutableStateOf(initial.getInt("wallpaper_bottom_tint", 45).coerceIn(0, 100) / 100f)
        private set
    var compactHome by mutableStateOf(initial.getBoolean("home_compact", false))
        private set
    var homeLayout by mutableStateOf(HomeLayout.fromToken(initial.getString("home_layout_style", null)))
        private set
    private var legacyHomeCards by mutableStateOf(CustomHomeCard.restore(initial.getString("home_custom_order", null)))
    private var portraitHomeFrames by mutableStateOf(decodeHomeFrames(initial.getString("home_freeform_portrait", null)))
    private var landscapeHomeFrames by mutableStateOf(decodeHomeFrames(initial.getString("home_freeform_landscape", null)))
    var statusBackground by mutableStateOf(initial.getString("home_status_background", null)?.takeIf(::isAppearanceImageName))
        private set
    var statusBackgroundDim by mutableStateOf(initial.getFloat("home_status_background_dim", 0.45f).finiteIn(0.25f, 0.85f, 0.45f))
        private set
    var homeTitleImage by mutableStateOf(HomeTitleImage(
        filename = initial.getString("home_title_image", null)?.takeIf(::isAppearanceImageName),
        enabled = initial.getBoolean("home_title_image_enabled", false),
        dayOpacity = initial.getFloat("home_title_day_alpha", 1f).finiteIn(0f, 1f, 1f),
        nightOpacity = initial.getFloat("home_title_night_alpha", 1f).finiteIn(0f, 1f, 1f),
        dim = initial.getFloat("home_title_dim", 0f).finiteIn(0f, 1f, 0f),
        offset = initial.getFloat("home_title_offset", 0f).finiteIn(-200f, 200f, 0f),
    ))
        private set
    var hideNotices by mutableStateOf(initial.getBoolean("hide_notices", false))
        private set
    var stickers by mutableStateOf(readStickers())
        private set
    var launcherIcon by mutableStateOf(initial.getInt("launcher_icon", 0))
        private set
    var startupAnimation by mutableStateOf(initial.getBoolean("startup_animation", true))
        private set
    var interfaceAnimation by mutableStateOf(initial.getBoolean("interface_animation", true))
        private set
    internal var landscapeNavPosition by mutableStateOf(LandscapeNavPosition.restore(
        initial.getString("landscape_nav_position", null), initial.getBoolean("landscape_top_navigation", false),
    ))
        private set
    var themedIcon by mutableStateOf(initial.getBoolean("themed_icon", true))
        private set
    var customIcons by mutableStateOf(initial.getStringSet("custom_icons", emptySet()).orEmpty().sorted())
        private set

    fun getLabel(key: String) = labels["label_$key"]

    fun setLabel(key: String, value: String) {
        val pref = "label_$key"
        val label = value.trim().take(160)
        if (label.isEmpty()) {
            labels.remove(pref)
            prefs.edit().remove(pref).apply()
        } else {
            labels[pref] = label
            prefs.edit().putString(pref, label).apply()
        }
    }

    fun resetLabels() {
        prefs.edit().also { editor -> labels.keys.forEach { editor.remove(it) } }.apply()
        labels.clear()
    }

    fun setHomeDisplay(item: HomeDisplayItem, enabled: Boolean) {
        homeDisplay = if (enabled) homeDisplay + item else homeDisplay - item
        prefs.edit().putStringSet("home_display_items", homeDisplay.mapTo(mutableSetOf()) { it.key }).apply()
    }

    fun wallpaper(orientation: WallpaperOrientation): WallpaperOptions =
        if (orientation == WallpaperOrientation.Landscape) landscapeWallpaper else portraitWallpaper

    fun activeWallpaper(orientation: WallpaperOrientation): WallpaperOptions =
        selectWallpaper(orientation, portraitWallpaper, landscapeWallpaper)

    val hasAnyWallpaper: Boolean
        get() = portraitWallpaper.filename != null || landscapeWallpaper.filename != null

    fun referencesWallpaper(filename: String): Boolean =
        portraitWallpaper.filename == filename || landscapeWallpaper.filename == filename

    fun updateWallpaper(orientation: WallpaperOrientation, value: WallpaperOptions) {
        if (orientation == WallpaperOrientation.Landscape) landscapeWallpaper = value else portraitWallpaper = value
        val suffix = orientation.keySuffix
        prefs.edit().putString("home_background$suffix", value.filename)
            .putBoolean("home_background_fit$suffix", value.fit)
            .putFloat("wallpaper_zoom$suffix", value.framing.zoom)
            .putFloat("wallpaper_x$suffix", value.framing.x)
            .putFloat("wallpaper_y$suffix", value.framing.y)
            .putInt("wallpaper_crop_width$suffix", value.framing.ratio?.width ?: 0)
            .putInt("wallpaper_crop_height$suffix", value.framing.ratio?.height ?: 0).apply()
    }

    private fun readWallpaper(orientation: WallpaperOrientation): WallpaperOptions {
        val suffix = orientation.keySuffix
        return WallpaperOptions(
            filename = initial.getString("home_background$suffix", null)?.takeIf(::isAppearanceImageName),
            fit = initial.getBoolean("home_background_fit$suffix", false),
            framing = WallpaperFraming(
                initial.getFloat("wallpaper_zoom$suffix", 1f).coerceIn(1f, 4f),
                initial.getFloat("wallpaper_x$suffix", 0f).coerceIn(-1f, 1f),
                initial.getFloat("wallpaper_y$suffix", 0f).coerceIn(-1f, 1f),
                WallpaperRatio.create(
                    initial.getInt("wallpaper_crop_width$suffix", 0),
                    initial.getInt("wallpaper_crop_height$suffix", 0),
                ),
            ),
        )
    }

    fun setWallpaperBlur(radius: Float, persist: Boolean = false) {
        wallpaperBlur = radius
        if (persist) prefs.edit().putInt("wallpaper_blur", radius.roundToInt()).apply()
    }

    fun updateWallpaperColors(colors: WallpaperColorAdjustments, persist: Boolean = false) {
        wallpaperColors = colors
        if (persist) prefs.edit()
            .putInt("wallpaper_brightness", colors.brightness)
            .putInt("wallpaper_contrast", colors.contrast)
            .putInt("wallpaper_saturation", colors.saturation)
            .apply()
    }

    fun setWallpaperBarTint(bottom: Boolean, alpha: Float, persist: Boolean = false) {
        if (bottom) wallpaperBottomTint = alpha else wallpaperTopTint = alpha
        if (persist) prefs.edit().putInt(
            if (bottom) "wallpaper_bottom_tint" else "wallpaper_top_tint", (alpha * 100).roundToInt(),
        ).apply()
    }

    fun setHomeBackgroundStrength(strength: Float, persist: Boolean = false) {
        homeBackgroundStrength = strength.coerceIn(0.1f, 1f)
        if (persist) prefs.edit().putInt("home_background_strength", (homeBackgroundStrength * 100).roundToInt()).apply()
    }

    fun updateStartupAnimation(enabled: Boolean) {
        startupAnimation = enabled
        prefs.edit().putBoolean("startup_animation", enabled).apply()
    }

    fun updateInterfaceAnimation(enabled: Boolean) {
        interfaceAnimation = enabled
        prefs.edit().putBoolean("interface_animation", enabled).apply()
    }

    internal fun updateLandscapeNavPosition(position: LandscapeNavPosition) {
        landscapeNavPosition = position
        prefs.edit().putString("landscape_nav_position", position.preference).apply()
    }

    fun updateCompactHome(compact: Boolean) {
        compactHome = compact
        prefs.edit().putBoolean("home_compact", compact).apply()
    }

    fun updateHomeLayout(layout: HomeLayout) {
        homeLayout = layout
        prefs.edit().putString("home_layout_style", layout.token).apply()
    }

    val defaultHomeCards: List<CustomHomeCard> get() = legacyHomeCards

    fun savedHomeFrames(wide: Boolean): List<HomeWidgetFrame>? = if (wide) landscapeHomeFrames else portraitHomeFrames

    fun updateHomeFrames(wide: Boolean, frames: List<HomeWidgetFrame>) {
        if (wide) landscapeHomeFrames = frames else portraitHomeFrames = frames
        prefs.edit().putString(if (wide) "home_freeform_landscape" else "home_freeform_portrait", frames.encodeHomeFrames()).apply()
    }

    fun updateStatusBackground(filename: String?) {
        statusBackground = filename
        prefs.edit().putString("home_status_background", filename).apply()
    }

    fun updateStatusBackgroundDim(dim: Float, persist: Boolean = true) {
        statusBackgroundDim = dim.coerceIn(0.25f, 0.85f)
        if (persist) prefs.edit().putFloat("home_status_background_dim", statusBackgroundDim).apply()
    }

    fun updateHomeTitleImage(image: HomeTitleImage, persist: Boolean = true) {
        homeTitleImage = image
        if (persist) {
            prefs.edit().putString("home_title_image", image.filename)
                .putBoolean("home_title_image_enabled", image.enabled)
                .putFloat("home_title_day_alpha", image.dayOpacity)
                .putFloat("home_title_night_alpha", image.nightOpacity)
                .putFloat("home_title_dim", image.dim)
                .putFloat("home_title_offset", image.offset).apply()
        }
    }

    fun resetHomeLayout() {
        homeDisplay = defaultHomeDisplay()
        hideNotices = false
        compactHome = false
        homeLayout = HomeLayout.TingSu
        legacyHomeCards = CustomHomeCard.defaults
        portraitHomeFrames = null
        landscapeHomeFrames = null
        prefs.edit().remove("complete_status").remove("home_display_items")
            .remove("hide_notices").remove("home_compact").remove("home_layout_style")
            .remove("home_custom_order").remove("home_custom_two_columns")
            .remove("home_freeform_portrait").remove("home_freeform_landscape").apply()
    }

    fun updateHideNotices(value: Boolean) {
        hideNotices = value
        prefs.edit().putBoolean("hide_notices", value).apply()
    }

    fun updateStickers(value: List<StatusSticker>, persist: Boolean = true) {
        stickers = value.take(MAX_STICKERS)
        if (persist) persistStickers()
    }

    fun persistStickers() {
        val data = JSONArray()
        stickers.forEach { sticker ->
            data.put(JSONObject().put("file", sticker.filename)
                .put("x", sticker.x.toDouble()).put("y", sticker.y.toDouble())
                .put("scale", sticker.scale.toDouble()).put("angle", sticker.rotation.toDouble())
                .put("corner", sticker.cornerPercent))
        }
        prefs.edit().putString("stickers", data.toString()).apply()
    }

    fun setIcon(icon: Int, themed: Boolean) {
        launcherIcon = icon
        themedIcon = themed
        prefs.edit().putInt("launcher_icon", icon).putBoolean("themed_icon", themed).apply()
    }

    fun updateCustomIcons(value: List<String>) {
        customIcons = value.take(MAX_CUSTOM_ICONS)
        prefs.edit().putStringSet("custom_icons", customIcons.toSet()).apply()
    }

    private fun readStickers(): List<StatusSticker> = runCatching {
        val array = JSONArray(initial.getString("stickers", "[]") ?: "[]")
        (0 until minOf(array.length(), MAX_STICKERS)).mapNotNull { index ->
            val item = array.getJSONObject(index)
            val filename = item.getString("file").takeIf(::isAppearanceImageName) ?: return@mapNotNull null
            StatusSticker(filename,
                item.getDouble("x").toFloat().finiteIn(0f, 1f, 0.65f),
                item.getDouble("y").toFloat().finiteIn(0f, 1f, 0.48f),
                item.getDouble("scale").toFloat().finiteIn(0.4f, 2.5f, 1f),
                item.getDouble("angle").toFloat().finiteIn(-360f, 360f, 0f),
                item.optInt("corner", 22).coerceIn(0, 50))
        }
    }.getOrDefault(emptyList())

    companion object {
        const val MAX_STICKERS = 5
        const val MAX_CUSTOM_ICONS = 12

        @Volatile private var instance: AppearancePreferences? = null
        private var revision by mutableStateOf(0)

        // Applying a theme replaces the in-memory view of appearance settings for active screens.
        fun reload(context: Context) = synchronized(this) {
            instance = AppearancePreferences(context.applicationContext)
            revision++
        }

        fun preview(context: Context, values: Map<String, Any>): AppearancePreferences =
            AppearancePreferences(context.applicationContext, initial = ThemeValues(values))

        fun get(context: Context): AppearancePreferences {
            @Suppress("UNUSED_VARIABLE") val observeRevision = revision
            return instance ?: synchronized(this) {
                instance ?: AppearancePreferences(context.applicationContext).also { instance = it }
            }
        }
    }
}

private fun Float.finiteIn(min: Float, max: Float, fallback: Float): Float =
    if (isFinite()) coerceIn(min, max) else fallback

internal val LocalThemeAppearance = staticCompositionLocalOf<AppearancePreferences?> { null }

@Composable
internal fun currentAppearance(): AppearancePreferences =
    LocalThemeAppearance.current ?: AppearancePreferences.get(LocalContext.current)

@Composable
internal fun appearanceLabel(@StringRes id: Int): String {
    val context = LocalContext.current
    val default = stringResource(id)
    val key = context.resources.getResourceEntryName(id)
    return currentAppearance().getLabel(key) ?: default
}
