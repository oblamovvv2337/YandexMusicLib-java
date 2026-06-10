package ru.oblamovvv.yandexmusiclib;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public final class RequestUtils {
    private RequestUtils() {}

    public static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
