package me.weishu.kernelsu.files

import me.weishu.kernelsu.ui.screen.home.HomeServiceMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WorkspaceStorageTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun backendFollowsHomeWithoutEscalatingBridgeModeToRoot() {
        assertEquals(WorkspaceBackend.Root, WorkspaceBackend.preferred(HomeServiceMode.Su))
        assertEquals(WorkspaceBackend.Bridge, WorkspaceBackend.preferred(HomeServiceMode.Bridge))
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
