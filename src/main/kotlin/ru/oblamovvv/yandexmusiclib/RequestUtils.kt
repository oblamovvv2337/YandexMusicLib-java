package ru.oblamovvv.yandexmusiclib

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object RequestUtils {
    fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8)
}
