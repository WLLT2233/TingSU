package me.weishu.kernelsu.ui.screen.appearance

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.util.readBody
import okhttp3.CacheControl
import okhttp3.Request
import java.io.IOException

private const val MAX_ONLINE_WALLPAPER_BYTES = 8L * 1024 * 1024

private val wallpaperHttpClient by lazy {
    ksuApp.okhttpClient.newBuilder().followSslRedirects(false).build()
}

private suspend fun loadOnlineWallpaper(orientation: WallpaperOrientation): Bitmap {
    val endpoint = if (orientation == WallpaperOrientation.Landscape) "pc" else "pe"
    val request = Request.Builder()
        .url("https://www.loliapi.com/acg/$endpoint/")
        .cacheControl(CacheControl.FORCE_NETWORK)
        .build()
    return wallpaperHttpClient.newCall(request).readBody(timeoutMillis = 15_000) { body ->
        val source = body.source()
        if (body.contentLength() > MAX_ONLINE_WALLPAPER_BYTES || source.request(MAX_ONLINE_WALLPAPER_BYTES + 1)) {
            throw IOException("Wallpaper exceeds size limit")
        }
        decodeHomeBackground(source.readByteArray())
    }
}

@Composable
internal fun OnlineWallpaperDialog(
    orientation: WallpaperOrientation,
    onDismiss: () -> Unit,
    onChoose: (Bitmap) -> Unit,
) {
    var requestNumber by remember { mutableIntStateOf(0) }
    var result by remember(orientation, requestNumber) { mutableStateOf<Result<Bitmap>?>(null) }
    LaunchedEffect(orientation, requestNumber) {
        result = runCatching { loadOnlineWallpaper(orientation) }.onFailure {
            if (it is CancellationException) throw it
        }
    }
    val bitmap = result?.getOrNull()
    val preview = remember(bitmap) { bitmap?.asImageBitmap() }
    val windowHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val previewHeight = minOf(280.dp, windowHeight * 0.46f)
    AppearanceDialog(
        title = stringResource(R.string.wallpaper_online),
        onDismiss = onDismiss,
        confirmLabel = stringResource(R.string.wallpaper_online_apply),
        onConfirm = { bitmap?.let(onChoose) },
        cancelLabel = stringResource(android.R.string.cancel),
        confirmEnabled = bitmap != null,
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(previewHeight), contentAlignment = Alignment.Center) {
                if (preview != null) {
                    Image(preview, stringResource(R.string.wallpaper_online_preview), Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit)
                } else {
                    val status = if (result == null) R.string.wallpaper_online_loading else R.string.wallpaper_online_failed
                    AppearanceCopy(stringResource(status))
                }
            }
            AppearanceAction(
                text = stringResource(if (bitmap == null) R.string.network_retry else R.string.wallpaper_online_next),
                onClick = { requestNumber++ },
                enabled = result != null,
            )
        }
    }
}
