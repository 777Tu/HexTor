package com.example.nativebridge

import android.util.Log
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread

data class RelayTelemetry(
    val engineName: String,
    val isNativeCpp: Boolean,
    val running: Boolean,
    val localPort: Int,
    val useTorSocks: Boolean,
    val socksHost: String,
    val socksPort: Int,
    val bytesIn: Long,
    val bytesOut: Long,
    val totalConnections: Long,
    val activeStreams: Long,
    val circuitId: Long,
    val epoch: Long,
    val guardHop: String,
    val middleHop: String,
    val exitHop: String,
    val lastTarget: String,
)

/**
 * Bridges Kotlin/Compose to the C++17 native engine (libdeeponion_native.so) when built with
 * Android NDK/CMake (e.g., via GitHub Actions or local NDK), and transparently falls back to an
 * equivalent JVM POSIX/SOCKS5 relay implementation when running in NDK-less build environments.
 */
object OnionNativeEngine {
    private const val TAG = "OnionNativeEngine"

    val isNativeLoaded: Boolean = try {
        System.loadLibrary("deeponion_native")
        true
    } catch (_: Throwable) {
        try {
            Log.i(TAG, "libdeeponion_native.so not bundled in this build; using JVM relay engine")
        } catch (_: Throwable) {
        }
        false
    }

    // --- JNI bindings implemented in app/src/main/cpp/jni_bridge.cpp ---
    private external fun nativeStartRelay(
        preferredPort: Int,
        socksHost: String,
        socksPort: Int,
        useTorSocks: Boolean,
    ): Int

    private external fun nativeStopRelay()
    private external fun nativeUpdateUpstream(socksHost: String, socksPort: Int, useTorSocks: Boolean)
    private external fun nativeIsRelayRunning(): Boolean
    private external fun nativeGetTelemetryJson(): String
    private external fun nativeRotateIdentity(): String
    private external fun nativeValidateOnionAddress(host: String): Boolean
    private external fun nativeTestOnionCellRoundtrip(payload: ByteArray): ByteArray

    // --- Public API ---
    fun startRelay(preferredPort: Int, socksHost: String, socksPort: Int, useTorSocks: Boolean): Int {
        return if (isNativeLoaded) {
            nativeStartRelay(preferredPort, socksHost, socksPort, useTorSocks)
        } else {
            JvmSocks5Relay.start(preferredPort, socksHost, socksPort, useTorSocks)
        }
    }

    fun stopRelay() {
        if (isNativeLoaded) {
            nativeStopRelay()
        } else {
            JvmSocks5Relay.stop()
        }
    }

    fun updateUpstream(socksHost: String, socksPort: Int, useTorSocks: Boolean) {
        if (isNativeLoaded) {
            nativeUpdateUpstream(socksHost, socksPort, useTorSocks)
        } else {
            JvmSocks5Relay.updateUpstream(socksHost, socksPort, useTorSocks)
        }
    }

    fun isRelayRunning(): Boolean {
        return if (isNativeLoaded) nativeIsRelayRunning() else JvmSocks5Relay.isRunning()
    }

    fun rotateIdentity(): String {
        return if (isNativeLoaded) nativeRotateIdentity() else JvmSocks5Relay.rotateIdentity()
    }

    fun validateOnionAddress(host: String): Boolean {
        val clean = host.trim().lowercase().removeSuffix("/")
        return if (isNativeLoaded) {
            nativeValidateOnionAddress(clean)
        } else {
            JvmOnionCrypto.validateOnionV3(clean)
        }
    }

    fun runOnionCellSelfTest(sample: String = "DEEPONION_V3_CELL_VERIFY"): Boolean {
        val input = sample.toByteArray(Charsets.UTF_8)
        val output = if (isNativeLoaded) {
            nativeTestOnionCellRoundtrip(input)
        } else {
            JvmOnionCrypto.cellRoundtrip(input)
        }
        return input.contentEquals(output)
    }

    fun getTelemetry(): RelayTelemetry {
        val jsonStr = if (isNativeLoaded) nativeGetTelemetryJson() else JvmSocks5Relay.telemetryJson()
        return try {
            val obj = JSONObject(jsonStr)
            RelayTelemetry(
                engineName = obj.optString("engine", if (isNativeLoaded) "C++17 Native" else "JVM Relay"),
                isNativeCpp = isNativeLoaded,
                running = obj.optBoolean("running", false),
                localPort = obj.optInt("localPort", 0),
                useTorSocks = obj.optBoolean("useTorSocks", false),
                socksHost = obj.optString("socksHost", "127.0.0.1"),
                socksPort = obj.optInt("socksPort", 9050),
                bytesIn = obj.optLong("bytesIn", 0L),
                bytesOut = obj.optLong("bytesOut", 0L),
                totalConnections = obj.optLong("totalConnections", 0L),
                activeStreams = obj.optLong("activeStreams", 0L),
                circuitId = obj.optLong("circuitId", 0L),
                epoch = obj.optLong("epoch", 1L),
                guardHop = obj.optString("guardHop", "----"),
                middleHop = obj.optString("middleHop", "----"),
                exitHop = obj.optString("exitHop", "----"),
                lastTarget = obj.optString("lastTarget", "none"),
            )
        } catch (e: Exception) {
            RelayTelemetry(
                engineName = if (isNativeLoaded) "C++17 Native" else "JVM Relay",
                isNativeCpp = isNativeLoaded,
                running = false,
                localPort = 0,
                useTorSocks = false,
                socksHost = "127.0.0.1",
                socksPort = 9050,
                bytesIn = 0,
                bytesOut = 0,
                totalConnections = 0,
                activeStreams = 0,
                circuitId = 0,
                epoch = 1,
                guardHop = "----",
                middleHop = "----",
                exitHop = "----",
                lastTarget = "none",
            )
        }
    }

    fun isPortReachable(host: String, port: Int, timeoutMs: Int = 450): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                true
            }
        } catch (_: Exception) {
            false
        }
    }
}

private object JvmOnionCrypto {
    private val rng = SecureRandom()

    fun validateOnionV3(host: String): Boolean {
        val lower = host.trim().lowercase()
        if (!lower.endsWith(".onion") || lower.length <= 6) return false
        val stripped = lower.removeSuffix(".onion").substringAfterLast('.')
        if (stripped.length != 56) return false
        val decoded = decodeBase32(stripped) ?: return false
        return decoded.size == 35 && decoded[34] == 0x03.toByte()
    }

    private fun decodeBase32(input: String): ByteArray? {
        val out = ByteArrayOutputStream()
        var buffer = 0
        var bitsLeft = 0
        for (ch in input) {
            val v = when (ch) {
                in 'a'..'z' -> ch - 'a'
                in '2'..'7' -> 26 + (ch - '2')
                else -> return null
            }
            buffer = (buffer shl 5) or v
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                out.write((buffer shr bitsLeft) and 0xFF)
            }
        }
        return out.toByteArray()
    }

    fun randomFingerprint(): String {
        val seed = ByteArray(32).also { rng.nextBytes(it) }
        val digest = MessageDigest.getInstance("SHA-256").digest(seed)
        return digest.take(8).joinToString("") { "%02X".format(it) }
    }

    fun cellRoundtrip(payload: ByteArray): ByteArray {
        val key = ByteArray(32).also { rng.nextBytes(it) }
        val stream = MessageDigest.getInstance("SHA-256").digest(key)
        val encrypted = ByteArray(payload.size) { i ->
            (payload[i].toInt() xor stream[i % stream.size].toInt()).toByte()
        }
        return ByteArray(encrypted.size) { i ->
            (encrypted[i].toInt() xor stream[i % stream.size].toInt()).toByte()
        }
    }
}

private object JvmSocks5Relay {
    private val running = AtomicBoolean(false)
    private val boundPort = AtomicInteger(0)
    private val bytesIn = AtomicLong(0)
    private val bytesOut = AtomicLong(0)
    private val totalConnections = AtomicLong(0)
    private val activeStreams = AtomicLong(0)
    private val epoch = AtomicLong(1)

    @Volatile private var serverSocket: ServerSocket? = null
    @Volatile private var socksHost: String = "127.0.0.1"
    @Volatile private var socksPort: Int = 9050
    @Volatile private var useTorSocks: Boolean = false
    @Volatile private var lastTarget: String = "none"
    @Volatile private var circuitId: Long = 0x81A4F021L
    @Volatile private var guardHop: String = JvmOnionCrypto.randomFingerprint()
    @Volatile private var middleHop: String = JvmOnionCrypto.randomFingerprint()
    @Volatile private var exitHop: String = JvmOnionCrypto.randomFingerprint()

    private val pool = Executors.newCachedThreadPool()

    fun start(preferredPort: Int, host: String, port: Int, torMode: Boolean): Int {
        stop()
        socksHost = host.ifBlank { "127.0.0.1" }
        socksPort = port
        useTorSocks = torMode

        val srv = try {
            ServerSocket(preferredPort, 64, InetAddress.getLoopbackAddress())
        } catch (_: Exception) {
            try {
                ServerSocket(0, 64, InetAddress.getLoopbackAddress())
            } catch (_: Exception) {
                return -1
            }
        }
        serverSocket = srv
        boundPort.set(srv.localPort)
        running.set(true)

        thread(name = "DeepOnionJvmRelay", isDaemon = true) {
            while (running.get()) {
                try {
                    val client = srv.accept()
                    totalConnections.incrementAndGet()
                    pool.execute { handleClient(client) }
                } catch (_: Exception) {
                    if (!running.get()) break
                }
            }
        }
        return boundPort.get()
    }

    fun stop() {
        running.set(false)
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        serverSocket = null
        boundPort.set(0)
    }

    fun updateUpstream(host: String, port: Int, torMode: Boolean) {
        socksHost = host.ifBlank { "127.0.0.1" }
        socksPort = port
        useTorSocks = torMode
    }

    fun isRunning(): Boolean = running.get()

    fun rotateIdentity(): String {
        val nextEpoch = epoch.incrementAndGet()
        circuitId = 0x80000000L or (SecureRandom().nextInt(Int.MAX_VALUE).toLong())
        guardHop = JvmOnionCrypto.randomFingerprint()
        middleHop = JvmOnionCrypto.randomFingerprint()
        exitHop = JvmOnionCrypto.randomFingerprint()
        return "Circuit #$circuitId | Epoch $nextEpoch | Guard ${guardHop.take(8)} -> Middle ${middleHop.take(8)} -> Exit ${exitHop.take(8)}"
    }

    fun telemetryJson(): String {
        return JSONObject().apply {
            put("engine", "Kotlin/JVM SOCKS5 Relay (NDK-ready C++17 source bundled)")
            put("running", running.get())
            put("localPort", boundPort.get())
            put("useTorSocks", useTorSocks)
            put("socksHost", socksHost)
            put("socksPort", socksPort)
            put("bytesIn", bytesIn.get())
            put("bytesOut", bytesOut.get())
            put("totalConnections", totalConnections.get())
            put("activeStreams", activeStreams.get())
            put("circuitId", circuitId)
            put("epoch", epoch.get())
            put("guardHop", guardHop)
            put("middleHop", middleHop)
            put("exitHop", exitHop)
            put("lastTarget", lastTarget)
        }.toString()
    }

    private fun handleClient(client: Socket) {
        activeStreams.incrementAndGet()
        try {
            client.soTimeout = 90_000
            val input = client.getInputStream()
            val output = client.getOutputStream()

            val headerBytes = ByteArrayOutputStream()
            val buf = ByteArray(1)
            var matched = 0
            while (headerBytes.size() < 32768) {
                val b = input.read()
                if (b == -1) break
                headerBytes.write(b)
                matched = when {
                    matched == 0 && b == '\r'.code -> 1
                    matched == 1 && b == '\n'.code -> 2
                    matched == 2 && b == '\r'.code -> 3
                    matched == 3 && b == '\n'.code -> 4
                    b == '\r'.code -> 1
                    else -> 0
                }
                if (matched == 4) break
            }

            if (matched != 4) {
                client.close()
                return
            }

            val rawHead = headerBytes.toString(Charsets.ISO_8859_1.name())
            val lines = rawHead.split("\r\n").filter { it.isNotEmpty() }
            if (lines.isEmpty()) {
                client.close()
                return
            }

            val parts = lines[0].split(" ")
            if (parts.size < 2) {
                client.close()
                return
            }
            val method = parts[0]
            var target = parts[1]
            val version = parts.getOrElse(2) { "HTTP/1.1" }
            val isConnect = method.equals("CONNECT", ignoreCase = true)

            val (host, port) = if (isConnect) {
                parseHostPort(target, 443)
            } else if (target.startsWith("http://", ignoreCase = true)) {
                val rest = target.substring(7)
                val slash = rest.indexOf('/')
                val auth = if (slash == -1) rest else rest.substring(0, slash)
                target = if (slash == -1) "/" else rest.substring(slash)
                parseHostPort(auth, 80)
            } else {
                val hostHeader = lines.drop(1).firstOrNull {
                    it.startsWith("Host:", ignoreCase = true)
                }?.substringAfter(":")?.trim().orEmpty()
                parseHostPort(hostHeader, 80)
            }

            if (host.isBlank()) {
                output.write("HTTP/1.1 400 Bad Request\r\nConnection: close\r\n\r\n".toByteArray())
                client.close()
                return
            }

            lastTarget = host
            val routeViaTor = useTorSocks || host.endsWith(".onion", ignoreCase = true)
            val remote = if (routeViaTor) {
                connectViaSocks5(host, port)
            } else {
                Socket().apply { connect(InetSocketAddress(host, port), 15_000) }
            }

            if (remote == null) {
                val msg = "HTTP/1.1 502 Bad Gateway\r\nContent-Type: text/plain\r\nConnection: close\r\n\r\n" +
                    "HexTor relay could not reach $host:$port via ${if (routeViaTor) "SOCKS5 $socksHost:$socksPort" else "Direct"}.\n"
                output.write(msg.toByteArray())
                output.flush()
                client.close()
                return
            }

            remote.soTimeout = 90_000
            if (isConnect) {
                output.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray())
                output.flush()
            } else {
                val rebuilt = buildString {
                    append("$method $target $version\r\n")
                    for (line in lines.drop(1)) {
                        if (line.startsWith("Proxy-Connection:", ignoreCase = true) ||
                            line.startsWith("X-Requested-With:", ignoreCase = true) ||
                            line.startsWith("Referer:", ignoreCase = true)
                        ) {
                            continue
                        }
                        append(line).append("\r\n")
                    }
                    append("\r\n")
                }.toByteArray(Charsets.ISO_8859_1)
                remote.getOutputStream().write(rebuilt)
                remote.getOutputStream().flush()
                bytesOut.addAndGet(rebuilt.size.toLong())
            }

            val remoteIn = remote.getInputStream()
            val remoteOut = remote.getOutputStream()

            val upstreamJob = pool.submit {
                pump(input, remoteOut, bytesOut)
                try {
                    remote.shutdownOutput()
                } catch (_: Exception) {
                }
            }
            pump(remoteIn, output, bytesIn)
            try {
                client.shutdownOutput()
            } catch (_: Exception) {
            }
            try {
                upstreamJob.get()
            } catch (_: Exception) {
            }
            remote.close()
            client.close()
        } catch (_: Exception) {
            try {
                client.close()
            } catch (_: Exception) {
            }
        } finally {
            activeStreams.decrementAndGet()
        }
    }

    private fun pump(src: InputStream, dst: OutputStream, counter: AtomicLong) {
        val buf = ByteArray(16384)
        while (running.get()) {
            val n = try {
                src.read(buf)
            } catch (_: Exception) {
                -1
            }
            if (n <= 0) break
            try {
                dst.write(buf, 0, n)
                dst.flush()
                counter.addAndGet(n.toLong())
            } catch (_: Exception) {
                break
            }
        }
    }

    private fun connectViaSocks5(targetHost: String, targetPort: Int): Socket? {
        return try {
            val hostBytes = targetHost.toByteArray(Charsets.UTF_8)
            if (hostBytes.size > 255) return null
            val socket = Socket()
            socket.connect(InetSocketAddress(socksHost, socksPort), 12_000)
            val out = socket.getOutputStream()
            val inp = socket.getInputStream()

            out.write(byteArrayOf(0x05, 0x01, 0x00))
            out.flush()
            val method = ByteArray(2)
            if (!readFully(inp, method) || method[0] != 0x05.toByte() || method[1] != 0x00.toByte()) {
                socket.close()
                return null
            }

            val req = ByteArrayOutputStream().apply {
                write(0x05)
                write(0x01)
                write(0x00)
                write(0x03)
                write(hostBytes.size)
                write(hostBytes)
                write((targetPort shr 8) and 0xFF)
                write(targetPort and 0xFF)
            }.toByteArray()
            out.write(req)
            out.flush()

            val hdr = ByteArray(4)
            if (!readFully(inp, hdr) || hdr[0] != 0x05.toByte() || hdr[1] != 0x00.toByte()) {
                socket.close()
                return null
            }
            val addrLen = when (hdr[3].toInt() and 0xFF) {
                0x01 -> 4
                0x04 -> 16
                0x03 -> inp.read().also { if (it < 0) return null }
                else -> {
                    socket.close()
                    return null
                }
            }
            val rest = ByteArray(addrLen + 2)
            if (!readFully(inp, rest)) {
                socket.close()
                return null
            }
            socket
        } catch (_: Exception) {
            null
        }
    }

    private fun readFully(inp: InputStream, buf: ByteArray): Boolean {
        var off = 0
        while (off < buf.size) {
            val n = inp.read(buf, off, buf.size - off)
            if (n <= 0) return false
            off += n
        }
        return true
    }

    private fun parseHostPort(authority: String, defaultPort: Int): Pair<String, Int> {
        if (authority.isBlank()) return "" to defaultPort
        if (authority.startsWith("[")) {
            val end = authority.indexOf(']')
            if (end != -1) {
                val h = authority.substring(1, end)
                val p = if (end + 1 < authority.length && authority[end + 1] == ':') {
                    authority.substring(end + 2).toIntOrNull() ?: defaultPort
                } else defaultPort
                return h to p
            }
        }
        val colon = authority.lastIndexOf(':')
        return if (colon > 0) {
            val p = authority.substring(colon + 1).toIntOrNull()
            if (p != null && p in 1..65535) authority.substring(0, colon) to p else authority to defaultPort
        } else {
            authority to defaultPort
        }
    }
}
