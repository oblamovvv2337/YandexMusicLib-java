[![](https://jitpack.io/v/Ktilis/YandexMusicLib.svg)](https://jitpack.io/#Ktilis/YandexMusicLib)

# YandexMusicLib

Unofficial Yandex Music API library for Java.

This project is a lightweight Java wrapper around Yandex Music endpoints. It can search tracks, fetch metadata, resolve covers, work with playlists, and obtain direct stream links for authenticated users.

Forked from [YandexMusicApi](https://gitlab.com/KirMozor/YandexMusicApi).

## Status

This library is not an official Yandex SDK.

What that means in practice:

- API behavior can change without notice.
- Some endpoints may break when Yandex changes backend responses.
- The old password-based token method is deprecated and should not be used.
- For client apps, use this library as an integration layer, not as a security boundary.

## Features

- Track search
- Track metadata
- Cover URL generation
- Direct MP3 stream URL resolution
- Artist and album lookup
- Playlist endpoints
- Account endpoints for authenticated users
- Radio ("Моя волна" / My Wave) with feedback, paging, and settings
- Simple Swing demo player for manual testing

## Installation

### Gradle

```gradle
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.Ktilis:YandexMusicLib:0.1.6.0'
}
```

### Maven

```xml
<repositories>
    <repository>
        <id>jitpack.io</id>
        <url>https://jitpack.io</url>
    </repository>
</repositories>

<dependency>
    <groupId>com.github.Ktilis</groupId>
    <artifactId>YandexMusicLib</artifactId>
    <version>0.1.6.0</version>
</dependency>
```

## Requirements

- Java 11+
- Network access to Yandex Music endpoints
- Valid Yandex Music OAuth token for stream URLs and account methods

## Token setup

Do not use `Token.getTokenWithPassword(...)`.

Use an OAuth token instead:

1. Open:
   [https://oauth.yandex.ru/authorize?response_type=token&client_id=23cabbbdc6cd418abb4b39c32c41195d](https://oauth.yandex.ru/authorize?response_type=token&client_id=23cabbbdc6cd418abb4b39c32c41195d)
2. Sign in to Yandex.
3. Copy the value after `access_token=` from the redirect URL.

Initialize the library like this:

```java
Token.setToken("your_oauth_token");
Token.initUserId().get();
```

## Quick start

### Search tracks

```java
import org.json.JSONArray;
import org.json.JSONObject;
import org.ktilis.yandexmusiclib.Default;

JSONObject response = Default.search("Город.fm", 0, "track", false).get();
JSONArray tracks = response
        .getJSONObject("result")
        .getJSONObject("tracks")
        .getJSONArray("results");

System.out.println(tracks.getJSONObject(0).getString("title"));
```

### Load track metadata

```java
import org.ktilis.yandexmusiclib.Track;

Track track = new Track(114440636);
track.getInformation().get();

System.out.println(track.getTitle());
System.out.println(track.getDurationMs());
System.out.println(track.getAvailable());
```

### Get track cover

```java
import org.ktilis.yandexmusiclib.Track;

Track track = new Track(114440636);
track.getInformation().get();

String coverUrl = track.getCover().getURL("300x300").toString();
System.out.println(coverUrl);
```

### Get direct MP3 stream URL

```java
import org.ktilis.yandexmusiclib.Token;
import org.ktilis.yandexmusiclib.Track;

Token.setToken("your_oauth_token");
Token.initUserId().get();

Track track = new Track(114440636);
String mp3Url = track.getMp3Link().get();

System.out.println(mp3Url);
```

### «Моя волна» (My Wave) radio

```java
import ru.oblamovvv.yandexmusiclib.MyWave;
import ru.oblamovvv.yandexmusiclib.Token;
import ru.oblamovvv.yandexmusiclib.Track;

Token.setToken("your_oauth_token");
Token.initUserId().get();

// Start the station: sends radioStarted + fetches the first batch.
MyWave wave = MyWave.start().get();

for (Track track : wave.getCurrentTracks()) {
    track.getInformation().get();

    wave.trackStarted(track.getId()).get();
    // ... play the track here ...
    double playedSeconds = track.getDurationMs() / 1000.0;
    wave.trackFinished(track.getId(), playedSeconds).get();
}

// Request the next batch, passing the id of the last played track so Yandex
// can take it into account when shaping the queue.
int lastId = wave.getCurrentTracks().get(wave.getCurrentTracks().size() - 1).getId();
wave.next(lastId).get();
```

Feedback helpers mirror the Yandex web client:

| Method                                       | Meaning                                  |
|----------------------------------------------|------------------------------------------|
| `wave.trackStarted(trackId)`                 | track playback started                   |
| `wave.trackFinished(trackId, playedSeconds)` | track played until the end               |
| `wave.skip(trackId, playedSeconds)`          | user skipped the track                   |
| `wave.like(trackId)`                         | user liked the track (also likes in lib) |
| `wave.dislike(trackId)`                      | user disliked the track                  |

Tune the station:

```java
// moodEnergy: all | fun | active | calm | sad
// diversity:  default | diverse | discover | popular
// language:   any | russian | not-russian
MyWave.setSettings("active", "diverse", "any").get();
```

## Demo player

A basic Swing demo is included for manual testing:

[`src/main/java/org/ktilis/yandexmusiclib/demo/SimplePlayerDemo.java`](src/main/java/org/ktilis/yandexmusiclib/demo/SimplePlayerDemo.java)

It can:

- validate a token
- search tracks
- load «Моя волна» batches (requires token)
- display cover art
- show metadata
- resolve a direct stream URL
- play the stream inside the demo
- show detailed logs and error messages

Run this class:

```text
org.ktilis.yandexmusiclib.demo.SimplePlayerDemo
```

Suggested test flow:

1. Start the demo.
2. Paste your token.
3. Click `Check Token`.
4. Search for a track.
5. Select a result.
6. Click `Play`.

## Main API surface

Core classes:

- `Token`
- `Default`
- `Track`
- `Artist`
- `Album`
- `Playlist`
- `Account`
- `Rotor`
- `MyWave`

Network layer:

- `NetworkManager`

Demo:

- `org.ktilis.yandexmusiclib.demo.SimplePlayerDemo`

## Known limitations

- The library still uses raw JSON objects instead of a typed client model.
- Async methods often wrap blocking calls and are not optimized for high-load server use.
- API compatibility depends on current Yandex backend behavior.
- Some endpoints require a token even when metadata does not.
- This library is acceptable for tools, experiments, mods, and prototypes; for production apps you should isolate it behind your own service layer.

## Notes for Minecraft / Fabric usage

If you are integrating this into a client mod:

- do not run API calls on the render thread
- keep token storage outside source code
- treat stream playback as a separate subsystem
- cache cover images locally if you render them often

## License

See [`LICENSE`](LICENSE).
