# GTA VI Radio (experimental independent add-on)

Research snapshot: 2026-12-14. This is a separate, optional Morphe patch. It adds a local Android station directory via a private activity and a regular YouTube Music Settings entry. The directory can open the separate Adaptive Music Radio activity with a credited seed song. The source has not yet been compiled as an MPP or tested on an APK.

## What is implemented

- 26 catalog entries: 20 main music stations, two hidden/community-listed entries, two talk stations and two soundtrack entries. These are directory entries, not a claim that the game has exactly 24 broadcast stations. Sources disagree on whether special mixes count as stations.
- Station search, favorites and genre categories. Filter credited songs, resolve individual native song IDs, or construct explicitly requested native playback batches of up to 25. Review unresolved credits. A song can seed Adaptive Music Radio. Open saved native YouTube Music playlists; open four public community mixes; import 22 community station playlists using Morphe's separate music-links patch; browse credited songs using an on-demand public JSON request. Native search intents are attempted; if unsupported, the user can copy an exact query.
- Saved playlists are local and optional. Credited-track metadata is requested only when the user chooses Browse credited songs; the successful response is cached in memory. It is not downloaded periodically. Native playback remains responsible for availability, audio, account, controls and background playback. Selecting a source link intentionally opens the relevant external site.
- No downloaded or redistributed audio, extracted game assets, DJ recordings, artwork, hidden streams, automatic polling, or external credentials.
- No claim of live/synchronized in-game radio or official station playlist availability. Search results may be fan-made. A user-saved playlist is not automatically certified as faithful.

## Sources

Official credits: https://www.rockstargames.com/VI/credits
Official radio previews and albums: https://www.rockstargames.com/VI/music
Spotify's editorial destination and 20+ station playlists: https://newsroom.spotify.com/2026-11-20/grand-theft-auto-vi-spotify/
Official score: https://www.rockstargames.com/newswire/article/178oa87k22o9k5/grand-theft-auto-vi-original-score-by-justice-out-now
Community cross-reference: https://gta6pocket.com/en/radio-stations/
Alternative community cross-reference: https://gta.guide/gta-6/soundtrack

The community directory's YouTube Music playlist links could not be verified and are intentionally not bundled. The official Spotify editorial collection does not imply official audio streams for every station on YouTube Music. Station-specific source pages are used where the page URL was actually inspected; the remaining entries point to official credits.

Community credit dataset: https://gta6radio.live/data (833 credited song entries as of November 23, 2026; source attribution: GTA VI Radio and Rockstar's credits). The JSON is requested from https://gta6radio.live/data/gta-6-radio.json. Community Spotify links: https://gist.github.com/yxssxn/0b245b4e79b9432de4af72e7abecff92. Mixes link to existing public YouTube uploads, not bundled audio. Their current regional playability and fidelity are not verified.

## Build and verification

Static inspection: 26 unique station/directory IDs; 22 Spotify playlist links with syntactically valid 22-character IDs, four YouTube video IDs with syntactically valid 11-character IDs, and all mappings correspond to directory entries. These are structural checks only; no Java/Android compilation or device test was run for this new patch.

Morphe upstream reference: 38d767448dfaec76a5d4d8ef1a007f958bdcb8d9.
The implementation uses the template's extension bundle and Morphe resource XML APIs. It does not import Morphe's internal navigation/settings classes or mutate its native queue. The original settings XML is the entry point; a future navigation tab can be added after native compatibility is established.
All listed APK targets are marked experimental. Test the Gradle build, resource compilation, Android activity lifecycle, Settings entry, explicit playlist intent, package-cloning compatibility, native search and other Morphe patch combinations. Do not publish an MPP until these checks pass.

## Adaptive station mode

A credited song can now launch the separate adaptive radio builder. This is GTA-inspired seed-based discovery, not a station-faithful continuous algorithm. The portable core contains station-adaptive and station-faithful policies; full verified station membership and ongoing native radio hooks are not yet wired to them. Keep exact soundtrack listening distinct from discovery. Station-faithful mode must restrict candidates to recordings credited to the chosen station and only use confirmed available versions. An optional GTA-inspired mode can use the adaptive ranker with station membership as a contextual signal and allow additional similar tracks. Never silently insert off-station tracks into a faithful playlist. External mixes with DJ dialogue cannot be reconstructed from unrelated tracks; official previews are the appropriate source.

See [RADIO-INTEGRATION.md](RADIO-INTEGRATION.md) for the updated native queue and device-verification details. The latest source code is not yet compiled as an MPP.

## Current additions

The credits adapter uses stable identifiers for the 22 music/unlockable stations, retains guest-set entries, and can display a global searchable catalog with manual refresh. Exact collaborator-name formatting is normalized without dropping guest names or version qualifiers. Native result labels show duration and song/video type when returned. Users may remember a reviewed song or batch of matches, then reopen remembered tracks in batches of at most 25; matching does not certify playback availability or the exact master. A station can launch adaptive radio with up to 100 remembered IDs; station-only mode excludes outside candidates, while station-plus-discovery permits them. The remembered catalog is local and does not change the native account's likes or library. No claim is made that every credit is available as a native song. The Android changes are not yet compiled or device-tested.
