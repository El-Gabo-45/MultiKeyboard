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

## Source organization

The service is an orchestrator, not a place for new policies. Put editor capability decisions,
clipboard eligibility, language layout profiles, and other independently testable rules in small
classes under `input/`. Keep settings resource mappings out of the layout builder. Before adding to a
large file, run `./tools/mk hotspots` and extract a cohesive responsibility when practical.

The CLI and CI enforce offline safety checks, a pure-Java core smoke test, reviewed source-size
budgets, formatting, Android unit tests, lint, and a debug APK build. Update a test whenever a bug is
fixed; do not weaken a guard to make a broken feature pass.
