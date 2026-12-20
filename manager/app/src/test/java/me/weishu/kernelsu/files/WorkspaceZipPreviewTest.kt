package me.weishu.kernelsu.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class WorkspaceZipPreviewTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun readsUtf8AndLegacyEntryNames() {
        val cases = listOf(Charsets.UTF_8 to "\u8cc7\u6599.txt", Charset.forName("IBM437") to "caf\u00e9.txt")
        cases.forEachIndexed { index, (charset, name) ->
            val archive = temp.newFile("archive-$index.zip")
            ZipOutputStream(archive.outputStream(), charset).use { zip ->
                zip.putNextEntry(ZipEntry("folder/"))
                zip.closeEntry()
                zip.putNextEntry(ZipEntry(name))
                zip.write(byteArrayOf(1, 2, 3))
                zip.closeEntry()
            }
            val entries = listWorkspaceZip(archive)
            assertTrue(entries.first().directory)
            assertEquals(name, entries.last().name)
            assertEquals(3L, entries.last().size)
        }
    }

    @Test(expected = IOException::class)
    fun rejectsInvalidZipInsteadOfShowingAnEmptyArchive() {
        val archive = temp.newFile("broken.zip").apply { writeText("not a ZIP") }
        listWorkspaceZip(archive)
    }
}
