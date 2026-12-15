package me.weishu.kernelsu.ui.screen.appearance

import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

internal const val THEME_MANIFEST = "theme.properties"
internal const val MAX_THEME_BYTES = 48L * 1024 * 1024
internal const val MAX_THEME_IMAGE_BYTES = 16L * 1024 * 1024
private const val MAX_MANIFEST_BYTES = 64L * 1024
private const val MAX_ENTRIES = 22
private val themeAssetName = Regex("[0-9a-f-]{36}\\.png")

internal object ThemePack {
    fun write(source: File, output: OutputStream) {
        val files = source.listFiles().orEmpty()
        require(files.any { it.name == THEME_MANIFEST })
        require(files.size <= MAX_ENTRIES && files.sumOf { it.length() } <= MAX_THEME_BYTES)
        ZipOutputStream(output).use { zip ->
            files.sortedBy { it.name != THEME_MANIFEST }.forEach { file ->
                require(file.isFile && file.name.isThemeEntry())
                require(file.length() in 1..entryLimit(file.name))
                zip.putNextEntry(ZipEntry(file.name))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    // The destination is a fresh private directory, discarded by the caller on failure.
    fun read(input: InputStream, destination: File) {
        val names = mutableSetOf<String>()
        var total = 0L
        ZipInputStream(CappedInput(input, MAX_THEME_BYTES + 1024 * 1024)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                require(!entry.isDirectory && name.isThemeEntry() && names.add(name) && names.size <= MAX_ENTRIES)
                val buffer = ByteArray(8192)
                val limit = entryLimit(name)
                var size = 0L
                File(destination, name).outputStream().use { output ->
                    while (true) {
                        val count = zip.read(buffer)
                        if (count < 0) break
                        size += count
                        total += count
                        require(size <= limit && total <= MAX_THEME_BYTES)
                        output.write(buffer, 0, count)
                    }
                }
                require(size > 0)
                zip.closeEntry()
            }
        }
        require(THEME_MANIFEST in names)
    }

    private fun entryLimit(name: String) = if (name == THEME_MANIFEST) MAX_MANIFEST_BYTES else MAX_THEME_IMAGE_BYTES
    private fun String.isThemeEntry() = this == THEME_MANIFEST || themeAssetName.matches(this)

    private class CappedInput(input: InputStream, private var remaining: Long) : FilterInputStream(input) {
        override fun read(): Int = super.read().also { if (it != -1) consume(1) }
        override fun read(bytes: ByteArray, off: Int, len: Int): Int =
            super.read(bytes, off, len).also { if (it > 0) consume(it) }

        private fun consume(amount: Int) {
            remaining -= amount
            require(remaining >= 0) { "Compressed theme exceeds size limit" }
        }
    }
}
