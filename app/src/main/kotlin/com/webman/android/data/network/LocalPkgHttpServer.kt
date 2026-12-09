package com.webman.android.data.network

import android.content.Context
import android.net.Uri
import com.webman.android.ui.i18n.AppLocale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Servidor HTTP leve na rede local (equivalente ao Package Linker) para servir um `.pkg`
 * selecionado no Android diretamente ao console via `/install_ps3?url=http://<lanIp>:<port>/pkg.pkg`.
 *
 * Mantém a URL curta em ASCII minúsculo (<= 240 caracteres, terminando em `.pkg`),
 * suporta `HEAD`, `GET` e `Range`, e encerra automaticamente após entrega ou cancelamento.
 */
class LocalPkgHttpServer(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val sessionLock = Any()
    private var activeSessionCount = 0
    private val activeSession = MutableStateFlow(false)
    val hasActiveSession: StateFlow<Boolean> = activeSession.asStateFlow()


    data class HostedPkgSession(
        val url: String,
        val fileName: String,
        val totalBytes: Long,
        val close: () -> Unit,
    )

    suspend fun findLocalLanIpv4(targetHost: String? = null): String? = withContext(ioDispatcher) {
        if (!targetHost.isNullOrBlank()) {
            val routedIp = runCatching {
                DatagramSocket().use { sock ->
                    sock.connect(InetAddress.getByName(targetHost.trim()), 80)
                    val addr = sock.localAddress
                    if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isAnyLocalAddress) {
                        addr.hostAddress
                    } else {
                        null
                    }
                }
            }.getOrNull()
            if (!routedIp.isNullOrBlank()) return@withContext routedIp
        }
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching null
            val prioritized = mutableListOf<Pair<Int, String>>()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                val name = iface.name.lowercase(Locale.ROOT)
                val ifRank = when {
                    name.startsWith("wlan") -> 0
                    name.startsWith("eth") -> 1
                    name.startsWith("ap") -> 2
                    else -> 3
                }
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        val ip = addr.hostAddress ?: continue
                        prioritized += ifRank to ip
                    }
                }
            }
            prioritized.minByOrNull { it.first }?.second
        }.getOrNull()
    }

    suspend fun startSession(
        scope: CoroutineScope,
        pkgUri: Uri,
        fileName: String,
        totalBytes: Long,
        targetHost: String? = null,
        onProgress: (bytesServed: Long, totalBytes: Long) -> Unit,
        onComplete: () -> Unit,
        onError: (String) -> Unit,
    ): HostedPkgSession? = withSessionContext {
        val lanIp = findLocalLanIpv4(targetHost) ?: return@withSessionContext null
        val effectiveTotalBytes = if (totalBytes > 0L) {
            totalBytes
        } else {
            runCatching {
                context.contentResolver.openFileDescriptor(pkgUri, "r")?.use { pfd ->
                    pfd.statSize.takeIf { it > 0L }
                }
            }.getOrNull() ?: totalBytes
        }

        currentCoroutineContext().ensureActive()
        val serverSocket = runCatching {
            ServerSocket(0).apply { soTimeout = IDLE_TIMEOUT_MS }
        }.getOrNull() ?: return@withSessionContext null

        val port = serverSocket.localPort
        // URL ASCII minúscula e curta (<= 240 chars) para caber no limite de /install_ps3?url=
        val url = "http://$lanIp:$port/pkg.pkg"
        if (url.length > MAX_PKG_URL_LENGTH) {
            runCatching { serverSocket.close() }
            return@withSessionContext null
        }

        var job: Job? = null
        val activeClientRef = AtomicReference<Socket?>(null)
        val closed = AtomicBoolean(false)
        synchronized(sessionLock) {
            activeSessionCount++
            activeSession.value = true
        }
        val closeSocketsOnly = {
            if (closed.compareAndSet(false, true)) {
                runCatching { serverSocket.close() }
                activeClientRef.getAndSet(null)?.let { s ->
                    runCatching { s.setSoLinger(true, 0) }
                    runCatching { s.close() }
                }
                synchronized(sessionLock) {
                    activeSessionCount--
                    activeSession.value = activeSessionCount > 0
                }
            }
            Unit
        }
        val closeAction = {
            job?.cancel()
            closeSocketsOnly()
        }

        job = scope.launch(Dispatchers.IO) {
            var completedFullGet = false
            var timedOut = false
            try {
                while (isActive && !completedFullGet && !closed.get()) {
                    val client = try {
                        serverSocket.accept()
                    } catch (_: SocketTimeoutException) {
                        timedOut = true
                        break
                    }
                    activeClientRef.set(client)
                    if (closed.get()) {
                        activeClientRef.compareAndSet(client, null)
                        client.close()
                        break
                    }
                    completedFullGet = try {
                        handleClient(
                            socket = client,
                            pkgUri = pkgUri,
                            totalBytes = effectiveTotalBytes,
                            onProgress = onProgress,
                        )
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: IOException) {
                        // Erro isolado de conexão/probe do cliente não derruba o servidor até entrega ou timeout.
                        false
                    } finally {
                        activeClientRef.compareAndSet(client, null)
                    }
                }
                if (completedFullGet) {
                    onComplete()
                } else if (timedOut && isActive) {
                    onError(AppLocale.tr("Tempo esgotado aguardando o console baixar o pacote.", "Timed out waiting for the console to download the package."))
                }
            } catch (_: CancellationException) {
                // Cancelamento esperado
            } catch (_: Exception) {
                if (isActive && !serverSocket.isClosed) {
                    onError(AppLocale.tr("Falha no servidor web local.", "The local web server encountered an error."))
                }
            } finally {
                closeSocketsOnly()
            }
        }
        job.invokeOnCompletion { closeSocketsOnly() }

        HostedPkgSession(
            url = url,
            fileName = fileName,
            totalBytes = effectiveTotalBytes,
            close = closeAction,
        )
    }

    private suspend fun withSessionContext(start: suspend () -> HostedPkgSession?): HostedPkgSession? {
        var opened: HostedPkgSession? = null
        return try {
            withContext(ioDispatcher) { start().also { opened = it } }
        } catch (cancelled: CancellationException) {
            opened?.close?.invoke()
            throw cancelled
        }
    }

    private suspend fun handleClient(
        socket: Socket,
        pkgUri: Uri,
        totalBytes: Long,
        onProgress: (Long, Long) -> Unit,
    ): Boolean = withContext(Dispatchers.IO) {
        socket.use { s ->
            s.soTimeout = CLIENT_IO_TIMEOUT_MS
            val reader = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.US_ASCII))
            val requestLine = reader.readLine() ?: return@withContext false
            val method = requestLine.substringBefore(' ').uppercase(Locale.ROOT)

            var rangeStart = 0L
            var rangeEnd = if (totalBytes > 0) totalBytes - 1 else -1L
            var hasRange = false

            while (true) {
                val line = reader.readLine() ?: break
                if (line.isBlank()) break
                if (line.startsWith("Range:", ignoreCase = true) && totalBytes > 0) {
                    val spec = line.substringAfter('=').trim()
                    val startStr = spec.substringBefore('-').trim()
                    val endStr = spec.substringAfter('-', "").trim()
                    val parsedStart = startStr.toLongOrNull()
                    if (parsedStart != null && parsedStart in 0 until totalBytes) {
                        hasRange = true
                        rangeStart = parsedStart
                        rangeEnd = endStr.toLongOrNull()?.coerceIn(rangeStart, totalBytes - 1) ?: (totalBytes - 1)
                    }
                }
            }

            val out = s.getOutputStream()
            val contentLength = if (totalBytes > 0) (rangeEnd - rangeStart + 1) else -1L
            val headers = buildString {
                append(if (hasRange) "HTTP/1.1 206 Partial Content\r\n" else "HTTP/1.1 200 OK\r\n")
                append("Content-Type: application/octet-stream\r\n")
                append("Accept-Ranges: bytes\r\n")
                if (contentLength >= 0) append("Content-Length: $contentLength\r\n")
                if (hasRange && totalBytes > 0) {
                    append("Content-Range: bytes $rangeStart-$rangeEnd/$totalBytes\r\n")
                }
                append("Connection: close\r\n\r\n")
            }
            out.write(headers.toByteArray(Charsets.US_ASCII))
            if (method == "HEAD") {
                out.flush()
                return@withContext false
            }

            val resolver = context.contentResolver
            val input = BufferedInputStream(resolver.openInputStream(pkgUri) ?: return@withContext false)
            input.use { stream ->
                if (rangeStart > 0) {
                    var toSkip = rangeStart
                    while (toSkip > 0) {
                        val skipped = stream.skip(toSkip)
                        if (skipped <= 0) {
                            if (stream.read() < 0) break else toSkip--
                        } else {
                            toSkip -= skipped
                        }
                    }
                }
                val buf = ByteArray(32 * 1024)
                var served = 0L
                var remaining = contentLength
                var lastUiUpdateMs = 0L
                while (remaining != 0L) {
                    currentCoroutineContext().ensureActive()
                    val toRead = if (remaining > 0) minOf(buf.size.toLong(), remaining).toInt() else buf.size
                    val n = stream.read(buf, 0, toRead)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    served += n
                    if (remaining > 0) remaining -= n
                    val now = System.currentTimeMillis()
                    if (now - lastUiUpdateMs >= 250L || remaining == 0L) {
                        lastUiUpdateMs = now
                        onProgress(rangeStart + served, totalBytes)
                    }
                }
                out.flush()
                return@withContext if (totalBytes > 0) (rangeStart + served) >= totalBytes else served > 0L
            }
        }
    }

    companion object {
        private const val IDLE_TIMEOUT_MS = 120_000
        private const val CLIENT_IO_TIMEOUT_MS = 30_000
        private const val MAX_PKG_URL_LENGTH = 240
    }
}
