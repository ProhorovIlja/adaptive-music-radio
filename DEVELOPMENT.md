# Adaptive Music Radio — development status

Independent research project for YouTube Music / Morphe. **Not an installable patch yet.** The portable Java recommendation and transaction core is implemented; Android bytecode integration, native track resolution, persistent feedback and APK verification are not implemented. ProviderCatalog implements Last.fm and ListenBrainz request/response contracts, and AndroidJsonTransport implements bounded HTTPS JSON requests; live service and SDK tests remain outstanding. No release or workflow has been initiated.

## Build and test the core manually

From the repository root with JDK 17 or newer:

```sh
mkdir -p out
javac --release 8 -d out core/src/main/java/radio/adaptive/*.java core/src/test/java/radio/adaptive/*.java
java -cp out radio.adaptive.AdaptiveRadioTest
java -cp out radio.adaptive.ProviderCatalogTest
```

## Recommendation architecture

1. The native radio seed and native upcoming songs are the starting point. For every explicit radio session, collect provider candidates on demand. No recurring polling.
2. Last.fm track.getSimilar and ListenBrainz recording recommendations are priority optional providers. MusicBrainz identifies recordings (MBID/ISRC); it is not itself a similarity model. Audio embeddings are optional and must be obtained from authorized audio/features. Spotify, Apple Music, Deezer and TIDAL are optional authorized providers only; no embedded API credentials.
3. Resolve metadata to a native playable video ID before ranking. Strict artist/title/version/duration matching, recording IDs and conservative confidence thresholds prevent wrong recordings. Do not equate an external platform ID with a YouTube video ID. Missing metadata means fail closed, not invent it.
4. Fuse provider evidence using one vote per source, weighted reciprocal-rank and similarity. Separate seed similarity, transition continuity, local preference and exploration. Soft artist repetition penalties; hard duplicate and dislike exclusions. Missing embeddings fall back to relevance.
5. The profile uses bounded local Bayesian-style affinity with event decay. Explicit dislikes exclude a track until liked. Actual playback events need wiring and debouncing; do not treat buffering or interruptions as skips.
6. Only explicit RD radio playlist identifiers are eligible initially. Disabled by default. No ordinary playlist changes, no queue replacement, no removal, no playback interruption. Append at most five verified tracks via a native owner-executor transaction, with generation and request token checks. If native atomic validation is not possible, do not append.
7. Test availability, version matching, stale sessions, playback, queue ownership and compatibility before any MPP release. Benchmark against native radio with user-consented evaluation: skip rate, completed tracks, repeated artists, novelty, resolution precision, latency and error rate. No superiority claim until evaluated.

See [TEST-RESULTS.md](TEST-RESULTS.md) for the manually verified 25 assertions.

## Upstream integration findings

Pinned research reference: Morphe main commit 38d767448dfaec76a5d4d8ef1a007f958bdcb8d9 (2026-12-14). The current queue ABI differs from the original PR, so do not build from the PR alone.

- [Queue likes filter PR 4929](https://github.com/MorpheApp/morphe-patches/pull/4929): QueueEnqueueFingerprint, QueueStorageAbi, native queue executor, lane items, manual enqueue hook, playlist ID and video ID hooks.
- [Music links PR 5978](https://github.com/MorpheApp/morphe-patches/pull/5978): QueueAddEndpoints.videoAtEnd, MusicLinksQueue.CommandResolver and serialized QueueAddEndpoint command construction. The endpoint only appends; immediate next-track replacement is not established.
- The upstream helper symbols are internal to the Morphe patch build. Do not pretend that arbitrary third-party MPPs can import those Kotlin symbols. Investigate an upstream-compatible source overlay first, then isolate independent patch dependencies. Inspect the exact upstream revision and APK version before implementing fingerprints.
- Native queue operations must execute on the correct native queue executor / main thread as applicable. A command resolver is asynchronous; merely dispatching a command does not prove a successful insertion. Confirm completion and generation before subsequent changes. Preserve all manual items and the current song.
- Avoid enabling competing queue-mutating patches until interoperability tests pass (Queue likes filter, No automatic mix, Jam queue sharing, etc.).

## Provider references

- https://www.last.fm/api/show/track.getSimilar
- https://listenbrainz.readthedocs.io/en/latest/users/api/recommendation.html
- https://musicbrainz.org/doc/MusicBrainz_API
- https://github.com/metabrainz/troi-recommendation-playground
- https://github.com/NeptuneHub/AudioMuse-AI
- https://developer.spotify.com/documentation/web-api
- https://developer.apple.com/documentation/applemusicapi

Last.fm and ListenBrainz have request/response adapters. Other network providers are presently interfaces/data inputs only. No account data is collected or transferred by this core. No automatic workflow changes, no scheduled jobs, no credentials. Keep the existing GPL-3.0 license and upstream notices for any reused upstream code.
