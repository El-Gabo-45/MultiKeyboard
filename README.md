# MultiKeyboard

A fast, customizable, multilingual keyboard for **Android 4.4+ (API 19)** with a modern, Gboard-inspired interface drawn entirely with the Android framework (no AndroidX or Material dependencies).

| Light | Dark |
| --- | --- |
| ![Light keyboard](docs/screenshots/keyboard-light.png) | ![Dark keyboard](docs/screenshots/keyboard-dark.png) |
| **Settings** | **Emoji** |
| ![Settings](docs/screenshots/settings.png) | ![Emoji panel](docs/screenshots/emoji.png) |

## Features

- **Languages**: English, Spanish, Portuguese, Russian (Cyrillic), Korean (Hangul 2-beolsik), Japanese, Chinese (Pinyin/Jyutping/Bopomofo), and other bundled layouts/languages.
  - Per-language Latin layout choice: QWERTY, AZERTY, QWERTZ, Colemak and Dvorak.
  - Script-specific layouts for Cyrillic, Greek, Hangul, Japanese and phonetic Chinese input.
- **Japanese (Gboard-style, built on OpenWnn kana tables)**:
  - 12-key flick keyboard and QWERTY romaji mode.
  - Tri-state `あa1` toggle (12-key / Japanese QWERTY / number pad).
  - Kanji conversion powered by bundled dictionary data (JMdict/Mozc-derived assets as included in the project notices).
  - Flick hints shown around the key (left/up/right/down) for better readability.
- **Swipe typing (integrated)**:
  - `libswipetype` modules vendored in `swipetype-core/` and `swipetype-android/` (Apache-2.0).
  - Native engine used with bundled `.glide` dictionaries; Java fallback (`swipe/SwipeTyper.java`) when native dictionary/engine is unavailable.
  - Swipe trail drawn on the keyboard while gesturing; the recognized word is committed on release and feeds suggestions/learning when the editor allows it.
  - Disabled for password/NO_SUGGESTIONS fields and for Japanese/phonetic input modes.
- **Suggestions & autocorrect**:
  - Current-word suggestions and frequency-ranked next-word predictions from bundled dictionaries.
  - SymSpell-lite correction index (prebuilt in background) for fast typo correction.
  - Personal learned words plus optional custom word-list import.
  - Auto-correct on space (optional, off by default) and optional “Backspace undoes auto-correct”.
  - No learning from password/sensitive/NO_SUGGESTIONS fields.
- **Emoji / GIFs / clipboard**:
  - Optional recent-emoji strip above the toolbar.
  - Categorized emoji grid with recents, bundled NotoColorEmoji rendering, and a text-emoticons (kaomoji) tab.
  - In-keyboard GIF/sticker panel (Giphy browse/search) with image commit support where available.
  - Clipboard panel with history suggestions, image paste for supporting editors, and screenshot import on supported Android versions.
- **Gboard-style interaction**:
  - Long-press accent/symbol picker with slide-to-select; comma/period long-press stays punctuation-only, while text emoticons live in the emoji panel.
  - Key preview popups, Shift double-tap for Caps Lock.
  - Cursor control by swiping space bar.
  - Number row, symbols pages (`?123` → `=\<`), and an optional emoji key.
  - Customizable toolbar: reorder and show/hide shortcuts from Settings, or drag tools from the toolbar menu directly onto the bar while the 4-dot menu is open.
- **Personalization**:
  - Multiple themes and accent colors, including AMOLED, Ocean, Rose, Mint, Lavender, Sunset and custom colors.
  - Adjustable keyboard height, key radius, key text size, and emoji size.
  - Toggles for sounds, vibration, previews, number row, key borders, suggestions, recent emoji, auto-caps, double-space period, space cursor, learning and more.

## Project layout

```text
app/                      Active Gradle application (Java, minSdk 19)
  src/main/java/com/elgabo45/multikeyboard/
    MultiKeyboardService.java   InputMethodService implementation
    SettingsActivity.java       Custom-drawn settings screen
    input/                      Languages, layouts, dictionaries, suggestion/autocorrect, emoji data
    swipe/                      Java swipe fallback module
    ui/                         Keyboard view, panels, toolbar, emoji/GIF/clipboard UI, themes
    util/                       Shared preferences and helpers
  src/main/assets/dict/         Bundled dictionary binaries (.bin) and generated .glide swipe dicts
  src/main/assets/ngram/        Bundled next-word n-gram binaries (.bin)
data/dict/                      Dictionary text sources used to generate .bin assets
data/ngram/                     N-gram text sources used to generate .bin assets
tools/PackDictionaries.java     Packs text sources into compact .bin assets
  src/main/res/                 Manifest resources, strings, icons
swipetype-core/           Vendored libswipetype C++ core (native swipe engine)
swipetype-android/        Vendored libswipetype Android/JNI wrapper
legacy/openwnn/           Preserved upstream OpenWnn source tree (Apache 2.0, not compiled)
docs/architecture.md       Architecture and change-safety rules
docs/screenshots/         Screenshots
```

## Building

Requirements:

- JDK 17+ (use a full JDK with `jlink`; AGP 8.5 JDK image transform needs it)
- Android SDK Platform 34 and Build-Tools 34.0.0
- Android NDK 25.2.9519653 (needed for `swipetype-android` native build)
- `local.properties` pointing at your SDK (`sdk.dir=/path/to/Android/Sdk`)

```bash
# Build debug APK
JAVA_HOME=/path/to/jdk-17-full ./gradlew assembleDebug

# Run unit tests
JAVA_HOME=/path/to/jdk-17-full ./gradlew :app:testDebugUnitTest

# Check / apply Java formatting (Spotless + google-java-format AOSP)
JAVA_HOME=/path/to/jdk-17-full ./gradlew spotlessCheck
JAVA_HOME=/path/to/jdk-17-full ./gradlew spotlessApply

# Check / apply C++ formatting (clang-format)
tools/check-cpp-format.sh
tools/format-cpp.sh

# Run native swipe-core tests with formatting and warnings as errors
cmake -S swipetype-core -B build/swipetype-core \
  -DCMAKE_BUILD_TYPE=Release -DSWIPETYPE_BUILD_TESTS=ON
cmake --build build/swipetype-core --parallel
ctest --test-dir build/swipetype-core --output-on-failure

# Install on a connected device
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Releases: each push to `main` publishes a `build-<run>` GitHub release with the debug APK attached; tags matching `v*` publish a release using the tag name.

## Enabling on a device

1. Open **MultiKeyboard** from the launcher.
2. Tap **Enable keyboard** and enable *MultiKeyboard* in the system list.
3. Tap **Choose keyboard** and select *MultiKeyboard*.

From adb:

```bash
adb shell ime enable com.elgabo45.multikeyboard/.MultiKeyboardService
adb shell ime set com.elgabo45.multikeyboard/.MultiKeyboardService
```

## Android 4.4 / API 19 notes

- The app avoids AndroidX/Material and keeps compatibility with API 19.
- The tablet target is low-memory (API 19 / ~128MB Dalvik class); heavy work is moved off the UI thread where possible.
- Emoji are drawn with the bundled NotoColorEmoji font; glyphs that cannot be rendered are hidden instead of shown blank.
- Swipe uses the libswipetype native engine when available; the Java fallback remains for unsupported/missing `.glide` cases, and the committed word updates suggestions and learning when allowed.

## License and attribution

MultiKeyboard is licensed under the **GNU General Public License v3.0** (see [`LICENSE`](LICENSE)).

Third-party components retain their own licenses:

- Derived from and inspired by **[OpenWnn](https://github.com/changeworld/OpenWnn)** (© OMRON SOFTWARE Co., Ltd. and AOSP contributors), Apache 2.0. Upstream source preserved under [`legacy/openwnn/`](legacy/openwnn/).
- Frequency word lists derived from **[FrequencyWords](https://github.com/hermitdave/FrequencyWords)** (MIT).
- `libswipetype` (vendored) is licensed under Apache-2.0 (see [`third_party_libswipetype_LICENSE`](third_party_libswipetype_LICENSE)).
- Full attribution is in [`NOTICE`](NOTICE) (also bundled in app assets).

## Developer workflow

Use the repository CLI instead of invoking individual scripts from memory:

```sh
./tools/mk doctor       # inspect Java, Android SDK, and Gradle prerequisites
./tools/mk check        # offline architecture/privacy/layout regression guards
./tools/mk smoke        # compile/run layout, MIME, editor-session and privacy checks offline
./tools/mk hotspots     # find the largest Java files before adding code
./tools/mk format       # apply the Java formatter
./tools/mk verify       # formatting, unit tests, lint, and debug APK build
```

`verify` is the required pre-push gate. It intentionally fails at the first failed stage. Image paste
is only exposed for editors that explicitly advertise a compatible image MIME type; keyboard layout
choices are stored per language and use a shared Latin layout-profile registry.
