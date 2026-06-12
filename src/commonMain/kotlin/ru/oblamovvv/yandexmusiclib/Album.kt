package ru.oblamovvv.yandexmusiclib

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

class Album(val id: Int) {

    var availableForPremiumUsers: Boolean? = null
    var availablePartially: Boolean? = null
    var year: Int? = null
    var releaseDate: java.util.Date? = null   // kept for compatibility; not fully parsed in v1
    var available: Boolean? = null
    var title: String? = null
    var ogImage: String? = null
    var labels: List<String> = emptyList()
    var metaTagId: String? = null
    var availableForMobile: Boolean? = null
    var trackCount: Int? = null
    var artists: List<Artist> = emptyList()
    var genre: String? = null
    var metaType: String? = null
    var bests: List<String> = emptyList()
    var coverUri: String? = null
    var recent: Boolean? = null

    private companion object {
        const val BaseUrl = "https://api.music.yandex.net:443"
    }

    suspend fun getInformation(): JSONObject = withContext(Dispatchers.IO) {
        val result = NetworkManager.getWithHeaders("$BaseUrl/albums/$id", false)
        val obj = result.getJSONObject("result")

        runCatching {
            artists = obj.getJSONArray("artists").let { arr ->
                (0 until arr.length()).map { idx ->
                    val a = arr.getJSONObject(idx)
                    Artist(a.getInt("id"))
                }
            }

            labels = obj.getJSONArray("labels").let { arr ->
                (0 until arr.length()).map { idx ->
                    arr.getJSONObject(idx).getString("name")
                }
            }

            availableForPremiumUsers = obj.getBoolean("availableForPremiumUsers")
            title = obj.getString("title")
            trackCount = obj.getInt("trackCount")
            available = obj.getBoolean("available")
            availableForMobile = obj.getBoolean("availableForMobile")
            availablePartially = obj.getBoolean("availablePartially")
            ogImage = obj.getString("ogImage")
            genre = obj.getString("genre")
            year = obj.getInt("year")
            coverUri = obj.optString("coverUri", obj.optString("ogImage", null))
        }

        result
    }

    suspend fun getTracks(): JSONObject = withContext(Dispatchers.IO) {
        NetworkManager.getWithHeaders("$BaseUrl/albums/$id/with-tracks", false)
    }

    fun getOgImageUrl(size: String? = "200x200"): String? {
        val img = ogImage ?: return null
        val s = size ?: "200x200"
        return img.replace("%%", s)
    }

    override fun toString(): String = "Album(id=$id, title=$title)"
}
