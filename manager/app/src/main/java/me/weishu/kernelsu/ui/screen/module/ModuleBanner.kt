package me.weishu.kernelsu.ui.screen.module

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.topjohnwu.superuser.io.SuFile
import com.topjohnwu.superuser.io.SuFileInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.data.model.Module
import me.weishu.kernelsu.data.script.ScriptPackage
import me.weishu.kernelsu.ui.util.getRootShell
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

private const val MAX_BANNER_BYTES = 4 * 1024 * 1024
private val moduleRoots = listOf("/data/adb/modules", "/data/adb/modules_update")
private val segment = Regex("[A-Za-z0-9_. -]{1,128}")
private val imageExtensions = setOf("png", "jpg", "jpeg", "webp")

// Only read images belonging to this module; a decorative card never makes network requests.
internal fun moduleBannerPaths(id: String, reference: String): List<String> {
    if (!ScriptPackage.isValidModuleId(id) || reference.length > 512) return emptyList()
    val roots = moduleRoots.map { "$it/$id/" }
    val value = reference.trim().removePrefix("./")
    val absoluteRoot = roots.firstOrNull { value.startsWith(it) }
    if (value.startsWith("/") && absoluteRoot == null) return emptyList()
    val relative = if (absoluteRoot != null) value.removePrefix(absoluteRoot) else value
    if (relative.split('/').any { it in listOf(".", "..") || !segment.matches(it) } ||
        relative.substringAfterLast('.', "").lowercase() !in imageExtensions
    ) return emptyList()
    return (absoluteRoot?.let(::listOf) ?: roots).map { it + relative }
}

private val bannerCache = object : LruCache<String, ImageBitmap>(12 * 1024 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
}

@Composable
internal fun rememberModuleBanner(module: Module): ImageBitmap? {
    val paths = module.banner?.let { moduleBannerPaths(module.id, it) }.orEmpty()
    if (paths.isEmpty()) return null
    return key(paths, module.versionCode, module.update) {
        val bitmap by produceState<ImageBitmap?>(null) {
            value = withContext(Dispatchers.IO) {
                if (runCatching { getRootShell().isRoot }.getOrDefault(false)) {
                    paths.firstNotNullOfOrNull { loadModuleBanner(module.id, it) }
                } else null
            }
        }
        bitmap
    }
}

private fun loadModuleBanner(id: String, path: String): ImageBitmap? = runCatching {
    val shell = getRootShell()
    val file = SuFile(path).apply { this.shell = shell }
    val canonical = file.canonicalPath
    if (moduleRoots.none { canonical.startsWith("$it/$id/") } || !file.isFile ||
        file.length() !in 1L..MAX_BANNER_BYTES.toLong()
    ) return null
    val cacheKey = "$canonical:${file.lastModified()}:${file.length()}"
    bannerCache.get(cacheKey)?.let { return it }
    val bytes = SuFileInputStream.open(SuFile(canonical).apply { this.shell = shell }).use { input ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (output.size() + count > MAX_BANNER_BYTES) return null
            output.write(buffer, 0, count)
        }
        output.toByteArray()
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outMimeType !in setOf("image/png", "image/jpeg", "image/webp") ||
        bounds.outWidth !in 1..8192 || bounds.outHeight !in 1..8192
    ) return null
    val options = BitmapFactory.Options().apply {
        inSampleSize = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / inSampleSize > 1024) inSampleSize *= 2
    }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()?.also { bannerCache.put(cacheKey, it) }
}.getOrNull()

internal fun Modifier.moduleBanner(banner: ImageBitmap?, surface: Color): Modifier {
    if (banner == null) return this
    return drawWithCache {
        if (size.width <= 0 || size.height <= 0) return@drawWithCache onDrawBehind {}
        val zoom = maxOf(size.width / banner.width, size.height / banner.height)
        val width = (size.width / zoom).roundToInt().coerceIn(1, banner.width)
        val height = (size.height / zoom).roundToInt().coerceIn(1, banner.height)
        val scrim = Brush.horizontalGradient(listOf(surface.copy(alpha = .96f), surface.copy(alpha = .84f), surface.copy(alpha = .60f)))
        onDrawBehind {
            drawImage(banner, IntOffset((banner.width - width) / 2, (banner.height - height) / 2),
                IntSize(width, height), dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
            drawRect(scrim)
        }
    }
}
