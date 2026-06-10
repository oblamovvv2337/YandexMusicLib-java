package ru.oblamovvv.yandexmusiclib;

import lombok.Getter;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.scheduling.annotation.Async;
import ru.oblamovvv.yandexmusiclib.exeptions.NoTokenFoundException;

import javax.annotation.Nullable;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

/**
 * "Моя волна" (My Wave) — personalized Yandex Music radio.
 *
 * <p>Wraps the {@code rotor/station/user:onyourwave/*} endpoints, including
 * the feedback contract required by Yandex (radioStarted, trackStarted,
 * trackFinished, skip) so that the station keeps shaping the queue based on
 * how the user interacts with it.
 *
 * <p>Typical flow:
 * <pre>{@code
 * Token.setToken("oauth-token");
 * Token.initUserId().get();
 *
 * MyWave wave = MyWave.start().get();
 * for (Track track : wave.getCurrentTracks()) {
 *     track.getInformation().get();
 *     wave.trackStarted(track.getId()).get();
 *     // play the track here (blocking or async)
 *     wave.trackFinished(track.getId(), track.getDurationMs() / 1000.0).get();
 * }
 * // ask for the next batch, passing the last finished track id
 * wave.next(lastPlayedTrackId).get();
 * }</pre>
 */
public class MyWave {
    private static final String BaseUrl = "https://api.music.yandex.net:443";

    /** Station id used by the Yandex web client for "Моя волна". */
    public static final String STATION_ID = "user:onyourwave";

    /** The {@code from} field sent with every feedback event. */
    private static final String DEFAULT_FROM = "desktop-user-onyourwave";

    private volatile @Getter String batchId;
    private final List<Track> currentTracks = new ArrayList<>();
    private int cursor;
    private @Getter Integer lastDispensedTrackId;

    private MyWave(String batchId, List<Track> initialTracks) {
        this.batchId = batchId;
        this.currentTracks.addAll(initialTracks);
        this.cursor = 0;
    }

    /**
     * @return a defensive copy of tracks from the currently loaded batch
     */
    public synchronized List<Track> getCurrentTracks() {
        return new ArrayList<>(currentTracks);
    }

    /**
     * Starts the "Моя волна" radio session:
     * <ol>
     *     <li>sends the {@code radioStarted} feedback event</li>
     *     <li>requests the first batch of tracks</li>
     * </ol>
     *
     * @return a MyWave instance with the initial batch populated
     */
    @Async
    public static CompletableFuture<MyWave> start()
            throws IOException, InterruptedException, ExecutionException, NoTokenFoundException {
        requireToken();

        // Best-effort radioStarted ping — not fatal if it fails.
        try {
            sendFeedback("radioStarted", null, null, null).get();
        } catch (ExecutionException | InterruptedException ignored) {
            // Yandex still returns tracks without this event, keep going.
        }

        JSONObject result = NetworkManager
                .getWithHeaders(BaseUrl + "/rotor/station/" + STATION_ID + "/tracks", true)
                .get()
                .getJSONObject("result");

        String batchId = result.optString("batchId", null);
        List<Track> tracks = parseSequence(result.optJSONArray("sequence"));
        return CompletableFuture.completedFuture(new MyWave(batchId, tracks));
    }

    /**
     * Fetches the next batch of tracks. Pass the id of the last played track as
     * {@code queue} so Yandex can take it into account when picking the next
     * sequence; pass {@code null} to simply reshuffle.
     */
    @Async
    public synchronized CompletableFuture<List<Track>> next(@Nullable Integer lastPlayedTrackId)
            throws IOException, InterruptedException, ExecutionException, NoTokenFoundException {
        requireToken();

        String url = BaseUrl + "/rotor/station/" + STATION_ID + "/tracks";
        if (lastPlayedTrackId != null) {
            url += "?queue=" + lastPlayedTrackId;
        }

        JSONObject result = NetworkManager.getWithHeaders(url, true).get().getJSONObject("result");
        this.batchId = result.optString("batchId", this.batchId);

        List<Track> tracks = parseSequence(result.optJSONArray("sequence"));
        this.currentTracks.clear();
        this.currentTracks.addAll(tracks);
        this.cursor = 0;

        return CompletableFuture.completedFuture(Collections.unmodifiableList(new ArrayList<>(this.currentTracks)));
    }

    /**
     * Returns the next track from the current batch, transparently fetching a
     * fresh batch from Yandex when the current one is exhausted. Effectively
     * turns «Моя волна» into an infinite iterator.
     *
     * <p>The returned {@link Track} is a lightweight handle — call
     * {@link Track#getInformation()} on it to populate metadata.
     *
     * @return the next track, or {@code null} if Yandex returned an empty batch
     */
    @Async
    public synchronized CompletableFuture<Track> nextTrack()
            throws IOException, InterruptedException, ExecutionException, NoTokenFoundException {
        requireToken();

        if (cursor >= currentTracks.size()) {
            // Batch exhausted — ask Yandex for a new one using the last track as queue hint.
            Integer hint = this.lastDispensedTrackId;
            String url = BaseUrl + "/rotor/station/" + STATION_ID + "/tracks";
            if (hint != null) {
                url += "?queue=" + hint;
            }
            JSONObject result = NetworkManager.getWithHeaders(url, true).get().getJSONObject("result");
            this.batchId = result.optString("batchId", this.batchId);
            List<Track> tracks = parseSequence(result.optJSONArray("sequence"));
            this.currentTracks.clear();
            this.currentTracks.addAll(tracks);
            this.cursor = 0;
            if (this.currentTracks.isEmpty()) {
                return CompletableFuture.completedFuture(null);
            }
        }

        Track next = currentTracks.get(cursor++);
        this.lastDispensedTrackId = next.getId();
        return CompletableFuture.completedFuture(next);
    }

    /**
     * @return how many more tracks remain in the currently cached batch before
     *         {@link #nextTrack()} will trigger another backend call
     */
    public synchronized int remainingInBatch() {
        return Math.max(0, currentTracks.size() - cursor);
    }

    /** Fires the {@code trackStarted} feedback for the given track. */
    @Async
    public CompletableFuture<JSONObject> trackStarted(int trackId)
            throws IOException, InterruptedException, ExecutionException, NoTokenFoundException {
        return sendFeedback("trackStarted", trackId, null, this.batchId);
    }

    /** Fires the {@code trackFinished} feedback for the given track. */
    @Async
    public CompletableFuture<JSONObject> trackFinished(int trackId, double totalPlayedSeconds)
            throws IOException, InterruptedException, ExecutionException, NoTokenFoundException {
        return sendFeedback("trackFinished", trackId, totalPlayedSeconds, this.batchId);
    }

    /** Fires the {@code skip} feedback for the given track. */
    @Async
    public CompletableFuture<JSONObject> skip(int trackId, double totalPlayedSeconds)
            throws IOException, InterruptedException, ExecutionException, NoTokenFoundException {
        return sendFeedback("skip", trackId, totalPlayedSeconds, this.batchId);
    }

    /** Fires the {@code like} feedback for the given track. */
    @Async
    public CompletableFuture<JSONObject> like(int trackId)
            throws IOException, InterruptedException, ExecutionException, NoTokenFoundException {
        return sendFeedback("like", trackId, null, this.batchId);
    }

    /** Fires the {@code dislike} feedback for the given track. */
    @Async
    public CompletableFuture<JSONObject> dislike(int trackId)
            throws IOException, InterruptedException, ExecutionException, NoTokenFoundException {
        return sendFeedback("dislike", trackId, null, this.batchId);
    }

    /**
     * @return raw station info (name, icon, restrictions, current settings)
     */
    @Async
    public static CompletableFuture<JSONObject> getInfo()
            throws IOException, InterruptedException, ExecutionException, NoTokenFoundException {
        requireToken();
        return CompletableFuture.completedFuture(
                NetworkManager.getWithHeaders(BaseUrl + "/rotor/station/" + STATION_ID + "/info", true).get()
        );
    }

    /**
     * Updates station settings (mood, diversity, language).
     * Any {@code null} argument is omitted, which leaves the server-side value
     * unchanged for that dimension.
     *
     * @param moodEnergy one of: {@code all}, {@code fun}, {@code active},
     *                   {@code calm}, {@code sad}
     * @param diversity  one of: {@code default}, {@code diverse},
     *                   {@code discover}, {@code popular}
     * @param language   one of: {@code any}, {@code russian},
     *                   {@code not-russian}
     */
    @Async
    public static CompletableFuture<JSONObject> setSettings(
            @Nullable String moodEnergy,
            @Nullable String diversity,
            @Nullable String language
    ) throws IOException, InterruptedException, ExecutionException, NoTokenFoundException {
        requireToken();

        JSONObject body = new JSONObject();
        if (moodEnergy != null) body.put("moodEnergy", moodEnergy);
        if (diversity != null) body.put("diversity", diversity);
        if (language != null) body.put("language", language);

        return CompletableFuture.completedFuture(
                NetworkManager.postDataAndHeaders(
                        BaseUrl + "/rotor/station/" + STATION_ID + "/settings3",
                        body.toString(),
                        true
                ).get()
        );
    }

    // ---- internals --------------------------------------------------------

    private static CompletableFuture<JSONObject> sendFeedback(
            String type,
            @Nullable Integer trackId,
            @Nullable Double totalPlayedSeconds,
            @Nullable String batchId
    ) throws IOException, InterruptedException, ExecutionException, NoTokenFoundException {
        requireToken();

        JSONObject body = new JSONObject();
        body.put("type", type);
        body.put("timestamp", Instant.now().toString());
        body.put("from", DEFAULT_FROM);
        if (trackId != null) body.put("trackId", String.valueOf(trackId));
        if (totalPlayedSeconds != null) body.put("totalPlayedSeconds", totalPlayedSeconds);

        String url = BaseUrl + "/rotor/station/" + STATION_ID + "/feedback";
        if (batchId != null && !batchId.isEmpty()) {
            url += "?batch-id=" + RequestUtils.encode(batchId);
        }

        return CompletableFuture.completedFuture(
                NetworkManager.postDataAndHeaders(url, body.toString(), true).get()
        );
    }

    private static List<Track> parseSequence(@Nullable JSONArray sequence) {
        List<Track> list = new ArrayList<>();
        if (sequence == null) return list;

        for (Object raw : sequence) {
            if (!(raw instanceof JSONObject)) continue;
            JSONObject item = (JSONObject) raw;
            JSONObject trackObj = item.optJSONObject("track");
            if (trackObj == null) continue;

            Integer id = readTrackId(trackObj);
            if (id == null) continue;
            list.add(new Track(id));
        }
        return list;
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

    private static void requireToken() throws NoTokenFoundException {
        if (Objects.equals(Token.getToken(), "")) {
            throw new NoTokenFoundException();
        }
    }
}
