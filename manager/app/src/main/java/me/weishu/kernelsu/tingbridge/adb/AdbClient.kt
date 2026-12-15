package me.weishu.kernelsu.tingbridge.adb

import android.util.Log
import me.weishu.kernelsu.tingbridge.adb.AdbProtocol.A_CLSE
import me.weishu.kernelsu.tingbridge.adb.AdbProtocol.A_CNXN
import me.weishu.kernelsu.tingbridge.adb.AdbProtocol.A_MAXDATA
import me.weishu.kernelsu.tingbridge.adb.AdbProtocol.A_OKAY
import me.weishu.kernelsu.tingbridge.adb.AdbProtocol.A_OPEN
import me.weishu.kernelsu.tingbridge.adb.AdbProtocol.A_STLS
import me.weishu.kernelsu.tingbridge.adb.AdbProtocol.A_STLS_VERSION
import me.weishu.kernelsu.tingbridge.adb.AdbProtocol.A_VERSION
import me.weishu.kernelsu.tingbridge.adb.AdbProtocol.A_WRTE
import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.net.InetSocketAddress
import javax.net.ssl.SSLSocket

private const val TAG = "AdbClient"
internal const val LOOPBACK = "127.0.0.1"

private const val CONNECT_TIMEOUT_MS = 5_000

/** A peer that accepts and then says nothing must not hold the attempt forever. */
private const val READ_TIMEOUT_MS = 30_000

/** The largest data length the protocol can carry, so a bad header cannot ask for gigabytes. */
private const val MAX_DATA_LENGTH = 1024 * 1024

internal class AdbClient(private val port: Int, private val key: AdbKey) : Closeable {

    private lateinit var socket: Socket
    private lateinit var plainInputStream: DataInputStream
    private lateinit var plainOutputStream: DataOutputStream

    private var useTls = false

    private var tlsSocket: SSLSocket? = null
    private var tlsInputStream: DataInputStream? = null
    private var tlsOutputStream: DataOutputStream? = null

    private val inputStream get() = if (useTls) tlsInputStream!! else plainInputStream
    private val outputStream get() = if (useTls) tlsOutputStream!! else plainOutputStream

    fun connect() {
        // A retry starts from a plain socket. Left over from a failed TLS attempt, useTls and
        // the TLS streams would send the first command down the old, dead socket.
        useTls = false
        tlsSocket = null
        tlsInputStream = null
        tlsOutputStream = null

        // Assigned to the field, not a local: close() has to reach the same socket, and a
        // connection that fails halfway must not leave it open.
        socket = Socket()
        try {
            doConnect()
        } catch (e: Throwable) {
            close()
            throw e
        }
    }

    private fun doConnect() {
        socket.connect(InetSocketAddress(LOOPBACK, port), CONNECT_TIMEOUT_MS)
        socket.soTimeout = READ_TIMEOUT_MS
        socket.tcpNoDelay = true
        plainInputStream = DataInputStream(socket.getInputStream())
        plainOutputStream = DataOutputStream(socket.getOutputStream())

        write(A_CNXN, A_VERSION, A_MAXDATA, "host::")

        check(read().command == A_STLS) { "Android wireless debugging did not offer TLS" }
        write(A_STLS, A_STLS_VERSION, 0)
        val tls = key.sslContext.socketFactory.createSocket(socket, LOOPBACK, port, true) as SSLSocket
        tlsSocket = tls
        tls.soTimeout = READ_TIMEOUT_MS
        tls.startHandshake()
        tlsInputStream = DataInputStream(tls.inputStream)
        tlsOutputStream = DataOutputStream(tls.outputStream)
        useTls = true
        check(read().command == A_CNXN) { "Android wireless debugging rejected the connection" }
    }

    fun shell(cmd: String, listener: (ByteArray) -> Unit) {
        val localId = 1
        write(A_OPEN, localId, 0, "shell:$cmd")

        var message = read()
        when (message.command) {
            A_OKAY -> {
                while (true) {
                    message = read()
                    val remoteId = message.arg0
                    if (message.command == A_WRTE) {
                        if (message.data_length > 0) {
                            listener(message.data!!)
                        }
                        write(A_OKAY, localId, remoteId)
                    } else if (message.command == A_CLSE) {
                        write(A_CLSE, localId, remoteId)
                        break
                    } else {
                        error("not A_WRTE or A_CLSE")
                    }
                }
            }
            A_CLSE -> {
                val remoteId = message.arg0
                write(A_CLSE, localId, remoteId)
            }
            else -> {
                error("not A_OKAY or A_CLSE")
            }
        }
    }

    private fun write(command: Int, arg0: Int, arg1: Int, data: ByteArray? = null) = write(AdbMessage(command, arg0, arg1, data))

    private fun write(command: Int, arg0: Int, arg1: Int, data: String) = write(AdbMessage(command, arg0, arg1, data))

    private fun write(message: AdbMessage) {
        outputStream.write(message.toByteArray())
        outputStream.flush()
        Log.d(TAG, "write ${message.toStringShort()}")
    }

    private fun read(): AdbMessage {
        val buffer = ByteBuffer.allocate(AdbMessage.HEADER_LENGTH).order(ByteOrder.LITTLE_ENDIAN)

        inputStream.readFully(buffer.array(), 0, 24)

        val command = buffer.int
        val arg0 = buffer.int
        val arg1 = buffer.int
        val dataLength = buffer.int
        val checksum = buffer.int
        val magic = buffer.int
        if (dataLength !in 0..MAX_DATA_LENGTH) {
            error("message data length $dataLength is out of range")
        }
        val data: ByteArray?
        if (dataLength >= 0) {
            data = ByteArray(dataLength)
            inputStream.readFully(data, 0, dataLength)
        } else {
            data = null
        }
        val message = AdbMessage(command, arg0, arg1, dataLength, checksum, magic, data)
        message.validateOrThrow()
        Log.d(TAG, "read ${message.toStringShort()}")
        return message
    }

    override fun close() {
        try {
            plainInputStream.close()
        } catch (e: Throwable) {
        }
        try {
            plainOutputStream.close()
        } catch (e: Throwable) {
        }
        try {
            socket.close()
        } catch (e: Exception) {
        }

        // Not guarded by useTls: a socket created before a failed handshake never set the flag,
        // and it still has to be closed.
        try {
            tlsInputStream?.close()
        } catch (e: Throwable) {
        }
        try {
            tlsOutputStream?.close()
        } catch (e: Throwable) {
        }
        try {
            tlsSocket?.close()
        } catch (e: Exception) {
        }
    }
}
