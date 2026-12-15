package me.weishu.kernelsu.ui.screen.appearance

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.TextField as CouiTextField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.component.ImportFileType
import me.weishu.kernelsu.ui.component.rememberFloatingSingleFilePicker
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import kotlin.math.roundToInt

@Composable
internal fun HomeDisplayControls(prefs: AppearancePreferences) {
    AppearancePanel(Modifier.fillMaxWidth()) {
        AppearanceCopy(stringResource(R.string.appearance_home_display), Modifier.padding(16.dp), title = true)
        HomeDisplayItem.entries.forEach { item ->
            AppearanceToggle(
                title = appearanceLabel(item.title),
                checked = item in prefs.homeDisplay,
                onChange = { prefs.setHomeDisplay(item, it) },
                summary = if (item == HomeDisplayItem.ModuleCount) stringResource(R.string.appearance_module_count_summary) else null,
            )
        }
        AppearanceToggle(
            title = appearanceLabel(R.string.appearance_hide_notices),
            checked = prefs.hideNotices,
            onChange = prefs::updateHideNotices,
            summary = stringResource(R.string.appearance_hide_notices_summary),
        )
        AppearanceToggle(stringResource(R.string.appearance_compact_home), prefs.compactHome, prefs::updateCompactHome)
        AppearanceAction(stringResource(R.string.appearance_reset_home_layout), prefs::resetHomeLayout)
    }
}

@Composable
internal fun HomeBackgroundControls(prefs: AppearancePreferences) {
    AppearancePanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppearanceCopy(stringResource(R.string.appearance_home_background), title = true)
            AppearanceCopy(stringResource(R.string.appearance_home_background_summary))
            WallpaperSlotControls(prefs, WallpaperOrientation.Portrait)
            WallpaperSlotControls(prefs, WallpaperOrientation.Landscape)
            if (prefs.hasAnyWallpaper) {
                AppearanceCopy(stringResource(R.string.wallpaper_shared_effects), title = true)
                Box(Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(14.dp))) {
                    AppBackground {}
                }
                AppearanceCopy(stringResource(R.string.appearance_background_strength, (prefs.homeBackgroundStrength * 100).roundToInt()))
                val onChange: (Float) -> Unit = { prefs.setHomeBackgroundStrength(it) }
                val onFinish = { prefs.setHomeBackgroundStrength(prefs.homeBackgroundStrength, persist = true) }
                AppearanceSlider(prefs.homeBackgroundStrength, onChange, onFinish, 0.1f..1f)
                AppearanceCopy(stringResource(R.string.wallpaper_blur, prefs.wallpaperBlur.roundToInt()))
                AppearanceSlider(prefs.wallpaperBlur, { prefs.setWallpaperBlur(it) },
                    { prefs.setWallpaperBlur(prefs.wallpaperBlur, persist = true) }, 0f..40f)
                WallpaperColorControls(prefs)
                for (bottom in listOf(false, true)) {
                    val tint = if (bottom) prefs.wallpaperBottomTint else prefs.wallpaperTopTint
                    AppearanceCopy(stringResource(if (bottom) R.string.wallpaper_bottom_tint else R.string.wallpaper_top_tint,
                        (tint * 100).roundToInt()))
                    AppearanceSlider(tint, { prefs.setWallpaperBarTint(bottom, it) }, {
                        prefs.setWallpaperBarTint(bottom,
                            if (bottom) prefs.wallpaperBottomTint else prefs.wallpaperTopTint, persist = true)
                    }, 0f..1f)
                }
            }
        }
    }
}

@Composable
private fun WallpaperColorControls(prefs: AppearancePreferences) {
    val colors = prefs.wallpaperColors
    val save = { prefs.updateWallpaperColors(prefs.wallpaperColors, persist = true) }
    AppearanceCopy(stringResource(R.string.wallpaper_brightness, colors.brightness))
    AppearanceSlider(colors.brightness.toFloat(), {
        prefs.updateWallpaperColors(prefs.wallpaperColors.copy(brightness = it.roundToInt()))
    }, save, -50f..50f)
    AppearanceCopy(stringResource(R.string.wallpaper_contrast, colors.contrast))
    AppearanceSlider(colors.contrast.toFloat(), {
        prefs.updateWallpaperColors(prefs.wallpaperColors.copy(contrast = it.roundToInt()))
    }, save, 50f..150f)
    AppearanceCopy(stringResource(R.string.wallpaper_saturation, colors.saturation))
    AppearanceSlider(colors.saturation.toFloat(), {
        prefs.updateWallpaperColors(prefs.wallpaperColors.copy(saturation = it.roundToInt()))
    }, save, 0f..200f)
    AppearanceAction(
        text = stringResource(R.string.wallpaper_reset_colors),
        onClick = { prefs.updateWallpaperColors(WallpaperColorAdjustments(), persist = true) },
        enabled = colors != WallpaperColorAdjustments(),
    )
}

@Composable
private fun WallpaperSlotControls(prefs: AppearancePreferences, orientation: WallpaperOrientation) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    var cropping by rememberSaveable { mutableStateOf(false) }
    var selectingOnline by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(
        if (orientation == WallpaperOrientation.Landscape) R.string.wallpaper_landscape else R.string.wallpaper_portrait,
    )
    val wallpaper = prefs.wallpaper(orientation)
    fun startImport(loadImage: () -> String?) {
        if (importing) return
        importing = true
        scope.launch {
            var imported: String? = null
            var committed = false
            try {
                withContext(Dispatchers.IO) {
                    imported = runCatching(loadImage).getOrNull()
                }
                val filename = imported
                if (filename != null) {
                    val current = prefs.wallpaper(orientation)
                    val previous = current.filename
                    prefs.updateWallpaper(orientation, current.withImage(filename))
                    committed = true
                    if (previous != null && !prefs.referencesWallpaper(previous)) {
                        withContext(Dispatchers.IO + NonCancellable) { appearanceImage(context, previous).delete() }
                    }
                } else {
                    Toast.makeText(context, R.string.appearance_import_failed, Toast.LENGTH_SHORT).show()
                }
            } finally {
                val unused = imported
                if (unused != null && !committed) withContext(Dispatchers.IO + NonCancellable) { appearanceImage(context, unused).delete() }
                importing = false
            }
        }
    }
    val pickImage = rememberFloatingSingleFilePicker(R.string.appearance_choose_background, ImportFileType.Wallpaper) { uri ->
        startImport { importHomeBackground(context, uri) }
    }
    Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AppearanceCopy(title, title = true)
        if (orientation == WallpaperOrientation.Landscape && wallpaper.filename == null) {
            AppearanceCopy(stringResource(R.string.wallpaper_landscape_fallback))
        }
        if (wallpaper.filename != null) {
            AppearanceToggle(stringResource(R.string.appearance_background_fit), wallpaper.fit, { fit ->
                prefs.updateWallpaper(orientation, prefs.wallpaper(orientation).copy(fit = fit))
            }, summary = stringResource(R.string.appearance_background_fit_summary))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AppearanceAction(stringResource(R.string.appearance_choose_background), pickImage, enabled = !importing)
            AppearanceAction(stringResource(R.string.wallpaper_online), { selectingOnline = true }, enabled = !importing)
            if (wallpaper.filename != null) {
                AppearanceAction(stringResource(R.string.wallpaper_crop), { cropping = true }, enabled = !importing)
                AppearanceAction(
                    stringResource(R.string.appearance_remove_background),
                    enabled = !importing,
                    onClick = {
                        val current = prefs.wallpaper(orientation)
                        val previous = current.filename ?: return@AppearanceAction
                        prefs.updateWallpaper(orientation, current.withImage(null))
                        if (!prefs.referencesWallpaper(previous)) {
                            scope.launch(Dispatchers.IO) { appearanceImage(context, previous).delete() }
                        }
                    },
                )
            }
        }
    }
    if (selectingOnline) {
        OnlineWallpaperDialog(orientation, onDismiss = { selectingOnline = false }) { bitmap ->
            selectingOnline = false
            startImport { saveHomeBackground(context, bitmap) }
        }
    }
    if (cropping && wallpaper.filename != null) {
        key(wallpaper.filename) {
            WallpaperCropDialog(
                wallpaper.filename, wallpaper.framing, orientation,
                onSave = { framing -> prefs.updateWallpaper(orientation, wallpaper.copy(framing = framing, fit = framing.ratio != null)) },
                onDismiss = { cropping = false },
            )
        }
    }
}

private val wallpaperRatioPresets = listOfNotNull(
    WallpaperRatio.create(1, 1),
    WallpaperRatio.create(3, 4),
    WallpaperRatio.create(4, 3),
    WallpaperRatio.create(9, 16),
    WallpaperRatio.create(16, 9),
)

@Composable
private fun WallpaperCropDialog(
    filename: String,
    initialFraming: WallpaperFraming,
    orientation: WallpaperOrientation,
    onSave: (WallpaperFraming) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val bitmap = rememberAppearanceBitmap(filename)
    val window = LocalWindowInfo.current.containerSize
    val screenRatio = orientation.cropAspectRatio(window.width, window.height)
    val maxHeight = with(LocalDensity.current) { (window.height * 0.4f).toDp().coerceIn(60.dp, 300.dp) }
    val contentHeight = with(LocalDensity.current) { (window.height * 0.52f).toDp().coerceAtLeast(110.dp) }
    val screenIndex = 0
    val customIndex = wallpaperRatioPresets.size + 1
    var selectedIndex by rememberSaveable {
        mutableIntStateOf(if (initialFraming.ratio == null) screenIndex
            else wallpaperRatioPresets.indexOf(initialFraming.ratio).let { if (it >= 0) it + 1 else customIndex })
    }
    var zoomFactor by rememberSaveable { mutableFloatStateOf(initialFraming.zoom) }
    var cropX by rememberSaveable { mutableFloatStateOf(initialFraming.x) }
    var cropY by rememberSaveable { mutableFloatStateOf(initialFraming.y) }
    val widthField = rememberTextFieldState((initialFraming.ratio?.width ?: 4).toString())
    val heightField = rememberTextFieldState((initialFraming.ratio?.height ?: 3).toString())
    val selectedRatio = when (selectedIndex) {
        screenIndex -> null
        customIndex -> WallpaperRatio.create(
            widthField.text.toString().toIntOrNull() ?: 0,
            heightField.text.toString().toIntOrNull() ?: 0,
        )
        else -> wallpaperRatioPresets[selectedIndex - 1]
    }
    val aspect = selectedRatio?.aspect ?: screenRatio
    val framing = WallpaperFraming(zoomFactor, cropX, cropY, selectedRatio)
    AppearanceDialog(
        title = stringResource(R.string.wallpaper_crop),
        onDismiss = onDismiss,
        confirmLabel = stringResource(android.R.string.ok),
        cancelLabel = stringResource(android.R.string.cancel),
        onConfirm = {
            if (selectedIndex == customIndex && selectedRatio == null) {
                Toast.makeText(context, R.string.wallpaper_crop_invalid_ratio, Toast.LENGTH_SHORT).show()
            } else if (bitmap != null) {
                onSave(framing)
                onDismiss()
            }
        },
        content = {
            if (bitmap == null) {
                AppearanceCopy(stringResource(R.string.refresh_refresh))
            } else {
                Column(
                    Modifier.heightIn(max = contentHeight).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppearanceCopy(stringResource(R.string.wallpaper_crop_hint))
                    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        val pixel = with(LocalDensity.current) { 1f.toDp() }
                        val width = minOf(maxWidth, maxHeight * aspect)
                        Box(Modifier.size(width.coerceAtLeast(pixel), (width / aspect).coerceAtLeast(pixel))
                            .border(1.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(0.dp))
                            .pointerInput(bitmap, aspect) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val transform = WallpaperFraming(zoomFactor, cropX, cropY).transform(
                                        size.width.toFloat(), size.height.toFloat(), bitmap.width, bitmap.height,
                                        zoom, pan.x, pan.y,
                                    )
                                    zoomFactor = transform.zoom
                                    cropX = transform.x
                                    cropY = transform.y
                                }
                            }
                        ) {
                            WallpaperImage(bitmap, Modifier.matchParentSize(), fit = selectedRatio != null, framing = framing)
                            Canvas(Modifier.matchParentSize()) {
                                for (line in 1..2) {
                                    val x = size.width * line / 3
                                    val y = size.height * line / 3
                                    val grid = Color.White.copy(alpha = 0.5f)
                                    drawLine(grid, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                                    drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                                }
                            }
                        }
                    }
                    val labels = listOf(stringResource(R.string.wallpaper_crop_screen)) +
                        wallpaperRatioPresets.map(WallpaperRatio::toString) + stringResource(R.string.wallpaper_crop_custom)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        labels.forEachIndexed { index, label ->
                            AppearanceAction(if (index == selectedIndex) "\u2713 $label" else label, { selectedIndex = index })
                        }
                    }
                    if (selectedIndex == customIndex) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CropRatioField(R.string.wallpaper_crop_width, widthField, Modifier.weight(1f))
                            CropRatioField(R.string.wallpaper_crop_height, heightField, Modifier.weight(1f))
                        }
                    }
                    AppearanceSlider(zoomFactor, { zoomFactor = it }, {}, 1f..4f)
                    AppearanceAction(stringResource(R.string.wallpaper_reset_crop), {
                        zoomFactor = 1f
                        cropX = 0f
                        cropY = 0f
                    })
                }
            }
        },
    )
}

@Composable
private fun CropRatioField(label: Int, state: TextFieldState, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AppearanceCopy(stringResource(label))
        val keyboard = KeyboardOptions(keyboardType = KeyboardType.Number)
        val line = TextFieldLineLimits.SingleLine
        when (LocalUiStyle.current) {
            UiStyle.Coui -> CouiTextField(state = state, lineLimits = line, keyboardOptions = keyboard)
            UiStyle.Miuix -> MiuixTextField(state = state, lineLimits = line, keyboardOptions = keyboard)
            UiStyle.Material -> OutlinedTextField(state = state, lineLimits = line, keyboardOptions = keyboard)
        }
    }
}
