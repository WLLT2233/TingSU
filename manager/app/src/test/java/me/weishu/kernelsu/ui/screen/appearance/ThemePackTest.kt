package me.weishu.kernelsu.ui.screen.appearance

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ThemePackTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun roundTripPreservesManifestAndImage() {
        val source = temp.newFolder()
        val image = "00000000-0000-0000-0000-000000000001.png"
        val data = mapOf(THEME_MANIFEST to "format=1\nname=Sample".toByteArray(), image to byteArrayOf(1, 2, 3))
        data.forEach { (name, bytes) -> File(source, name).writeBytes(bytes) }
        val buffer = ByteArrayOutputStream().also { ThemePack.write(source, it) }
        val output = temp.newFolder()
        ThemePack.read(buffer.toByteArray().inputStream(), output)
        data.forEach { (name, bytes) -> assertArrayEquals(bytes, File(output, name).readBytes()) }
    }

    @Test fun rejectsTraversalAndUnknownEntriesBeforeWriting() {
        val output = temp.newFolder()
        for (name in listOf("../outside.png", "assets/anything.png", "/theme.properties", "permissions.xml")) {
            assertThrows(IllegalArgumentException::class.java) {
                ThemePack.read(archive(name to byteArrayOf(1)).inputStream(), output)
            }
        }
        assertFalse(File(output.parentFile, "outside.png").exists())
    }

    @Test fun rejectsOversizedAndMissingManifest() {
        assertThrows(IllegalArgumentException::class.java) {
            ThemePack.read(archive(THEME_MANIFEST to ByteArray(65537)).inputStream(), temp.newFolder())
        }
        assertThrows(IllegalArgumentException::class.java) {
            ThemePack.read(archive().inputStream(), temp.newFolder())
        }
    }

    private fun archive(vararg contents: Pair<String, ByteArray>): ByteArray = ByteArrayOutputStream().also { buffer ->
        ZipOutputStream(buffer).use { zip ->
            contents.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }.toByteArray()
}
