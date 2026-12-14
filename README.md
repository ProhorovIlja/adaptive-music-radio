# Adaptive Music Radio

Experimental independent recommendation engine for YouTube Music / Morphe.

**Development only — there is no installable MPP or Manager patch source release yet.** The portable Java ranker and queue transaction boundary are implemented. Last.fm and ListenBrainz request/response contracts and an Android HTTPS transport are included; the native YouTube Music resolver and bytecode hooks are still missing.

## GTA VI Radio (independent experimental patch)

Adds a station directory to YouTube Music Settings, with 26 entries, 22 sourced Spotify station-playlist links, 4 public fan-mix links, saved native playlists and on-demand credited-track browsing. Requires an actual Android/MPP build and device validation. The separate Morphe `Open other music player links` patch is needed for Spotify playlist import. See [GTA-RADIO.md](GTA-RADIO.md).

## Current source

- [AdaptiveRadio](core/src/main/java/radio/adaptive/AdaptiveRadio.java) — weighted recommendation evidence, seed and transition similarity, adaptive local affinity, diversity, deduplication and recording identity.
- [RadioSession](core/src/main/java/radio/adaptive/RadioSession.java) — fail-closed transaction guard, radio-only queue append, stale-session protection.
- [ProviderCatalog](core/src/main/java/radio/adaptive/ProviderCatalog.java) — opt-in Last.fm similar tracks, ListenBrainz collaborative recommendations, conservative resolver contract.
- [AndroidJsonTransport](android-adapter/src/main/java/radio/adaptive/AndroidJsonTransport.java) — bounded HTTPS JSON transport; Android SDK compilation still required.
- [Development guide](DEVELOPMENT.md) — upstream integration research, manual build and verification plan.

The core is not connected to your YouTube Music account. No embedded keys, no automatic releases, no background polling. Do not add the repository to Morphe Manager expecting a working patch until a verified release exists.

## License

GNU General Public License v3.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
