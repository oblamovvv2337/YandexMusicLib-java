package ru.oblamovvv.yandexmusiclib

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import ru.oblamovvv.yandexmusiclib.exeptions.NoTokenFoundException
import java.time.Instant

/**
 * "Моя волна" (My Wave) personalized radio.
 *
 * Usage with coroutines:
 * ```
 * Token.setToken("...")
 * Token.initUserId()
 *
 * val wave = MyWave.start()
 * for (track in wave.currentTracks) {
 *     track.getInformation()
 *     wave.trackStarted(track.id)
 *     // play...
 *     wave.trackFinished(track.id, playedSeconds)
 * }
 * wave.next(lastId)
 * ```
 */
class MyWave private constructor(
    batchId: String?,
    initialTracks: List<Track>
) {
    companion object {
        private const val BaseUrl = "https://api.music.yandex.net:443"
        const val STATION_ID = "user:onyourwave"
        private const val DEFAULT_FROM = "desktop-user-onyourwave"

        @Throws(NoTokenFoundException::class)
        suspend fun start(): MyWave = withContext(Dispatchers.IO) {
            requireToken()

            // Best effort radioStarted
            runCatching { sendFeedbackStatic("radioStarted", null, null, null) }

            val result = NetworkManager
                .getWithHeaders("$BaseUrl/rotor/station/$STATION_ID/tracks", true)
                .getJSONObject("result")

            val batchId = result.optString("batchId", null)
            val tracks = parseSequence(result.optJSONArray("sequence"))
            MyWave(batchId, tracks)
        }

        @Throws(NoTokenFoundException::class)
        suspend fun getInfo(): JSONObject = withContext(Dispatchers.IO) {
            requireToken()
            NetworkManager.getWithHeaders("$BaseUrl/rotor/station/$STATION_ID/info", true)
        }

        @Throws(NoTokenFoundException::class)
        suspend fun setSettings(
            moodEnergy: String? = null,
            diversity: String? = null,
            language: String? = null
        ): JSONObject = withContext(Dispatchers.IO) {
            requireToken()
            val body = JSONObject().apply {
                if (moodEnergy != null) put("moodEnergy", moodEnergy)
                if (diversity != null) put("diversity", diversity)
                if (language != null) put("language", language)
            }
            NetworkManager.postDataAndHeaders(
                "$BaseUrl/rotor/station/$STATION_ID/settings3",
                body.toString(),
                true
            )
        }

        // ---- private helpers for static feedback ----
        @Throws(NoTokenFoundException::class)
        private suspend fun sendFeedbackStatic(
            type: String,
            trackId: Int?,
            totalPlayedSeconds: Double?,
            batchId: String?
        ): JSONObject = withContext(Dispatchers.IO) {
            requireToken()

            val body = JSONObject().apply {
                put("type", type)
                put("timestamp", Instant.now().toString())
                put("from", DEFAULT_FROM)
                if (trackId != null) put("trackId", trackId.toString())
                if (totalPlayedSeconds != null) put("totalPlayedSeconds", totalPlayedSeconds)
            }

            var url = "$BaseUrl/rotor/station/$STATION_ID/feedback"
            if (!batchId.isNullOrEmpty()) {
                url += "?batch-id=${RequestUtils.encode(batchId)}"
            }
            NetworkManager.postDataAndHeaders(url, body.toString(), true)
        }

        private fun parseSequence(sequence: JSONArray?): List<Track> {
            if (sequence == null) return emptyList()
            return sequence
                .let { arr -> (0 until arr.length()).mapNotNull { arr.optJSONObject(it) } }
                .mapNotNull { item ->
                    val t = item.optJSONObject("track") ?: return@mapNotNull null
                    val id = readTrackId(t) ?: return@mapNotNull null
                    Track(id)
                }
        }

        private fun readTrackId(trackObj: JSONObject): Int? = when (val raw = trackObj.opt("id")) {
            is Number -> raw.toInt()
            is String -> raw.trim().toIntOrNull()
            else -> null
        }

        @Throws(NoTokenFoundException::class)
        private fun requireToken() {
            if (Token.getToken().isBlank()) throw NoTokenFoundException()
        }
    }

    @Volatile
    var batchId: String? = batchId
        private set

    private val currentTracks = initialTracks.toMutableList()
    private var cursor = 0
    var lastDispensedTrackId: Int? = null
        private set

    /**
     * Defensive copy of currently loaded batch.
     */
    fun getCurrentTracks(): List<Track> = synchronized(this) {
        ArrayList(currentTracks)
    }

    @Throws(NoTokenFoundException::class)
    suspend fun next(lastPlayedTrackId: Int? = null): List<Track> = withContext(Dispatchers.IO) {
        requireToken()

        var url = "$BaseUrl/rotor/station/$STATION_ID/tracks"
        if (lastPlayedTrackId != null) url += "?queue=$lastPlayedTrackId"

        val result = NetworkManager.getWithHeaders(url, true).getJSONObject("result")
        this@MyWave.batchId = result.optString("batchId", this@MyWave.batchId)

        val tracks = parseSequence(result.optJSONArray("sequence"))
        synchronized(this) {
            currentTracks.clear()
            currentTracks.addAll(tracks)
            cursor = 0
        }
        getCurrentTracks()
    }

    /**
     * Iterator-like: returns next track, auto-fetching new batch when needed.
     */
    @Throws(NoTokenFoundException::class)
    suspend fun nextTrack(): Track? = withContext(Dispatchers.IO) {
        requireToken()

        synchronized(this) {
            if (cursor < currentTracks.size) {
                val next = currentTracks[cursor++]
                lastDispensedTrackId = next.id
                return@withContext next
            }
        }

        // Need new batch
        val hint = lastDispensedTrackId
        var url = "$BaseUrl/rotor/station/$STATION_ID/tracks"
        if (hint != null) url += "?queue=$hint"

        val result = NetworkManager.getWithHeaders(url, true).getJSONObject("result")
        this@MyWave.batchId = result.optString("batchId", this@MyWave.batchId)
        val tracks = parseSequence(result.optJSONArray("sequence"))

        synchronized(this) {
            currentTracks.clear()
            currentTracks.addAll(tracks)
            cursor = 0
            if (currentTracks.isEmpty()) return@withContext null
            val next = currentTracks[cursor++]
            lastDispensedTrackId = next.id
            next
        }
    }

    fun remainingInBatch(): Int = synchronized(this) {
        (currentTracks.size - cursor).coerceAtLeast(0)
    }

    @Throws(NoTokenFoundException::class)
    suspend fun trackStarted(trackId: Int): JSONObject =
        sendFeedback("trackStarted", trackId, null)

    @Throws(NoTokenFoundException::class)
    suspend fun trackFinished(trackId: Int, totalPlayedSeconds: Double): JSONObject =
        sendFeedback("trackFinished", trackId, totalPlayedSeconds)

    @Throws(NoTokenFoundException::class)
    suspend fun skip(trackId: Int, totalPlayedSeconds: Double): JSONObject =
        sendFeedback("skip", trackId, totalPlayedSeconds)

    @Throws(NoTokenFoundException::class)
    suspend fun like(trackId: Int): JSONObject =
        sendFeedback("like", trackId, null)

    @Throws(NoTokenFoundException::class)
    suspend fun dislike(trackId: Int): JSONObject =
        sendFeedback("dislike", trackId, null)

    // internal
    @Throws(NoTokenFoundException::class)
    private suspend fun sendFeedback(
        type: String,
        trackId: Int?,
        totalPlayedSeconds: Double?
    ): JSONObject = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("type", type)
            put("timestamp", Instant.now().toString())
            put("from", DEFAULT_FROM)
            if (trackId != null) put("trackId", trackId.toString())
            if (totalPlayedSeconds != null) put("totalPlayedSeconds", totalPlayedSeconds)
        }

        var url = "$BaseUrl/rotor/station/$STATION_ID/feedback"
        val bid = batchId
        if (!bid.isNullOrEmpty()) {
            url += "?batch-id=${RequestUtils.encode(bid)}"
        }
        NetworkManager.postDataAndHeaders(url, body.toString(), true)
    }

    private fun parseSequence(sequence: JSONArray?): List<Track> = Companion.parseSequence(sequence)

    @Throws(NoTokenFoundException::class)
    private fun requireToken() = Companion.requireToken()
}
