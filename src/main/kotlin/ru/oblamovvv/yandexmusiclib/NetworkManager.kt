package ru.oblamovvv.yandexmusiclib

import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import ru.oblamovvv.yandexmusiclib.exeptions.NoTokenFoundException
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.security.InvalidKeyException
import java.security.NoSuchAlgorithmException
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

/**
 * Low-level HTTP client for Yandex Music API.
 * All network calls are suspending (Kotlin coroutines).
 */
object NetworkManager {

    private const val USER_AGENT = "YandexMusicLib/2.0.0-kotlin"
    private const val X_YANDEX_MUSIC_CLIENT = "YandexMusicAndroid/24023621"
    private const val SECRET = "p93jhgh689SBReK6ghtw62"

    private const val CONNECT_TIMEOUT_MS = 10_000L
    private const val READ_TIMEOUT_MS = 15_000L

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(CONNECT_TIMEOUT_MS, java.util.concurrent.TimeUnit.MILLISECONDS)
        .readTimeout(READ_TIMEOUT_MS, java.util.concurrent.TimeUnit.MILLISECONDS)
        .build()

    private fun buildRequest(url: String, method: String, authorization: Boolean, body: RequestBody? = null): Request {
        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("accept", "application/json")
            .header("Accept-Language", "ru")

        if (authorization) {
            val token = Token.getToken()
            if (token.isBlank()) {
                // We let caller decide; but for safety we still attach if present.
            }
            reqBuilder.header("Authorization", "OAuth $token")
        }

        return when (method) {
            "GET" -> reqBuilder.get().build()
            "POST" -> reqBuilder.post(body ?: "".toRequestBody("application/x-www-form-urlencoded".toMediaType())).build()
            else -> reqBuilder.method(method, body).build()
        }
    }

    private suspend fun execute(request: Request): Response = suspendCoroutine { cont ->
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                cont.resume(response)
            }
        })
    }

    private suspend fun readBody(response: Response): String {
        val body = response.body ?: throw IOException("Empty response body. HTTP ${response.code}")
        val content = body.string()
        if (!response.isSuccessful) {
            throw IOException("HTTP ${response.code}: $content")
        }
        return content
    }

    private suspend fun readJsonResponse(response: Response): JSONObject {
        val text = readBody(response)
        return try {
            JSONObject(text)
        } catch (e: Exception) {
            // Fallback in case of weird encoding
            JSONObject(text)
        }
    }

    // Public API (suspend)

    suspend fun get(url: String): JSONObject {
        val request = buildRequest(url, "GET", authorization = false)
        val resp = execute(request)
        return readJsonResponse(resp)
    }

    suspend fun getWithHeaders(url: String, authorization: Boolean): JSONObject {
        val request = buildRequest(url, "GET", authorization)
        val resp = execute(request)
        return readJsonResponse(resp)
    }

    suspend fun getXml(url: String): String {
        val request = buildRequest(url, "GET", authorization = false)
        val resp = execute(request)
        return readBody(resp)
    }

    suspend fun postReq(url: String, postParams: String): JSONObject {
        val contentType = if (postParams.trimStart().startsWith("{")) {
            "application/json; charset=utf-8"
        } else {
            "application/x-www-form-urlencoded; charset=utf-8"
        }
        val body = postParams.toRequestBody(contentType.toMediaType())
        val request = buildRequest(url, "POST", authorization = false, body = body)
        val resp = execute(request)
        return readJsonResponse(resp)
    }

    suspend fun postDataAndHeaders(url: String, postParams: String, authorization: Boolean): JSONObject {
        val contentType = if (postParams.trimStart().startsWith("{")) {
            "application/json; charset=utf-8"
        } else {
            "application/x-www-form-urlencoded; charset=utf-8"
        }
        val body = postParams.toRequestBody(contentType.toMediaType())
        val request = buildRequest(url, "POST", authorization, body)
        val resp = execute(request)
        return readJsonResponse(resp)
    }

    /**
     * Special signed request used to obtain streaming/download info.
     * Mirrors the Android client signing logic.
     */
    @Throws(NoSuchAlgorithmException::class, InvalidKeyException::class)
    suspend fun getDownloadInfoRequest(trackId: Int): JSONObject {
        val timestamp = (System.currentTimeMillis() / 1000).toString()
        val data = "$trackId$timestamp"

        val mac = Mac.getInstance("HmacSHA256")
        val secretKey = SecretKeySpec(SECRET.toByteArray(StandardCharsets.UTF_8), "HmacSHA256")
        mac.init(secretKey)
        val sign = Base64.getEncoder().encodeToString(mac.doFinal(data.toByteArray(StandardCharsets.UTF_8)))

        val url = "https://api.music.yandex.net/tracks/$trackId/download-info?can_use_streaming=true&ts=$timestamp&sign=$sign"

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("accept", "application/json")
            .header("Accept-Language", "ru")
            .header("Authorization", "OAuth ${Token.getToken()}")
            .header("X-Yandex-Music-Client", X_YANDEX_MUSIC_CLIENT)
            .get()
            .build()

        val resp = execute(request)
        return readJsonResponse(resp)
    }
}
