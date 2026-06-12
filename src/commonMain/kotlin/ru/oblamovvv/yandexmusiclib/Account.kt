package ru.oblamovvv.yandexmusiclib

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import ru.oblamovvv.yandexmusiclib.exeptions.NoTokenFoundException

object Account {

    private const val BaseUrl = "https://api.music.yandex.net:443"

    @Throws(NoTokenFoundException::class)
    suspend fun experiments(): JSONObject = withContext(Dispatchers.IO) {
        if (Token.getToken().isBlank()) throw NoTokenFoundException()
        NetworkManager.getWithHeaders("$BaseUrl/account/experiments", true)
    }

    @Throws(NoTokenFoundException::class)
    suspend fun promocode(promocode: String, language: String): JSONObject = withContext(Dispatchers.IO) {
        if (Token.getToken().isBlank()) throw NoTokenFoundException()
        val body = "code=${RequestUtils.encode(promocode)}&language=${RequestUtils.encode(language)}"
        NetworkManager.postDataAndHeaders("$BaseUrl/account/consume-promo-code", body, true)
    }

    @Throws(NoTokenFoundException::class)
    suspend fun showSettings(): JSONObject = withContext(Dispatchers.IO) {
        if (Token.getToken().isBlank()) throw NoTokenFoundException()
        NetworkManager.getWithHeaders("$BaseUrl/account/settings", true)
    }

    @Throws(NoTokenFoundException::class)
    suspend fun settingsChange(data: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        if (Token.getToken().isBlank()) throw NoTokenFoundException()
        NetworkManager.postDataAndHeaders("$BaseUrl/account/settings", data.toString(), true)
    }

    @Throws(NoTokenFoundException::class)
    suspend fun showInformAccount(): JSONObject = withContext(Dispatchers.IO) {
        if (Token.getToken().isBlank()) throw NoTokenFoundException()
        NetworkManager.getWithHeaders("$BaseUrl/account/status", true)
    }

    @Throws(NoTokenFoundException::class)
    suspend fun getLikesTrack(): JSONObject = withContext(Dispatchers.IO) {
        if (Token.getToken().isBlank()) throw NoTokenFoundException()
        val uid = Token.getUserId() ?: throw NoTokenFoundException()
        NetworkManager.getWithHeaders("$BaseUrl/users/$uid/likes/tracks", true)
    }

    @Throws(NoTokenFoundException::class)
    suspend fun getDislikesTracks(): JSONObject = withContext(Dispatchers.IO) {
        if (Token.getToken().isBlank()) throw NoTokenFoundException()
        val uid = Token.getUserId() ?: throw NoTokenFoundException()
        NetworkManager.getWithHeaders("$BaseUrl/users/$uid/dislikes/tracks", true)
    }
}
