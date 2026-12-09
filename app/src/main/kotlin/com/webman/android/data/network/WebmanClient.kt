package com.webman.android.data.network

import com.webman.android.data.parser.Ps3MapiParser
import com.webman.android.model.Ps3Profile
import com.webman.android.ui.i18n.AppLocale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.PortUnreachableException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Erros tipados do webMAN MOD, com mensagens localizadas para a interface. */
sealed class WebmanException(message: String, cause: Throwable? = null) : IOException(message, cause) {
    /** Não conectou (PS3 desligado, IP errado, outra rede). */
    class Offline(cause: Throwable? = null) :
        WebmanException(AppLocale.tr("Console não encontrado na rede. Verifique se ele está ligado, na mesma rede Wi-Fi, e se o IP está correto.", "Console not found on the network. Check that it is on, on the same Wi-Fi network, and that the IP address is correct."), cause)

    /** Conectou mas não respondeu a tempo. */
    class Timeout(cause: Throwable? = null) :
        WebmanException(AppLocale.tr("O console demorou demais para responder.", "The console took too long to respond."), cause)

    /** Conexão interrompida no meio (o webMAN fecha o socket após comandos `.ps3`). */
    class Network(cause: Throwable? = null) :
        WebmanException(AppLocale.tr("A conexão com o console foi interrompida.", "The connection to the console was interrupted."), cause)

    /** HTTP 400 `ERROR\nADMIN Disabled`: comando restrito em modo USER. */
    class AdminRequired :
        WebmanException(AppLocale.tr("Este comando exige o modo Admin do webMAN MOD. Configure a senha admin nas opções avançadas do console.", "This command requires webMAN MOD Admin mode. Set the Admin password in the console’s advanced options."))

    /** Senha admin recusada pelo webMAN MOD (ou módulo Admin indisponível). */
    class InvalidAdminPassword :
        WebmanException(AppLocale.tr("Senha Admin do webMAN MOD incorreta ou recusada pelo console.", "The console rejected the webMAN MOD Admin password."))

    /** HTTP 403: acesso remoto bloqueado nas configurações do webMAN. */
    class Forbidden :
        WebmanException(AppLocale.tr("O webMAN MOD bloqueou o acesso deste aparelho (acesso remoto restrito nas configurações do webMAN MOD).", "webMAN MOD blocked this device. Check the remote access settings in webMAN MOD."))

    /** HTTP 503: servidor ocupado (scan de jogos em andamento etc.). */
    class Busy :
        WebmanException(AppLocale.tr("O webMAN MOD está ocupado.", "webMAN MOD is busy."))

    class NotFound(val path: String) :
        WebmanException(AppLocale.tr("Recurso não encontrado ou comando indisponível nesta versão do webMAN MOD.", "The resource was not found or the command is unavailable in this version of webMAN MOD."))

    class Http(val code: Int) :
        WebmanException(AppLocale.tr("O console respondeu com erro HTTP $code.", "The console returned HTTP error $code."))

    class BadResponse(detail: String, internal val serverDetail: String? = null) : WebmanException(detail)

    class InvalidAddress(address: String) :
        WebmanException(AppLocale.tr(
            "Endereço do console inválido (${address.substringBefore('?')}).",
            "Invalid console address (${address.substringBefore('?')}).",
        ))
}

/**
 * Wrapper fino sobre OkHttp para o servidor HTTP do webMAN MOD.
 *
 * Cuidados de protocolo (ver `include/www/www_client.h`):
 * - Só aceita `GET /...`; request inteiro precisa caber em 2048 bytes.
 * - Comandos `.ps3` sempre fecham o socket → enviamos `Connection: close`.
 * - No máximo 8 threads no servidor → o [OkHttpClient] injetado já limita a 2 por host.
 * - Erros: 400 (admin), 403 (acesso remoto), 404, 503 (ocupado).
 */
class WebmanClient(
    private val client: OkHttpClient,
    private val slowClient: OkHttpClient = client,
) {

    private val packageCommandClient = slowClient.newBuilder()
        .retryOnConnectionFailure(false)
        .followRedirects(false)
        .addNetworkInterceptor { chain ->
            val response = chain.proceed(chain.request())
            // O OkHttp pode reenviar um HTTP 503 com Retry-After: 0 mesmo com retry de conexão desativado.
            if (response.code == 503) response.newBuilder().removeHeader("Retry-After").build() else response
        }
        .build()

    /** GET e retorna o corpo como texto UTF-8. Lança [WebmanException]. */
    suspend fun getText(
        profile: Ps3Profile,
        path: String,
        slow: Boolean = false,
        forceClose: Boolean = false,
    ): String = String(getBytes(profile, path, slow, forceClose), Charsets.UTF_8)

    /** Executa uma solicitação de pacote sem reenvio automático pelo cliente HTTP. */
    internal suspend fun getPackageCommandText(profile: Ps3Profile, path: String): String =
        String(getBytes(profile, path, packageCommandClient), Charsets.UTF_8)

    /** GET e retorna o corpo bruto (ex.: `slist.bin`). Lança [WebmanException]. */
    suspend fun getBytes(
        profile: Ps3Profile,
        path: String,
        slow: Boolean = false,
        forceClose: Boolean = false,
    ): ByteArray = getBytes(profile, path, if (slow) slowClient else client, forceClose)

    private suspend fun getBytes(
        profile: Ps3Profile,
        path: String,
        http: OkHttpClient,
        forceClose: Boolean = false,
    ): ByteArray {
        val url = buildUrl(profile, path)
        val builder = Request.Builder().url(url).get()
        if (forceClose || isCommand(path)) builder.header("Connection", "close")
        val request = builder.build()
        try {
            val response = http.newCall(request).executeCancellable()
            return withContext(Dispatchers.IO) { response.use { handle(it, path) } }
        } catch (e: CancellationException) {
            throw e
        } catch (e: WebmanException) {
            throw e
        } catch (e: IOException) {
            throw mapIoException(e)
        }
    }

    private fun handle(response: Response, path: String): ByteArray {
        val bytes = response.body?.bytes() ?: ByteArray(0)
        return when (response.code) {
            in 200..299 -> bytes
            400 -> {
                val text = String(bytes, Charsets.UTF_8)
                val clean = Ps3MapiParser.parseSimpleHtmlResult(text)
                val adminStatus = clean.lineSequence().any { line ->
                    val status = line.trim().trimEnd('!', '.')
                    status.equals("ADMIN Disabled", ignoreCase = true) ||
                        status.equals("ADMIN Desativado", ignoreCase = true) ||
                        status.equals("ERROR ADMIN Disabled", ignoreCase = true) ||
                        status.equals("ERRO ADMIN Desativado", ignoreCase = true)
                }
                if (adminStatus) throw WebmanException.AdminRequired()
                if (clean.isNotBlank()) {
                    throw WebmanException.BadResponse(
                        AppLocale.tr("O console recusou o comando.", "The console rejected the command."),
                        serverDetail = clean.take(180),
                    )
                }
                throw WebmanException.Http(400)
            }
            403 -> throw WebmanException.Forbidden()
            404 -> throw WebmanException.NotFound(path)
            503 -> throw WebmanException.Busy()
            else -> throw WebmanException.Http(response.code)
        }
    }

    companion object {
        /** Monta a URL absoluta sem vazar comandos ou credenciais em erros de endereço. */
        fun buildUrl(profile: Ps3Profile, path: String): HttpUrl {
            val base = profile.baseUrl.toHttpUrlOrNull()
                ?: throw WebmanException.InvalidAddress(profile.host.ifBlank { AppLocale.tr("desconhecido", "unknown") })
            val normalized = if (path.startsWith("/")) path else "/$path"
            val raw = profile.baseUrl + normalized
            return raw.toHttpUrlOrNull() ?: throw WebmanException.InvalidAddress(base.toString())
        }

        /** Comandos (`/xxx.ps3`, `/cpursx_ps3`, `/mount_ps3/...`) vs arquivos estáticos (`/dev_*`). */
        fun isCommand(path: String): Boolean = !path.startsWith("/dev_")

        fun mapIoException(e: IOException): WebmanException = when (e) {
            is WebmanException -> e
            is ConnectException, is NoRouteToHostException, is UnknownHostException,
            is PortUnreachableException -> WebmanException.Offline(e)
            is SocketTimeoutException ->
                if (e.message?.contains("connect", ignoreCase = true) == true) WebmanException.Offline(e)
                else WebmanException.Timeout(e)
            is InterruptedIOException -> WebmanException.Timeout(e) // callTimeout do OkHttp
            else -> WebmanException.Network(e)
        }
    }
}

/** Executa a chamada de forma assíncrona e cancela o request se a coroutine for cancelada. */
suspend fun Call.executeCancellable(): Response = suspendCancellableCoroutine { cont ->
    cont.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            if (cont.isActive) cont.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            if (cont.isActive) cont.resume(response) else response.close()
        }
    })
}
