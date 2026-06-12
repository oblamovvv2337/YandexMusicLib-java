package ru.oblamovvv.yandexmusiclib

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import ru.oblamovvv.yandexmusiclib.exeptions.NoTokenFoundException

object Playlist {

    private const val BaseUrl = "https://api.music.yandex.net:443"

    suspend fun getTrack(
        uid: String,
        kind: String,
        page: String? = "0",
        pageSize: String? = "20"
    ): JSONObject = withContext(Dispatchers.IO) {
        val p = page ?: "0"
        val ps = pageSize ?: "20"
        NetworkManager.getWithHeaders("$BaseUrl/users/$uid/playlists/$kind?page=$p&page-size=$ps", false)
    }

    @Throws(NoTokenFoundException::class)
    suspend fun getPlaylistUser(): JSONObject = withContext(Dispatchers.IO) {
        if (Token.getToken().isBlank()) throw NoTokenFoundException()
        val uid = Token.getUserId()?.toString() ?: throw NoTokenFoundException()
        NetworkManager.getWithHeaders("$BaseUrl/users/$uid/playlists/list", true)
    }

    suspend fun informPlaylist(playlistUid: String, playlistKind: String): JSONObject = withContext(Dispatchers.IO) {
        NetworkManager.getWithHeaders("$BaseUrl/users/$playlistUid/playlists/$playlistKind", false)
    }
}
