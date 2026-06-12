package ru.oblamovvv.yandexmusiclib

import java.net.MalformedURLException
import java.net.URL

/**
 * Helper for building cover image URLs from Yandex prefixes.
 */
data class Cover(
    val prefix: String,
    val type: String,
    private val url: String
) {
    /**
     * @param size format "200x200", available: 100x100, 200x200, 300x300, 400x400. Default "200x200"
     */
    @Throws(MalformedURLException::class)
    fun getURL(size: String? = null): URL {
        val s = size ?: "200x200"
        return URL("https://${url.replace("%%", s)}")
    }

    @Throws(MalformedURLException::class)
    fun getURL(): URL = getURL(null)

    /**
     * OgImage variant (often used on track search results etc.)
     */
    data class OgImage(private val url: String) {
        @Throws(MalformedURLException::class)
        fun getURL(size: String? = null): URL {
            val s = size ?: "200x200"
            return URL("https://${url.replace("%%", s)}")
        }

        @Throws(MalformedURLException::class)
        fun getURL(): URL = getURL(null)
    }

    /**
     * Track cover uri helper.
     */
    data class TrackCover(private val url: String) {
        @Throws(MalformedURLException::class)
        fun getURL(size: String? = null): URL {
            val s = size ?: "200x200"
            return URL("https://${url.replace("%%", s)}")
        }

        @Throws(MalformedURLException::class)
        fun getURL(): URL = getURL(null)
    }
}
