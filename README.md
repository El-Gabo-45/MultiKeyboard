# MultiKeyboard

A fast, customizable, multilingual keyboard for **Android 4.4+ (API 19)** with a modern, Gboard-inspired interface drawn entirely with the Android framework (no AndroidX or Material dependencies).

| Light | Dark |
| --- | --- |
| ![Light keyboard](docs/screenshots/keyboard-light.png) | ![Dark keyboard](docs/screenshots/keyboard-dark.png) |
| **Settings** | **Emoji** |
| ![Settings](docs/screenshots/settings.png) | ![Emoji panel](docs/screenshots/emoji.png) |

## Features

- **Languages**: English, Spanish, Portuguese, Russian (Cyrillic) and Korean (Hangul 2-beolsik composition, including double consonants and compound vowels via Shift/long-press).
- **Unicode emoji**: categorized emoji grid with recents, search-free quick categories, and a space/backspace row. Emoji are inserted as standard Unicode characters.
- **Word suggestions**: frequency-ranked dictionaries bundled for all five languages (top 20,000 words each from [FrequencyWords](https://github.com/hermitdave/FrequencyWords)), plus a personal learned-word dictionary and `.txt` dictionary import.
- **Gboard-style interaction**:
  - Long-press accent/symbol picker with slide-to-select.
  - Key preview popups, Shift double-tap for Caps Lock.
  - Auto-capitalization and double-space period.
  - Backspace hold-to-repeat.
  - Number row and symbols pages (`?123` → `=\<`).
  - Globe key cycles languages; long-press the space bar for a language chooser.
  - Selection-aware deletion through the standard `InputConnection` API.
  - Clipboard panel with paste action.
- **Personalization**:
  - Six themes: Light, Dark, AMOLED, Mint, Lavender, Sunset.
  - Seven accent colors.
  - Adjustable keyboard height (170–360 dp).
  - Toggle key sounds, vibration, key previews, number row, key borders, word suggestions, auto-caps, double-space period, and learning.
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
- Korean composition, Russian/Spanish/Portuguese layout variants, emoji insertion, suggestions and settings were verified on an Android 4.4.2 tablet (Huawei T1 7.0, API 19, 600×1024 mdpi).
- Emoji are inserted as standard Unicode strings. Older system fonts may render newer emoji as missing glyphs or monochrome/classic glyphs; this is a font limitation of the device, not of the keyboard input logic.
- Resulting APK is small (~0.8 MB).

## License and attribution

MultiKeyboard is licensed under the **GNU General Public License v3.0** (see [`LICENSE`](LICENSE)).

- Derived from and inspired by **[OpenWnn](https://github.com/changeworld/OpenWnn)** (© OMRON SOFTWARE Co., Ltd. and AOSP contributors), licensed under Apache 2.0. The upstream source is preserved under [`legacy/openwnn/`](legacy/openwnn/), including its original `NOTICE` and `MODULE_LICENSE_APACHE2`.
- Bundled frequency word lists are derived from **[FrequencyWords](https://github.com/hermitdave/FrequencyWords)** by Hermit Dave, licensed under the MIT License.
- Full attribution is in [`NOTICE`](NOTICE), which is also bundled in the app and viewable from **Settings → About → View license**.
