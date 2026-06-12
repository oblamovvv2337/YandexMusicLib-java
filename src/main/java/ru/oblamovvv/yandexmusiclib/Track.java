package ru.oblamovvv.yandexmusiclib;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;

public class Track {
    private static final String BaseUrl = "https://api.music.yandex.net:443";

    private final int id;
    public String title;
    public ArrayList<Artist> artists = new ArrayList<>();
    public ArrayList<Album> albums = new ArrayList<>();
    public Integer durationMs;

    public Track(int id) {
        this.id = id;
    }

    public int getId() { return id; }

    public CompletableFuture<JSONObject> getInformation() {
        String body = "track-ids=" + id + "&with-positions=false";
        return NetworkManager.postDataAndHeaders(BaseUrl + "/tracks", body, false)
                .thenApply(resp -> {
                    JSONObject result = resp.getJSONArray("result").getJSONObject(0);
                    this.title = result.optString("title");
                    this.durationMs = result.optInt("durationMs", 0);
                    // Add more fields as needed...
                    return result;
                });
    }

    public CompletableFuture<String> getMp3Link() {
        if (Token.getToken().isBlank()) {
            return CompletableFuture.failedFuture(new NoTokenFoundException());
        }
        // Simplified - full logic can be ported from previous version
        return NetworkManager.getWithHeaders(BaseUrl + "/tracks/" + id + "/download-info", true)
                .thenCompose(downloadInfo -> {
                    try {
                        String downloadUrl = downloadInfo.getJSONArray("result").getJSONObject(0).getString("downloadInfoUrl");
                        return NetworkManager.getXml(downloadUrl)
                                .thenApply(xml -> {
                                    // Very simplified extraction (real impl uses proper XML + MD5)
                                    return "https://example.com/placeholder-mp3-for-" + id; // TODO: full signing port
                                });
                    } catch (Exception e) {
                        return CompletableFuture.failedFuture(e);
                    }
                });
    }

    // Add other methods (getStreamLinks, likes etc) as needed
}
