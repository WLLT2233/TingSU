package me.weishu.kernelsu.ui.screen.appearance

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.MainActivity
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.util.UUID
import java.util.zip.ZipInputStream

private const val MAX_IMAGE_BYTES = 4 * 1024 * 1024
private const val MAX_ARCHIVE_BYTES = 24 * 1024 * 1024
private const val MAX_IMAGE_SIDE = 4096
private const val MAX_OUTPUT_SIDE = 512

internal fun isAppearanceImageName(value: String) = Regex("[0-9a-f-]{36}\\.png").matches(value)
internal fun appearanceImage(context: Context, name: String): File {
    require(isAppearanceImageName(name))
    return File(File(context.filesDir, "appearance-images"), name)
}

private fun InputStream.boundedBytes(limit: Int): ByteArray = ByteArrayOutputStream().use { output ->
    val buffer = ByteArray(8192)
    while (true) {
        val size = read(buffer)
        if (size < 0) break
        require(output.size() + size <= limit) { "Image exceeds size limit" }
        output.write(buffer, 0, size)
    }
    output.toByteArray()
}

private fun storeImage(context: Context, bytes: ByteArray): String? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outMimeType !in setOf("image/png", "image/jpeg", "image/webp") ||
        bounds.outWidth !in 1..MAX_IMAGE_SIDE || bounds.outHeight !in 1..MAX_IMAGE_SIDE
    ) return null
    val options = BitmapFactory.Options().apply {
        inSampleSize = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / inSampleSize > MAX_OUTPUT_SIDE) inSampleSize *= 2
    }
    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
    val name = "${UUID.randomUUID()}.png"
    val output = appearanceImage(context, name)
    try {
        output.parentFile?.mkdirs()
        output.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        return name
    } catch (error: Exception) {
        output.delete()
        throw error
    } finally {
        bitmap.recycle()
    }
}

internal fun importSticker(context: Context, uri: Uri): String? =
    context.contentResolver.openInputStream(uri)?.use { storeImage(context, it.boundedBytes(MAX_IMAGE_BYTES)) }

internal fun importHomeBackground(context: Context, uri: Uri): String? {
    val bytes = context.contentResolver.openInputStream(uri)?.use { it.boundedBytes(MAX_ARCHIVE_BYTES) }
        ?: return null
    val bitmap = decodeHomeBackground(bytes)
    try {
        return saveHomeBackground(context, bitmap)
    } finally {
        bitmap.recycle()
    }
}

internal fun decodeHomeBackground(bytes: ByteArray): Bitmap =
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
        require(info.mimeType in setOf("image/png", "image/jpeg", "image/webp") && !info.isAnimated)
        val longestSide = maxOf(info.size.width, info.size.height)
        require(longestSide in 1..12000 && minOf(info.size.width, info.size.height) > 0)
        val ratio = minOf(1.0, 1920.0 / longestSide)
        decoder.setTargetSize(
            (info.size.width * ratio).toInt().coerceAtLeast(1),
            (info.size.height * ratio).toInt().coerceAtLeast(1),
        )
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }

internal fun saveHomeBackground(context: Context, bitmap: Bitmap): String {
    val name = "${UUID.randomUUID()}.png"
    val output = appearanceImage(context, name)
    try {
        output.parentFile?.mkdirs()
        output.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        return name
    } catch (error: Exception) {
        output.delete()
        throw error
    }
}

internal fun importIcons(context: Context, uri: Uri, limit: Int): List<String> {
    if (limit <= 0) return emptyList()
    val source = context.contentResolver.openInputStream(uri) ?: return emptyList()
    val saved = mutableListOf<String>()
    val bounded = object : FilterInputStream(source) {
        var remaining = MAX_ARCHIVE_BYTES
        override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
            require(remaining > 0) { "ZIP file exceeds size limit" }
            return super.read(bytes, offset, minOf(length, remaining)).also { if (it > 0) remaining -= it }
        }
    }
    try {
        ZipInputStream(bounded).use { zip ->
            var remaining = MAX_ARCHIVE_BYTES
            repeat(64) {
                val entry = zip.nextEntry ?: return saved
                require(entry.size <= MAX_IMAGE_BYTES)
                val data = zip.boundedBytes(minOf(remaining, MAX_IMAGE_BYTES))
                remaining -= data.size
                if (!entry.isDirectory) {
                    if (entry.name.substringAfterLast('.').lowercase() in setOf("png", "jpg", "jpeg", "webp")) {
                        storeImage(context, data)?.let(saved::add)
                        if (saved.size == limit) return saved
                    }
                }
                zip.closeEntry()
            }
            require(zip.nextEntry == null) { "Too many ZIP entries" }
        }
        return saved
    } catch (error: Exception) {
        saved.forEach { appearanceImage(context, it).delete() }
        throw error
    }
}

private val launcherAliases = listOf("LauncherTingSu", "LauncherTingSuPlain", "LauncherClassic", "LauncherClassicPlain")

internal fun setLauncherIcon(context: Context, icon: Int, themed: Boolean) {
    val chosen = icon * 2 + if (themed) 0 else 1
    val manager = context.packageManager
    val components = launcherAliases.map { ComponentName(context, "${MainActivity::class.java.packageName}.$it") }
    val flags = PackageManager.DONT_KILL_APP
    if (Build.VERSION.SDK_INT >= 33) {
        manager.setComponentEnabledSettings(components.mapIndexed { index, component ->
            PackageManager.ComponentEnabledSetting(component, if (index == chosen)
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED, flags)
        })
    } else {
        manager.setComponentEnabledSetting(components[chosen], PackageManager.COMPONENT_ENABLED_STATE_ENABLED, flags)
        components.filterIndexed { index, _ -> index != chosen }.forEach {
            manager.setComponentEnabledSetting(it, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, flags)
        }
    }
}

internal fun pinCustomIcon(context: Context, filename: String): Boolean {
    if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false
    val bitmap = BitmapFactory.decodeFile(appearanceImage(context, filename).absolutePath) ?: return false
    val shortcut = ShortcutInfoCompat.Builder(context, "appearance-${filename.removeSuffix(".png")}")
        .setShortLabel(context.getString(R.string.app_name))
        .setIntent(Intent(context, MainActivity::class.java).setAction(Intent.ACTION_MAIN))
        .setIcon(IconCompat.createWithBitmap(bitmap))
        .build()
    return ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
}
