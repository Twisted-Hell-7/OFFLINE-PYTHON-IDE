<div align="center">

# Offline Python IDE

**A local-first Python workspace for Android.**

Write, organize, and run Python 3.11 scripts on your phone or tablet. Your projects and installed packages stay in the app's private storage, so everyday editing and execution work offline.

![Android](https://img.shields.io/badge/Android-API%2026%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2.20-7F52FF?logo=kotlin&logoColor=white)
![Python](https://img.shields.io/badge/Python-3.11-3776AB?logo=python&logoColor=white)
![UI](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)
![Build](https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE/actions/workflows/android-release.yml/badge.svg)

</div>

---

## Overview

Offline Python IDE is a native Android app built with Kotlin, Jetpack Compose, and Material 3. It embeds CPython 3.11 with Chaquopy, providing a practical, on-device environment for editing small Python projects, running scripts, and managing compatible pure-Python packages.

| Create | Edit | Run | Extend |
| --- | --- | --- | --- |
| Keep multiple projects, folders, and files in a local workspace. | Use syntax colors, line numbers, smart insertion, tabs, search, and go-to-line. | Run CPython on-device and inspect console output, errors, and tracebacks. | Install pure-Python wheels online from PyPI or from a local archive for offline use. |

## Features

### Project workspace

- Create and switch between projects, each with its own app-private workspace.
- Create Python files and folders; import a file from device storage; rename or delete workspace items.
- Open multiple files in editor tabs. Changes are saved to the local workspace.

### Code editor

- Python syntax coloring and a line-number gutter.
- Smart indentation when starting a new line and automatic bracket/quote pairing.
- Find and replace with an optional match-case setting, plus go-to-line.
- Basic completion for Python keywords and built-ins—not a full language server or type-aware autocomplete.
- Adjustable monospace text size, line wrapping, and a current line/column indicator.

### Python execution

- Embedded CPython **3.11**, running locally through Chaquopy.
- Separate standard output and error display, tracebacks, and execution duration.
- `input()` support using queued lines entered in the console before a run; enter one response per line.
- Stop and interpreter-restart controls, plus a configurable 1–120 second cooperative timeout.
- Console output is capped at 512 KiB to protect the app from runaway output.

### Package management

- Start an online PyPI install on demand, including dependencies when compatible.
- Install supported `.whl` or `.zip` archives selected from device storage.
- Review installed packages and remove them from the app's package area.
- Keep installed package files on-device so they can be imported in later offline runs.

### Appearance

- Light and dark themes, Android dynamic colors, and an adjustable editor font size.

## Documentation

The complete manual is in the [project wiki](https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE/wiki), with sources versioned in [`docs/wiki/`](docs/wiki):

- [Getting Started](https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE/wiki/Getting-Started) — install, first project, first run
- [Editor](https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE/wiki/User-Guide-Editor) · [Projects](https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE/wiki/User-Guide-Projects) · [Running Code](https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE/wiki/User-Guide-Running-Code) · [Packages](https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE/wiki/User-Guide-Packages)
- [Architecture](https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE/wiki/Architecture) · [Editor Engine](https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE/wiki/Editor-Engine) · [Python Runtime](https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE/wiki/Python-Runtime-Internals) · [Storage](https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE/wiki/Storage-and-Data-Layout)
- [Building](https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE/wiki/Building-from-Source) · [Testing](https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE/wiki/Testing) · [CI & Releases](https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE/wiki/CI-and-Releases) · [Contributing](https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE/wiki/Contributing)
- [Security](https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE/wiki/Security-and-Privacy) · [Troubleshooting & FAQ](https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE/wiki/Troubleshooting-and-FAQ) · [Roadmap & Limitations](https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE/wiki/Roadmap-and-Known-Limitations)

Publish changes with `scripts/publish-wiki.sh` (see the script header for the one-time GitHub wiki setup).

## Get started

1. Open the **Editor** screen. A starter project and `main.py` are created for a new workspace.
2. Write a script or choose **Projects** to create a project, add files/folders, or import a file.
3. Tap **Run**. Results and errors appear in the console; use its input box to queue `input()` responses for the next run.
4. Open **Packages** to install a compatible package. PyPI requires a connection only while you explicitly install online; a compatible local archive can be installed without internet.

For example, enter the following in `main.py`:

```python
name = input("Your name: ")
print(f"Hello, {name}!")
```

Enter a name in the console's stdin box, then tap **Run**.

## Build and install from source

### Requirements

- JDK 17 or newer (the GitHub Actions workflow uses JDK 17).
- Android SDK Platform 36 and Android build tools 36.0.0.
- Python 3 on `PATH` for the Chaquopy build. To use a specific executable, set `CHAQUOPY_BUILD_PYTHON`.
- Internet access for the first Gradle dependency resolution.

The Gradle wrapper is included. From the repository root:

```bash
git clone https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE.git
cd OFFLINE-PYTHON-IDE
./gradlew :app:assembleDebug
```

On Windows, use `gradlew.bat :app:assembleDebug`.

Install the generated debug APK on a connected device with Android Platform Tools:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The app supports **Android API 26 and newer** and currently packages the `arm64-v8a` and `x86_64` native ABIs.

## Tests

Run the local unit suite, lint, and instrumentation APK compilation with:

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
./gradlew :app:assembleDebugAndroidTest
```

The host-side editor suite includes one million deterministic property checks across line mapping, syntax-token bounds/types, smart insertion, search and replacement, and completions. These are editor-logic checks—not one million Android UI launches or Python interpreter runs.

An Android runtime smoke test is also included. It must be run on a connected device or emulator; building the instrumentation APK alone does not execute it:

```bash
./gradlew :app:connectedDebugAndroidTest
```

## Automatic APK builds and GitHub Releases

The repository includes a GitHub Actions workflow in [`.github/workflows/android-release.yml`](.github/workflows/android-release.yml):

- **Pull requests:** runs unit tests and lint, compiles the Android instrumentation APK, and builds the app's debug APK. The APK is kept as a workflow artifact for 30 days.
- **Every push to `main`:** does the same, then attaches the APK to a GitHub Release tagged `build-<run-number>`. These builds are marked as pre-releases.
- **Every `v*` tag push:** builds the APK and publishes it as the latest, non-pre-release GitHub Release for that tag.
- **Manual runs:** use the workflow's **Run workflow** button to build and release on demand.

Download the newest build from the [Releases page](https://github.com/Twisted-Hell-7/OFFLINE-PYTHON-IDE/releases). Open the latest entry (for example `build-3`) and use the download link at the top of its notes or the APK under **Assets**. Branch builds are marked pre-release, so `/releases/latest` redirects to the list rather than a single release. Each default-branch push adds another build release, so remove old ones if you want to keep the list short.

> **Signing note:** these are Gradle debug builds for development and testing, not production- or Play Store-signed releases. No release keystore or signing credentials are configured in this repository. A production release should use a protected signing keystore and repository secrets; debug APKs may need a clean install rather than an in-place update if their signing certificate changes.

The workflow authenticates with the repository's built-in `GITHUB_TOKEN`; no personal token is embedded. It needs **Actions enabled** for the repository and the `contents: write` permission, which the workflow declares itself. GitHub-hosted `ubuntu-latest` runners are used, so no self-hosted runner is required.

## Package compatibility and network use

| Install method | Supported | Notes |
| --- | --- | --- |
| PyPI | Yes, when you explicitly start an online install | Dependencies are resolved, but only compatible universal pure-Python wheels are accepted. |
| Local `.whl` file | Yes, for wheels tagged `py*-none-any` | Choose a wheel containing no native/compiled extension. |
| Local `.zip` archive | Yes, for supported pure-Python source archives | Archive extraction has safety checks. |
| Native Android wheels or source builds | No | ABI-specific native packages and building from source are not supported. |

Normal editing and running of scripts, plus later use of already-installed packages, do not need a network connection. The app has Android's `INTERNET` permission so the optional PyPI installer can connect; Python scripts you write can also make their own network requests if they choose to. Installed package files are subject to a 250 MB storage limit.

## Architecture and project layout

The Android application code is Kotlin. Chaquopy provides the embedded CPython runtime used to execute user-authored Python scripts.

| Path | Responsibility |
| --- | --- |
| `app/src/main/kotlin/.../ui/` | Compose screens, navigation, and the ViewModel that coordinates editor state and actions. |
| `app/src/main/kotlin/.../domain/` | Editor logic and contracts for projects, packages, and Python execution. |
| `app/src/main/kotlin/.../data/` | Chaquopy runtime bridge, app-private project repository, and package installation/storage. |
| `app/src/main/kotlin/.../di/` | Hilt dependency bindings. |
| `app/src/test/` | Host-side editor property and regression tests. |
| `app/src/androidTest/` | Device/emulator smoke test for the embedded Python runtime. |

## Runtime and security boundaries

- Projects and imported packages are stored in app-private storage, not a shared desktop-style filesystem.
- User Python executes inside the Android app process under the app's UID. It is not isolated in a separately hardened process; run code and package archives you trust.
- Stop and timeout checks are cooperative at Python line events. They cannot interrupt a blocking native call until it returns.
- Normal app use is local, but the app-wide Internet permission allows user-authored scripts to access the network.

## Troubleshooting

- **Gradle cannot find Python:** install Python 3 and ensure `python3` is on `PATH`, or set `CHAQUOPY_BUILD_PYTHON` to the executable.
- **A package will not install:** check that the wheel is universal and tagged `py*-none-any`; native extensions and source builds are not supported.
- **The APK cannot update an older CI build:** debug signing is for testing and may differ between CI runners. Uninstall the previous build and install the new APK, or configure a persistent production signing key for controlled updates.
- **The release workflow fails to publish:** confirm the repository has Actions enabled and that workflows are allowed to create releases (Settings → Actions → General → Workflow permissions → *Read and write permissions*).

For GitHub's release behavior, see [Releases](https://docs.github.com/en/repositories/releasing-projects-on-github) and [softprops/action-gh-release](https://github.com/softprops/action-gh-release), which the workflow uses to create them.
