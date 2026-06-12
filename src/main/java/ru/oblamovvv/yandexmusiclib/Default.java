package ru.oblamovvv.yandexmusiclib;

import org.json.JSONObject;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;

public final class Default {

    private static final String BaseUrl = "https://api.music.yandex.net:443";

    public static CompletableFuture<JSONObject> search(String searchRequest, Integer page, String typeSearch, Boolean nocorrect) {
        if (Objects.isNull(page)) page = 0;
        if (Objects.isNull(typeSearch)) typeSearch = "all";
        if (Objects.isNull(nocorrect)) nocorrect = false;
        String url = BaseUrl + "/search?text=" + RequestUtils.encode(searchRequest)
                + "&page=" + page
                + "&type=" + RequestUtils.encode(typeSearch)
                + "&nocorrect=" + nocorrect;
        return NetworkManager.get(url);
    }

    public static CompletableFuture<JSONObject> searchBest(String searchRequest) {
        String url = BaseUrl + "/search/suggest?part=" + RequestUtils.encode(searchRequest);
        return NetworkManager.get(url);
    }

    public static CompletableFuture<JSONObject> getAllGenres() {
        return NetworkManager.get(BaseUrl + "/genres");
    }

    public static CompletableFuture<JSONObject> getAllFeed(Integer page) {
        if (Objects.equals(Token.getToken(), "")) {
            return CompletableFuture.failedFuture(new NoTokenFoundException());
        }
        if (Objects.isNull(page)) page = 0;
        return NetworkManager.getWithHeaders(BaseUrl + "/feed?page=" + page, true);
    }

    public static CompletableFuture<JSONObject> getChart() {
        return NetworkManager.get(BaseUrl + "/landing3/chart");
    }

    public static CompletableFuture<JSONObject> getNewPlaylists() {
        if (Objects.equals(Token.getToken(), "")) {
            return CompletableFuture.failedFuture(new NoTokenFoundException());
        }
        return NetworkManager.getWithHeaders(BaseUrl + "/landing3/new-playlists", true);
    }

    public static CompletableFuture<JSONObject> getPodcasts() {
        return NetworkManager.getWithHeaders(BaseUrl + "/landing3/podcasts", false);
    }
}
