package ru.oblamovvv.yandexmusiclib;

import lombok.Getter;
import org.json.JSONArray;
import org.json.JSONObject;
import ru.oblamovvv.yandexmusiclib.exeptions.NoTokenFoundException;
import org.springframework.scheduling.annotation.Async;

import javax.annotation.Nullable;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

public class Rotor {
    private static final String BaseUrl = "https://api.music.yandex.net:443";

    @Async
    public static CompletableFuture<JSONObject> stationList(@Nullable String language, @Nullable String page, @Nullable String pageSize) throws IOException, InterruptedException, ExecutionException, NoTokenFoundException {
        if (Objects.equals(Token.getToken(), "")) throw new NoTokenFoundException();
        if(Objects.isNull(language)) language = "ru";
        if(Objects.isNull(page)) page = "0";
        if(Objects.isNull(pageSize)) pageSize = "10";
        String urlToRequest = "/rotor/stations/list?language=" + language + "&page=" + page + "&page-size=" + pageSize;
        return CompletableFuture.completedFuture(NetworkManager.getWithHeaders(BaseUrl + urlToRequest, true).get());
    }

    @Async
    public static CompletableFuture<JSONObject> stationsDashboard() throws IOException, InterruptedException, ExecutionException, NoTokenFoundException {
        if (Objects.equals(Token.getToken(), "")) throw new NoTokenFoundException();
        String urlToRequest = "/rotor/stations/dashboard";
        return CompletableFuture.completedFuture(NetworkManager.getWithHeaders(BaseUrl + urlToRequest, true).get());
    }

    public static class Station {
        private final @Getter String id;

        public Station(String id) {
            this.id = id;
        }

        @Async
        public CompletableFuture<ArrayList<Track>> getTracks() throws IOException, InterruptedException, ExecutionException, NoTokenFoundException {
            return getTracks(null);
        }

        /**
         * Loads a batch of tracks for this station.
         *
         * @param queue optional id of the last played track, sent as the
         *              {@code queue} query parameter so that Yandex can take it
         *              into account when shaping the next batch
         */
        @Async
        public CompletableFuture<ArrayList<Track>> getTracks(@Nullable Integer queue) throws IOException, InterruptedException, ExecutionException, NoTokenFoundException {
            if (Objects.equals(Token.getToken(), "")) throw new NoTokenFoundException();
            String urlToRequest = "/rotor/station/" + id + "/tracks";
            if (queue != null) {
                urlToRequest += "?queue=" + queue;
            }
            JSONObject obj = NetworkManager.getWithHeaders(BaseUrl + urlToRequest, true).get().getJSONObject("result");
            ArrayList<Track> list = new ArrayList<>();
            JSONArray sequence = obj.optJSONArray("sequence");
            if (sequence != null) {
                for (Object obj2_1 : sequence) {
                    if (!(obj2_1 instanceof JSONObject)) continue;
                    JSONObject obj2_2 = (JSONObject) obj2_1;
                    JSONObject trackObj = obj2_2.optJSONObject("track");
                    if (trackObj == null) continue;
                    Integer trackId = readTrackId(trackObj);
                    if (trackId == null) continue;
                    list.add(new Track(trackId));
                }
            }
            return CompletableFuture.completedFuture(list);
        }

        /**
         * Raw batch response including {@code batchId} and the full track
         * sequence. Useful when you need to pass {@code batchId} back with
         * feedback events.
         */
        @Async
        public CompletableFuture<JSONObject> getTracksRaw(@Nullable Integer queue) throws IOException, InterruptedException, ExecutionException, NoTokenFoundException {
            if (Objects.equals(Token.getToken(), "")) throw new NoTokenFoundException();
            String urlToRequest = "/rotor/station/" + id + "/tracks";
            if (queue != null) {
                urlToRequest += "?queue=" + queue;
            }
            return CompletableFuture.completedFuture(NetworkManager.getWithHeaders(BaseUrl + urlToRequest, true).get());
        }

        @Async
        public CompletableFuture<JSONObject> getInfo() throws IOException, InterruptedException, ExecutionException, NoTokenFoundException {
            if (Objects.equals(Token.getToken(), "")) throw new NoTokenFoundException();
            String urlToRequest = "/rotor/station/" + id + "/info";
            return CompletableFuture.completedFuture(NetworkManager.getWithHeaders(BaseUrl + urlToRequest, true).get());
        }

        /**
         * Sends a feedback event for this station.
         *
         * @param type               one of: {@code radioStarted},
         *                           {@code trackStarted}, {@code trackFinished},
         *                           {@code skip}, {@code like}, {@code dislike}
         * @param from               identifier of the client source, e.g.
         *                           {@code desktop-user-onyourwave}
         * @param trackId            optional track the event refers to
         * @param totalPlayedSeconds optional number of seconds actually played
         * @param batchId            optional {@code batchId} from the batch the
         *                           track belongs to
         */
        @Async
        public CompletableFuture<JSONObject> sendFeedback(
                String type,
                String from,
                @Nullable Integer trackId,
                @Nullable Double totalPlayedSeconds,
                @Nullable String batchId
        ) throws IOException, InterruptedException, ExecutionException, NoTokenFoundException {
            if (Objects.equals(Token.getToken(), "")) throw new NoTokenFoundException();

            JSONObject body = new JSONObject();
            body.put("type", type);
            body.put("timestamp", Instant.now().toString());
            body.put("from", from);
            if (trackId != null) body.put("trackId", String.valueOf(trackId));
            if (totalPlayedSeconds != null) body.put("totalPlayedSeconds", totalPlayedSeconds);

            String url = BaseUrl + "/rotor/station/" + id + "/feedback";
            if (batchId != null && !batchId.isEmpty()) {
                url += "?batch-id=" + RequestUtils.encode(batchId);
            }
            return CompletableFuture.completedFuture(
                    NetworkManager.postDataAndHeaders(url, body.toString(), true).get()
            );
        }

        /**
         * Updates station settings (mood, diversity, language). Any argument
         * passed as {@code null} is omitted from the request body.
         */
        @Async
        public CompletableFuture<JSONObject> setSettings(
                @Nullable String moodEnergy,
                @Nullable String diversity,
                @Nullable String language
        ) throws IOException, InterruptedException, ExecutionException, NoTokenFoundException {
            if (Objects.equals(Token.getToken(), "")) throw new NoTokenFoundException();

            JSONObject body = new JSONObject();
            if (moodEnergy != null) body.put("moodEnergy", moodEnergy);
            if (diversity != null) body.put("diversity", diversity);
            if (language != null) body.put("language", language);

            return CompletableFuture.completedFuture(
                    NetworkManager.postDataAndHeaders(
                            BaseUrl + "/rotor/station/" + id + "/settings3",
                            body.toString(),
                            true
                    ).get()
            );
        }

        private static Integer readTrackId(JSONObject trackObj) {
            Object raw = trackObj.opt("id");
            if (raw instanceof Number) {
                return ((Number) raw).intValue();
            }
            if (raw instanceof String) {
                try {
                    return Integer.parseInt(((String) raw).trim());
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
            return null;
        }
    }
}
