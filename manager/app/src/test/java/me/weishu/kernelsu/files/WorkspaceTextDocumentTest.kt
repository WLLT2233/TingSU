package me.weishu.kernelsu.files

import java.io.ByteArrayOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WorkspaceTextDocumentTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun pagesKeepUnicodeAndOriginalNewlines() {
        val text = "0123456\u4e2d\u6587\r\nline 2\n" + "\ud83d\ude42".repeat(30) + "\n"
        val file = temp.newFile().apply { writeText(text) }
        val document = indexWorkspaceText(file, sectionBytes = 8)
        val pages = document.sections.indices.map(document::page)
        assertTrue(pages.all { it.validUtf8 })
        assertEquals(text, pages.joinToString("") { it.text })
        assertEquals(1, document.sections.first().firstLine)
        assertTrue(document.sections.any { it.firstLine == 3 })
    }

    @Test fun replacesOnlySelectedSectionWithoutTranscodingOtherBytes() {
        val tail = byteArrayOf(0, 0xff.toByte(), 0, 7)
        val bytes = "before!\nhello!!\n".toByteArray() + tail
        val file = temp.newFile().apply { writeBytes(bytes) }
        val document = indexWorkspaceText(file, sectionBytes = 8)
        assertFalse(document.page(2).validUtf8)
        val out = ByteArrayOutputStream()
        document.writeReplacement(1, "different\r\n", out)
        assertArrayEquals("before!\ndifferent\r\n".toByteArray() + tail, out.toByteArray())
        assertArrayEquals(bytes, file.readBytes())
        assertThrows(IllegalArgumentException::class.java) { document.writeReplacement(2, "bad", out) }
    }

    @Test fun emptyFileHasOneEditableSection() {
        val file = temp.newFile()
        val document = indexWorkspaceText(file)
        assertEquals(WorkspaceTextPage("", true), document.page(0))
        val out = ByteArrayOutputStream()
        document.writeReplacement(0, "new\n", out)
        assertEquals("new\n", out.toString("UTF-8"))
    }

    @Test fun editorCommitPassesPathsLiterallyAndChecksBothFileDigests() {
        val token = "a".repeat(32)
        val digest = "b".repeat(64)
        val payload = "c".repeat(64)
        val file = "/storage/Download/a quote' and spaces.sh"
        val command = WorkspaceOperation.EditCommit.command(file, "$digest:$payload:$token")
        assertFalse(command[2].contains(file))
        assertEquals(file, command[4])
        assertEquals("/storage/Download/.tingsu-edit-$token", command[5])
        assertEquals(digest, command[6])
        assertEquals(payload, command[7])
        assertEquals("$file.bak", command[8])
        assertEquals(".tingsu-backup-$token.bak", workspaceBackupName("x".repeat(255), token, alternate = false))
        assertThrows(IllegalArgumentException::class.java) {
            WorkspaceOperation.EditCommit.command(file, "$digest:$payload:../unsafe")
        }
    }
}
