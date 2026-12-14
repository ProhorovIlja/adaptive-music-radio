# Manual test results — 2026-12-14

Local OpenJDK 21.0.12; compiled using javac --release 8. Source copies were checked byte-for-byte against the repository Git blob hashes before/after compilation.

```
PASS 13 assertions
PASS 12 provider assertions
```

25/25 offline assertions passed. The compiler emitted only warnings that Java 8 source/target are obsolete.

| File | Tested Git blob SHA |
|---|---|
| AdaptiveRadio.java | c506ac39905b232c0a869723cd43abb75e7a6d05 |
| RadioSession.java | ca6997b4537bae8202c117520df9bf5468bcf30f |
| ProviderCatalog.java | 0ab0d0f30e89b0f72d821a89eaa0a0b3ebcd2dd9 |
| AdaptiveRadioTest.java | ede9ee8c2fd609d78d4024636c1ee4252a14dbc4 |
| ProviderCatalogTest.java | 919223511177c9b765e50bfd30b9bc2675880f74 |

Coverage: source fusion, seed/duplicate exclusion, recording-version matching, confidence filtering, dislike blocking, manual-item exclusion, radio-only gating, disabled-by-default behavior, single-use and superseded queue requests, opt-in networking, URL encoding, provider response parsing, raw score handling, ambiguous track rejection, provider error isolation and deadlines.

Not tested: Android SDK compilation, live provider authentication or availability, YouTube Music native track resolution, actual queue operations, patcher fingerprints, patch combination compatibility, device playback, or listening-quality improvement. The Android transport is not included in the JVM test run.

Upstream integration reference inspected: MorpheApp/morphe-patches main commit [38d767448dfaec76a5d4d8ef1a007f958bdcb8d9](https://github.com/MorpheApp/morphe-patches/commit/38d767448dfaec76a5d4d8ef1a007f958bdcb8d9), 2026-12-14. Current upstream source differs from the original queue filter PR, so implementation must target the exact selected revision.

No GitHub Actions run was intentionally initiated. This is not a release or installable patch.

## Updated context-aware core — 2026-12-14

The revised six Java source files were compiled locally with OpenJDK 21.0.12.1 and `javac --release 8`. All Git blob hashes were compared with the committed source. Results:

```
PASS 13 assertions
PASS 12 provider assertions
PASS 8 context assertions
```

33/33 passed. The new tests cover cross-source aliases, strict station membership, empty station fallback, recent recording exclusions, dislike aliases and single-artist queue diversity.

| File | Tested Git blob SHA |
|---|---|
| AdaptiveRadio.java | 9ac08954abaac9b603297ec665bef1b8caa37f51 |
| RadioSession.java | ca6997b4537bae8202c117520df9bf5468bcf30f |
| ProviderCatalog.java | 0ab0d0f30e89b0f72d821a89eaa0a0b3ebcd2dd9 |
| AdaptiveRadioTest.java | ede9ee8c2fd609d78d4024636c1ee4252a14dbc4 |
| ProviderCatalogTest.java | 919223511177c9b765e50bfd30b9bc2675880f74 |
| RadioContextTest.java | 70579eff59cdbcfb67bb921f7e5623a83f0c244f |

Android SDK and Gradle dependencies were unavailable in the local environment, and direct GitHub DNS access from the build container failed. No Android compilation, live native lookup, MPP generation, patch application, or device testing took place. Core tests are not evidence of actual playback, account integration or superior recommendation quality. No CI was dispatched.

## Current development round — 2026-12-14

Locally compiled four exact source copies using OpenJDK 21.0.12.1 and `javac --release 8`. Git blob SHA values were compared against the repository. Results:

```
PASS 18 native link assertions
PASS 12 credit match assertions
```

| File | Tested Git blob SHA |
|---|---|
| NativeLink.java | 04a785d4e95b58001a58686ecf33724e9d6171a0 |
| NativeLinkTest.java | 3dc044bcdef2614f5971703f23eae852a3c8f641 |
| CreditMatch.java | 9c8f0895d2c94a0ba52ed329dbae34cc470e3b8a |
| CreditMatchTest.java | edfcd936b3e252157c3100faba81e9304e9da678 |

These 30 assertions passed. The previous 33 assertions apply to the earlier tested blob hashes, not the latest modifications to AdaptiveRadio and ProviderCatalog. The full latest core, Android adapters, APK and MPP still require verification. No Android SDK or Gradle installation is available in this container; GitHub DNS access from the build environment failed. GitHub connector commits succeeded. No CI was dispatched.
