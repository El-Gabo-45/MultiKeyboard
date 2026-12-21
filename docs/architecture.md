# Architecture and change-safety rules

## Editor and clipboard capabilities

`EditorSession` owns state derived from the currently focused `EditorInfo`. It resets on every editor
transition and carries three separate decisions: password protection, suggestion visibility, and
learning permission. Do not duplicate these decisions in UI code.

`ImageCommitSupport` is the only MIME-contract gate for image insertion, and `ImageContentCommitter`
owns the native `commitContent` handshake. The active editor must advertise `image/*` or the exact
image MIME being committed through `EditorInfo.contentMimeTypes`.
If it advertises no image type (or the platform is below API 25, where this implementation has no
native `commitContent` path), image paste UI must remain hidden. Never commit an image URI as plain
text. `ClipboardPanel` filters history per MIME type without deleting entries that the current editor
cannot consume.

`ClipboardSuggestionPolicy` is a pure selector: unsupported images and contact/address-like values
are skipped, allowing a safe text item later in history to be suggested instead.

## Keyboard layouts

`LatinLayoutProfile` is the single registry for Latin-family physical key order and geometry. Layout
selection remains per language. `KeyboardLayout.cacheKey` must include the effective layout ID; the
same language code can have different physical layouts. Cached rows and keys are copied on read so a
view or test cannot mutate shared cached state.

Add new Latin distributions to the profile registry and its regression matrix. Script-specific
rows live in `ScriptLayoutBuilder`; shared character-key construction lives in `KeyRowBuilder`.
Do not add another layout-specific branch to `KeyboardLayout` or `SettingsActivity`. Key alternatives
remain sourced from `Language`, independently from physical key order. Settings previews are
rendered by `KeyboardLayoutPreview`, not by the settings navigation activity.

## Swipe input

`MultiKeyboardService` builds a `KeyboardLayoutDescriptor` from the visible letter keys and loads
the active language's `.glide` dictionary off the IME thread. Native gesture callbacks are matched
against a request generation and the current language/editor state so stale decodes cannot commit
after a layout, language or field change. If the native engine or dictionary is unavailable, the
in-process `SwipeTyper` fallback matches the path against dictionary candidates. Decoded words pass
through `EditorSession` privacy and learning rules before committing and refreshing suggestions;
swipe is skipped for Japanese/phonetic input and password/NO_SUGGESTIONS fields.

## Toolbar and emoji

`Prefs` owns toolbar order and enabled state. `RecentEmojiBar` is a separate strip above the
suggestion bar and is shown only when the recent item is enabled and recents exist. `SuggestionBar`
renders suggestions or the toolbar and switches to edit mode while `ToolbarMenuPanel` is open so
shortcuts can be dragged directly on the bar. Emoji recents, categories and the kaomoji list live in
`EmojiData` and `EmojiPanel`; text emoticons stay out of comma/period long-press lists.

## Source organization

The service is an orchestrator, not a place for new policies. Put editor capability decisions,
clipboard eligibility, language layout profiles, and other independently testable rules in small
classes under `input/`. Keep settings resource mappings out of the layout builder. Before adding to a
large file, run `./tools/mk hotspots` and extract a cohesive responsibility when practical.

The CLI and CI enforce offline safety checks, a pure-Java core smoke test, reviewed source-size
budgets, formatting, Android unit tests, lint, and a debug APK build. Update a test whenever a bug is
fixed; do not weaken a guard to make a broken feature pass.
