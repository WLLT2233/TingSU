package me.weishu.kernelsu.ui.screen.appearance

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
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
                AppearanceCopy(stringResource(R.string.appearance_background_strength, (prefs.homeBackgroundStrength * 100).roundToInt()))
                val onChange: (Float) -> Unit = { prefs.setHomeBackgroundStrength(it) }
                val onFinish = { prefs.setHomeBackgroundStrength(prefs.homeBackgroundStrength, persist = true) }
                AppearanceSlider(prefs.homeBackgroundStrength, onChange, onFinish, 0.1f..1f)
                AppearanceCopy(stringResource(R.string.wallpaper_blur, prefs.wallpaperBlur.roundToInt()))
                AppearanceSlider(prefs.wallpaperBlur, { prefs.setWallpaperBlur(it) },
                    { prefs.setWallpaperBlur(prefs.wallpaperBlur, persist = true) }, 0f..40f)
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
private fun WallpaperSlotControls(prefs: AppearancePreferences, orientation: WallpaperOrientation) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    var cropping by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(
        if (orientation == WallpaperOrientation.Landscape) R.string.wallpaper_landscape else R.string.wallpaper_portrait,
    )
    val wallpaper = prefs.wallpaper(orientation)
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || importing) return@rememberLauncherForActivityResult
        scope.launch {
            importing = true
            var imported: String? = null
            var committed = false
            try {
                withContext(Dispatchers.IO) {
                    imported = runCatching { importHomeBackground(context, uri) }.getOrNull()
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
            AppearanceAction(stringResource(R.string.appearance_choose_background), enabled = !importing, onClick = {
                pickImage.launch(arrayOf("image/png", "image/jpeg", "image/webp"))
            })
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
    if (cropping && wallpaper.filename != null) {
        key(wallpaper.filename) {
            WallpaperCropDialog(
                wallpaper.filename, wallpaper.framing, orientation,
                onSave = { framing -> prefs.updateWallpaper(orientation, wallpaper.copy(framing = framing, fit = false)) },
                onDismiss = { cropping = false },
            )
        }
    }
}

@Composable
private fun WallpaperCropDialog(
    filename: String,
    initialFraming: WallpaperFraming,
    orientation: WallpaperOrientation,
    onSave: (WallpaperFraming) -> Unit,
    onDismiss: () -> Unit,
) {
    val bitmap = rememberAppearanceBitmap(filename)
    val window = LocalWindowInfo.current.containerSize
    val ratio = orientation.cropAspectRatio(window.width, window.height)
    val maxHeight = with(LocalDensity.current) { (window.height * 0.4f).toDp().coerceIn(60.dp, 300.dp) }
    val contentHeight = with(LocalDensity.current) { (window.height * 0.52f).toDp().coerceAtLeast(110.dp) }
    var framing by remember { mutableStateOf(initialFraming) }
    AppearanceDialog(
        title = stringResource(R.string.wallpaper_crop),
        onDismiss = onDismiss,
        confirmLabel = stringResource(android.R.string.ok),
        cancelLabel = stringResource(android.R.string.cancel),
        onConfirm = {
            if (bitmap != null) onSave(framing)
            onDismiss()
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
                        val width = minOf(maxWidth, maxHeight * ratio)
                        WallpaperImage(bitmap, Modifier.size(width, width / ratio).pointerInput(bitmap) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                framing = framing.transform(size.width.toFloat(), size.height.toFloat(),
                                    bitmap.width, bitmap.height, zoom, pan.x, pan.y)
                            }
                        }, fit = false, framing = framing)
                    }
                    AppearanceSlider(framing.zoom, { framing = framing.copy(zoom = it) }, {}, 1f..4f)
                    AppearanceAction(stringResource(R.string.wallpaper_reset_crop), { framing = WallpaperFraming() })
                }
            }
        },
    )
}
