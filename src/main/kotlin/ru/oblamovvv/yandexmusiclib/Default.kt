package ru.oblamovvv.yandexmusiclib

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import ru.oblamovvv.yandexmusiclib.exeptions.NoTokenFoundException

/**
 * General unauthenticated + some authenticated endpoints.
 */
object Default {

    private const val BaseUrl = "https://api.music.yandex.net:443"

    suspend fun search(
        searchRequest: String,
        page: Int? = 0,
        typeSearch: String? = "all",
        nocorrect: Boolean? = false
    ): JSONObject = withContext(Dispatchers.IO) {
        val p = page ?: 0
        val t = typeSearch ?: "all"
        val nc = nocorrect ?: false
        val url = "/search?text=${RequestUtils.encode(searchRequest)}&page=$p&type=${RequestUtils.encode(t)}&nocorrect=$nc"
        NetworkManager.get(BaseUrl + url)
    }

    suspend fun searchBest(searchRequest: String): JSONObject = withContext(Dispatchers.IO) {
        val url = "/search/suggest?part=${RequestUtils.encode(searchRequest)}"
        NetworkManager.get(BaseUrl + url)
    }

    suspend fun getAllGenres(): JSONObject = withContext(Dispatchers.IO) {
        NetworkManager.get("$BaseUrl/genres")
    }

    @Throws(NoTokenFoundException::class)
    suspend fun getAllFeed(page: Int? = 0): JSONObject = withContext(Dispatchers.IO) {
        if (Token.getToken().isBlank()) throw NoTokenFoundException()
        val p = page ?: 0
        NetworkManager.getWithHeaders("$BaseUrl/feed?page=$p", true)
    }

    suspend fun getChart(): JSONObject = withContext(Dispatchers.IO) {
        NetworkManager.get("$BaseUrl/landing3/chart")
    }

    @Throws(NoTokenFoundException::class)
    suspend fun getNewPlaylists(): JSONObject = withContext(Dispatchers.IO) {
        if (Token.getToken().isBlank()) throw NoTokenFoundException()
        NetworkManager.getWithHeaders("$BaseUrl/landing3/new-playlists", true)
    }

    suspend fun getPodcasts(): JSONObject = withContext(Dispatchers.IO) {
        NetworkManager.getWithHeaders("$BaseUrl/landing3/podcasts", false)
    }
}
