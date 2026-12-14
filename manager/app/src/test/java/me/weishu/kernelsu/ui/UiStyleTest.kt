package me.weishu.kernelsu.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class UiStyleTest {
    @Test
    fun newInstallDefaultsToMiuix() {
        assertEquals(UiStyle.Miuix, UiStyle.fromValue(null))
        assertEquals(UiStyle.Miuix, UiStyle.fromValue("unknown"))
    }

    @Test
    fun preservesStoredChoices() {
        assertEquals(UiStyle.Miuix, UiStyle.fromValue("miuix"))
        assertEquals(UiStyle.Material, UiStyle.fromValue("material"))
        UiStyle.entries.forEach { assertEquals(it, UiStyle.fromValue(it.value)) }
    }
}
