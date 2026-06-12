package ru.oblamovvv.yandexmusiclib

import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets
import java.security.NoSuchAlgorithmException
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

private const val SECRET = "p93jhgh689SBReK6ghtw62"
private const val USER_AGENT = "YandexMusicLib/2.0.0-kmp"
private const val X_YANDEX_MUSIC_CLIENT = "YandexMusicAndroid/24023621"

actual suspend fun getDownloadInfoRequestJvm(trackId: Int): String = withContext(Dispatchers.IO) {
    val timestamp = (System.currentTimeMillis() / 1000).toString()
    val data = "$trackId$timestamp"

    val mac = Mac.getInstance("HmacSHA256")
    val secretKey = SecretKeySpec(SECRET.toByteArray(StandardCharsets.UTF_8), "HmacSHA256")
    mac.init(secretKey)
    val sign = Base64.getEncoder().encodeToString(mac.doFinal(data.toByteArray(StandardCharsets.UTF_8)))

    val url = "https://api.music.yandex.net/tracks/$trackId/download-info?can_use_streaming=true&ts=$timestamp&sign=$sign"

    val response: HttpResponse = NetworkManager.client.get(url) {
        userAgent(USER_AGENT)
        header(HttpHeaders.Accept, "application/json")
        header(HttpHeaders.AcceptLanguage, "ru")
        header("Authorization", "OAuth ${Token.getToken()}")
        header("X-Yandex-Music-Client", X_YANDEX_MUSIC_CLIENT)
    }
    val body = response.bodyAsText()
    if (response.status.value !in 200..299) {
        throw Exception("HTTP ${response.status.value}: $body")
    }
    body
}

// The client is visible from commonMain as internal in jvmMain context.
