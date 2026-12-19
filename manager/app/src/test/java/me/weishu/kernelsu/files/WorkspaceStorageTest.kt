package me.weishu.kernelsu.files

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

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

    @Test fun supportsOctal777AndPassesScriptPathAndWorkingDirectorySeparately() {
        assertEquals("0777", workspaceModeArgument("777"))
        assertEquals("0777", workspaceModeArgument("0777"))
        assertEquals("rwxrwxrwx", workspacePermissionBits("0777").symbolic())
        assertThrows(IllegalArgumentException::class.java) { workspaceModeArgument("0888") }
        val script = "/storage/Download/with spaces/it's a script.sh"
        val args = workspaceScriptCommand(script, emptyList(), busybox = false)
        assertEquals(listOf(script, "/storage/Download/with spaces"), args.takeLast(2))
        assertFalse(args[2].contains(script))
        assertTrue(args[2].contains("/system/bin/sh"))
    }

    @Test fun passesOptionalScriptArgumentsLiterally() {
        val script = "/storage/Download/demo.sh"
        val arguments = workspaceScriptArguments(" a b \r\n\nquote'\n\$(example); *")
        assertEquals(listOf(" a b ", "quote'", "\$(example); *"), arguments)
        val command = workspaceScriptCommand(script, arguments, busybox = true)
        assertEquals(arguments, command.takeLast(arguments.size))
        assertTrue(command[2].contains("\"\$@\""))
        assertFalse(command[2].contains("example"))
        assertTrue(workspaceRootScriptBootstrap(command).contains(workspaceShellQuote(arguments.last())))
        assertTrue(workspaceScriptArguments("").isEmpty())
        assertThrows(IllegalArgumentException::class.java) {
            workspaceScriptCommand(script, listOf("bad\u0000value"), busybox = false)
        }
    }

    @Test fun parsesDeletePreview() {
        assertEquals(WorkspaceDeleteSummary(12345, 10, 3), parseWorkspaceDeleteSummary("12345 10 3\n"))
        assertThrows(IOException::class.java) { parseWorkspaceDeleteSummary("12345 10") }
    }

    @Test(timeout = 15_000) fun streamsPromptsAndAcceptsBlankReplies() {
        val child = temp.newFile("WorkspacePrompt.java").apply {
            writeText("""
                class WorkspacePrompt {
                    public static void main(String[] args) throws Exception {
                        var input = new java.io.BufferedReader(new java.io.InputStreamReader(System.in));
                        System.out.print("Continue? ");
                        System.out.flush();
                        if (!"".equals(input.readLine())) System.exit(1);
                        System.out.println("Name?");
                        System.out.println("Name: " + input.readLine());
                        System.exit(7);
                    }
                }
            """.trimIndent())
        }
        val java = File(System.getProperty("java.home"), "bin/java").path
        val process = ProcessBuilder(java, child.path).redirectErrorStream(true).start()
        val session = LocalWorkspaceScriptSession(process)
        try {
            assertEquals("Continue? ", session.output.readNBytes(10).toString(Charsets.UTF_8))
            session.input.write("\n".toByteArray())
            session.input.flush()
            val reader = session.output.bufferedReader()
            assertEquals("Name?", reader.readLine())
            session.input.write("my answer\n".toByteArray())
            session.input.flush()
            assertEquals("Name: my answer", reader.readLine())
            assertEquals(7, session.waitFor())
        } finally {
            session.stop()
        }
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
            listOf("a folder", "b", "a.zip", "z space.txt"),
            listWorkspaceDirectory(temp.root).map { it.name },
        )
    }

    @Test fun preservesPermissionBitsAndRejectsInvalidOwnership() {
        val bits = workspacePermissionBits("7640")
        assertEquals("7640", bits.mode())
        assertEquals("rwSr-S--T", bits.symbolic())
        assertTrue(workspaceValidOwnership("0:2000"))
        assertFalse(workspaceValidOwnership("0:-1"))
        assertFalse(workspaceValidOwnership("0:2147483648"))
    }

    @Test fun batchDoesNotOperateOnChildAndParentSeparately() {
        assertEquals(listOf("/storage/DCIM", "/storage/DCIM2"),
            workspaceBatchPaths(listOf("/storage/DCIM/a.jpg", "/storage/DCIM", "/storage/DCIM2", "/storage/DCIM")))
        assertThrows(IllegalArgumentException::class.java) { workspaceBatchPaths(listOf("/")) }
    }

    @Test fun rejectsUnsafeArchiveEntryNames() {
        assertEquals(listOf("photos", "2026"), workspaceZipParts("photos/2026/"))
        for (name in listOf("../outside", "/outside", "inside/../outside", "C:/outside", "inside\\outside", "a//b")) {
            assertThrows(IOException::class.java) { workspaceZipParts(name) }
        }
    }

    @Test fun searchesNestedNamesAndDoesNotVisitHiddenFoldersByDefault() = runBlocking {
        val child = temp.newFolder("Photos")
        val hidden = temp.newFolder(".private")
        val photo = File(child, "Holiday.JPG").apply { createNewFile() }
        File(hidden, "Holiday.jpg").createNewFile()
        val normal = searchWorkspaceDirectory(temp.root.toPath(), "holiday", hidden = false)
        assertEquals(listOf(photo.path), normal.hits.map { it.path })
        val limited = searchWorkspaceDirectory(temp.root.toPath(), "holiday", hidden = true, maxHits = 1)
        assertEquals(1, limited.hits.size)
        assertTrue(limited.limited)
    }
}
