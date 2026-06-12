package ru.oblamovvv.yandexmusiclib

import io.ktor.client.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Low-level HTTP client for Yandex Music API using Ktor (multiplatform ready).
 *
 * In this first KMP version most methods return raw JSON **string**.
 * On JVM you can still wrap it with org.json.JSONObject if you want the old style.
 */
object NetworkManager {

    private const val USER_AGENT = "YandexMusicLib/2.0.0-kmp"
    private const val X_YANDEX_MUSIC_CLIENT = "YandexMusicAndroid/24023621"
    private const val SECRET = "p93jhgh689SBReK6ghtw62"

    // Ktor client - engine is provided by platform dependencies (CIO on JVM)
    internal val client = HttpClient {
        expectSuccess = false
        install(io.ktor.client.plugins.HttpTimeout) {
            requestTimeoutMillis = 20_000
            connectTimeoutMillis = 10_000
        }
    }

    private fun buildUrl(base: String): Url = URLBuilder(base).build()

    private suspend fun executeGet(url: String, authorization: Boolean): String {
        val response: HttpResponse = client.get(url) {
            userAgent(USER_AGENT)
            header(HttpHeaders.Accept, "application/json")
            header(HttpHeaders.AcceptLanguage, "ru")
            if (authorization) {
                val token = Token.getToken()
                if (token.isNotBlank()) {
                    header(HttpHeaders.Authorization, "OAuth $token")
                }
            }
        }
        val body = response.bodyAsText()
        if (response.status.value !in 200..299) {
            throw Exception("HTTP ${response.status.value}: $body")
        }
        return body
    }

    private suspend fun executePost(url: String, bodyParams: String, authorization: Boolean): String {
        val isJson = bodyParams.trimStart().startsWith("{")
        val contentType = if (isJson) ContentType.Application.Json else ContentType.Application.FormUrlEncoded

        val response: HttpResponse = client.post(url) {
            userAgent(USER_AGENT)
            header(HttpHeaders.Accept, "application/json")
            header(HttpHeaders.AcceptLanguage, "ru")
            if (authorization) {
                val token = Token.getToken()
                if (token.isNotBlank()) header(HttpHeaders.Authorization, "OAuth $token")
            }
            contentType(contentType)
            setBody(bodyParams)
        }
        val body = response.bodyAsText()
        if (response.status.value !in 200..299) {
            throw Exception("HTTP ${response.status.value}: $body")
        }
        return body
    }

    // Public API returning raw body string (works on all targets)

    suspend fun get(url: String): String =
        withContext(Dispatchers.IO) { executeGet(url, authorization = false) }

    suspend fun getWithHeaders(url: String, authorization: Boolean): String =
        withContext(Dispatchers.IO) { executeGet(url, authorization) }

    suspend fun getXml(url: String): String =
        withContext(Dispatchers.IO) { executeGet(url, authorization = false) }

    suspend fun postReq(url: String, postParams: String): String =
        withContext(Dispatchers.IO) { executePost(url, postParams, authorization = false) }

    suspend fun postDataAndHeaders(url: String, postParams: String, authorization: Boolean): String =
        withContext(Dispatchers.IO) { executePost(url, postParams, authorization) }

    /**
     * Special signed request for download info (HMAC + ts).
     * Implemented only on JVM for now (uses javax.crypto).
     * On other targets it will throw NotImplementedError.
     */
    suspend fun getDownloadInfoRequest(trackId: Int): String =
        getDownloadInfoRequestJvm(trackId)
}

expect suspend fun getDownloadInfoRequestJvm(trackId: Int): String
