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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.LocalUiMode
import me.weishu.kernelsu.ui.UiMode
import me.weishu.kernelsu.ui.screen.home.HomePreviewCount
import me.weishu.kernelsu.ui.screen.home.HomeUiState
import me.weishu.kernelsu.ui.screen.home.InfoCardMaterial
import me.weishu.kernelsu.ui.screen.home.InfoCardMiuix
import me.weishu.kernelsu.ui.screen.home.StatusCardMaterial
import me.weishu.kernelsu.ui.screen.home.StatusCardMiuix
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun AppearanceMaterialColors(content: @Composable () -> Unit) {
    if (LocalUiMode.current != UiMode.Miuix) {
        content()
        return
    }
    val c = MiuixTheme.colorScheme
    val base = if (isInDarkTheme()) darkColorScheme() else lightColorScheme()
    MaterialTheme(base.copy(
        primary = c.primary, onPrimary = c.onPrimary,
        primaryContainer = c.secondaryContainer, onPrimaryContainer = c.onSecondaryContainer,
        background = c.background, onBackground = c.onBackground,
        surface = c.surface, onSurface = c.onSurface,
        surfaceVariant = c.secondaryContainer, onSurfaceVariant = c.onSecondaryContainer,
        surfaceContainer = c.surface, surfaceContainerHigh = c.secondaryContainer,
    ), content = content)
}

@Composable
internal fun AppearanceImage(filename: String, modifier: Modifier, description: String? = null) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, filename) {
        value = withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(appearanceImage(context, filename).absolutePath)?.asImageBitmap()
        }
    }
    bitmap?.let { Image(it, description, modifier, contentScale = ContentScale.Fit) }
}

@Composable
private fun StickerOverlay(
    stickers: List<StatusSticker>,
    modifier: Modifier,
) {
    Layout(modifier = modifier, content = {
        stickers.forEach { sticker ->
            key(sticker.filename) {
                Box(Modifier.graphicsLayer { rotationZ = sticker.rotation }) {
                    AppearanceImage(sticker.filename, Modifier.matchParentSize())
                }
            }
        }
    }) { measurables, constraints ->
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
        val height = if (constraints.hasBoundedHeight) constraints.maxHeight else constraints.minHeight
        val placements = measurables.mapIndexed { index, measurable ->
            val sticker = stickers[index]
            val placement = statusStickerPlacement(
                width, height, 48.dp.toPx(), sticker.x, sticker.y, sticker.scale, sticker.rotation,
            )
            placement to measurable.measure(Constraints.fixed(placement.side, placement.side))
        }
        layout(width, height) {
            placements.forEach { (position, placeable) -> placeable.place(position.left, position.top) }
        }
    }
}

@Composable
internal fun StatusStickerLayer(content: @Composable BoxScope.() -> Unit) {
    val prefs = AppearancePreferences.get(LocalContext.current)
    Box(Modifier.fillMaxWidth()) {
        // The native status card clips this layer and draws text and buttons above it.
        if (prefs.stickers.isNotEmpty()) StickerOverlay(prefs.stickers, Modifier.matchParentSize())
        content()
    }
}

@Composable
internal fun AppearancePreview(state: HomeUiState, modifier: Modifier = Modifier) {
    val mode = LocalUiMode.current.name
    var enlarged by rememberSaveable { mutableStateOf(false) }
    AppearanceMaterialColors {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Card(onClick = { enlarged = true }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.appearance_preview, mode), style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        val colors = MaterialTheme.colorScheme
                        listOf(colors.primary, colors.primaryContainer, colors.onSurfaceVariant).forEach {
                            Box(Modifier.size(14.dp).background(it, CircleShape))
                        }
                    }
                    Text(stringResource(R.string.appearance_preview_summary), style = MaterialTheme.typography.bodySmall)
                }
            }
            PreviewStatusCard(state)
        }
        if (enlarged) AlertDialog(onDismissRequest = { enlarged = false },
            title = { Text(stringResource(R.string.appearance_preview, mode)) },
            text = { HomeAppearanceDetails(state) },
            confirmButton = { TextButton(onClick = { enlarged = false }) { Text(stringResource(R.string.close)) } })
    }
}

@Composable
private fun PreviewStatusCard(state: HomeUiState) {
    when (LocalUiMode.current) {
        UiMode.Miuix -> StatusCardMiuix(state)
        UiMode.Material -> StatusCardMaterial(state)
    }
}

@Composable
private fun HomeAppearanceDetails(state: HomeUiState) {
    val prefs = AppearancePreferences.get(LocalContext.current)
    Column(
        Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(appearanceLabel(R.string.app_name), style = MaterialTheme.typography.titleMedium)
        PreviewStatusCard(state)
        if (state.isRootPreview) {
            Text(stringResource(R.string.home_root_preview))
            HomePreviewCount(state.previewModuleCount)
        }
        if (!prefs.hideNotices) {
            if (state.checkUpdateEnabled && state.hasUpdate) {
                Text(stringResource(R.string.upstream_version_available, state.latestVersionInfo.versionCode))
            }
            if (state.showLkmUpdate) Text(stringResource(R.string.home_lkm_update_available))
        }
        when (LocalUiMode.current) {
            UiMode.Miuix -> InfoCardMiuix(state.systemInfo, prefs.completeStatus, Modifier.fillMaxWidth())
            UiMode.Material -> InfoCardMaterial(state.systemInfo, prefs.completeStatus)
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
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.appearance_stickers), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.appearance_sticker_summary, stickers.size), style = MaterialTheme.typography.bodySmall)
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
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                stickers.forEachIndexed { index, sticker ->
                    val border = if (sticker.filename == activeSticker?.filename) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    AppearanceImage(sticker.filename, Modifier.size(40.dp).clip(RoundedCornerShape(8.dp))
                        .border(1.dp, border, RoundedCornerShape(8.dp)).clickable { selected = sticker.filename },
                        stringResource(R.string.appearance_sticker, index + 1))
                }
            }
            Row {
                TextButton(onClick = { addSticker.launch("image/*") },
                    enabled = !importing && stickers.size < AppearancePreferences.MAX_STICKERS) {
                    Text(stringResource(R.string.appearance_add_sticker))
                }
                TextButton(onClick = {
                    val name = activeSticker?.filename ?: return@TextButton
                    prefs.updateStickers(stickers.filterNot { it.filename == name })
                    selected = prefs.stickers.firstOrNull()?.filename
                    scope.launch(Dispatchers.IO) { appearanceImage(context, name).delete() }
                }, enabled = activeSticker != null) {
                    Text(stringResource(R.string.appearance_remove_sticker))
                }
            }
        }
    }
}
