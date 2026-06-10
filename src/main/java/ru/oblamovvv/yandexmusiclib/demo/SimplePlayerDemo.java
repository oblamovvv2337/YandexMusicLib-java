package ru.oblamovvv.yandexmusiclib.demo;

import javazoom.jl.player.advanced.AdvancedPlayer;
import org.json.JSONArray;
import org.json.JSONObject;
import ru.oblamovvv.yandexmusiclib.Default;
import ru.oblamovvv.yandexmusiclib.MyWave;
import ru.oblamovvv.yandexmusiclib.NetworkManager;
import ru.oblamovvv.yandexmusiclib.Token;
import ru.oblamovvv.yandexmusiclib.Track;

import javax.imageio.ImageIO;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Image;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;

public class SimplePlayerDemo extends JFrame {
    private final JPasswordField tokenField = new JPasswordField(36);
    private final JTextField searchField = new JTextField("jdflag", 24);
    private final JButton searchButton = new JButton("Search");
    private final JButton myWaveButton = new JButton("Моя волна");
    private final JButton checkTokenButton = new JButton("Check Token");
    private final JButton clearTokenButton = new JButton("Clear");
    private final JButton playButton = new JButton("Play");
    private final JButton stopButton = new JButton("Stop");
    private final JButton openStreamButton = new JButton("Open linke");
    private final JButton openCoverButton = new JButton("Open Cover");
    private final JLabel statusLabel = new JLabel("Enter a query and press Search");
    private final JLabel coverLabel = new JLabel("No cover", SwingConstants.CENTER);
    private final JTextArea detailsArea = new JTextArea();
    private final JTextArea logArea = new JTextArea();
    private final DefaultListModel<SearchTrack> searchModel = new DefaultListModel<>();
    private final JList<SearchTrack> searchResults = new JList<>(searchModel);

    private String currentStreamUrl;
    private String currentCoverUrl;
    private volatile StreamPlayback playback;
    private volatile MyWave activeWave;
    private volatile Integer lastWaveTrackId;
    private volatile boolean waveAutoPlay;

    public SimplePlayerDemo() {
        super("селфкод либка хах");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1100, 720));
        setLocationRelativeTo(null);

        detailsArea.setEditable(false);
        detailsArea.setLineWrap(true);
        detailsArea.setWrapStyleWord(true);

        logArea.setEditable(false);
        logArea.setLineWrap(true);
        logArea.setWrapStyleWord(true);

        searchResults.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        coverLabel.setPreferredSize(new Dimension(320, 320));

        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        topPanel.add(new JLabel("Token:"));
        topPanel.add(tokenField);
        topPanel.add(checkTokenButton);
        topPanel.add(clearTokenButton);
        topPanel.add(new JLabel("Query:"));
        topPanel.add(searchField);
        topPanel.add(searchButton);
        topPanel.add(myWaveButton);

        JPanel rightPanel = new JPanel(new BorderLayout(8, 8));
        rightPanel.add(coverLabel, BorderLayout.NORTH);
        rightPanel.add(new JScrollPane(detailsArea), BorderLayout.CENTER);

        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actionPanel.add(playButton);
        actionPanel.add(stopButton);
        actionPanel.add(openStreamButton);
        actionPanel.add(openCoverButton);
        rightPanel.add(actionPanel, BorderLayout.SOUTH);

        JSplitPane topSplitPane = new JSplitPane(
                JSplitPane.HORIZONTAL_SPLIT,
                new JScrollPane(searchResults),
                rightPanel
        );
        topSplitPane.setDividerLocation(340);

        JSplitPane mainSplitPane = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                topSplitPane,
                new JScrollPane(logArea)
        );
        mainSplitPane.setDividerLocation(500);

        add(topPanel, BorderLayout.NORTH);
        add(mainSplitPane, BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);

        openStreamButton.setEnabled(false);
        openCoverButton.setEnabled(false);
        playButton.setEnabled(false);
        stopButton.setEnabled(false);

        searchButton.addActionListener(event -> searchTracks());
        myWaveButton.addActionListener(event -> loadMyWave());
        checkTokenButton.addActionListener(event -> checkToken());
        clearTokenButton.addActionListener(event -> clearToken());
        playButton.addActionListener(event -> playCurrentTrack());
        stopButton.addActionListener(event -> stopPlayback());
        openStreamButton.addActionListener(event -> openUrl(currentStreamUrl));
        openCoverButton.addActionListener(event -> openUrl(currentCoverUrl));
        searchResults.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                SearchTrack selected = searchResults.getSelectedValue();
                if (selected != null) {
                    loadTrack(selected);
                }
            }
        });
        searchResults.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    SearchTrack selected = searchResults.getSelectedValue();
                    if (selected != null) {
                        loadTrack(selected);
                    }
                }
            }
        });

        log("Demo started. Search works without token. Stream URLs require token.");
    }

    private void searchTracks() {
        String query = searchField.getText().trim();
        if (query.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Enter a search query.");
            return;
        }

        waveAutoPlay = false;
        searchButton.setEnabled(false);
        statusLabel.setText("Searching...");
        searchModel.clear();
        detailsArea.setText("");
        coverLabel.setIcon(null);
        coverLabel.setText("Loading...");
        currentStreamUrl = null;
        currentCoverUrl = null;
        openStreamButton.setEnabled(false);
        openCoverButton.setEnabled(false);
        playButton.setEnabled(false);
        stopButton.setEnabled(playback != null && playback.isRunning());
        log("Search request: " + query);

        new SwingWorker<List<SearchTrack>, Void>() {
            @Override
            protected List<SearchTrack> doInBackground() throws Exception {
                JSONObject response = Default.search(query, 0, "track", false).get();
                JSONObject result = response.optJSONObject("result");
                if (result == null) {
                    throw new IllegalStateException("Search response does not contain result object: " + response);
                }

                JSONObject tracks = result.optJSONObject("tracks");
                if (tracks == null) {
                    throw new IllegalStateException("Search response does not contain tracks object: " + result);
                }

                JSONArray items = tracks.optJSONArray("results");
                if (items == null) {
                    items = tracks.optJSONArray("items");
                }
                if (items == null) {
                    throw new IllegalStateException("Search response does not contain results array: " + tracks);
                }

                List<SearchTrack> found = new ArrayList<>();
                for (int i = 0; i < items.length(); i++) {
                    JSONObject item = items.getJSONObject(i);
                    JSONArray artistsArray = item.optJSONArray("artists");
                    List<String> artistNames = new ArrayList<>();
                    if (artistsArray != null) {
                        for (int j = 0; j < artistsArray.length(); j++) {
                            artistNames.add(artistsArray.getJSONObject(j).optString("name", "unknown"));
                        }
                    }
                    found.add(new SearchTrack(
                            item.getInt("id"),
                            item.optString("title", "untitled"),
                            artistNames.isEmpty() ? "unknown" : String.join(", ", artistNames)
                    ));
                }
                return found;
            }

            @Override
            protected void done() {
                searchButton.setEnabled(true);
                try {
                    List<SearchTrack> found = get();
                    if (found.isEmpty()) {
                        coverLabel.setText("Nothing found");
                        detailsArea.setText("Search completed, but the API returned an empty track list.");
                        statusLabel.setText("No tracks found");
                        log("Search finished with 0 results.");
                        return;
                    }
                    for (SearchTrack track : found) {
                        searchModel.addElement(track);
                    }
                    searchResults.setSelectedIndex(0);
                    statusLabel.setText("Found " + found.size() + " tracks");
                    log("Search succeeded. Found " + found.size() + " tracks.");
                } catch (InterruptedException | ExecutionException e) {
                    String message = rootMessage(e);
                    coverLabel.setText("Search failed");
                    detailsArea.setText("Search error:\n" + message);
                    statusLabel.setText("Search failed");
                    log("Search failed: " + message);
                }
            }
        }.execute();
    }

    private void loadMyWave() {
        String token = readToken();
        if (token.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Paste a token first — «Моя волна» requires auth.");
            return;
        }

        // Stop anything that was playing before (search track or previous wave).
        waveAutoPlay = false;
        stopPlayback();

        myWaveButton.setEnabled(false);
        searchButton.setEnabled(false);
        statusLabel.setText("Starting «Моя волна»...");
        searchModel.clear();
        detailsArea.setText("");
        coverLabel.setIcon(null);
        coverLabel.setText("Loading wave...");
        currentStreamUrl = null;
        currentCoverUrl = null;
        openStreamButton.setEnabled(false);
        openCoverButton.setEnabled(false);
        playButton.setEnabled(false);
        stopButton.setEnabled(false);
        log("Starting «Моя волна» session...");

        new SwingWorker<MyWave, Void>() {
            @Override
            protected MyWave doInBackground() throws Exception {
                Token.setToken(token);
                Token.initUserId().get();
                return MyWave.start().get();
            }

            @Override
            protected void done() {
                myWaveButton.setEnabled(true);
                searchButton.setEnabled(true);
                try {
                    activeWave = get();
                    lastWaveTrackId = null;
                    waveAutoPlay = true;
                    log("Wave session started: batchId=" + activeWave.getBatchId()
                            + ", tracks in batch=" + activeWave.remainingInBatch());
                    advanceWave();
                } catch (InterruptedException | ExecutionException e) {
                    String message = rootMessage(e);
                    coverLabel.setText("Wave failed");
                    detailsArea.setText("«Моя волна» start failed:\n" + message);
                    statusLabel.setText("Wave start failed");
                    log("Wave start failed: " + message);
                    waveAutoPlay = false;
                }
            }
        }.execute();
    }

    private void advanceWave() {
        MyWave wave = activeWave;
        if (wave == null || !waveAutoPlay) {
            return;
        }

        statusLabel.setText("«Моя волна»: resolving next track...");
        log("Wave: resolving next track (remaining in batch=" + wave.remainingInBatch() + ")");

        new SwingWorker<WaveStep, Void>() {
            @Override
            protected WaveStep doInBackground() throws Exception {
                Track track = wave.nextTrack().get();
                if (track == null) {
                    return null;
                }
                track.getInformation().get();

                // Fire trackStarted feedback before we actually start the audio stream.
                try {
                    wave.trackStarted(track.getId()).get();
                } catch (Exception ex) {
                    log("trackStarted feedback failed: " + rootMessage(ex));
                }

                String mp3 = track.getMp3Link().get();
                String coverUrl = track.getCover() != null
                        ? track.getCover().getURL("300x300").toString()
                        : null;
                ImageIcon icon = null;
                if (coverUrl != null) {
                    try {
                        Image image = ImageIO.read(new URL(coverUrl));
                        if (image != null) {
                            icon = new ImageIcon(image.getScaledInstance(300, 300, Image.SCALE_SMOOTH));
                        }
                    } catch (Exception ignored) {}
                }

                List<String> artistNames = new ArrayList<>();
                if (track.getArtists() != null) {
                    for (int i = 0; i < track.getArtists().size(); i++) {
                        artistNames.add("artist#" + track.getArtists().get(i).getId());
                    }
                }

                StringBuilder details = new StringBuilder();
                details.append("«Моя волна» — NOW PLAYING\n");
                details.append("Title: ").append(track.getTitle()).append("\n");
                details.append("Artists: ").append(artistNames.isEmpty() ? "?" : String.join(", ", artistNames)).append("\n");
                details.append("Track ID: ").append(track.getId()).append("\n");
                details.append("Duration: ").append(formatDuration(track.getDurationMs())).append("\n");
                details.append("Batch: ").append(wave.getBatchId()).append("\n");
                details.append("Remaining in batch after this: ").append(wave.remainingInBatch()).append("\n");
                details.append("Cover URL: ").append(coverUrl == null ? "n/a" : coverUrl).append("\n");
                details.append("Stream URL: ").append(mp3).append("\n");

                return new WaveStep(track, mp3, coverUrl, icon, details.toString());
            }

            @Override
            protected void done() {
                if (!waveAutoPlay) {
                    return;
                }
                try {
                    WaveStep step = get();
                    if (step == null) {
                        log("Wave returned no track — stopping auto-play.");
                        statusLabel.setText("Wave ended");
                        waveAutoPlay = false;
                        return;
                    }

                    currentStreamUrl = step.mp3Url;
                    currentCoverUrl = step.coverUrl;
                    coverLabel.setIcon(step.icon);
                    coverLabel.setText(step.icon == null ? "No cover" : "");
                    detailsArea.setText(step.details);
                    openCoverButton.setEnabled(step.coverUrl != null);
                    openStreamButton.setEnabled(step.mp3Url != null);
                    lastWaveTrackId = step.track.getId();

                    playWaveTrack(step.track, step.mp3Url);
                } catch (InterruptedException | ExecutionException e) {
                    String message = rootMessage(e);
                    log("Wave advance failed: " + message);
                    statusLabel.setText("Wave advance failed");
                    detailsArea.setText("Wave advance failed:\n" + message);
                    waveAutoPlay = false;
                }
            }
        }.execute();
    }

    private void playWaveTrack(Track track, String mp3Url) {
        StreamPlayback newPlayback = new StreamPlayback(mp3Url);
        playback = newPlayback;
        playButton.setEnabled(false);
        stopButton.setEnabled(true);
        statusLabel.setText("Wave: " + track.getTitle());

        long startedAt = System.currentTimeMillis();
        log("Wave play: " + track.getTitle() + " (" + track.getId() + ")");

        Thread playbackThread = new Thread(() -> {
            Throwable playError = null;
            try {
                newPlayback.play();
            } catch (Exception e) {
                playError = e;
            }

            double playedSeconds = (System.currentTimeMillis() - startedAt) / 1000.0;
            MyWave wave = activeWave;
            if (wave != null) {
                try {
                    wave.trackFinished(track.getId(), playedSeconds).get();
                } catch (Exception ex) {
                    log("trackFinished feedback failed: " + rootMessage(ex));
                }
            }

            final Throwable finalError = playError;
            SwingUtilities.invokeLater(() -> {
                if (playback == newPlayback) {
                    playback = null;
                }
                if (finalError != null) {
                    log("Wave playback failed: " + rootMessage(finalError));
                    statusLabel.setText("Wave playback failed");
                    waveAutoPlay = false;
                    playButton.setEnabled(currentStreamUrl != null);
                    stopButton.setEnabled(false);
                    return;
                }
                log("Wave track finished: " + track.getId() + " (played " + String.format("%.1f", playedSeconds) + "s)");
                if (waveAutoPlay) {
                    advanceWave();
                } else {
                    playButton.setEnabled(currentStreamUrl != null);
                    stopButton.setEnabled(false);
                    statusLabel.setText("Wave stopped");
                }
            });
        }, "yandex-wave-player");
        playbackThread.setDaemon(true);
        playbackThread.start();
    }

    private void checkToken() {
        String token = readToken();
        if (token.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Paste a token first.");
            return;
        }

        checkTokenButton.setEnabled(false);
        statusLabel.setText("Checking token...");
        log("Checking token...");

        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() throws Exception {
                Token.setToken(token);
                return Token.initUserId().get();
            }

            @Override
            protected void done() {
                checkTokenButton.setEnabled(true);
                try {
                    Integer userId = get();
                    statusLabel.setText("Token OK");
                    detailsArea.setText("Token is valid.\nUser ID: " + userId);
                    log("Token is valid. User ID: " + userId);
                } catch (InterruptedException | ExecutionException e) {
                    String message = rootMessage(e);
                    statusLabel.setText("Token check failed");
                    detailsArea.setText("Token check failed:\n" + message);
                    log("Token check failed: " + message);
                }
            }
        }.execute();
    }

    private void clearToken() {
        tokenField.setText("");
        Token.clear();
        stopPlayback();
        log("Token cleared in UI and library state.");
        statusLabel.setText("Token cleared");
    }

    private void loadTrack(SearchTrack selected) {
        waveAutoPlay = false;
        statusLabel.setText("Loading track " + selected.getId() + "...");
        detailsArea.setText("");
        coverLabel.setIcon(null);
        coverLabel.setText("Loading cover...");
        currentStreamUrl = null;
        currentCoverUrl = null;
        openStreamButton.setEnabled(false);
        openCoverButton.setEnabled(false);
        playButton.setEnabled(false);
        stopButton.setEnabled(playback != null && playback.isRunning());
        log("Loading track: " + selected);

        new SwingWorker<LoadedTrack, Void>() {
            @Override
            protected LoadedTrack doInBackground() throws Exception {
                String token = readToken();
                if (!token.isEmpty()) {
                    Token.setToken(token);
                } else {
                    Token.clear();
                }

                Track track = new Track(selected.getId());
                track.getInformation().get();

                String coverUrl = track.getCover() != null ? track.getCover().getURL("300x300").toString() : null;
                String mp3Url = null;
                String streamError = null;
                if (!token.isEmpty()) {
                    try {
                        Token.initUserId().get();
                        mp3Url = track.getMp3Link().get();
                    } catch (Exception e) {
                        streamError = rootMessage(e);
                    }
                }

                ImageIcon icon = null;
                if (coverUrl != null) {
                    Image image = ImageIO.read(new URL(coverUrl));
                    if (image != null) {
                        icon = new ImageIcon(image.getScaledInstance(300, 300, Image.SCALE_SMOOTH));
                    }
                }

                StringBuilder details = new StringBuilder();
                details.append("Title: ").append(track.getTitle()).append("\n");
                details.append("Artists: ").append(selected.getArtists()).append("\n");
                details.append("Track ID: ").append(track.getId()).append("\n");
                details.append("Duration: ").append(formatDuration(track.getDurationMs())).append("\n");
                details.append("Available: ").append(track.getAvailable()).append("\n");
                details.append("Lyrics: ").append(track.getLyricsAvailable()).append("\n");
                details.append("Cover URL: ").append(coverUrl == null ? "not available" : coverUrl).append("\n");
                if (mp3Url != null) {
                    details.append("Stream URL: ").append(mp3Url).append("\n");
                } else if (token.isEmpty()) {
                    details.append("Stream URL: token required\n");
                } else {
                    details.append("Stream URL error: ").append(streamError).append("\n");
                }

                return new LoadedTrack(icon, details.toString(), coverUrl, mp3Url, streamError);
            }

            @Override
            protected void done() {
                try {
                    LoadedTrack loadedTrack = get();
                    coverLabel.setText(loadedTrack.getIcon() == null ? "No cover" : "");
                    coverLabel.setIcon(loadedTrack.getIcon());
                    detailsArea.setText(loadedTrack.getDetails());
                    currentCoverUrl = loadedTrack.getCoverUrl();
                    currentStreamUrl = loadedTrack.getStreamUrl();
                    openCoverButton.setEnabled(currentCoverUrl != null);
                    openStreamButton.setEnabled(currentStreamUrl != null);
                    playButton.setEnabled(currentStreamUrl != null);
                    stopButton.setEnabled(playback != null && playback.isRunning());
                    statusLabel.setText("Track loaded");
                    if (loadedTrack.getStreamError() != null) {
                        log("Track loaded, but stream URL failed: " + loadedTrack.getStreamError());
                    } else {
                        log("Track loaded successfully.");
                    }
                } catch (InterruptedException | ExecutionException e) {
                    String message = rootMessage(e);
                    coverLabel.setText("Load failed");
                    statusLabel.setText("Track load failed");
                    detailsArea.setText("Track load failed:\n" + message);
                    log("Track load failed: " + message);
                }
            }
        }.execute();
    }

    private void openUrl(String url) {
        if (url == null || url.isBlank()) {
            return;
        }
        try {
            Desktop.getDesktop().browse(URI.create(url));
            log("Opened URL: " + url);
        } catch (Exception e) {
            String message = rootMessage(e);
            log("Cannot open URL: " + message);
            JOptionPane.showMessageDialog(this, "Cannot open URL: " + message);
        }
    }

    private void playCurrentTrack() {
        if (currentStreamUrl == null || currentStreamUrl.isBlank()) {
            JOptionPane.showMessageDialog(this, "No stream URL available for this track.");
            return;
        }

        stopPlayback();

        StreamPlayback newPlayback = new StreamPlayback(currentStreamUrl);
        playback = newPlayback;
        playButton.setEnabled(false);
        stopButton.setEnabled(true);
        statusLabel.setText("Starting playback...");
        log("Starting playback: " + currentStreamUrl);

        Thread playbackThread = new Thread(() -> {
            try {
                newPlayback.play();
                SwingUtilities.invokeLater(() -> {
                    if (playback == newPlayback) {
                        playButton.setEnabled(currentStreamUrl != null);
                        stopButton.setEnabled(false);
                        statusLabel.setText("Playback finished");
                    }
                });
                log("Playback finished.");
            } catch (Exception e) {
                String message = rootMessage(e);
                SwingUtilities.invokeLater(() -> {
                    if (playback == newPlayback) {
                        playButton.setEnabled(currentStreamUrl != null);
                        stopButton.setEnabled(false);
                        statusLabel.setText("Playback failed");
                    }
                });
                log("Playback failed: " + message);
            } finally {
                if (playback == newPlayback) {
                    playback = null;
                }
            }
        }, "yandex-demo-player");
        playbackThread.setDaemon(true);
        playbackThread.start();
    }

    private void stopPlayback() {
        waveAutoPlay = false;
        StreamPlayback currentPlayback = playback;
        if (currentPlayback != null) {
            currentPlayback.stop();
            playback = null;
            log("Playback stopped.");
        }
        playButton.setEnabled(currentStreamUrl != null);
        stopButton.setEnabled(false);
    }

    private String readToken() {
        return new String(tokenField.getPassword()).trim();
    }

    private void log(String message) {
        logArea.append(message + "\n");
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    private static String formatDuration(Integer durationMs) {
        if (durationMs == null) {
            return "unknown";
        }
        int totalSeconds = durationMs / 1000;
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        return String.format("%d:%02d", minutes, seconds);
    }

    private static String rootMessage(Throwable throwable) {
        Throwable cursor = throwable;
        while (cursor.getCause() != null) {
            cursor = cursor.getCause();
        }
        return cursor.getMessage() == null ? cursor.getClass().getSimpleName() : cursor.getMessage();
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}

        SwingUtilities.invokeLater(() -> new SimplePlayerDemo().setVisible(true));
    }

    private static final class SearchTrack {
        private final int id;
        private final String title;
        private final String artists;

        private SearchTrack(int id, String title, String artists) {
            this.id = id;
            this.title = title;
            this.artists = artists;
        }

        private int getId() {
            return id;
        }

        private String getArtists() {
            return artists;
        }

        @Override
        public String toString() {
            return title + " - " + artists + " (" + id + ")";
        }
    }

    private static final class LoadedTrack {
        private final ImageIcon icon;
        private final String details;
        private final String coverUrl;
        private final String streamUrl;
        private final String streamError;

        private LoadedTrack(ImageIcon icon, String details, String coverUrl, String streamUrl, String streamError) {
            this.icon = icon;
            this.details = details;
            this.coverUrl = coverUrl;
            this.streamUrl = streamUrl;
            this.streamError = streamError;
        }

        private ImageIcon getIcon() {
            return icon;
        }

        private String getDetails() {
            return details;
        }

        private String getCoverUrl() {
            return coverUrl;
        }

        private String getStreamUrl() {
            return streamUrl;
        }

        private String getStreamError() {
            return streamError;
        }
    }

    private static final class WaveStep {
        private final Track track;
        private final String mp3Url;
        private final String coverUrl;
        private final ImageIcon icon;
        private final String details;

        private WaveStep(Track track, String mp3Url, String coverUrl, ImageIcon icon, String details) {
            this.track = track;
            this.mp3Url = mp3Url;
            this.coverUrl = coverUrl;
            this.icon = icon;
            this.details = details;
        }
    }

    private static final class StreamPlayback {
        private final String url;
        private volatile AdvancedPlayer player;
        private volatile InputStream inputStream;
        private volatile boolean running;

        private StreamPlayback(String url) {
            this.url = url;
        }

        private void play() throws Exception {
            URLConnection connection = new URL(url).openConnection();
            connection.setRequestProperty("User-Agent", "YandexMusicLib-Demo/0.1");
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(15_000);

            try (InputStream sourceStream = connection.getInputStream();
                 BufferedInputStream bufferedInputStream = new BufferedInputStream(sourceStream)) {
                inputStream = bufferedInputStream;
                player = new AdvancedPlayer(bufferedInputStream);
                running = true;
                player.play();
            } finally {
                running = false;
                player = null;
                inputStream = null;
            }
        }

        private void stop() {
            running = false;
            AdvancedPlayer currentPlayer = player;
            if (currentPlayer != null) {
                currentPlayer.close();
            }
            InputStream currentInputStream = inputStream;
            if (currentInputStream != null) {
                try {
                    currentInputStream.close();
                } catch (Exception ignored) {}
            }
        }

        private boolean isRunning() {
            return running;
        }
    }
}
