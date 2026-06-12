package ru.oblamovvv.yandexmusiclib

object Link {

    data class ArtistLink(
        val href: String,
        val title: String,
        val type: String,
        val socialNetwork: String? = null
    )

    /**
     * Represents one entry from /tracks/{id}/download-info
     */
    data class DownloadInfo(
        val preview: Boolean,
        val container: String,
        val codec: String,
        val bitrateInKbps: Int,
        val downloadInfoUrl: String,
        val direct: Boolean,
        val gain: Boolean
    )
}
