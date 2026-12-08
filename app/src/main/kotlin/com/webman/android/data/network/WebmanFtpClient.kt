package com.webman.android.data.network

import com.webman.android.ui.i18n.AppLocale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicReference

/**
 * Cliente FTP passivo leve em Kotlin puro para envio de arquivos ao webMAN MOD.
 *
 * Respeita o comportamento de `webMAN-MOD/include/ftp/ftp.h`:
 * - Envia `USER anonymous`, `PASS wmandroid`, `TYPE I`, `PASV`;
 * - Conecta o socket de dados logo após receber `227 (...)`, ANTES de enviar `STOR <path>`;
 * - Aguarda `226` de confirmação final antes de retornar sucesso;
 * - Executa `DELE <path>` (best-effort) se houver cancelamento ou falha para não deixar lixo parcial;
 * - Serializa envios por [Mutex] (no máximo 1 transferência FTP simultânea no console).
 */
class WebmanFtpClient {

    private val mutex = Mutex()

    suspend fun upload(
        host: String,
        port: Int = DEFAULT_FTP_PORT,
        password: String = "",
        remotePath: String,
        totalBytes: Long,
        openInputStream: () -> InputStream?,
        onProgress: (bytesSent: Long) -> Unit,
    ) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val ctx = currentCoroutineContext()
            val controlRef = AtomicReference<Socket?>(null)
            val dataRef = AtomicReference<Socket?>(null)
            val cancelHandle = ctx.job.invokeOnCompletion { cause ->
                if (cause != null) {
                    abortDataSocketRst(dataRef.getAndSet(null))
                    runCatching { controlRef.getAndSet(null)?.close() }
                }
            }
            var controlSocket: Socket? = null
            var dataSocket: Socket? = null
            var reader: BufferedReader? = null
            var writer: BufferedWriter? = null
            var completed = false
            var storStarted = false
            var inputStream: InputStream? = null

            try {
                // Abre o stream local ANTES de conectar/enviar STOR para nunca truncar arquivo remoto em Uri expirada.
                inputStream = openInputStream() ?: throw FtpException(AppLocale.tr("Não foi possível ler o arquivo selecionado.", "Could not read the selected file."))
                ctx.ensureActive()

                controlSocket = Socket().apply {
                    soTimeout = CONTROL_TIMEOUT_MS
                    connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
                }
                controlRef.set(controlSocket)
                reader = BufferedReader(InputStreamReader(controlSocket.getInputStream(), Charsets.UTF_8))
                writer = BufferedWriter(OutputStreamWriter(controlSocket.getOutputStream(), Charsets.UTF_8))

                expectCode(readReply(reader), 220)
                sendCommand(writer, "USER anonymous")
                val userReply = readReply(reader)
                if (userReply.code == 331) {
                    sendCommand(writer, "PASS ${password.ifBlank { "wmandroid@local" }}")
                    expectCode(readReply(reader), 230)
                } else {
                    expectCode(userReply, 230)
                }

                sendCommand(writer, "TYPE I")
                expectCode(readReply(reader), 200)

                sendCommand(writer, "PASV")
                val pasvReply = readReply(reader)
                expectCode(pasvReply, 227)
                val (dataHost, dataPort) = parsePasvEndpoint(pasvReply.message, fallbackHost = host)

                // Quirk crítico do webMAN MOD (ftp.h): conectar socket de dados antes de STOR.
                dataSocket = Socket().apply {
                    soTimeout = DATA_TIMEOUT_MS
                    connect(InetSocketAddress(dataHost, dataPort), CONNECT_TIMEOUT_MS)
                }
                dataRef.set(dataSocket)

                storStarted = true
                sendCommand(writer, "STOR $remotePath")
                val storReply = readReply(reader)
                if (storReply.code !in setOf(125, 150)) {
                    storStarted = false
                    throw FtpException(AppLocale.tr("O console recusou o envio FTP (${storReply.code}).", "The console rejected the FTP upload (${storReply.code})."))
                }

                inputStream.use { input ->
                    val out = dataSocket.getOutputStream()
                    val buffer = ByteArray(CHUNK_SIZE_BYTES)
                    var sent = 0L
                    while (true) {
                        ctx.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (read > 0) {
                            out.write(buffer, 0, read)
                            sent += read
                            onProgress(sent.coerceAtMost(if (totalBytes > 0) totalBytes else sent))
                        }
                    }
                    out.flush()
                }
                inputStream = null

                dataRef.compareAndSet(dataSocket, null)
                runCatching { dataSocket.close() }
                dataSocket = null

                val finishReply = readReply(reader)
                if (finishReply.code != 226 && finishReply.code != 250) {
                    throw FtpException(AppLocale.tr("O console não confirmou o envio FTP (${finishReply.code}).", "The console did not confirm the FTP upload (${finishReply.code})."))
                }
                completed = true
                runCatching { sendCommand(writer, "QUIT") }
            } catch (e: CancellationException) {
                abortDataSocketRst(dataRef.getAndSet(null) ?: dataSocket)
                dataSocket = null
                if (storStarted) {
                    cleanupRemotePartial(controlSocket, writer, reader, remotePath)
                }
                throw e
            } catch (e: Exception) {
                if (!completed) {
                    abortDataSocketRst(dataRef.getAndSet(null) ?: dataSocket)
                    dataSocket = null
                    if (storStarted) {
                        cleanupRemotePartial(controlSocket, writer, reader, remotePath)
                    }
                }
                if (e is FtpException) throw e
                throw FtpException(AppLocale.tr("Falha no envio FTP.", "FTP upload failed."), e)
            } finally {
                cancelHandle.dispose()
                runCatching { inputStream?.close() }
                runCatching { dataRef.getAndSet(null)?.close() }
                runCatching { dataSocket?.close() }
                runCatching { controlRef.getAndSet(null)?.close() }
                runCatching { controlSocket?.close() }
            }
        }
    }

    private fun abortDataSocketRst(socket: Socket?) {
        if (socket == null) return
        // Envia TCP RST imediato para que recv() em ftp.h aborte e acione cellFsUnlink do arquivo parcial
        runCatching { socket.setSoLinger(true, 0) }
        runCatching { socket.close() }
    }

    private fun cleanupRemotePartial(
        controlSocket: Socket?,
        writer: BufferedWriter?,
        reader: BufferedReader?,
        remotePath: String,
    ) {
        if (writer == null || reader == null) return
        if (controlSocket == null || controlSocket.isClosed) return
        runCatching {
            controlSocket.soTimeout = 2_000
            // Consumir eventual resposta pendente de STOR antes de enviar ABOR/DELE sequencialmente (`ftp.h`).
            runCatching { readReply(reader) }
            sendCommand(writer, "ABOR")
            runCatching { readReply(reader) }
            sendCommand(writer, "DELE $remotePath")
            runCatching { readReply(reader) }
        }
    }

    private class FtpException(message: String, cause: Throwable? = null) : IOException(message, cause)

    private data class FtpReply(val code: Int, val message: String)

    private fun sendCommand(writer: BufferedWriter, cmd: String) {
        writer.write(cmd)
        writer.write("\r\n")
        writer.flush()
    }

    private fun readReply(reader: BufferedReader): FtpReply {
        val firstLine = reader.readLine() ?: throw FtpException(AppLocale.tr("Conexão FTP encerrada pelo console.", "The console closed the FTP connection."))
        val code = firstLine.take(3).toIntOrNull() ?: throw FtpException(AppLocale.tr("Resposta FTP inválida.", "Invalid FTP response."))
        if (firstLine.length > 3 && firstLine[3] == '-') {
            val sb = StringBuilder(firstLine).append('\n')
            val endPrefix = "$code "
            while (true) {
                val line = reader.readLine() ?: break
                sb.append(line).append('\n')
                if (line.startsWith(endPrefix)) break
            }
            return FtpReply(code, sb.toString().trim())
        }
        return FtpReply(code, firstLine.drop(4).trim())
    }

    private fun expectCode(reply: FtpReply, expected: Int) {
        if (reply.code != expected) {
            throw FtpException(AppLocale.tr("Resposta FTP inesperada (${reply.code}, esperado $expected).", "Unexpected FTP response (${reply.code}, expected $expected)."))
        }
    }

    companion object {
        const val DEFAULT_FTP_PORT = 21
        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val CONTROL_TIMEOUT_MS = 15_000
        private const val DATA_TIMEOUT_MS = 30_000
        private const val CHUNK_SIZE_BYTES = 32 * 1024

        private val PASV_REGEX = Regex("""\((\d+),(\d+),(\d+),(\d+),(\d+),(\d+)\)""")
        internal val allPatterns: List<Regex> get() = listOf(PASV_REGEX)

        fun parsePasvEndpoint(message: String, fallbackHost: String): Pair<String, Int> {
            val match = PASV_REGEX.find(message)
                ?: throw FtpException(AppLocale.tr("O console retornou uma porta FTP passiva inválida.", "The console returned an invalid passive FTP port."))
            val h1 = match.groupValues[1].toInt()
            val h2 = match.groupValues[2].toInt()
            val h3 = match.groupValues[3].toInt()
            val h4 = match.groupValues[4].toInt()
            val p1 = match.groupValues[5].toInt()
            val p2 = match.groupValues[6].toInt()
            val port = (p1 shl 8) or p2
            val parsedHost = "$h1.$h2.$h3.$h4"
            val targetHost = if (parsedHost == "0.0.0.0") fallbackHost else parsedHost
            return targetHost to port
        }
    }
}
