# MultiKeyboard

A fast, customizable, multilingual keyboard for **Android 4.4+ (API 19)** with a modern, Gboard-inspired interface drawn entirely with the Android framework (no AndroidX or Material dependencies).

| Light | Dark |
| --- | --- |
| ![Light keyboard](docs/screenshots/keyboard-light.png) | ![Dark keyboard](docs/screenshots/keyboard-dark.png) |
| **Settings** | **Emoji** |
| ![Settings](docs/screenshots/settings.png) | ![Emoji panel](docs/screenshots/emoji.png) |

## Features

- **Languages**: English, Spanish, Portuguese, Russian (Cyrillic), Korean (Hangul 2-beolsik composition, including double consonants and compound vowels via Shift/long-press) and Japanese.
- **Japanese (Gboard-style, built on OpenWnn kana tables)**:
  - 12-key flick keyboard with undo, cursor keys, dynamic globe/dakuten key while composing (tap cycles dakuten, hold toggles small kana), smiley+記 symbols key, 変換/space key and punctuation flick key (`。` center, `、` left, `？` up, `！` right, `…` down).
  - Tri-state `あa1` pill (enabled by default): 12-key → Japanese QWERTY with number row and romaji-to-kana input → full Japanese number pad with sub-hint flick keys, and back.
  - Kanji conversion powered by the bundled JMdict dictionary (Space/変換 converts composing kana; candidates appear in the suggestion strip).
  - Japanese settings: layout (12-key / QWERTY / number pad), kana output (Hiragana / Katakana / half-width), kana hints, tri-state toggle, half-width space and flick sensitivity.
- **Unicode emoji**: categorized emoji grid with recents, quick categories, and a space/backspace row. Emoji are inserted as standard Unicode characters.
- **Word suggestions**: frequency-ranked dictionaries bundled for all supported languages (top 20,000 words each from [FrequencyWords](https://github.com/hermitdave/FrequencyWords)), plus the Japanese JMdict conversion dictionary, a personal learned-word dictionary and `.txt` dictionary import.
- **Gboard-style interaction**:
  - Long-press accent/symbol picker with slide-to-select.
  - Key preview popups, Shift double-tap for Caps Lock.
  - Auto-capitalization and double-space period.
  - Backspace hold-to-repeat.
  - Number row and symbols pages (`?123` → `=\<`).
  - Globe key cycles languages; long-press the space bar for a language chooser.
  - Selection-aware deletion through the standard `InputConnection` API.
  - Clipboard panel with paste action and an undo history in the Japanese 12-key layout.
  - Gboard-inspired dark and light palettes with rounded keys, pill-shaped Enter/あa1 keys and adaptive Japanese typography.
- **Personalization**:
  - Eight themes: Light, Dark, AMOLED, Mint, Lavender, Sunset, Ocean, Rose.
  - Eight accent colors (Gboard blue default).
  - Adjustable keyboard height (170–400 dp), key radius and key text size.
  - Toggle key sounds, vibration and duration, key previews, number row, key borders, word suggestions, auto-caps, double-space period, space cursor, learning and more.
  - Japanese card with 12-key/QWERTY/number layout, kana output, tri-state keyboard, half-width space and flick sensitivity.
- **Bundled and offline**: No network access is required; all dictionaries and emoji data ship inside the APK.

## Project layout

```
app/                      Active Gradle application (Java, minSdk 19, targetSdk 28)
  src/main/java/com/elgabo45/multikeyboard/
    MultiKeyboardService.java   InputMethodService implementation
    SettingsActivity.java       Custom-drawn settings screen
    TestActivity.java           "Try keyboard" playground
    input/                      Languages, layouts, Hangul composer, dictionaries, emoji data
    ui/                         Custom keyboard view, suggestion bar, overlay, emoji/clipboard panels, themes
    util/                       Shared preferences and helpers
  src/main/assets/dict/         Bundled frequency dictionaries (plain UTF-8 text)
  src/main/res/                 Manifest resources, strings (en/es), launch icons
legacy/openwnn/           Preserved upstream OpenWnn source tree (Apache 2.0, not compiled)
docs/screenshots/         Screenshots captured on the test device
```

## Building

Requirements:

- JDK 17 or newer (tested with JDK 21)
- Android SDK Platform 34 and Build-Tools 34.0.0
- `local.properties` pointing at your SDK (`sdk.dir=/path/to/Android/Sdk`)

```bash
# Build the debug APK
./gradlew assembleDebug

# Install on a connected device
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Enabling on a device

1. Open **MultiKeyboard** from the launcher (or *Settings → Language & input → MultiKeyboard*).
2. Tap **Enable keyboard**, enable *MultiKeyboard* in the system list, then return.
3. Tap **Choose keyboard** (or use the system input method picker) and select *MultiKeyboard*.
4. Tap **Try keyboard** and start typing in any enabled language.

From adb:

```bash
adb shell ime enable com.elgabo45.multikeyboard/.MultiKeyboardService
adb shell ime set com.elgabo45.multikeyboard/.MultiKeyboardService
adb shell am start -n com.elgabo45.multikeyboard/.TestActivity
```

## Dictionary import

Bundled dictionaries are already included for all five languages. To import a custom word list:

1. Prepare a UTF-8 `.txt` file with one word per line (up to 20,000 lines).
2. In **Settings → Dictionaries**, import the file for the currently selected language.
3. Imported and learned words are stored locally on the device; use **Clear learned words** to reset them.

## Android 4.4 / API 19 notes

- The app deliberately avoids AndroidX, Material components, `java.util.stream`, and API 21+ window APIs so it runs on API 19.
- Korean composition, Japanese 12-key/QWERTY/number-pad layouts, flick input, dakuten/small kana, conversion, undo, emoji insertion, suggestions and settings were verified on an Android 4.4.2 tablet (Huawei T1 7.0, API 19, 600×1024 mdpi).
- Emoji are inserted as standard Unicode strings. Older system fonts may render newer emoji as missing glyphs or monochrome/classic glyphs; this is a font limitation of the device, not of the keyboard input logic.
- Resulting APK is small (~0.8 MB).

## License and attribution

MultiKeyboard is licensed under the **GNU General Public License v3.0** (see [`LICENSE`](LICENSE)).

- Derived from and inspired by **[OpenWnn](https://github.com/changeworld/OpenWnn)** (© OMRON SOFTWARE Co., Ltd. and AOSP contributors), licensed under Apache 2.0. The upstream source is preserved under [`legacy/openwnn/`](legacy/openwnn/), including its original `NOTICE` and `MODULE_LICENSE_APACHE2`.
- Bundled frequency word lists are derived from **[FrequencyWords](https://github.com/hermitdave/FrequencyWords)** by Hermit Dave, licensed under the MIT License.
- Full attribution is in [`NOTICE`](NOTICE), which is also bundled in the app and viewable from **Settings → About → View license**.
