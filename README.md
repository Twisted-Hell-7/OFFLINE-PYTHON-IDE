<div align="center">

# Offline Python IDE

**A local-first Python workspace for Android.**

Write, organize, and run Python 3.11 scripts on your device—with your projects and installed pure-Python packages kept in app storage.

![Android](https://img.shields.io/badge/Android-API%2026%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2.20-7F52FF?logo=kotlin&logoColor=white)
![Python](https://img.shields.io/badge/Python-3.11-3776AB?logo=python&logoColor=white)
![UI](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)

</div>

---

## At a glance

| Edit | Run | Keep it local |
| --- | --- | --- |
| Syntax colors, line numbers, smart indentation, bracket pairing, find and replace, go to line, and lightweight completions. | Embedded CPython 3.11, an output console, `input()` support, tracebacks, project-scoped sessions, and a configurable timeout. | Multiple projects and files, autosave, local archive installs, and installed packages are stored in the app's private space. |

## What you can do

- **Work across projects and files.** Create and switch projects; create, import, rename, and delete files; and keep multiple editor tabs open.
- **Write comfortably on a phone.** Use Python syntax highlighting, a line-number gutter, smart indentation and bracket/quote pairing, search and replace, go-to-line, adjustable text size, and basic keyword/builtin completions.
- **Run Python on-device.** Execute scripts with embedded CPython 3.11, inspect standard output and errors, respond to queued `input()` lines, and restart a project's interpreter session.
- **Use packages online or offline.** Start a PyPI install when you choose, or import a supported package archive from device storage. Installed packages stay available for later offline runs.
- **Make the interface yours.** Choose light or dark appearance, use Android dynamic colors, and set an execution timeout.

## Build and install

### Requirements

- JDK 17 or newer
- Android SDK Platform 36
- Python 3 available on `PATH` for the Chaquopy build (or set `CHAQUOPY_BUILD_PYTHON` to its executable)
- Internet access for the first Gradle dependency resolution

### Build

```bash
git clone https://gitlab.com/lenkasunil722/offline-python-ide.git
cd offline-python-ide
./gradlew :app:assembleDebug
```

On Windows, use `gradlew.bat :app:assembleDebug`.

Install the debug build on a connected Android device with Android Platform Tools:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The app supports **Android API 26 and newer** and currently packages `arm64-v8a` and `x86_64` native ABIs.

## Tests

Run the host-side unit tests, Android lint, and instrumentation APK build with:

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
./gradlew :app:assembleDebugAndroidTest
```

The editor-core unit suite includes one million deterministic property checks across highlighting, line mapping, smart insertion, search and replacement, and completions. That count describes editor-logic checks—not full app launches or Python runs. An Android runtime smoke test is included separately; run it on a connected device or emulator with:

```bash
./gradlew :app:connectedDebugAndroidTest
```

## Package and network support

Normal editing and running of scripts—and later use of already-installed packages—work without a network connection. **PyPI access happens only when you explicitly start an online install.** PyPI installs resolve dependencies but accept only universal, pure-Python wheels tagged `py*-none-any`. You can also install supported pure-Python wheels or ZIP source archives from device storage.

Native/Android wheels and source builds are not supported. Installed packages have a 250 MB storage cap. Because the app has Android's Internet permission, Python scripts you write can also make their own network requests if they choose to.

## How it is put together

The app is written in Kotlin with Jetpack Compose and Material 3. A ViewModel coordinates the editor and project/package screens; domain interfaces separate editor logic, project storage, and Python execution. Chaquopy embeds CPython 3.11 for user-authored scripts, while projects and package files live in app-private storage.

## Runtime notes

Python runs inside the app process under Android's app UID; it is not isolated in a separately hardened process. The configurable timeout and stop request are cooperative checks at Python line events. They cannot interrupt a blocking native call until that call returns. Treat scripts and imported code as code you trust.
