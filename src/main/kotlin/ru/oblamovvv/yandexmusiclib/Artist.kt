package ru.oblamovvv.yandexmusiclib

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

class Artist(val id: Int) {

    var dbAliases: List<String> = emptyList()
    var composer: Boolean? = null

    var countAlsoAlbums: Int? = null
    var countDirectAlbums: Int? = null
    var countAlsoTracks: Int? = null
    var countTracks: Int? = null

    var available: Boolean? = null
    var noPicturesFromSearch: Boolean? = null
    var ticketsAvailable: Boolean? = null
    var ogImage: Cover.OgImage? = null
    var cover: Cover? = null
    var likesCount: Int? = null
    var various: Boolean? = null
    var genres: List<String> = emptyList()
    var ratingsWeek: Int? = null
    var ratingsMonth: Int? = null
    var ratingsDay: Int? = null
    var name: String? = null
    var links: List<Link.ArtistLink> = emptyList()
    var allCovers: List<Cover> = emptyList()
    var lastReleaseIds: List<Album> = emptyList()
    var similarArtists: List<Artist> = emptyList()
    var hasPromotions: Boolean? = null
    var concerts: List<String>? = null
    var vinyls: List<String>? = null
    var alsoAlbums: List<Album> = emptyList()
    var lastReleases: List<Album> = emptyList()
    var tracksInChart: List<Track.ChartTrack> = emptyList()
    var backgroundVideoUrl: String? = null
    var popularTracks: List<Track> = emptyList()

    private companion object {
        const val BaseUrl = "https://api.music.yandex.net:443"
    }

    suspend fun getTracks(page: String? = "0", pageSize: String? = "20"): JSONObject = withContext(Dispatchers.IO) {
        val p = page ?: "0"
        val ps = pageSize ?: "20"
        NetworkManager.getWithHeaders("$BaseUrl/artists/$id/tracks?page=$p&page-size=$ps", false)
    }

    suspend fun getTrackIdsByRating(): JSONObject = withContext(Dispatchers.IO) {
        NetworkManager.getWithHeaders("$BaseUrl/artists/$id/track-ids-by-rating", false)
    }

    suspend fun getBriefInfo(): JSONObject = withContext(Dispatchers.IO) {
        NetworkManager.getWithHeaders("$BaseUrl/artists/$id/brief-info", false)
    }

    suspend fun getDirectAlbums(
        page: String? = "0",
        pageSize: String? = "20",
        sortBy: String? = "--"
    ): JSONObject = withContext(Dispatchers.IO) {
        val p = page ?: "0"
        val ps = pageSize ?: "20"
        val url = if (sortBy == "--" || sortBy == null) {
            "$BaseUrl/artists/$id/direct-albums?page=$p&page-size=$ps"
        } else {
            "$BaseUrl/artists/$id/direct-albums?page=$p&page-size=$ps&sort-by=${RequestUtils.encode(sortBy)}"
        }
        NetworkManager.getWithHeaders(url, false)
    }

    suspend fun getInformation(): JSONObject = withContext(Dispatchers.IO) {
        val result = NetworkManager.getWithHeaders("$BaseUrl/artists/$id", false).getJSONObject("result")

        val artist = result.getJSONObject("artist")

        dbAliases = artist.getJSONArray("dbAliases").let { arr ->
            (0 until arr.length()).map { arr.getString(it) }
        }
        composer = artist.getBoolean("composer")

        val counts = artist.getJSONObject("counts")
        countAlsoAlbums = counts.getInt("alsoAlbums")
        countDirectAlbums = counts.getInt("directAlbums")
        countAlsoTracks = counts.getInt("alsoTracks")
        countTracks = counts.getInt("tracks")

        available = artist.getBoolean("available")
        noPicturesFromSearch = runCatching { artist.getBoolean("noPicturesFromSearch") }.getOrNull()
        ticketsAvailable = artist.getBoolean("ticketsAvailable")
        ogImage = Cover.OgImage(artist.getString("ogImage"))

        val coverObj = artist.getJSONObject("cover")
        cover = Cover(
            prefix = coverObj.getString("prefix"),
            type = coverObj.getString("type"),
            url = coverObj.getString("uri")
        )

        likesCount = artist.getInt("likesCount")
        various = artist.getBoolean("various")

        genres = artist.getJSONArray("genres").let { arr ->
            (0 until arr.length()).map { arr.getString(it) }
        }

        val ratings = artist.getJSONObject("ratings")
        ratingsWeek = ratings.getInt("week")
        ratingsMonth = ratings.getInt("month")
        ratingsDay = ratings.getInt("day")

        name = artist.getString("name")

        links = artist.getJSONArray("links").let { arr ->
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                Link.ArtistLink(
                    href = obj.getString("href"),
                    title = obj.getString("title"),
                    type = obj.getString("type"),
                    socialNetwork = runCatching { obj.getString("socialNetwork") }.getOrNull()
                )
            }
        }

        allCovers = result.getJSONArray("allCovers").let { arr ->
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                Cover(obj.getString("prefix"), obj.getString("type"), obj.getString("uri"))
            }
        }

        lastReleaseIds = result.getJSONArray("lastReleaseIds").let { arr ->
            (0 until arr.length()).map { Album(arr.getInt(it)) }
        }

        similarArtists = result.getJSONArray("similarArtists").let { arr ->
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                Artist(obj.getInt("id"))
            }
        }

        hasPromotions = result.getBoolean("hasPromotions")
        concerts = null // TODO
        vinyls = null // TODO

        alsoAlbums = result.getJSONArray("alsoAlbums").let { arr ->
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                Album(o.getInt("id"))
            }
        }

        lastReleases = result.getJSONArray("lastReleases").let { arr ->
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                Album(o.getInt("id"))
            }
        }

        tracksInChart = runCatching {
            result.getJSONArray("tracksInChart").let { arr ->
                (0 until arr.length()).map { idx ->
                    val obj = arr.getJSONObject(idx)
                    Track.ChartTrack(
                        listeners = obj.getInt("listeners"),
                        trackId = obj.getJSONObject("trackId").getInt("id"),
                        shift = obj.getInt("shift"),
                        progress = obj.getString("progress"),
                        position = obj.getInt("position")
                    )
                }
            }
        }.getOrElse { emptyList() }

        backgroundVideoUrl = runCatching { result.getString("backgroundVideoUrl") }.getOrNull()

        popularTracks = result.getJSONArray("popularTracks").let { arr ->
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                Track(obj.getInt("id"))
            }
        }

        result
    }

    override fun toString(): String = "Artist(id=$id, name=$name)"
}
