package me.weishu.kernelsu.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WorkspaceStorageTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun normalizesAbsolutePathsAndRejectsInvalidInputs() {
        assertEquals("/storage/Download/a b.sh", workspaceAbsolutePath("/storage/./Pictures/../Download//a b.sh"))
        assertNull(workspaceAbsolutePath("relative.zip"))
        assertFalse(workspaceValidName("../relative"))
        assertFalse(workspaceValidMode("755;"))
        assertTrue(workspaceValidMode("0644"))
    }

    @Test fun keepsPathAndModeAsSeparateArguments() {
        val path = "/storage/quo'te;name.sh"
        val args = WorkspaceOperation.Mode.command(path, "0755")
        assertEquals(listOf("0755", path), args.takeLast(2))
        assertFalse(args[2].contains(path))
        assertEquals(WorkspaceFileType.Script, workspaceFileType(path))
    }

    @Test fun textPreviewIsBoundedAndReportsTruncation() {
        val longer = ByteArray(WORKSPACE_TEXT_LIMIT + 1) { 'a'.code.toByte() }
        val text = readWorkspaceText(longer.inputStream())
        assertEquals(WORKSPACE_TEXT_LIMIT, text.content.length)
        assertTrue(text.truncated)
        assertEquals(WorkspaceText("hello", false), readWorkspaceText("hello".byteInputStream()))
    }

    @Test fun parentCannotEscapeSharedDirectory() {
        val boundary = temp.newFolder("storage")
        val child = File(boundary, "Download")
        assertEquals(boundary.path, workspaceParent(child.path, boundary.path))
        assertNull(workspaceParent(boundary.path, boundary.path))
        assertNull(workspaceParent(File(boundary.parentFile, "outside").path, boundary.path))
    }

    @Test fun listsDirectoriesBeforeFilesAndPreservesNames() {
        temp.newFile("a.zip")
        temp.newFolder("b")
        temp.newFolder("a folder")
        temp.newFile("z space.txt")
        assertEquals(
            listOf(WorkspaceEntry("a folder", true), WorkspaceEntry("b", true),
                WorkspaceEntry("a.zip", false), WorkspaceEntry("z space.txt", false)),
            listWorkspaceDirectory(temp.root),
        )
    }
}
