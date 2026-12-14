# Radio integration and compatibility

Development snapshot: 2026-12-14. Upstream reference MorpheApp/morphe-patches main 38d767448dfaec76a5d4d8ef1a007f958bdcb8d9; all supported app versions are still experimental for this repository.

## What is connected

Both optional patches register private Android activities, accessible via the host Settings XML. They share one extension bundle. There is no separate audio player, injected account API, credential extraction, audio download, ad/premium entitlement override, recurring refresh, or automatic queue mutation. Every lookup is requested explicitly by the user. The app builds native URLs using song IDs; queue creation is a separate user action, and opening playback requires confirmation.

Adaptive Music Radio: choose seed artist/title; resolve exact metadata using Morphe's existing public WebRequests extension when present; request one music-radio page; optionally fetch Last.fm similar songs; rank up to 24 candidates and open a temporary playlist with the seed. Local preference feedback uses a bounded device-local record and is not the native Like button. Recent-history and station membership policies are available in the portable core but not fed by native listening-history hooks. The radio builder does not replace YouTube Music's existing automatic radio algorithm or generate a continuous custom queue.

GTA VI Radio: browse credits by station; use native lookup per song; build batches of up to 25; preserve credit order or shuffle; review ambiguous/unresolved songs; open adaptive radio from a selected GTA song. A complete station can be browsed in batches. The community station-playlist import can be used separately, if the Morphe music-links patch is installed. No claim that every credited recording exists in YouTube Music. Metadata matches and public video IDs are not authoritative proof of playable regional availability or the exact master. Mixes with DJ speech are independent public uploads, not individual tracks.

## Compatibility and failure behavior

Native playback uses explicit package-scoped intents. No app-account writes are issued by the patch. Liked Songs, Save to playlist, library, background play, queue and audio quality are controlled by the original host app and account entitlements. In the native player, liking a real song can add that song to Liked Songs; liking an hour-long radio upload cannot like each underlying song. Never auto-like or bulk-save tracks. Temporary queues are not guaranteed permanent user playlists.

The current native search adapter calls Morphe's existing WebRequests API by reflection, validates the HTTPS music endpoint, handles unavailable/changed APIs and provides manual native search fallback in the GTA directory. The native radio request shape is based on ytmusicapi's documented watch playlist behavior and the public WEB_REMIX response; it is not signed-in account personalization. The temporary playlist path follows Morphe's existing music-links design. Refused requests or CAPTCHA redirects fail closed; no bypass is attempted.

References:
- https://github.com/MorpheApp/morphe-patches/pull/5978
- https://ytmusicapi.readthedocs.io/en/latest/reference/watch.html
- https://github.com/sigma67/ytmusicapi
- https://gta6radio.live/data (community metadata, Rockstar credits as primary source)

## Manual release gate

1. Build the actual extension and MPP in an Android/Gradle-enabled environment.
2. Apply each patch alone and both together, alongside the official Morphe music-links patch, to the exact target APK. Verify the extension classes, manifest, Settings resource, app package rename and Android versions.
3. Exercise native radio and search parsing against live responses; test missing artist/title, wrong versions, unavailable tracks, multiple IDs, empty responses, timeout, cancellation, API failure, no native handler, CAPTCHA redirects and package cloning.
4. Test station metadata coverage for all 22 credited stations, guest sets, unresolved entries and the source attribution.
5. On a device, play individual native tracks, like/unlike, add to library, save to a playlist, switch audio/video, change stations, open ordinary playlists and test native controls, Android Auto and background playback where supported by the host. Check that the existing queue is not modified before explicit confirmation.
6. Verify core tests and compare recommendations to native radio using user-approved sample listening sessions before claiming improved quality. No automatic telemetry or workflow needed.

The portable Java tests have run; the Android build and device checks have not. Do not publish or install an unverified MPP.

## Current additions

`RadioShareActivity` handles ACTION_SEND text/plain and validates a single YouTube video ID before forwarding only that ID to the private builder. Sharing does not start network requests or playback. The builder asks for explicit action, resolves seed metadata, and optionally expands one related native radio page. Recent queue avoidance tracks handed-off IDs, not actual listening. Last.fm is optional; public ListenBrainz candidates are resolved using MusicBrainz recording metadata, exact credits and duration tolerance, with rate limiting and no assignment of an unverified MBID to a YouTube ID. Both external services may fail without preventing native recommendations. The GTA remembered-station mode accepts only remembered IDs supplied by the private GTA activity. Station-plus-discovery may add native and optional external candidates. Neither mode certifies exact masters, actual playability, or complete station coverage. All actions are explicit, not scheduled. Continuous interception of the existing automatic radio queue remains unimplemented.

Release checks must now include share-intent validation, Android lifecycle cancellation, shared extension lookup, station-only seed and fallback boundaries, recent-queue reset, full credits browsing, guest sets, remembered-match removal and both optional providers. The 30 new portable assertions were executed locally; latest full-core and Android integration tests remain outstanding.
