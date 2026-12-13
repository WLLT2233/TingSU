package me.weishu.kernelsu.ui.screen.appearance

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import io.github.suqi8.coui.kmp.theme.COUITheme
import me.weishu.kernelsu.ui.screen.home.InfoCardCoui
import me.weishu.kernelsu.ui.screen.home.StatusCardCoui
import me.weishu.kernelsu.ui.LocalUiStyle
import me.weishu.kernelsu.ui.UiStyle
import me.weishu.kernelsu.ui.screen.home.HomeWarnings
import me.weishu.kernelsu.ui.screen.home.HomeUiState
import me.weishu.kernelsu.ui.screen.home.InfoCardMaterial
import me.weishu.kernelsu.ui.screen.home.InfoCardMiuix
import me.weishu.kernelsu.ui.screen.home.StatusCardMaterial
import me.weishu.kernelsu.ui.screen.home.StatusCardMiuix
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun AppearanceImage(
    filename: String,
    modifier: Modifier,
    description: String? = null,
    contentScale: ContentScale = ContentScale.Fit,
    alpha: Float = 1f,
) {
    rememberAppearanceBitmap(filename)?.let { image ->
        Image(image, description, modifier, contentScale = contentScale, alpha = alpha)
    }
}

@Composable
internal fun rememberAppearanceBitmap(filename: String?): ImageBitmap? = key(filename) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, filename, context) {
        if (filename != null) value = withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(appearanceImage(context, filename).absolutePath)?.asImageBitmap()
        }
    }
    bitmap
}

@Composable
internal fun BoxScope.HomeBackgroundLayer(prefs: AppearancePreferences) {
    rememberAppearanceBitmap(prefs.homeBackground)?.let { bitmap ->
        WallpaperImage(
            bitmap = bitmap,
            modifier = Modifier.matchParentSize(),
            fit = prefs.fitHomeBackground,
            framing = prefs.wallpaperFraming,
            alpha = prefs.homeBackgroundStrength,
            blur = prefs.wallpaperBlur,
        )
    }
}

@Composable
internal fun StatusStickerLayer(content: @Composable BoxScope.() -> Unit) {
    val prefs = AppearancePreferences.get(LocalContext.current)
    val artwork = prefs.stickers.mapNotNull { sticker ->
        key(sticker.filename) { rememberAppearanceBitmap(sticker.filename)?.let { sticker to it } }
    }
    Box(
        Modifier.fillMaxWidth().drawWithCache {
            // Decorative images must not participate in the card's intrinsic measurement.
            val layers = artwork.mapNotNull { (sticker, bitmap) ->
                val slot = statusStickerPlacement(
                    size.width.toInt(), size.height.toInt(), 48.dp.toPx(),
                    sticker.x, sticker.y, sticker.scale, sticker.rotation,
                )
                val fit = fitStatusSticker(slot, bitmap.width, bitmap.height, sticker.cornerPercent)
                    ?: return@mapNotNull null
                val bounds = Rect(
                    fit.left.toFloat(), fit.top.toFloat(), (fit.left + fit.width).toFloat(), (fit.top + fit.height).toFloat(),
                )
                StickerDrawLayer(
                    bitmap, fit, sticker.rotation, Offset(slot.left + slot.side / 2f, slot.top + slot.side / 2f),
                    Path().apply { addRoundRect(RoundRect(bounds, CornerRadius(fit.radius))) },
                )
            }
            onDrawWithContent {
                layers.forEach { layer ->
                    rotate(layer.rotation, layer.pivot) {
                        clipPath(layer.outline) {
                            drawImage(
                                layer.bitmap,
                                dstOffset = IntOffset(layer.fit.left, layer.fit.top),
                                dstSize = IntSize(layer.fit.width, layer.fit.height),
                            )
                        }
                    }
                }
                drawContent()
            }
        },
        content = content,
    )
}

private data class StickerDrawLayer(
    val bitmap: ImageBitmap,
    val fit: StickerImagePlacement,
    val rotation: Float,
    val pivot: Offset,
    val outline: Path,
)

@Composable
internal fun AppearancePreview(state: HomeUiState, modifier: Modifier = Modifier) {
    val mode = LocalUiStyle.current.label
    var enlarged by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppearancePanel(Modifier.fillMaxWidth(), onClick = { enlarged = true }) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AppearanceCopy(stringResource(R.string.appearance_preview, mode), title = true)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    val swatches = when (LocalUiStyle.current) {
                        UiStyle.Coui -> COUITheme.colorScheme.let { listOf(it.primary, it.containerTheme, it.labelSecondary) }
                        UiStyle.Miuix -> MiuixTheme.colorScheme.let { listOf(it.primary, it.secondaryContainer, it.onSurfaceVariantSummary) }
                        UiStyle.Material -> MaterialTheme.colorScheme.let { listOf(it.primary, it.primaryContainer, it.onSurfaceVariant) }
                    }
                    swatches.forEach {
                        Box(Modifier.size(14.dp).background(it, CircleShape))
                    }
                }
                AppearanceCopy(stringResource(R.string.appearance_preview_summary))
            }
        }
        HomeAppearanceDetails(state, Modifier.heightIn(max = 300.dp))
    }
    if (enlarged) AppearanceDialog(
        title = stringResource(R.string.appearance_preview, mode),
        onDismiss = { enlarged = false },
        confirmLabel = stringResource(R.string.close),
        onConfirm = { enlarged = false },
        content = { HomeAppearanceDetails(state, Modifier.heightIn(max = 440.dp)) },
    )
}

@Composable
private fun homePreviewBackgroundColor() = when (LocalUiStyle.current) {
    UiStyle.Coui -> COUITheme.colorScheme.backgroundWithCard
    UiStyle.Miuix -> MiuixTheme.colorScheme.background
    UiStyle.Material -> MaterialTheme.colorScheme.surfaceContainer
}

@Composable
private fun PreviewStatusCard(state: HomeUiState) {
    when (LocalUiStyle.current) {
        UiStyle.Coui -> StatusCardCoui(state)
        UiStyle.Miuix -> StatusCardMiuix(state)
        UiStyle.Material -> StatusCardMaterial(state)
    }
}

@Composable
private fun HomeAppearanceDetails(state: HomeUiState, modifier: Modifier) {
    val prefs = AppearancePreferences.get(LocalContext.current)
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(homePreviewBackgroundColor())) {
        HomeBackgroundLayer(prefs)
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(if (prefs.compactHome) 6.dp else 12.dp),
        ) {
            AppearancePanel(Modifier.fillMaxWidth()) {
                AppearanceCopy(appearanceLabel(R.string.app_name), Modifier.padding(12.dp), title = true)
            }
            PreviewStatusCard(state)
            HomeWarnings(state, actions = null, appearance = prefs)
            when (LocalUiStyle.current) {
                UiStyle.Coui -> InfoCardCoui(state.systemInfo, prefs.homeDisplay)
                UiStyle.Miuix -> InfoCardMiuix(state.systemInfo, prefs.homeDisplay, Modifier.fillMaxWidth())
                UiStyle.Material -> InfoCardMaterial(state.systemInfo, prefs.homeDisplay)
            }
        }
    }
}

@Composable
internal fun StickerEditor(prefs: AppearancePreferences, state: HomeUiState, notify: (Int) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    val addSticker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && prefs.stickers.size < AppearancePreferences.MAX_STICKERS && !importing) scope.launch {
            importing = true
            try {
                val name = withContext(Dispatchers.IO) { runCatching { importSticker(context, uri) }.getOrNull() }
                if (name == null) notify(R.string.appearance_import_failed)
                else {
                    prefs.updateStickers(prefs.stickers + StatusSticker(name))
                    selected = name
                }
            } finally {
                importing = false
            }
        }
    }
    val stickers = prefs.stickers
    val activeSticker = stickers.firstOrNull { it.filename == selected } ?: stickers.firstOrNull()
    LaunchedEffect(stickers) {
        delay(350)
        prefs.persistStickers()
    }
    DisposableEffect(prefs) { onDispose { prefs.persistStickers() } }
    AppearancePanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppearanceCopy(stringResource(R.string.appearance_stickers), title = true)
            AppearanceCopy(stringResource(R.string.appearance_sticker_summary, stickers.size))
            Box(
                Modifier.fillMaxWidth()
                    .pointerInput(activeSticker?.filename) {
                        val target = activeSticker?.filename ?: return@pointerInput
                        detectTransformGestures { _, pan, zoom, rotate ->
                            if (size.width <= 0 || size.height <= 0) return@detectTransformGestures
                            prefs.updateStickers(prefs.stickers.map { sticker ->
                                if (sticker.filename != target) sticker else sticker.copy(
                                    x = (sticker.x + pan.x / size.width).coerceIn(0f, 1f),
                                    y = (sticker.y + pan.y / size.height).coerceIn(0f, 1f),
                                    scale = (sticker.scale * zoom).coerceIn(0.4f, 2.5f),
                                    rotation = (sticker.rotation + rotate) % 360f,
                                )
                            }, persist = false)
                        }
                    }
            ) {
                PreviewStatusCard(state)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                stickers.forEachIndexed { index, sticker ->
                    val isSelected = sticker.filename == activeSticker?.filename
                    val border = when (LocalUiStyle.current) {
                        UiStyle.Coui -> with(COUITheme.colorScheme) { if (isSelected) primary else divider }
                        UiStyle.Miuix -> if (isSelected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary
                        UiStyle.Material -> if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    }
                    AppearanceImage(sticker.filename, Modifier.size(40.dp).clip(RoundedCornerShape(8.dp))
                        .border(1.dp, border, RoundedCornerShape(8.dp)).clickable { selected = sticker.filename },
                        stringResource(R.string.appearance_sticker, index + 1))
                }
            }
            if (activeSticker != null) {
                AppearanceCopy(stringResource(R.string.appearance_sticker_corner, activeSticker.cornerPercent))
                AppearanceSlider(activeSticker.cornerPercent.toFloat(), { corner ->
                    prefs.updateStickers(prefs.stickers.map {
                        if (it.filename == activeSticker.filename) it.copy(cornerPercent = corner.toInt()) else it
                    }, persist = false)
                }, prefs::persistStickers, 0f..50f)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AppearanceAction(stringResource(R.string.appearance_add_sticker), onClick = { addSticker.launch("image/*") },
                    enabled = !importing && stickers.size < AppearancePreferences.MAX_STICKERS)
                AppearanceAction(stringResource(R.string.appearance_remove_sticker), onClick = {
                    val name = activeSticker?.filename ?: return@AppearanceAction
                    prefs.updateStickers(stickers.filterNot { it.filename == name })
                    selected = prefs.stickers.firstOrNull()?.filename
                    scope.launch(Dispatchers.IO) { appearanceImage(context, name).delete() }
                }, enabled = activeSticker != null)
            }
        }
    }
}
