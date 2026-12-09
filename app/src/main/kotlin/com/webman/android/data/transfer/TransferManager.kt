package com.webman.android.data.transfer

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.webman.android.data.network.WebmanClient
import com.webman.android.data.network.WebmanFtpClient
import com.webman.android.data.network.WebmanUrlCodec
import com.webman.android.data.network.executeCancellable
import com.webman.android.data.prefs.ConsolePreferences
import com.webman.android.data.repository.WebmanRepository
import com.webman.android.model.Ps3Profile
import com.webman.android.model.TransferDirection
import com.webman.android.model.TransferRecord
import com.webman.android.model.TransferStatus
import com.webman.android.ui.i18n.AppLocale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import java.net.ConnectException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Gerenciador único de envios (FTP) e downloads (HTTP → SAF Android).
 *
 * Regras:
 * - No máximo 1 transferência ativa por vez (protege servidor do console);
 * - Histórico persistido no DataStore, mais recentes primeiro;
 * - Limpa arquivos parciais em cancelamento/falha antes de encerrar.
 */
class TransferManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val consolePreferences: ConsolePreferences,
    private val repository: WebmanRepository,
    baseOkHttpClient: OkHttpClient,
    private val ftpClient: WebmanFtpClient = WebmanFtpClient(),
) {
    private val transferClient = baseOkHttpClient.newBuilder()
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.SECONDS)
        .build()

    private val queueMutex = Mutex()
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val activeTransfers = MutableStateFlow<Map<String, TransferRecord>>(emptyMap())

    val hasActiveTransfers: StateFlow<Boolean> = activeTransfers
        .map { it.isNotEmpty() }
        .stateIn(scope, SharingStarted.Eagerly, false)

    val transfers: StateFlow<List<TransferRecord>> = combine(
        consolePreferences.preferences,
        activeTransfers,
    ) { prefs, live ->
        val merged = LinkedHashMap<String, TransferRecord>()
        for ((id, rec) in live) merged[id] = rec
        for (hist in prefs.transferHistory) {
            if (!merged.containsKey(hist.id)) {
                merged[hist.id] = if (hist.status == TransferStatus.IN_PROGRESS) {
                    hist.copy(
                        status = TransferStatus.CANCELLED,
                        errorMessage = AppLocale.tr("Transferência interrompida.", "Transfer interrupted."),
                    )
                } else {
                    hist
                }
            }
        }
        merged.values.sortedByDescending { it.updatedAtMs }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    fun startDownload(
        profile: Ps3Profile,
        remotePath: String,
        fileName: String,
        expectedBytes: Long?,
        treeUri: Uri,
    ): String {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val safeName = sanitizeFileName(fileName)
        val record = TransferRecord(
            id = id,
            fileName = safeName,
            consoleId = profile.id,
            consoleName = profile.name.ifBlank { profile.host },
            remotePath = remotePath,
            localUri = treeUri.toString(),
            direction = TransferDirection.DOWNLOAD,
            status = TransferStatus.IN_PROGRESS,
            bytesTransferred = 0L,
            totalBytes = expectedBytes ?: -1L,
            createdAtMs = now,
            updatedAtMs = now,
        )
        enqueueTransfer(record) { executeDownload(profile, record, treeUri) }
        return id
    }

    fun startUpload(
        profile: Ps3Profile,
        sourceFileUri: Uri,
        targetRemoteDir: String,
    ): String {
        val (rawFileName, fileSize) = queryUriNameAndSize(sourceFileUri)
        val fileName = sanitizeFileName(rawFileName)
        val cleanDir = targetRemoteDir.trimEnd('/').ifEmpty { "/dev_hdd0" }
        val remotePath = "$cleanDir/$fileName"
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val record = TransferRecord(
            id = id,
            fileName = fileName,
            consoleId = profile.id,
            consoleName = profile.name.ifBlank { profile.host },
            remotePath = remotePath,
            localUri = sourceFileUri.toString(),
            direction = TransferDirection.UPLOAD,
            status = TransferStatus.IN_PROGRESS,
            bytesTransferred = 0L,
            totalBytes = fileSize,
            createdAtMs = now,
            updatedAtMs = now,
        )
        enqueueTransfer(record) { executeUpload(profile, record, sourceFileUri) }
        return id
    }

    fun retryTransfer(record: TransferRecord, profiles: List<Ps3Profile>): Boolean {
        val profile = profiles.firstOrNull { it.id == record.consoleId } ?: return false
        val uriStr = record.localUri ?: return false
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return false
        return when (record.direction) {
            TransferDirection.DOWNLOAD -> {
                startDownload(profile, record.remotePath, record.fileName, record.totalBytes.takeIf { it > 0 }, uri)
                true
            }
            TransferDirection.UPLOAD -> {
                val targetDir = record.remotePath.substringBeforeLast('/', "/dev_hdd0")
                startUpload(profile, uri, targetDir)
                true
            }
        }
    }

    fun cancelTransfer(id: String) {
        activeJobs[id]?.cancel()
    }

    fun clearCompletedHistory() {
        scope.launch { consolePreferences.clearCompletedTransfers() }
    }

    private fun enqueueTransfer(initial: TransferRecord, block: suspend () -> Unit) {
        updateActive(initial)
        val job = scope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
            try {
                consolePreferences.upsertTransferRecord(initial)
                queueMutex.withLock {
                    currentCoroutineContext().ensureActive()
                    block()
                }
            } catch (ce: CancellationException) {
                withContext(NonCancellable) {
                    val existing = activeTransfers.value[initial.id] ?: initial
                    if (existing.status == TransferStatus.IN_PROGRESS) {
                        finishTransfer(
                            existing.copy(
                                status = TransferStatus.CANCELLED,
                                errorMessage = AppLocale.tr("Transferência cancelada.", "Transfer cancelled."),
                                updatedAtMs = System.currentTimeMillis(),
                            ),
                        )
                    }
                }
                throw ce
            }
        }
        activeJobs[initial.id] = job
        job.invokeOnCompletion {
            activeTransfers.update { it - initial.id }
            activeJobs.remove(initial.id)
        }
        job.start()
    }

    private suspend fun executeDownload(profile: Ps3Profile, initial: TransferRecord, treeUri: Uri) {
        var createdDocUri: Uri? = null
        var current = initial
        val activeCallRef = AtomicReference<Call?>(null)
        val completionHandle = currentCoroutineContext().job.invokeOnCompletion { cause ->
            if (cause != null) activeCallRef.getAndSet(null)?.cancel()
        }
        try {
            val encodedPath = WebmanUrlCodec.encodeRawPath(initial.remotePath)
            val url = WebmanClient.buildUrl(profile, encodedPath)
            suspend fun openDownloadResponse(): okhttp3.Response {
                val request = Request.Builder().url(url).header("Connection", "close").get().build()
                val call = transferClient.newCall(request)
                activeCallRef.set(call)
                return call.executeCancellable()
            }

            var response = openDownloadResponse()
            if (response.code == 400 && profile.adminPassword.isNotBlank()) {
                val errBody = response.use { runCatching { it.body?.string().orEmpty() }.getOrDefault("") }
                if (errBody.contains("ADMIN", ignoreCase = true)) {
                    repository.enableAdmin(profile)
                    response = openDownloadResponse()
                } else {
                    throw IOException(
                        AppLocale.tr(
                            "Console respondeu com HTTP 400 ao baixar ${initial.fileName}.",
                            "Console returned HTTP 400 while downloading ${initial.fileName}.",
                        ),
                    )
                }
            }
            response.use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException(
                        AppLocale.tr(
                            "Console respondeu com HTTP ${resp.code} ao baixar ${initial.fileName}.",
                            "Console returned HTTP ${resp.code} while downloading ${initial.fileName}.",
                        ),
                    )
                }
                val body = resp.body ?: throw IOException(
                    AppLocale.tr("Corpo vazio retornado pelo console.", "Empty response body from console."),
                )
                val bodyLen = body.contentLength().takeIf { it >= 0L } ?: initial.totalBytes
                current = current.copy(totalBytes = bodyLen)
                updateActive(current)

                val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
                val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
                val targetDocUri = DocumentsContract.createDocument(
                    context.contentResolver,
                    parentDocUri,
                    "application/octet-stream",
                    initial.fileName,
                ) ?: throw IOException(
                    AppLocale.tr(
                        "Não foi possível criar o arquivo na pasta de destino do Android.",
                        "Could not create file in the Android destination folder.",
                    ),
                )
                createdDocUri = targetDocUri

                val output = context.contentResolver.openOutputStream(targetDocUri)
                    ?: throw IOException(
                        AppLocale.tr(
                            "Não foi possível gravar o arquivo na pasta escolhida.",
                            "Could not write file to the selected folder.",
                        ),
                    )

                var totalWritten = 0L
                var lastUiUpdateMs = 0L
                withContext(Dispatchers.IO) {
                    val ioCtx = currentCoroutineContext()
                    output.use { out ->
                        body.byteStream().use { input ->
                            val buf = ByteArray(32 * 1024)
                            while (ioCtx.isActive) {
                                ioCtx.ensureActive()
                                val read = input.read(buf)
                                if (read < 0) break
                                if (read > 0) {
                                    out.write(buf, 0, read)
                                    totalWritten += read
                                    val now = System.currentTimeMillis()
                                    if (now - lastUiUpdateMs >= 250L) {
                                        lastUiUpdateMs = now
                                        current = current.copy(bytesTransferred = totalWritten, updatedAtMs = now)
                                        updateActive(current)
                                    }
                                }
                            }
                            ioCtx.ensureActive()
                            out.flush()
                        }
                    }
                }
                currentCoroutineContext().ensureActive()
                if (bodyLen > 0 && totalWritten < bodyLen) {
                    throw IOException(
                        AppLocale.tr(
                            "Download interrompido antes da conclusão ($totalWritten de $bodyLen bytes).",
                            "Download interrupted before completion ($totalWritten of $bodyLen bytes).",
                        ),
                    )
                }
                val done = current.copy(
                    status = TransferStatus.COMPLETED,
                    bytesTransferred = totalWritten,
                    totalBytes = if (bodyLen >= 0L) bodyLen else totalWritten,
                    updatedAtMs = System.currentTimeMillis(),
                )
                finishTransfer(done)
            }
        } catch (ce: CancellationException) {
            withContext(NonCancellable) {
                deleteLocalPartial(createdDocUri)
                val cancelled = current.copy(
                    status = TransferStatus.CANCELLED,
                    errorMessage = AppLocale.tr("Download cancelado.", "Download cancelled."),
                    updatedAtMs = System.currentTimeMillis(),
                )
                finishTransfer(cancelled)
            }
            throw ce
        } catch (e: Exception) {
            withContext(NonCancellable) {
                deleteLocalPartial(createdDocUri)
                val failed = current.copy(
                    status = TransferStatus.FAILED,
                    errorMessage = e.message ?: AppLocale.tr("Falha no download.", "Download failed."),
                    updatedAtMs = System.currentTimeMillis(),
                )
                finishTransfer(failed)
            }
        } finally {
            activeCallRef.set(null)
            completionHandle.dispose()
        }
    }

    private suspend fun executeUpload(profile: Ps3Profile, initial: TransferRecord, sourceUri: Uri) {
        var current = initial
        try {
            val ftpReady = repository.ensureFtpRunning(profile).getOrElse { err ->
                throw IOException(
                    err.message ?: AppLocale.tr(
                        "Serviço FTP indisponível no webMAN MOD.",
                        "FTP service unavailable in webMAN MOD.",
                    ),
                )
            }
            if (!ftpReady) {
                throw IOException(
                    AppLocale.tr(
                        "O serviço FTP não pôde ser iniciado no console.",
                        "Could not start the FTP service on the console.",
                    ),
                )
            }
            var lastUiUpdateMs = 0L
            val ftpPort = repository.ftpPortFor(profile)
            var attempt = 0
            while (true) {
                try {
                    ftpClient.upload(
                        host = profile.host,
                        port = ftpPort,
                        password = profile.adminPassword,
                        remotePath = initial.remotePath,
                        totalBytes = initial.totalBytes,
                        openInputStream = { context.contentResolver.openInputStream(sourceUri) },
                        onProgress = { sent ->
                            val now = System.currentTimeMillis()
                            if (now - lastUiUpdateMs >= 250L) {
                                lastUiUpdateMs = now
                                current = current.copy(bytesTransferred = sent, updatedAtMs = now)
                                updateActive(current)
                            }
                        },
                    )
                    break
                } catch (e: ConnectException) {
                    if (attempt++ >= 2) throw e
                    delay(500L)
                }
            }
            val done = current.copy(
                status = TransferStatus.COMPLETED,
                bytesTransferred = if (current.totalBytes > 0) current.totalBytes else current.bytesTransferred,
                updatedAtMs = System.currentTimeMillis(),
            )
            finishTransfer(done)
        } catch (_: CancellationException) {
            withContext(NonCancellable) {
                val cancelled = current.copy(
                    status = TransferStatus.CANCELLED,
                    errorMessage = AppLocale.tr("Envio cancelado.", "Upload cancelled."),
                    updatedAtMs = System.currentTimeMillis(),
                )
                finishTransfer(cancelled)
            }
        } catch (e: Exception) {
            withContext(NonCancellable) {
                val failed = current.copy(
                    status = TransferStatus.FAILED,
                    errorMessage = e.message ?: AppLocale.tr("Falha no envio FTP.", "FTP upload failed."),
                    updatedAtMs = System.currentTimeMillis(),
                )
                finishTransfer(failed)
            }
        }
    }

    private fun deleteLocalPartial(docUri: Uri?) {
        if (docUri == null) return
        runCatching { DocumentsContract.deleteDocument(context.contentResolver, docUri) }
    }

    private fun queryUriNameAndSize(uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: AppLocale.tr("arquivo", "file")
        var size = -1L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                    }
                }
        }
        return name to size
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.trim().map { ch ->
            if (ch in "\\/:*?\"<>|" || ch.code < 32) '_' else ch
        }.joinToString("").trim('.')
        return cleaned.ifEmpty { AppLocale.tr("arquivo", "file") }
    }

    private fun updateActive(record: TransferRecord) {
        activeTransfers.update { it + (record.id to record) }
    }

    private suspend fun finishTransfer(record: TransferRecord) {
        consolePreferences.upsertTransferRecord(record)
        activeTransfers.update { it - record.id }
    }
}
