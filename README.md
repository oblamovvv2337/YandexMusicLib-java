[![](https://jitpack.io/v/Ktilis/YandexMusicLib.svg)](https://jitpack.io/#Ktilis/YandexMusicLib)

# YandexMusicLib

**Kotlin v2** — Unofficial Yandex Music API library.

This is the second version of the library, fully rewritten in **Kotlin** using coroutines.

It is a lightweight wrapper around Yandex Music endpoints. Search tracks, fetch metadata, resolve covers, playlists, account methods, direct stream links, and full "Моя волна" (My Wave) + Rotor radio support.

Forked originally from [YandexMusicApi](https://gitlab.com/KirMozor/YandexMusicApi).

> **Note:** The Java version lives in the `main` branch (v1). This is the Kotlin/coroutines version (v2). Use the appropriate branch or tag for your language preference.

## Status

This library is not an official Yandex SDK.

What that means in practice:

- API behavior can change without notice.
- Some endpoints may break when Yandex changes backend responses.
- The old password-based token method is deprecated and should not be used.
- For client apps, use this library as an integration layer, not as a security boundary.

## Features

- Track search (including best match suggest)
- Full track / artist / album metadata
- Cover + ogImage URL helpers
- Direct MP3 (legacy) + modern stream link resolution (multiple codecs/bitrates)
- Playlists (user + public)
- Account (likes, dislikes, settings, experiments, promo)
- Full Rotor stations + **"Моя волна"** (My Wave) with complete feedback protocol (radioStarted, trackStarted, trackFinished, skip, like, dislike)
- Settings for radio (moodEnergy, diversity, language)
- No Spring / Lombok / heavy runtime dependencies (only OkHttp + coroutines + org.json)

## Installation

### Gradle (Kotlin DSL)

```kotlin
repositories {
    maven { url = uri("https://jitpack.io") }
}

dependencies {
    implementation("com.github.Ktilis:YandexMusicLib:2.0.0-alpha") // or latest tag on the kotlin branch
}
```

### Gradle (Groovy)

```gradle
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.Ktilis:YandexMusicLib:2.0.0-alpha'
}
```

## Requirements

- Java 17+ (bytecode target 17)
- Kotlin + coroutines (the library brings `kotlinx-coroutines-core`)
- Network access to Yandex Music endpoints
- Valid Yandex Music OAuth token for stream URLs and authenticated methods (likes, My Wave, etc.)

## Token setup

Do not use the deprecated password method in production.

Use an OAuth token:

1. Open: [https://oauth.yandex.ru/authorize?response_type=token&client_id=23cabbbdc6cd418abb4b39c32c41195d](https://oauth.yandex.ru/authorize?response_type=token&client_id=23cabbbdc6cd418abb4b39c32c41195d)
2. Sign in.
3. Copy the `access_token` value.

```kotlin
Token.setToken("your_oauth_token")
Token.initUserId()   // suspend function - call from a coroutine
```

## Quick start (Kotlin + Coroutines)

All heavy methods are `suspend` functions. Use `runBlocking` for simple scripts / main, or call from your existing `CoroutineScope`.

```kotlin
import kotlinx.coroutines.runBlocking
import ru.oblamovvv.yandexmusiclib.*

fun main() = runBlocking {
    Token.setToken("OAUTH_TOKEN_HERE")
    Token.initUserId()

    // Search
    val search = Default.search("Группировка", page = 0, typeSearch = "track")
    println(search.toString(2))

    // Load track + metadata
    val track = Track(114440636)
    track.getInformation()
    println("${track.title} — ${track.artists.joinToString { it.name ?: "?" }}")

    val cover = track.cover?.getURL("300x300")
    println("Cover: $cover")

    // Direct MP3 link (legacy path)
    val mp3 = track.getMp3Link()
    println("MP3: $mp3")

    // Modern stream options (recommended)
    val streams = track.getStreamLinks()
    streams.forEach { println("${it.codec} ${it.bitrateInKbps}kbps → ${it.downloadInfoUrl}") }
}
```

### «Моя волна» (My Wave)

```kotlin
import kotlinx.coroutines.runBlocking
import ru.oblamovvv.yandexmusiclib.*

fun main() = runBlocking {
    Token.setToken("OAUTH_TOKEN_HERE")
    Token.initUserId()

    val wave = MyWave.start()

    for (track in wave.getCurrentTracks()) {
        track.getInformation()
        println("Now playing: ${track.title}")

        wave.trackStarted(track.id)
        // ... actually play audio here ...
        val played = (track.durationMs ?: 180_000) / 1000.0
        wave.trackFinished(track.id, played)
    }

    // Ask for next batch (pass last played id)
    val last = wave.getCurrentTracks().lastOrNull()?.id
    wave.next(last)

    // Or use the convenient iterator that auto-fetches batches:
    // val nextTrack = wave.nextTrack()
}
```

Feedback methods:

| Method                        | Meaning                     |
|-------------------------------|-----------------------------|
| `trackStarted(id)`            | started playback            |
| `trackFinished(id, seconds)`  | finished / almost finished  |
| `skip(id, seconds)`           | user skipped                |
| `like(id)` / `dislike(id)`    | user feedback + library like|

Tune My Wave / Rotor:

```kotlin
MyWave.setSettings(moodEnergy = "active", diversity = "diverse", language = "any")
```

## Main API

- `Token`
- `Default` (search, chart, feed, genres, landing)
- `Track`, `Artist`, `Album`
- `Playlist`, `Account`
- `Rotor` + `Rotor.Station`
- `MyWave` (recommended high-level radio API)
- `Cover`, `Link`, `RequestUtils`

All network / heavy work is `suspend`. Raw `JSONObject` responses are still returned for flexibility (same philosophy as v1).

## Known limitations (same as v1)

- Many endpoints still return raw JSON (you decide how to model it).
- The library performs network on the IO dispatcher internally.
- Yandex can change responses at any time.

## Notes

- No more Spring `@Async` / `CompletableFuture` — pure `kotlinx.coroutines`.
- Much lighter runtime (no Lombok, no spring-context, no jlayer).
- For Minecraft/Fabric or other environments: call from appropriate thread / scope and cache covers.

## License

See [`LICENSE`](LICENSE).

---

**This is the Kotlin v2 rewrite.** The original Java implementation remains available in the repository history / main branch for reference.
