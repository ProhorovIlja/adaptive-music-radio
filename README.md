# Adaptive Music Radio + GTA VI Radio

Independent experimental add-on patches for Morphe YouTube Music. Both are optional and disabled by default.

**Source development only. No verified MPP release.** Earlier ranking-core revision passed 33 offline assertions; this development round independently compiled and passed 30 additional link-validation and credit-matching assertions. The latest whole core has not been rerun. Android/Gradle compilation, patch application, actual YouTube Music playback, live services and device interoperability have not been verified.

## Latest development round

- Share a YouTube Music song to Adaptive Music Radio, or paste its link; the receiver validates the ID and waits for explicit user action before requesting anything.
- Optional wider native radio pool, Last.fm, and public ListenBrainz recommendations with duration-checked MusicBrainz metadata. Provider matches are provisional; no signed-in YouTube history access.
- Local avoidance of the last 75 song IDs handed to the native player (not verified listening history), plus resettable explicit preferences.
- GTA: search all credited songs across stations and guest sets; refresh manually; remember reviewed native matches; play remembered station batches; launch remembered-station-only or station-plus-discovery adaptive queues.
- Both patch declarations remain experimental. No new workflows or automated release.

## Adaptive Music Radio

An experimental Settings entry for a manually started radio builder:
- choose a seed song using exact artist/title matching, a validated shared link or a remembered station song;
- ingest a page of YouTube Music's public native radio results through Morphe's existing web-music extension;
- optionally augment with Last.fm similar songs using a user-supplied, session-only API key, or public ListenBrainz recommendations with MusicBrainz metadata;
- rank candidates with Balanced, Familiar, Discovery, remembered-station-only or station-plus-discovery mode, source fusion, local explicit preference feedback, version-aware deduplication and artist diversity;
- review a ranked queue of up to 25 individual song IDs (including the seed), then open the temporary native queue.

Local preferences are separate from native account likes. The normal player is responsible for playing songs, saving to playlists, library, likes and any features available to the user's account. No account credentials are read or written by this add-on. Continuous enhancement of the existing native radio queue, playback-history capture, native likes/skips integration, signed-in personalized radio, Spotify/Apple/Deezer/TIDAL recommendation APIs and audio-model generation are **not implemented**. Native search and public radio requests are experimental dependencies, not stable official APIs.

## GTA VI Radio

A separate Settings entry: 26 directory entries (22 music/unlockable stations, two talk stations, two soundtrack entries), 22 community station playlist links and four public fan-mix links. The [credits dataset](https://gta6radio.live/data) contains 833 song credits (Rockstar's credits as original source). Browse, filter, resolve individual credited songs, favorite stations, save native playlists, build native station batches of up to 25 credited songs, review unmatched/ambiguous results, or launch Adaptive Music Radio from a selected GTA song. All matching is provisional; source credits do not establish native availability or exact recording masters. Whole community-station playlist import requires Morphe's separate `Open other music player links` patch.

See [GTA-RADIO.md](GTA-RADIO.md) for sources and [RADIO-INTEGRATION.md](RADIO-INTEGRATION.md) for implementation and verification.

## Manual development

See [TEST-RESULTS.md](TEST-RESULTS.md) for portable Java tests. [DEVELOPMENT.md](DEVELOPMENT.md) contains earlier architecture notes. The template's Gradle and Morphe dependencies require a development environment with network and Android tooling. Do not expect installation from Manager until a verified release exists.

No new workflows, scheduled jobs, polling or automatic releases. Commits from this work use `[skip ci]`.

GNU GPL v3.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
