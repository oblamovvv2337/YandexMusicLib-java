package ru.oblamovvv.yandexmusiclib

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.oblamovvv.yandexmusiclib.exeptions.NoTokenFoundException

/**
 * Token holder and account initialization.
 *
 * Recommended: use OAuth token (not password).
 */
object Token {

    @Volatile
    private var token: String = ""

    @Volatile
    private var userId: Int? = null

    private const val GetTokenUrl = "https://oauth.yandex.com/token"

    @Deprecated("Use OAuth token instead of password login.")
    suspend fun getTokenWithPassword(login: String, password: String): String = withContext(Dispatchers.IO) {
        val body = "grant_type=password&client_id=23cabbbdc6cd418abb4b39c32c41195d&client_secret=53bc75238f0c4d08a118e51fe9203300&username=$login&password=$password"
        val obj: JSONObject = NetworkManager.postReq(GetTokenUrl, body)
        val t = obj.getString("access_token")
        token = t
        userId = obj.getInt("uid")
        t
    }

    fun setToken(newToken: String?) {
        token = newToken?.trim() ?: ""
    }

    fun clear() {
        token = ""
        userId = null
    }

    fun setUserId(id: Int?) {
        userId = id
    }

    fun getToken(): String = token

    fun getUserId(): Int? = userId

    /**
     * Fetches and stores the user id from /account/status.
     * Must be called after setToken for methods that require user context.
     */
    @Throws(NoTokenFoundException::class)
    suspend fun initUserId(): Int = withContext(Dispatchers.IO) {
        if (token.isBlank()) throw NoTokenFoundException()

        val statusJson = NetworkManager.getWithHeaders("https://api.music.yandex.net/account/status", true)
        // On JVM user can do JSONObject(statusJson).getJSONObject...
        // For KMP we do a very basic extraction (or user parses)
        val uid = extractUidFromStatus(statusJson)
        userId = uid
        uid
    }
}

// Very naive extractor so it compiles in common. On JVM you can use full JSONObject.
private fun extractUidFromStatus(json: String): Int {
    val uidKey = "\"uid\":"
    val idx = json.indexOf(uidKey)
    if (idx == -1) throw IllegalStateException("uid not found in status")
    val start = idx + uidKey.length
    val end = json.indexOfAny(charArrayOf(',', '}', ' '), start)
    val numStr = if (end == -1) json.substring(start) else json.substring(start, end)
    return numStr.trim().toIntOrNull() ?: throw IllegalStateException("bad uid")
}
