package me.weishu.kernelsu.ui.util

import org.junit.Assert.assertEquals
import org.junit.Test

class ManagerVersionDisplayTest {
    private val version = "v0.0.5-019-b57ab51358bb"

    @Test
    fun abbreviatesOnlyTheCommitSuffixUsingTheConfiguredLength() {
        assertEquals("v0.0.5-019-b57ab513", version.toManagerDisplayVersion(8))
        assertEquals("v0.0.5-019-b57ab5135", version.toManagerDisplayVersion(9))
        assertEquals(version, version.toManagerDisplayVersion(13))
    }

    @Test
    fun leavesOtherVersionFormatsUnchanged() {
        for (name in listOf("v0.0.5-019", "v0.0.5-019-b57ab513", "v3.3.2-7-g6f02d301", "")) {
            assertEquals(name, name.toManagerDisplayVersion(8))
        }
    }
}
