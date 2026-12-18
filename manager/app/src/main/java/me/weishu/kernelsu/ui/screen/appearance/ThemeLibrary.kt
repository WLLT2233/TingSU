package me.weishu.kernelsu.ui.screen.appearance

import android.content.Context
import android.content.SharedPreferences
import android.graphics.BitmapFactory
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.materialkolor.dynamiccolor.ColorSpec
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.theme.AppSettings
import me.weishu.kernelsu.ui.theme.ColorMode
import me.weishu.kernelsu.ui.theme.PaletteStyle
import me.weishu.kernelsu.ui.theme.effectiveFor
import org.json.JSONArray
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.Properties
import java.util.UUID

internal class ThemeValues(val all: Map<String, *>) {
    fun getString(key: String, fallback: String?) = all[key] as? String ?: fallback
    fun getBoolean(key: String, fallback: Boolean) = all[key] as? Boolean ?: fallback
    fun getInt(key: String, fallback: Int) = all[key] as? Int ?: fallback
    fun getFloat(key: String, fallback: Float) = all[key] as? Float ?: fallback
    @Suppress("UNCHECKED_CAST")
    fun getStringSet(key: String, fallback: Set<String>?) = all[key] as? Set<String> ?: fallback
}

internal data class ThemePreset(val id: String, val name: String, val values: Map<String, Any>, val directory: File) {
    private val settings get() = ThemeValues(values)
    val style get() = UiStyle.fromValue(settings.getString("ui_mode", null))
    val appSettings: AppSettings
        get() {
            val mode = ColorMode.fromValue(settings.getInt("color_mode", 0))
            val palette = PaletteStyle.entries.firstOrNull { it.name == values["color_style"] } ?: PaletteStyle.TonalSpot
            val spec = ColorSpec.SpecVersion.entries.firstOrNull { it.name == values["color_spec"] }
                ?: ColorSpec.SpecVersion.SPEC_2025
            val resolvedMode = if (style == UiStyle.Material) mode else if (settings.getBoolean("miuix_monet", false)) {
                ColorMode.fromValue(mode.toMonetMode())
            } else ColorMode.fromValue(mode.toNonMonetMode())
            return AppSettings(resolvedMode, settings.getInt("key_color", 0), palette, spec.effectiveFor(palette),
                settings.getBoolean("miuix_pure_black", false))
        }
}

private enum class ValueType { Text, Bool, Int, Float, TextSet }
private val imageKeys = setOf("home_background", "home_background_landscape", "home_status_background", "home_title_image")
private val appearanceTypes = buildMap {
    putAll(imageKeys.associateWith { ValueType.Text })
    for (key in listOf("home_layout_style", "home_custom_order", "home_freeform_portrait", "home_freeform_landscape",
        "landscape_nav_position", "stickers"))
        put(key, ValueType.Text)
    for (key in listOf("home_display_items", "custom_icons")) put(key, ValueType.TextSet)
    for (key in listOf("complete_status", "home_compact", "home_title_image_enabled",
        "startup_animation", "interface_animation", "landscape_top_navigation"))
        put(key, ValueType.Bool)
    for (key in listOf("home_background_strength", "wallpaper_blur", "wallpaper_brightness", "wallpaper_contrast",
        "wallpaper_saturation", "wallpaper_top_tint", "wallpaper_bottom_tint"))
        put(key, ValueType.Int)
    for (key in listOf("home_status_background_dim", "home_title_day_alpha", "home_title_night_alpha", "home_title_dim",
        "home_title_offset"))
        put(key, ValueType.Float)
    for (suffix in listOf("", "_landscape")) {
        put("home_background_fit$suffix", ValueType.Bool)
        for (key in listOf("wallpaper_zoom", "wallpaper_x", "wallpaper_y")) put(key + suffix, ValueType.Float)
        for (key in listOf("wallpaper_crop_width", "wallpaper_crop_height")) put(key + suffix, ValueType.Int)
    }
}
private val colorTypes = buildMap {
    for (key in listOf("ui_mode", "color_style", "color_spec")) put(key, ValueType.Text)
    for (key in listOf("color_mode", "key_color", "module_description_max_lines")) put(key, ValueType.Int)
    for (key in listOf("miuix_monet", "miuix_pure_black", "enable_blur", "enable_floating_bottom_bar",
        "enable_floating_bottom_bar_miuix", "enable_floating_bottom_bar_coui", "enable_navigation_badge"))
        put(key, ValueType.Bool)
    put("page_scale", ValueType.Float)
}
private val labelKey = Regex("label_[a-z0-9_]{1,80}")
private fun typeOf(key: String) = appearanceTypes[key] ?: colorTypes[key] ?: ValueType.Text.takeIf { labelKey.matches(key) }
private fun isAppearanceKey(key: String) = key in appearanceTypes || labelKey.matches(key)
private const val MAX_SAVED_THEMES = 16
private const val MAX_LIBRARY_BYTES = 192L * 1024 * 1024

internal class ThemeLibrary(private val context: Context) {
    private val root get() = File(context.filesDir, "theme-library")
    private val appearance get() = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
    private val colors get() = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val library get() = context.getSharedPreferences("theme-library", Context.MODE_PRIVATE)

    fun list(): List<ThemePreset> = root.listFiles().orEmpty()
        .filter { it.isDirectory && runCatching { UUID.fromString(it.name).toString() == it.name }.getOrDefault(false) }
        .sortedByDescending { it.lastModified() }
        .mapNotNull { dir -> runCatching { readPreset(dir) }.getOrNull() }

    fun save(name: String): ThemePreset = create { dir ->
        val values = buildMap {
            appearance.all.forEach { (key, value) -> if (value != null && isAppearanceKey(key)) put(key, value) }
            colors.all.forEach { (key, value) -> if (value != null && key in colorTypes) put(key, value) }
        }
        val manifest = Properties().apply {
            setProperty("format", "1")
            setProperty("name", validateName(name))
            values.forEach { (key, value) ->
                setProperty(key, if (value is Set<*>) value.joinToString("|") else value.toString())
            }
        }
        val parsed = parseValues(manifest)
        assetNames(parsed).forEach { image ->
            val source = appearanceImage(context, image)
            validateImage(source)
            source.copyTo(File(dir, image))
        }
        File(dir, THEME_MANIFEST).outputStream().use { manifest.store(it, null) }
    }

    fun import(input: InputStream): ThemePreset = create { dir -> ThemePack.read(input, dir) }

    fun export(preset: ThemePreset, output: OutputStream) = ThemePack.write(preset.directory, output)

    fun remove(preset: ThemePreset) {
        synchronized(lock) {
            check(preset.directory.parentFile == root && preset.directory.deleteRecursively())
        }
    }

    private fun create(stage: (File) -> Unit): ThemePreset = synchronized(lock) {
        require(list().size < MAX_SAVED_THEMES) { "Theme library is full" }
        root.mkdirs()
        val id = UUID.randomUUID().toString()
        val staging = File(root, ".$id")
        check(staging.mkdir())
        try {
            stage(staging)
            val preset = readPreset(staging)
            val assets = assetNames(preset.values)
            require(staging.list()?.toSet() == assets + THEME_MANIFEST)
            assets.forEach { validateImage(File(staging, it)) }
            val incoming = staging.listFiles().orEmpty().sumOf { it.length() }
            val used = root.listFiles().orEmpty().filter { it != staging && !it.name.startsWith('.') }
                .sumOf { dir -> dir.listFiles().orEmpty().sumOf { it.length() } }
            require(incoming <= MAX_THEME_BYTES && used + incoming <= MAX_LIBRARY_BYTES)
            val saved = File(root, id)
            check(staging.renameTo(saved))
            preset.copy(id = id, directory = saved)
        } finally {
            staging.deleteRecursively()
        }
    }

    // Copy into unique active filenames so editing the current theme cannot mutate the library.
    fun apply(preset: ThemePreset) = synchronized(lock) {
        val currentAssets = library.getStringSet("active_theme_assets", emptySet()).orEmpty()
        val names = assetNames(preset.values).associateWith { "${UUID.randomUUID()}.png" }
        val created = mutableListOf<File>()
        var committed = false
        try {
            names.forEach { (before, after) ->
                val file = appearanceImage(context, after)
                file.parentFile?.mkdirs()
                created += file
                File(preset.directory, before).copyTo(file)
            }
            val remapped = preset.values.mapValues { (key, value) ->
                when {
                    key in imageKeys -> names.getValue(value as String)
                    key == "custom_icons" -> (value as Set<*>).map { names.getValue(it as String) }.toSet()
                    key == "stickers" -> JSONArray(value as String).let { array ->
                        for (index in 0 until array.length()) {
                            val entry = array.getJSONObject(index)
                            entry.put("file", names.getValue(entry.getString("file")))
                        }
                        array.toString()
                    }
                    else -> value
                }
            }
            val appearanceEdit = appearance.edit()
            appearance.all.keys.filter(::isAppearanceKey).forEach { appearanceEdit.remove(it) }
            val colorEdit = colors.edit()
            colorTypes.keys.forEach { colorEdit.remove(it) }
            remapped.forEach { (key, value) ->
                (if (isAppearanceKey(key)) appearanceEdit else colorEdit).putThemeValue(key, value)
            }
            // apply() publishes the new values together in each store before notifying observers.
            appearanceEdit.apply()
            AppearancePreferences.reload(context)
            colorEdit.apply()
            library.edit().putStringSet("active_theme_assets", names.values.toSet()).apply()
            committed = true
            currentAssets.filter(::isAppearanceImageName).forEach { appearanceImage(context, it).delete() }
        } finally {
            if (!committed) created.forEach { it.delete() }
        }
    }

    private fun readPreset(dir: File): ThemePreset {
        val manifest = File(dir, THEME_MANIFEST)
        require(manifest.length() in 1..65536)
        val data = Properties().apply { manifest.inputStream().use { load(it) } }
        require(data.getProperty("format") == "1")
        return ThemePreset(dir.name, validateName(data.getProperty("name", "")), parseValues(data), dir)
    }

    private fun parseValues(data: Properties): Map<String, Any> = buildMap {
        data.stringPropertyNames().filterNot { it == "format" || it == "name" }.forEach { key ->
            val value = data.getProperty(key)
            require(value.length <= if (key == "stickers") 4096 else 1024)
            put(key, when (typeOf(key)) {
                ValueType.Text -> when {
                    key == "ui_mode" -> value.also { require(UiStyle.entries.any { style -> style.value == it }) }
                    labelKey.matches(key) -> value.also { require(it.length <= 160) }
                    else -> value
                }
                ValueType.Bool -> value.toBooleanStrict()
                ValueType.Int -> value.toInt().let { if (key == "module_description_max_lines") it.coerceIn(1, 5) else it }
                ValueType.Float -> value.toFloat().also { require(it.isFinite()) }
                    .let { if (key == "page_scale") it.coerceIn(0.8f, 1.1f) else it }
                ValueType.TextSet -> if (value.isEmpty()) emptySet<String>() else value.split('|').toSet()
                null -> error("Unknown theme option")
            })
        }
    }

    private fun assetNames(values: Map<String, Any>): Set<String> = buildSet {
        imageKeys.mapNotNullTo(this) { values[it] as? String }
        (values["custom_icons"] as? Set<*>)?.let { icons ->
            require(icons.size <= AppearancePreferences.MAX_CUSTOM_ICONS)
            icons.forEach { add(it as String) }
        }
        (values["stickers"] as? String)?.let { raw ->
            val stickers = JSONArray(raw)
            require(stickers.length() <= AppearancePreferences.MAX_STICKERS)
            repeat(stickers.length()) { index ->
                val item = stickers.getJSONObject(index)
                require(listOf("x", "y", "scale", "angle").all { item.getDouble(it).isFinite() })
                add(item.getString("file"))
            }
        }
        require(all(::isAppearanceImageName))
    }

    private fun validateImage(file: File) {
        require(file.isFile && file.length() in 1..MAX_THEME_IMAGE_BYTES)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        require(bounds.outMimeType == "image/png" && bounds.outWidth in 1..1920 && bounds.outHeight in 1..1920)
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = 4 })
        checkNotNull(bitmap).recycle()
    }

    private companion object {
        val lock = Any()
        fun validateName(name: String): String = name.trim().also {
            require(it.length in 1..64 && it.none { char -> char.isISOControl() })
        }
    }
}

private fun SharedPreferences.Editor.putThemeValue(key: String, value: Any) {
    when (value) {
        is Int -> putInt(key, value)
        is Float -> putFloat(key, value)
        is Boolean -> putBoolean(key, value)
        is String -> putString(key, value)
        is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toSet())
        else -> error("Invalid theme value")
    }
}

internal val LocalThemeImageDirectory = staticCompositionLocalOf<File?> { null }

@Composable
internal fun themeImageFile(filename: String): File =
    LocalThemeImageDirectory.current?.let {
        require(isAppearanceImageName(filename))
        File(it, filename)
    } ?: appearanceImage(LocalContext.current, filename)
