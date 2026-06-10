package ru.oblamovvv.yandexmusiclib;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONObject;
import org.springframework.scheduling.annotation.Async;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.CompletableFuture;

public class NetworkManager {
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final String USER_AGENT = "YandexMusicLib/0.2.0";
    private static final String X_YANDEX_MUSIC_CLIENT = "YandexMusicAndroid/24023621";
    private static final String SECRET = "p93jhgh689SBReK6ghtw62";
    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 15_000;

    private static HttpURLConnection openConnection(String url, String method, boolean authorization) throws IOException {
        URL obj = new URL(url);
        HttpURLConnection httpURLConnection = (HttpURLConnection) obj.openConnection();
        httpURLConnection.setRequestMethod(method);
        httpURLConnection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        httpURLConnection.setReadTimeout(READ_TIMEOUT_MS);
        httpURLConnection.setRequestProperty("User-Agent", USER_AGENT);
        httpURLConnection.setRequestProperty("accept", "application/json");
        httpURLConnection.setRequestProperty("Accept-Language", "ru");

        if (authorization) {
            httpURLConnection.setRequestProperty("Authorization", "OAuth " + Token.getToken());
        }

        return httpURLConnection;
    }

    private static JSONObject readJsonResponse(HttpURLConnection httpURLConnection) throws IOException {
        String response = readResponse(httpURLConnection);
        try {
            return new JSONObject(response);
        } catch (RuntimeException exception) {
            JsonNode jsonNode = OBJECT_MAPPER.readTree(response);
            return new JSONObject(OBJECT_MAPPER.writeValueAsString(jsonNode));
        }
    }

    private static String readResponse(HttpURLConnection httpURLConnection) throws IOException {
        int responseCode = httpURLConnection.getResponseCode();
        InputStream stream = responseCode >= 200 && responseCode < 300
                ? httpURLConnection.getInputStream()
                : httpURLConnection.getErrorStream();

        if (stream == null) {
            throw new IOException("Empty response body. HTTP " + responseCode);
        }

        try (InputStream inputStream = stream) {
            String responseBody = new String(inputStream.readAllBytes(), resolveCharset(httpURLConnection));
            if (responseCode < 200 || responseCode >= 300) {
                throw new IOException("HTTP " + responseCode + ": " + responseBody);
            }
            return responseBody;
        }
    }

    private static Charset resolveCharset(HttpURLConnection httpURLConnection) {
        String contentType = httpURLConnection.getContentType();
        if (contentType != null) {
            String[] parts = contentType.split(";");
            for (String part : parts) {
                String trimmed = part.trim().toLowerCase();
                if (trimmed.startsWith("charset=")) {
                    try {
                        return Charset.forName(trimmed.substring("charset=".length()));
                    } catch (Exception ignored) {}
                }
            }
        }
        return StandardCharsets.UTF_8;
    }

    private static void writeBody(HttpURLConnection httpURLConnection, String postParams, String contentType) throws IOException {
        byte[] body = postParams.getBytes(StandardCharsets.UTF_8);
        httpURLConnection.setDoOutput(true);
        httpURLConnection.setRequestProperty("Content-Type", contentType);
        httpURLConnection.setRequestProperty("Content-Length", String.valueOf(body.length));
        try (OutputStream os = httpURLConnection.getOutputStream()) {
            os.write(body);
            os.flush();
        }
    }

    private static String detectContentType(String body) {
        if (body != null && body.trim().startsWith("{")) {
            return "application/json; charset=UTF-8";
        }
        return "application/x-www-form-urlencoded; charset=UTF-8";
    }

    @Async
    public static CompletableFuture<JSONObject> postReq(String url, String postParams) throws IOException {
        HttpURLConnection httpURLConnection = openConnection(url, "POST", false);
        writeBody(httpURLConnection, postParams, detectContentType(postParams));
        return CompletableFuture.completedFuture(readJsonResponse(httpURLConnection));
    }

    @Async
    public static CompletableFuture<JSONObject> getWithHeaders(String url, boolean authorization) throws IOException, InterruptedException {
        HttpURLConnection httpURLConnection = openConnection(url, "GET", authorization);
        return CompletableFuture.completedFuture(readJsonResponse(httpURLConnection));
    }

    /**
     * @author Gleb Liutsko
     * @param trackId
     */
    @Async
    public static CompletableFuture<JSONObject> getDownloadInfoRequest(Integer trackId) throws IOException, NoSuchAlgorithmException, InvalidKeyException {
        String TIMESTAMP = String.valueOf(System.currentTimeMillis() / 1000);

        // Generate sign
        String data = trackId+TIMESTAMP;
        Mac sha256_HMAC = Mac.getInstance("HmacSHA256");
        SecretKeySpec secret_key = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        sha256_HMAC.init(secret_key);
        String sign = Base64.encodeBase64String(sha256_HMAC.doFinal(data.getBytes(StandardCharsets.UTF_8)));

        String URL = "https://api.music.yandex.net/tracks/"+trackId+"/download-info?can_use_streaming=true&ts="+TIMESTAMP+"&sign="+sign;
        HttpURLConnection httpURLConnection = openConnection(URL, "GET", true);
        httpURLConnection.setRequestProperty("X-Yandex-Music-Client", X_YANDEX_MUSIC_CLIENT);
        return CompletableFuture.completedFuture(readJsonResponse(httpURLConnection));
    }

    @Async
    public static CompletableFuture<JSONObject> postDataAndHeaders(String url, String postParams, boolean authorization) throws IOException {
        HttpURLConnection httpURLConnection = openConnection(url, "POST", authorization);
        writeBody(httpURLConnection, postParams, detectContentType(postParams));
        return CompletableFuture.completedFuture(readJsonResponse(httpURLConnection));
    }

    @Async
    public static CompletableFuture<JSONObject> get(String url) throws IOException {
        HttpURLConnection httpURLConnection = openConnection(url, "GET", false);
        return CompletableFuture.completedFuture(readJsonResponse(httpURLConnection));
    }
    @Async
    public static CompletableFuture<String> getXml(String url) throws IOException {
        HttpURLConnection httpURLConnection = openConnection(url, "GET", false);
        return CompletableFuture.completedFuture(readResponse(httpURLConnection));
    }
}
