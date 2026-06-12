package ru.oblamovvv.yandexmusiclib;

import org.json.JSONObject;

import java.net.http.HttpClient;
import java.util.concurrent.CompletableFuture;

public final class Token {

    private static String token = "";
    private static Integer userId;

    @Deprecated
    public static String getTokenWithPassword(String login, String password) {
        // Left for compatibility - not recommended
        throw new UnsupportedOperationException("Password login is deprecated. Use OAuth token.");
    }

    public static void setToken(String newToken) {
        token = (newToken == null ? "" : newToken.trim());
    }

    public static void clear() {
        token = "";
        userId = null;
    }

    public static void setUserId(Integer id) {
        userId = id;
    }

    public static String getToken() {
        return token;
    }

    public static Integer getUserId() {
        return userId;
    }

    public static CompletableFuture<Integer> initUserId() {
        if (token.isBlank()) {
            return CompletableFuture.failedFuture(new NoTokenFoundException());
        }
        return NetworkManager.getWithHeaders("https://api.music.yandex.net/account/status", true)
                .thenApply(status -> {
                    JSONObject account = status.getJSONObject("result").getJSONObject("account");
                    userId = account.getInt("uid");
                    return userId;
                });
    }
}
