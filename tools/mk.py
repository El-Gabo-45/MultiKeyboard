#!/usr/bin/env python3
"""MultiKeyboard developer CLI: one stable entry point for local quality gates."""

from __future__ import annotations

import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[1]
GRADLE = ROOT / "gradlew"
JAVA_ROOT = ROOT / "app/src/main/java"


def run(command: list[str], *, allow_failure: bool = False) -> int:
    print("+", " ".join(command), flush=True)
    result = subprocess.run(command, cwd=ROOT, check=False)
    if result.returncode and not allow_failure:
        return result.returncode
    return result.returncode


def doctor(_: argparse.Namespace) -> int:
    print("MultiKeyboard development environment")
    checks = {
        "Python 3": sys.version.split()[0],
        "Java": shutil.which("java") or "missing",
        "Android SDK": os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or "not configured",
        "ADB": shutil.which("adb") or "not found in PATH",
        "Gradle wrapper": "present" if GRADLE.is_file() else "missing",
    }
    for name, value in checks.items():
        print(f"  {name:16} {value}")
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if sdk:
        sdk_path = Path(sdk)
        print(f"  SDK directory   {'present' if sdk_path.is_dir() else 'path does not exist'}: {sdk_path}")
        print(f"  API 34 platform {'present' if (sdk_path / 'platforms/android-34').is_dir() else 'missing'}")
        print(f"  Build tools     {'present' if (sdk_path / 'build-tools/34.0.0').is_dir() else 'missing'}")
    wrapper_cache = Path.home() / ".gradle/wrapper/dists/gradle-8.8-bin"
    print(f"  Gradle 8.8 cache {'present' if wrapper_cache.exists() else 'not cached (first build needs network)'}")
    print("\nRun `./tools/mk verify` before pushing changes.")
    return 0


def static_check(_: argparse.Namespace) -> int:
    failures: list[str] = []
    warnings: list[str] = []
    required = {
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/input/ImageCommitSupport.java": [
            "acceptedImageMimeTypes", '"image/*"', "acceptsMimeType"
        ],
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/input/ImageContentCommitter.java": [
            "editorSession.isActive()", "ImageCommitSupport.acceptsMimeType", "commitContent"
        ],
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/input/LatinLayoutProfile.java": [
            "LAYOUT_AZERTY", "LAYOUT_QWERTZ", "LAYOUT_COLEMAK", "LAYOUT_DVORAK", "positionalHints"
        ],
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/input/ScriptLayoutBuilder.java": [
            "LAYOUT_CYRILLIC", "LAYOUT_GREEK", "LAYOUT_BOPOMOFO", "LAYOUT_HANGUL"
        ],
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/input/KeyRowBuilder.java": [
            "letterKey", "addStringRow", "shiftHangul"
        ],
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/input/EditorSession.java": [
            "ImageCommitSupport.acceptedImageMimeTypes", "InputSecurityPolicy", "finish()", "!active"
        ],
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/ui/ClipboardPanel.java": [
            "private boolean imagesEnabled;", "new String[0]", "ImageCommitSupport.acceptsMimeType"
        ],
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/input/ClipboardSuggestionPolicy.java": [
            "ImageCommitSupport.acceptsMimeType", "ClipboardImageStore.isCompleteImageFile"
        ],
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/MultiKeyboardService.java": [
            "editorSession.start(attribute)", "ImageContentCommitter", "ClipboardSuggestionPolicy.choose", "!editorSession.isActive()"
        ],
        ROOT / "app/src/test/java/com/elgabo45/multikeyboard/input/ImageCommitSupportTest.java": [
            "emptyOrTextOnlyMimeListsDoNotAdvertiseImagePaste", "offeredMimeMustMatchAdvertisedImageType"
        ],
        ROOT / "app/src/test/java/com/elgabo45/multikeyboard/input/EditorSessionTest.java": [
            "missingEditorMetadataFailsClosed", "startCapturesPrivacyAndImageCapabilities"
        ],
        ROOT / "app/src/test/java/com/elgabo45/multikeyboard/input/KeyboardLayoutTest.java": [
            "latinLayoutProfilesProvideCorrectPhysicalRows", "cachedLayoutsAreIsolatedFromCallerMutation", "LAYOUT_COLEMAK", "LAYOUT_DVORAK"
        ],
    }
    for path, tokens in required.items():
        if not path.is_file():
            failures.append(f"missing required file: {path.relative_to(ROOT)}")
            continue
        source = path.read_text(encoding="utf-8")
        for token in tokens:
            if token not in source:
                failures.append(f"{path.relative_to(ROOT)} is missing guard/token: {token}")

    service = (ROOT / "app/src/main/java/com/elgabo45/multikeyboard/MultiKeyboardService.java").read_text(encoding="utf-8")
    committer = (ROOT / "app/src/main/java/com/elgabo45/multikeyboard/input/ImageContentCommitter.java").read_text(encoding="utf-8")
    if 'commitText(uri.toString(), 1)' in service or 'commitText(uri.toString(), 1)' in committer:
        failures.append("image URI must never be silently inserted as plain text")
    if "ImageCommitSupport.acceptsMimeType" not in committer:
        failures.append("image commit is not checking the active editor MIME contract")
    if "editorSession.isActive()" not in committer:
        failures.append("image commit must fail closed without an active editor session")
    if "(language == null ? -1 : language.layout)" not in (ROOT / "app/src/main/java/com/elgabo45/multikeyboard/input/KeyboardLayout.java").read_text(encoding="utf-8"):
        failures.append("keyboard layout cache key does not include the selected layout")

    budgets = {
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/MultiKeyboardService.java": 155_000,
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/SettingsActivity.java": 112_000,
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/ui/KeyboardView.java": 82_000,
    }
    for path in JAVA_ROOT.rglob("*.java"):
        size = path.stat().st_size
        if size > 80_000:
            warnings.append(f"large Java source ({size // 1024} KiB): {path.relative_to(ROOT)}")
        if size > 180_000:
            failures.append(f"Java source exceeds hard limit (180 KiB): {path.relative_to(ROOT)}")
        if path in budgets and size > budgets[path]:
            failures.append(
                f"core source exceeds its reviewed size budget ({budgets[path] // 1024} KiB): {path.relative_to(ROOT)}"
            )

    for warning in warnings:
        print("WARN:", warning)
    for failure in failures:
        print("FAIL:", failure)
    if failures:
        return 1
    print("Static architecture and safety checks passed.")
    return 0


def gradle_task(task: str) -> int:
    return run([str(GRADLE), task, "--console=plain"])



def smoke(_: argparse.Namespace) -> int:
    """Compile and run the platform-independent keyboard/editor core with tiny Android API stubs."""
    javac = shutil.which("javac")
    java = shutil.which("java")
    if not javac or not java:
        print("FAIL: Java JDK is required for the offline core smoke test.", file=sys.stderr)
        return 1
    sources = [
        ROOT / "tools/smoke-stubs/android/os/Build.java",
        ROOT / "tools/smoke-stubs/android/os/Bundle.java",
        ROOT / "tools/smoke-stubs/android/text/InputType.java",
        ROOT / "tools/smoke-stubs/android/content/Context.java",
        ROOT / "tools/smoke-stubs/android/content/Intent.java",
        ROOT / "tools/smoke-stubs/android/content/ClipDescription.java",
        ROOT / "tools/smoke-stubs/android/net/Uri.java",
        ROOT / "tools/smoke-stubs/android/view/inputmethod/EditorInfo.java",
        ROOT / "tools/smoke-stubs/android/view/inputmethod/InputConnection.java",
        ROOT / "tools/smoke-stubs/android/view/inputmethod/InputContentInfo.java",
        ROOT / "tools/smoke-stubs/com/elgabo45/multikeyboard/util/Prefs.java",
        ROOT / "tools/smoke-stubs/com/elgabo45/multikeyboard/util/ClipboardImageStore.java",
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/input/Key.java",
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/input/Language.java",
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/input/LatinLayoutProfile.java",
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/input/KeyRowBuilder.java",
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/input/ScriptLayoutBuilder.java",
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/input/KeyboardLayout.java",
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/input/JapaneseInput.java",
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/input/InputSecurityPolicy.java",
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/input/ImageCommitSupport.java",
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/input/EditorSession.java",
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/input/ClipboardSuggestionPolicy.java",
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/input/ImageContentCommitter.java",
        ROOT / "app/src/main/java/com/elgabo45/multikeyboard/util/ClipboardEntry.java",
        ROOT / "tools/smoke/CoreSmoke.java",
    ]
    missing = [str(path.relative_to(ROOT)) for path in sources if not path.is_file()]
    if missing:
        print("FAIL: smoke source missing: " + ", ".join(missing), file=sys.stderr)
        return 1
    with tempfile.TemporaryDirectory(prefix="multikeyboard-smoke-") as output:
        command = [javac, "-encoding", "UTF-8", "-d", output] + [str(path) for path in sources]
        result = run(command)
        if result:
            return result
        return run([java, "-cp", output, "CoreSmoke"])


def hotspots(_: argparse.Namespace) -> int:
    sources = sorted(JAVA_ROOT.rglob("*.java"), key=lambda path: path.stat().st_size, reverse=True)
    print("Largest Java source files:")
    for path in sources[:20]:
        print(f"  {path.stat().st_size:>8} bytes  {path.relative_to(ROOT)}")
    return 0


def verify(_: argparse.Namespace) -> int:
    result = static_check(_)
    if result:
        return result
    result = smoke(_)
    if result:
        return result
    for task in ("spotlessCheck", ":app:testDebugUnitTest", ":app:lintDebug", ":app:assembleDebug"):
        result = gradle_task(task)
        if result:
            print(f"STOP: {task} failed (exit {result}).", file=sys.stderr)
            return result
    return 0


def parser() -> argparse.ArgumentParser:
    command_parser = argparse.ArgumentParser(
        prog="mk", description="MultiKeyboard build, test, and safety CLI"
    )
    subparsers = command_parser.add_subparsers(dest="command", required=True)
    subparsers.add_parser("doctor", help="inspect Java, Android SDK, and Gradle prerequisites").set_defaults(func=doctor)
    subparsers.add_parser("check", help="run offline architecture and safety checks").set_defaults(func=static_check)
    subparsers.add_parser("smoke", help="compile and run pure-Java layout/editor regressions offline").set_defaults(func=smoke)
    subparsers.add_parser("hotspots", help="list the largest Java sources to guide refactoring").set_defaults(func=hotspots)
    subparsers.add_parser("format", help="apply the repository Java formatter").set_defaults(func=lambda _: gradle_task("spotlessApply"))
    subparsers.add_parser("format-check", help="check Java formatting").set_defaults(func=lambda _: gradle_task("spotlessCheck"))
    subparsers.add_parser("test", help="run Android unit tests").set_defaults(func=lambda _: gradle_task(":app:testDebugUnitTest"))
    subparsers.add_parser("lint", help="run Android lint").set_defaults(func=lambda _: gradle_task(":app:lintDebug"))
    subparsers.add_parser("build", help="build the debug APK").set_defaults(func=lambda _: gradle_task(":app:assembleDebug"))
    subparsers.add_parser("verify", help="run static checks, formatting, tests, lint, and APK build").set_defaults(func=verify)
    return command_parser


def main() -> int:
    args = parser().parse_args()
    return int(args.func(args))


if __name__ == "__main__":
    raise SystemExit(main())
