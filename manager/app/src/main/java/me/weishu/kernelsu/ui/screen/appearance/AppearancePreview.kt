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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.LocalUiMode
import me.weishu.kernelsu.ui.UiMode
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
internal fun StickerOverlay(
    stickers: List<StatusSticker>,
    modifier: Modifier,
) {
    BoxWithConstraints(modifier.clip(RoundedCornerShape(22.dp))) {
        stickers.forEach { sticker ->
            val side = 48.dp
            AppearanceImage(
                sticker.filename,
                Modifier.absoluteOffset(x = maxWidth * sticker.x - side / 2, y = maxHeight * sticker.y - side / 2)
                    .size(side)
                    .graphicsLayer {
                        scaleX = sticker.scale
                        scaleY = sticker.scale
                        rotationZ = sticker.rotation
                    },
            )
        }
    }
}

@Composable
internal fun StatusStickerLayer(content: @Composable () -> Unit) {
    val prefs = AppearancePreferences.get(LocalContext.current)
    Box(Modifier.fillMaxWidth()) {
        content()
        if (prefs.stickers.isNotEmpty()) StickerOverlay(prefs.stickers, Modifier.matchParentSize())
    }
}

@Composable
internal fun AppearancePreview(mode: String, modifier: Modifier = Modifier) {
    var enlarged by rememberSaveable { mutableStateOf(false) }
    AppearanceMaterialColors {
        Card(modifier.fillMaxWidth().clickable { enlarged = true }) {
            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                MiniHomePreview(Modifier.size(width = 84.dp, height = 126.dp), compact = true)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
        }
        if (enlarged) AlertDialog(onDismissRequest = { enlarged = false },
            title = { Text(stringResource(R.string.appearance_preview, mode)) },
            text = { MiniHomePreview(Modifier.fillMaxWidth(), compact = false) },
            confirmButton = { TextButton(onClick = { enlarged = false }) { Text(stringResource(R.string.close)) } })
    }
}

@Composable
private fun MiniHomePreview(modifier: Modifier, compact: Boolean) {
    val c = MaterialTheme.colorScheme
    val prefs = AppearancePreferences.get(LocalContext.current)
    Column(modifier.clip(RoundedCornerShape(if (compact) 14.dp else 20.dp)).background(c.background)
        .padding(if (compact) 6.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)) {
        Text(appearanceLabel(R.string.app_name), color = c.onBackground, maxLines = 1,
            style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.titleMedium)
        StatusStickerLayer {
            Box(Modifier.fillMaxWidth().heightIn(min = if (compact) 36.dp else 88.dp)
                .background(c.primaryContainer, RoundedCornerShape(10.dp)).padding(5.dp),
                contentAlignment = Alignment.CenterStart) {
                Text(appearanceLabel(R.string.home_working), color = c.onPrimaryContainer, maxLines = 1,
                    style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyLarge)
            }
        }
        listOf(R.string.home_manager_version, R.string.home_kernel).forEach {
            Text(appearanceLabel(it), color = c.onBackground, maxLines = 1, style = MaterialTheme.typography.labelSmall)
        }
        if (prefs.completeStatus) {
            Text(appearanceLabel(R.string.home_selinux_status), color = c.onBackground,
                maxLines = 1, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
internal fun StickerEditor(prefs: AppearancePreferences, notify: (Int) -> Unit) {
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
    LaunchedEffect(stickers) {
        delay(350)
        prefs.updateStickers(stickers)
    }
    DisposableEffect(prefs) { onDispose { prefs.updateStickers(prefs.stickers) } }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.appearance_stickers), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.appearance_sticker_summary, stickers.size), style = MaterialTheme.typography.bodySmall)
            Box(
                Modifier.fillMaxWidth().heightIn(min = 138.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .pointerInput(selected) {
                        val target = selected ?: return@pointerInput
                        detectTransformGestures { _, pan, zoom, rotate ->
                            if (size.width <= 0 || size.height <= 0) return@detectTransformGestures
                            prefs.updateStickers(prefs.stickers.map { sticker ->
                                if (sticker.filename != target) sticker else sticker.copy(
                                    x = (sticker.x + pan.x / size.width).coerceIn(0.12f, 0.88f),
                                    y = (sticker.y + pan.y / size.height).coerceIn(0.2f, 0.8f),
                                    scale = (sticker.scale * zoom).coerceIn(0.4f, 2.5f),
                                    rotation = (sticker.rotation + rotate) % 360f,
                                )
                            }, persist = false)
                        }
                    }
            ) {
                Text(appearanceLabel(R.string.home_working), modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
                    style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                StickerOverlay(stickers, Modifier.matchParentSize())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                stickers.forEachIndexed { index, sticker ->
                    val border = if (sticker.filename == selected) MaterialTheme.colorScheme.primary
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
                    val name = selected ?: return@TextButton
                    prefs.updateStickers(stickers.filterNot { it.filename == name })
                    selected = prefs.stickers.firstOrNull()?.filename
                    scope.launch(Dispatchers.IO) { appearanceImage(context, name).delete() }
                }, enabled = selected != null) {
                    Text(stringResource(R.string.appearance_remove_sticker))
                }
            }
        }
    }
}
