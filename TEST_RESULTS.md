# Test results

## Passed

- `:app:assembleDebug` — debug APK built successfully with the bundled pip 25.2 wheel and on-demand PyPI installer.
- `:app:assembleDebugAndroidTest` — instrumentation test APK compiled successfully.
- `:app:lintDebug` — 0 errors; 17 warnings remain.
- `:app:testDebugUnitTest` — 2 tests passed, 0 failures, 0 errors. The suite includes 1,000,000 deterministic editor-core property cases covering line mapping, highlight-token bounds/types, search and replace, smart bracket/quote pairing, indentation, and completions, plus cached line-index regression checks.
- Host-side test of the embedded Python bootstrap extracted from the Kotlin runtime — bundled pip 25.2 installed `requests==2.32.4` and its dependencies from PyPI into a site directory, and the execution helper imported `requests` from that directory without network access. A second check verified the pinned PyPI/legacy-certificate install options with `idna==3.10`. These checks validate the installer logic and pure-wheel resolution, but are not a run inside Chaquopy on Android.
- The generated debug APK contains `pip-25.2-py3-none-any.whl` as an app asset.

## Not run

The Android instrumentation APK was built but not executed on an emulator/device. The sandbox has no hardware virtualization (`/dev/kvm` absent), and its software emulator could not allocate the 7.37 GB userdata requirement with 6.5 GB free. Therefore, the actual Android network install and embedded Chaquopy runtime still need on-device verification.

The million-case count refers to editor-core property inputs—not one million app launches or Python executions. See `README.md` for current feature and network-permission boundaries.
