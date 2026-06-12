package ru.oblamovvv.yandexmusiclib;

import org.json.JSONObject;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;

/**
 * Modern Java 21+ implementation using java.net.http.HttpClient.
 * No external HTTP library.
 */
public final class NetworkManager {

    private static final String USER_AGENT = "YandexMusicLib/2.0.0-java21";
    private static final String X_YANDEX_MUSIC_CLIENT = "YandexMusicAndroid/24023621";
    private static final String SECRET = "p93jhgh689SBReK6ghtw62";

    private static final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private NetworkManager() {}

    private static HttpRequest.Builder baseRequest(String url, boolean authorization) {
        var b = HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", USER_AGENT)
                .header("accept", "application/json")
                .header("Accept-Language", "ru")
                .timeout(Duration.ofSeconds(15));

        if (authorization) {
            String token = Token.getToken();
            if (!token.isBlank()) {
                b.header("Authorization", "OAuth " + token);
            }
        }
        return b;
    }

    public static CompletableFuture<JSONObject> get(String url) {
        HttpRequest req = baseRequest(url, false).GET().build();
        return client.sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenApply(NetworkManager::toJson);
    }

    public static CompletableFuture<JSONObject> getWithHeaders(String url, boolean authorization) {
        HttpRequest req = baseRequest(url, authorization).GET().build();
        return client.sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenApply(NetworkManager::toJson);
    }

    public static CompletableFuture<String> getXml(String url) {
        HttpRequest req = baseRequest(url, false).GET().build();
        return client.sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenApply(HttpResponse::body);
    }

    public static CompletableFuture<JSONObject> postDataAndHeaders(String url, String body, boolean authorization) {
        HttpRequest req = baseRequest(url, authorization)
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenApply(NetworkManager::toJson);
    }

    public static CompletableFuture<JSONObject> postReq(String url, String postParams) {
        return postDataAndHeaders(url, postParams, false);
    }

    public static CompletableFuture<JSONObject> getDownloadInfoRequest(int trackId) throws NoSuchAlgorithmException, InvalidKeyException {
        String ts = String.valueOf(System.currentTimeMillis() / 1000);
        String data = trackId + ts;

        Mac mac = Mac.getInstance("HmacSHA256");
        SecretKeySpec key = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        mac.init(key);
        String sign = Base64.getEncoder().encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));

        String url = "https://api.music.yandex.net/tracks/" + trackId + "/download-info?can_use_streaming=true&ts=" + ts + "&sign=" + sign;

        HttpRequest req = baseRequest(url, true)
                .header("X-Yandex-Music-Client", X_YANDEX_MUSIC_CLIENT)
                .GET()
                .build();

        return client.sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenApply(NetworkManager::toJson);
    }

    private static JSONObject toJson(HttpResponse<String> resp) {
        if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
            return new JSONObject(resp.body());
        }
        throw new RuntimeException("HTTP " + resp.statusCode() + ": " + resp.body());
    }
}
