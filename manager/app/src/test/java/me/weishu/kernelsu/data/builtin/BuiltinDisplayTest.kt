package me.weishu.kernelsu.data.builtin

import org.junit.Assert.assertEquals
import org.junit.Test

class BuiltinDisplayTest {
    private val zygisk = ZygiskStatus(
        enabled = true, active = true, monitorRunning = true, version = "1", zygotes = emptyMap(),
        standaloneProvider = null, externalProviders = emptyList(), runtimeReady = false,
    )

    @Test fun monitorIsNotProofOfInjection() {
        assertEquals(ZygiskDisplay.Starting, zygisk.display())
        val reported = zygisk.copy(zygotes = mapOf("zygote_64_status" to "injected"))
        assertEquals(ZygiskDisplay.Starting, reported.display())
        val injected = reported.copy(runtimeReady = true)
        assertEquals(ZygiskDisplay.Running, injected.display())
        assertEquals(ZygiskDisplay.Unverified, injected.copy(monitorRunning = false).display())
        assertEquals(ZygiskDisplay.Stopping, injected.copy(enabled = false, active = false).display())
        assertEquals(ZygiskDisplay.External, zygisk.copy(standaloneProvider = "nyazygisk").display())
        assertEquals(ZygiskDisplay.External, zygisk.copy(externalProviders = listOf("rezygisk")).display())
        assertEquals(ZygiskDisplay.Starting, zygisk.copy(standaloneProvider = "").display())
    }

    @Test fun suiDistinguishesPendingConflictsAndVerifiedBridge() {
        val sui = SuiStatus(
            enabled = true, state = "enabled_external_unverified", reason = "", installed = true,
            payloadVersion = "1", daemonHealthy = true, zygiskEnabled = true, rebootRequired = false,
            externalProviders = listOf("nyazygisk"), bridgeVerified = false, conflicts = emptyList(),
        )
        assertEquals(SuiDisplay.Unverified, sui.display())
        assertEquals(SuiDisplay.Running, sui.copy(bridgeVerified = true).display())
        assertEquals(SuiDisplay.Error, sui.copy(conflicts = listOf("sui"), bridgeVerified = true).display())
        assertEquals(SuiDisplay.Pending, sui.copy(state = "enabled_pending_reboot").display())
        assertEquals(SuiDisplay.Pending, sui.copy(rebootRequired = true, bridgeVerified = true).display())
        assertEquals(SuiDisplay.NotInstalled, sui.copy(enabled = false, state = "disabled", installed = false).display())
    }
}
