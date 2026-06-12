package ru.oblamovvv.yandexmusiclib

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import ru.oblamovvv.yandexmusiclib.exeptions.NoTokenFoundException
import java.math.BigInteger
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import java.io.ByteArrayInputStream

/**
 * Track entity. Call [getInformation] to populate metadata.
 */
class Track(val id: Int) {

    var realId: Int? = null
    var title: String? = null
    var artists: List<Artist> = emptyList()
    var albums: List<Album> = emptyList()
    var ogImage: Cover.OgImage? = null
    var durationMs: Int? = null
    var cover: Cover.TrackCover? = null
    var backgroundVideoUri: String? = null
    var trackSource: String? = null
    var availableForPremiumUsers: Boolean? = null
    var availableFullWithoutPermission: Boolean? = null
    var available: Boolean? = null
    var lyricsAvailable: Boolean? = null
    var type: String? = null
    var hasAvailableSyncLyrics: Boolean? = null
    var hasAvailableTextLyrics: Boolean? = null
    var previewDurationMs: Int? = null
    var majorName: String? = null
    var majorId: Int? = null
    var fileSize: Int? = null
    var storageDir: String? = null
    var trackSharingFlag: String? = null

    suspend fun getDownloadInfo(): JSONObject = withContext(Dispatchers.IO) {
        val url = "/tracks/$id/download-info"
        NetworkManager.getWithHeaders(DefaultBaseUrl + url, true)
    }

    /**
     * Resolves direct MP3 stream URL (legacy method using XML download info + signature).
     */
    @Throws(NoTokenFoundException::class)
    suspend fun getMp3Link(): String = withContext(Dispatchers.IO) {
        if (Token.getToken().isBlank()) throw NoTokenFoundException()

        val url = "/tracks/$id/download-info"
        val downloadInfoObj = NetworkManager.getWithHeaders(DefaultBaseUrl + url, true)
        val downloadInfoUrl = downloadInfoObj.getJSONArray("result").getJSONObject(0).getString("downloadInfoUrl")

        val xml = NetworkManager.getXml(downloadInfoUrl)

        // Parse XML -> values
        val dbFactory = DocumentBuilderFactory.newInstance()
        val dBuilder = dbFactory.newDocumentBuilder()
        val doc = dBuilder.parse(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))
        doc.documentElement.normalize()

        val root = doc.documentElement
        fun text(tag: String): String = (root.getElementsByTagName(tag).item(0) as Element).textContent

        val host = text("host")
        val path = text("path")
        val ts = text("ts")
        val s = text("s")

        val secret = "XGRlBW9FXlekgbPrRHuSiA" + path.substring(1, path.length - 1) + s
        val sign = md5(secret)

        "https://$host/get-mp3/$sign/$ts$path"
    }

    /**
     * Returns list of available stream/download formats from the signed endpoint.
     */
    suspend fun getStreamLinks(): List<Link.DownloadInfo> = withContext(Dispatchers.IO) {
        val obj = NetworkManager.getDownloadInfoRequest(id)
        val arr: JSONArray = obj.getJSONArray("result")
        val result = mutableListOf<Link.DownloadInfo>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            result += Link.DownloadInfo(
                preview = o.getBoolean("preview"),
                container = o.getString("container"),
                codec = o.getString("codec"),
                bitrateInKbps = o.getInt("bitrateInKbps"),
                downloadInfoUrl = o.getString("downloadInfoUrl"),
                direct = o.getBoolean("direct"),
                gain = o.optBoolean("gain", false)
            )
        }
        result
    }

    suspend fun getInformation(): JSONObject = withContext(Dispatchers.IO) {
        val url = "/tracks"
        val body = "track-ids=$id&with-positions=false"
        val resultRoot = NetworkManager.postDataAndHeaders(DefaultBaseUrl + url, body, false)
        val result = resultRoot.getJSONArray("result").getJSONObject(0)

        title = result.getString("title")
        type = result.getString("type")
        ogImage = Cover.OgImage(result.getString("ogImage"))
        durationMs = result.getInt("durationMs")
        cover = Cover.TrackCover(result.getString("coverUri"))

        backgroundVideoUri = runCatching { result.getString("backgroundVideoUri") }.getOrNull() ?: "null"

        artists = result.getJSONArray("artists").let { arr ->
            (0 until arr.length()).map { idx ->
                val a = arr.getJSONObject(idx)
                Artist(a.getInt("id"))
            }
        }

        albums = result.getJSONArray("albums").let { arr ->
            (0 until arr.length()).map { idx ->
                val a = arr.getJSONObject(idx)
                Album(a.getInt("id"))
            }
        }

        availableForPremiumUsers = result.getBoolean("availableForPremiumUsers")
        availableFullWithoutPermission = result.getBoolean("availableFullWithoutPermission")
        available = result.getBoolean("available")
        lyricsAvailable = result.getBoolean("lyricsAvailable")

        val lyricsInfo = result.getJSONObject("lyricsInfo")
        hasAvailableSyncLyrics = lyricsInfo.getBoolean("hasAvailableSyncLyrics")
        hasAvailableTextLyrics = lyricsInfo.getBoolean("hasAvailableTextLyrics")

        previewDurationMs = result.getInt("previewDurationMs")
        majorId = result.getJSONObject("major").getInt("id")
        majorName = result.getJSONObject("major").getString("name")
        fileSize = result.getInt("fileSize")
        realId = result.getString("realId").toIntOrNull()
        trackSharingFlag = result.getString("trackSharingFlag")

        result
    }

    suspend fun getTrackSimilar(): JSONObject = withContext(Dispatchers.IO) {
        NetworkManager.getWithHeaders("$DefaultBaseUrl/tracks/$id/similar", false)
    }

    suspend fun getSupplement(): JSONObject = withContext(Dispatchers.IO) {
        NetworkManager.getWithHeaders("$DefaultBaseUrl/tracks/$id/supplement", false)
    }

    // Static helpers for likes
    @Throws(NoTokenFoundException::class)
    suspend fun likesTracks(likeTracks: List<String>, userId: String): JSONObject = withContext(Dispatchers.IO) {
        if (Token.getToken().isBlank()) throw NoTokenFoundException()
        val ids = likeTracks.joinToString(",")
        val url = "$DefaultBaseUrl/users/$userId/likes/tracks/add-multiple"
        NetworkManager.postDataAndHeaders(url, "track-ids=$ids", true)
    }

    @Throws(NoTokenFoundException::class)
    suspend fun removeLikesTracks(likeTracks: List<String>, userId: String): JSONObject = withContext(Dispatchers.IO) {
        if (Token.getToken().isBlank()) throw NoTokenFoundException()
        val ids = likeTracks.joinToString(",")
        val url = "$DefaultBaseUrl/users/$userId/likes/tracks/remove"
        NetworkManager.postDataAndHeaders(url, "track-ids=$ids", true)
    }

    // Companion object to expose static-like API (to match original usage)
    companion object {
        private const val DefaultBaseUrl = "https://api.music.yandex.net:443"

        @Throws(NoTokenFoundException::class)
        suspend fun likesTracks(likeTracks: List<String>, userId: String): JSONObject =
            Track(0).likesTracks(likeTracks, userId)  // delegate (id unused)

        @Throws(NoTokenFoundException::class)
        suspend fun removeLikesTracks(likeTracks: List<String>, userId: String): JSONObject =
            Track(0).removeLikesTracks(likeTracks, userId)
    }

    private fun md5(input: String): String {
        return try {
            val md = MessageDigest.getInstance("MD5")
            val digest = md.digest(input.toByteArray())
            val no = BigInteger(1, digest)
            var hashtext = no.toString(16)
            while (hashtext.length < 32) {
                hashtext = "0$hashtext"
            }
            hashtext
        } catch (e: NoSuchAlgorithmException) {
            throw RuntimeException(e)
        }
    }

    data class ChartTrack(
        val listeners: Int,
        val trackId: Int,
        val shift: Int,
        val progress: String,
        val position: Int
    )

    override fun toString(): String {
        return "Track(id=$id, title=$title, artists=${artists.map { it.id }})"
    }
}
