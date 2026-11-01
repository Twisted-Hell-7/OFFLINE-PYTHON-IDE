# Offline Python IDE for Android

A Kotlin/Jetpack Compose Android IDE starter with an embedded CPython 3.11 runtime, app-private project storage, syntax-colored editing, and pure-Python package installation.

## Build

Requirements: Android SDK 36, JDK 17+, and network access the first time Gradle resolves dependencies. The Gradle wrapper is included.

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

Install the debug APK with Android platform tools:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Current features

- Kotlin-only Android app code; Jetpack Compose Material 3, Hilt, MVVM, repository interfaces, coroutines/Flow, and Navigation Compose.
- Embedded CPython 3.11 for local script execution, persistent project-scoped sessions, stdout/stderr capture, queued `input()` lines, tracebacks, line-event timeout checks, and cooperative stop requests.
- Internal multi-project workspace, autosave, file/folder creation, rename/delete, local file import, and multiple open editor tabs.
- Python lexical highlighting, line-number gutter, smart indentation/bracket pairing, find/replace, go-to-line, font sizing, and basic keyword/builtin completion.
- On-demand `pip` installs from PyPI, including dependencies, restricted to pure-Python wheels; installed files remain in app storage and can be imported offline afterward.
- Offline package install from pure-Python `py*-none-any` wheels or ZIP source archives, with path traversal and archive-size guards.
- Dark/light theme, Android dynamic colors, and adjustable execution timeout.

## Boundaries to know

The app connects to PyPI only when the user explicitly starts an online package install; normal editor use and later runs of installed packages do not need a connection. PyPI installs resolve dependencies but accept only universal pure-Python wheels (`py*-none-any`): native Android wheels and source builds are unsupported. Local wheel and ZIP installs remain available. Android's Internet permission is app-wide, so user-written Python scripts can also make network requests if they choose to do so. The embedded CPython interpreter is native runtime code distributed through Chaquopy; authored Android app sources are Kotlin, but the CPython engine itself is not Kotlin. Python runs inside the app process under Android's app UID, not in a separately hardened process. Timeout and stop checks run between Python line events; they cannot interrupt a blocking native call until it returns. The current screen implements a practical offline IDE MVP, not every advanced debugger, REPL, external-storage, multi-terminal, or Android ABI package feature listed in the source plan.

## Testing

The host-side suite contains exactly 1,000,000 deterministic property checks across editor line mapping, lexical-highlight offsets, smart insertion, search, and replacement. It tests Kotlin editor logic; it is not one million full Android UI launches or Python interpreter runs. Android instrumentation coverage is separate and requires an emulator/device.
