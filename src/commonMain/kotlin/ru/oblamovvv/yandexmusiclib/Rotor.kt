package ru.oblamovvv.yandexmusiclib

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import ru.oblamovvv.yandexmusiclib.exeptions.NoTokenFoundException
import java.time.Instant

object Rotor {

    private const val BaseUrl = "https://api.music.yandex.net:443"

    @Throws(NoTokenFoundException::class)
    suspend fun stationList(
        language: String? = "ru",
        page: String? = "0",
        pageSize: String? = "10"
    ): JSONObject = withContext(Dispatchers.IO) {
        if (Token.getToken().isBlank()) throw NoTokenFoundException()
        val lang = language ?: "ru"
        val p = page ?: "0"
        val ps = pageSize ?: "10"
        NetworkManager.getWithHeaders("$BaseUrl/rotor/stations/list?language=$lang&page=$p&page-size=$ps", true)
    }

    @Throws(NoTokenFoundException::class)
    suspend fun stationsDashboard(): JSONObject = withContext(Dispatchers.IO) {
        if (Token.getToken().isBlank()) throw NoTokenFoundException()
        NetworkManager.getWithHeaders("$BaseUrl/rotor/stations/dashboard", true)
    }

    /**
     * Represents a radio station (rotor).
     */
    class Station(val id: String) {

        @Throws(NoTokenFoundException::class)
        suspend fun getTracks(queue: Int? = null): List<Track> = withContext(Dispatchers.IO) {
            if (Token.getToken().isBlank()) throw NoTokenFoundException()
            val url = buildString {
                append("$BaseUrl/rotor/station/$id/tracks")
                if (queue != null) append("?queue=$queue")
            }
            val obj = NetworkManager.getWithHeaders(url, true).getJSONObject("result")
            parseSequence(obj.optJSONArray("sequence"))
        }

        @Throws(NoTokenFoundException::class)
        suspend fun getTracksRaw(queue: Int? = null): JSONObject = withContext(Dispatchers.IO) {
            if (Token.getToken().isBlank()) throw NoTokenFoundException()
            val url = buildString {
                append("$BaseUrl/rotor/station/$id/tracks")
                if (queue != null) append("?queue=$queue")
            }
            NetworkManager.getWithHeaders(url, true)
        }

        @Throws(NoTokenFoundException::class)
        suspend fun getInfo(): JSONObject = withContext(Dispatchers.IO) {
            if (Token.getToken().isBlank()) throw NoTokenFoundException()
            NetworkManager.getWithHeaders("$BaseUrl/rotor/station/$id/info", true)
        }

        @Throws(NoTokenFoundException::class)
        suspend fun sendFeedback(
            type: String,
            from: String,
            trackId: Int? = null,
            totalPlayedSeconds: Double? = null,
            batchId: String? = null
        ): JSONObject = withContext(Dispatchers.IO) {
            if (Token.getToken().isBlank()) throw NoTokenFoundException()

            val body = JSONObject().apply {
                put("type", type)
                put("timestamp", Instant.now().toString())
                put("from", from)
                if (trackId != null) put("trackId", trackId.toString())
                if (totalPlayedSeconds != null) put("totalPlayedSeconds", totalPlayedSeconds)
            }

            var url = "$BaseUrl/rotor/station/$id/feedback"
            if (!batchId.isNullOrEmpty()) {
                url += "?batch-id=${RequestUtils.encode(batchId)}"
            }
            NetworkManager.postDataAndHeaders(url, body.toString(), true)
        }

        @Throws(NoTokenFoundException::class)
        suspend fun setSettings(
            moodEnergy: String? = null,
            diversity: String? = null,
            language: String? = null
        ): JSONObject = withContext(Dispatchers.IO) {
            if (Token.getToken().isBlank()) throw NoTokenFoundException()

            val body = JSONObject().apply {
                if (moodEnergy != null) put("moodEnergy", moodEnergy)
                if (diversity != null) put("diversity", diversity)
                if (language != null) put("language", language)
            }

            NetworkManager.postDataAndHeaders(
                "$BaseUrl/rotor/station/$id/settings3",
                body.toString(),
                true
            )
        }

        private fun parseSequence(sequence: org.json.JSONArray?): List<Track> {
            if (sequence == null) return emptyList()
            val list = mutableListOf<Track>()
            for (i in 0 until sequence.length()) {
                val item = sequence.optJSONObject(i) ?: continue
                val trackObj = item.optJSONObject("track") ?: continue
                val trackId = readTrackId(trackObj) ?: continue
                list += Track(trackId)
            }
            return list
        }

        private fun readTrackId(trackObj: JSONObject): Int? {
            return when (val raw = trackObj.opt("id")) {
                is Number -> raw.toInt()
                is String -> raw.trim().toIntOrNull()
                else -> null
            }
        }
    }
}
