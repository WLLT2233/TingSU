package me.weishu.kernelsu.tingbridge

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.IOException

internal fun isAdbPairingCode(value: String): Boolean = value.length == 6 && value.all { it in '0'..'9' }

internal fun tingBridgeStarterPid(output: List<String>): Int? = output.lastOrNull()
    ?.takeIf { it.startsWith("TINGSU_START_PID=") }
    ?.substringAfter('=')
    ?.toIntOrNull()
    ?.takeIf { it > 0 }

// ADB's legacy shell stream doesn't carry an exit code. Append a receipt that
// expands $? on the Android shell, not in the Kotlin string.
internal fun adbStarterCommand(command: String): String =
    "$command 2>&1; printf '\\nTINGSU_START_EXIT=%s\\n' ${'$'}?"

// Interrupting a coroutine does not interrupt Java socket reads. Close the
// transport from the cancellation handler, including during TLS negotiation.
internal suspend fun <C : Closeable, T> C.runSocketOperation(block: C.() -> T): T = use {
    withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation {
                try {
                    close()
                } catch (_: IOException) {
                    // Concurrent completion may already have closed the socket.
                }
            }
            if (continuation.isActive) continuation.resumeWith(runCatching { block() })
        }
    }
}
