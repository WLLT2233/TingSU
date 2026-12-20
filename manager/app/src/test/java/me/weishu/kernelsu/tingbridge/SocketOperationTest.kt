package me.weishu.kernelsu.tingbridge

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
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
