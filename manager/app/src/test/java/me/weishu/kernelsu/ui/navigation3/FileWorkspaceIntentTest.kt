package me.weishu.kernelsu.ui.navigation3

import android.content.Intent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FileWorkspaceIntentTest {
    @Test fun onlyZipViewAndShareEnterFileReview() {
        assertTrue(isFileWorkspaceAction(Intent.ACTION_VIEW, "application/zip"))
        assertTrue(isFileWorkspaceAction(Intent.ACTION_SEND, "application/x-zip"))
        assertTrue(isFileWorkspaceAction(Intent.ACTION_SEND_MULTIPLE, "application/x-zip-compressed"))
        assertFalse(isFileWorkspaceAction(Intent.ACTION_MAIN, "application/zip"))
        assertFalse(isFileWorkspaceAction(Intent.ACTION_SEND, "application/octet-stream"))
        assertFalse(isFileWorkspaceAction(Intent.ACTION_VIEW, null))
    }
}
