# Upstream OpenWnn (preserved)

This directory contains the unmodified source tree of
[changeworld/OpenWnn](https://github.com/changeworld/OpenWnn) (commit `00c5379`),
kept for license compliance and as a reference for the Japanese WNN engine.

- License: Apache License 2.0 (see `NOTICE`, `MODULE_LICENSE_APACHE2`, `README.txt`).
- It is **not** included in the Gradle build; the active MultiKeyboard app lives in
  `app/` and implements the modern UI, Latin/Cyrillic/Hangul engines and Unicode emoji.
- The original project requires native `.so` dictionary libraries that are not part
  of the upstream Git repository, which is why MultiKeyboard ships its own Java input
  engine and bundled frequency dictionaries.
