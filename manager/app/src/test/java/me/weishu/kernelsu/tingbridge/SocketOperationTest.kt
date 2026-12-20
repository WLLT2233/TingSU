package me.weishu.kernelsu.tingbridge

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import me.weishu.kernelsu.tingbridge.adb.matchesLocalAdbEndpoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.Inet6Address
import java.net.ServerSocket
import java.net.Socket

class SocketOperationTest {
    @Test fun shellCanExpandTheStarterExitStatus() {
        assertTrue(adbStarterCommand("true").endsWith(" ${'$'}?"))
    }

    @Test fun onlySixAsciiDigitsAreAccepted() {
        assertTrue(isAdbPairingCode("000123"))
        assertFalse(isAdbPairingCode("12345"))
        assertFalse(isAdbPairingCode("１２３４５６"))
        assertFalse(isAdbPairingCode("12345\n"))
    }

    @Test fun rootDiagnosticsOnlyReadTheReportedProcess() {
        assertEquals(1234, tingBridgeStarterPid(listOf("Starting", "TINGSU_START_PID=1234")))
        assertNull(tingBridgeStarterPid(listOf("TINGSU_START_PID=0")))
        assertNull(tingBridgeStarterPid(listOf("TINGSU_START_PID=1; logcat")))
        assertNull(tingBridgeStarterPid(listOf("TINGSU_START_PID=1234", "Different output")))
    }

    @Test fun wirelessDiscoveryRequiresAnAddressOnThisPhoneAndAnOccupiedLoopbackPort() {
        val phone = InetAddress.getByAddress(byteArrayOf(10, 0, 0, 1))
        val neighbor = InetAddress.getByAddress(byteArrayOf(10, 0, 0, 2))
        assertFalse(matchesLocalAdbEndpoint(listOf(neighbor), sequenceOf(phone), 33333) { error("Not local") })
        assertFalse(matchesLocalAdbEndpoint(listOf(phone), sequenceOf(phone), 0) { error("Invalid port") })
        assertFalse(matchesLocalAdbEndpoint(listOf(phone), sequenceOf(phone), 33333) { false })
        assertTrue(matchesLocalAdbEndpoint(listOf(neighbor, phone), sequenceOf(phone), 33333) { it == 33333 })
    }

    @Test fun wirelessDiscoveryIgnoresVendorSpecificIpv6ScopeIds() {
        val address = InetAddress.getByName("fe80::42").address
        val advertised = Inet6Address.getByAddress(null, address, 0)
        val local = Inet6Address.getByAddress(null, address, 7)
        assertTrue(matchesLocalAdbEndpoint(listOf(advertised), sequenceOf(local), 33333) { true })
    }

    @Test fun cancellationClosesAStalledRead() = runBlocking {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            val client = Socket("127.0.0.1", server.localPort)
            server.accept().use { peer ->
                peer.soTimeout = 2_000
                val reading = CompletableDeferred<Unit>()
                val worker = launch {
                    client.runSocketOperation {
                        reading.complete(Unit)
                        getInputStream().read()
                    }
                }
                withTimeout(2_000) {
                    reading.await()
                    worker.cancelAndJoin()
                }
                assertTrue(client.isClosed)
                assertEquals(-1, peer.getInputStream().read())
            }
        }
    }
}
