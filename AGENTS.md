# FlickBoard — vvorth fork

Android keyboard (IME) that uses swipes instead of prediction: tap a key for its centre letter,
swipe toward a corner for the others. This repo is a fork of upstream
[codeberg.org/natkr/flickboard](https://codeberg.org/natkr/flickboard), and `origin` points to github.com/vvorth/flickboard.
No upstream remote is configured. Kotlin, Jetpack Compose, Gradle (KTS), minSdk 26 / targetSdk 36, Java 17.

## Fork state

- Fork-only commits are the newest ones on `main`: the `vvorth` flavor, auto-capitalization, and the
  "characters that are always shown" setting. Everything older is upstream.
- The `vvorth` flavor uses `applicationId vvorth.flickboard` and its own name "FlickBoard VV" and a teal icon background (`app/src/vvorth/res`), so it installs alongside upstream.
- Upstream does **not accept AI-assisted contributions** (CONTRIBUTING.md). Keep fork changes self-contained, and
  merge upstream rather than rebasing.

## Build / test

```
./gradlew :app:installVvorthDebug         # fork build to the connected device
./gradlew :app:assembleVvorthRelease      # signed with signing/keystore.properties, else ../flickboard.keystore.properties (upstream's path)
./gradlew :app:testPlainDebugUnitTest     # JVM unit tests (app/src/test)
```

Flavors (dimension `purpose`): `plain` (upstream default), `beta`, `vvorth`, `screengrab`. Build types
`debug` (`.debug` suffix), `release`, `unsignedRelease` (`.unsigned`), `benchmark`. `versionName` is in `app/build.gradle.kts`.

## Map

| Path | What | Details |
|---|---|---|
| `app/src/main/java/se/nullable/flickboard/` | `KeyboardService.kt` (the IME), `InputSession.kt` (all edits to the target text field), `MainActivity.kt` (settings app) | |
| `app/src/main/java/se/nullable/flickboard/model/` | key/action model, keyboard layouts, emoji, clipboard, zalgo, Room DB | [model/AGENTS.md](app/src/main/java/se/nullable/flickboard/model/AGENTS.md) |
| `app/src/main/java/se/nullable/flickboard/ui/` | Compose UI: `Keyboard.kt` (picks layers and renders), `Key.kt` (gesture detection on a key), theme, help, emoji, clipboard | |
| `app/src/main/java/se/nullable/flickboard/ui/settings/` | every user setting and the settings pages | [ui/settings/AGENTS.md](app/src/main/java/se/nullable/flickboard/ui/settings/AGENTS.md) |
| `app/src/main/java/se/nullable/flickboard/util/` | small generic helpers | |
| `app/src/main/res/` | `values/strings.xml` (English); `values-*` come from Codeberg Translate (Weblate), so don't edit them by hand; `raw/gestures.bin` | |
| `app/src/<variant>/res` | per-flavor/build-type overrides (name, icon) | |
| `app/src/test`, `app/src/androidTest` | a few unit tests; `TakeScreenshotsTest` drives fastlane screenshots | |
| `build-logic/` | Gradle plugins: `EmojiDbGeneratorTask` (generates the emoji DB from `vendor/emojibase`), `DependencyCollectorTask` (data for the credits screen) | |
| `benchmark/` | macrobenchmark (`PerformanceHammerBenchmark`) | |
| `test-apps/` | `formr`, `autofillr`: demo apps for testing the IME against fields and autofill | |
| `fastlane/` | store metadata (`metadata/android/en-US`) and the screenshot lanes | |

## Rules

- Don't read: `build/`, `.gradle/`, `.kotlin/`, `vendor/` (the `emojibase` git submodule, which is huge),
  `Gemfile.lock`, `*.png`, `app/logo.aseprite`.
- `signing/` (keystore and passwords) and `dist/` are gitignored. Never print their contents and never commit them.
- Large files (`model/KeyM.kt` ~1000 lines, `ui/settings/AppSettings.kt` ~1000, `InputSession.kt` ~960): grep them, then read line ranges.
- A new user-facing string goes in `values/strings.xml` only.
- `KeyboardService` is not an Activity, so it has to provide the owners that Compose and AndroidX look up (lifecycle, saved state, view model store, back, and navigation event; see `onCreateInputView`). After a dependency bump, test the keyboard itself, not only the settings app: a missing owner crashes only the IME.
