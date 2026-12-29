# OppoLockscreenNotification

A no-root notification restoration utility for ColorOS. It uses Shizuku and Android's native notification system to restore eligible notifications on the lock screen without posting duplicates.

## Download

[**Download the latest APK from GitHub Releases**](https://github.com/danl12353231/OppoLockscreenNotification/releases/latest)

[All releases](https://github.com/danl12353231/OppoLockscreenNotification/releases)

Designed for the OPPO Find X9 Ultra. The v10 update has not yet been tested on a physical device. Start Shizuku, grant the app Shizuku access and notification access, enable automatic restoration, and exempt the app from battery optimisation if necessary.

The v10 APK can update v9 in place. An installation of v8 signed with the previous key must be uninstalled first.

## v10

- Confirms Android's keyguard is showing and the display is non-interactive before initiating restoration.
- Stops starting new snoozes when the screen becomes interactive or keyguard is no longer showing.
- Skips detected phone and VoIP calls.
- Uses event-driven triggers and a single bounded retry per screen-off event, without continuous polling.
- Allows already-started recovery to finish so notifications do not remain hidden.

Keyguard detection works independently of whether the lock screen requires a password. A lock that engages after the bounded retry may be missed if the keyguard callback is unavailable. Device testing on current ColorOS is still required.

## Source code

The editable Android application is in [`app/src/main`](app/src/main). It includes all 21 Java classes and the application manifest recovered from the v10 APK. Decompiled control flow was checked against the original DEX and repaired where necessary; this is a reconstructed source tree, not the lost original development project.

- `MainActivity`: setup, notification access, Shizuku and battery settings.
- `LockListener`, `ScreenWatch`, `KeyguardWatch`: event-driven screen and keyguard monitoring.
- `RestoreWorker`, `Util`: eligibility, call-state and keyguard checks, silent restoration and group handling.
- `ShizukuClient`, `NativeService`: privileged worker connection and Binder interface.

### Build from Java source

Requires JDK 21, Android SDK API 36, build-tools 36.0.0, curl and zip. Set `ANDROID_SDK_ROOT` (or `ANDROID_HOME`) to your SDK location.

```sh
sdkmanager 'platforms;android-36' 'build-tools;36.0.0'
bash scripts/build-android.sh
```

The unsigned APK is written to `build/android/OppoLockscreenNotification-unsigned.apk`. The build uses the Android 16 framework JAR as a **compile-only** dependency for the hidden notification APIs used by the Shizuku worker; it is not bundled in the APK. GitHub Actions runs the same source build and uploads the unsigned APK as a build artifact.

To test an independently signed build, create your own development key with the existing signing tool:

```sh
python -m pip install -r requirements.txt
python tools/sign.py build/android/OppoLockscreenNotification-unsigned.apk dev.apk dev-signing-key.pem
```

Never commit private signing keys. A build signed with a different key cannot update the official APK. The reconstructed source build is not byte-for-byte identical to the published v10 APK and needs on-device validation.

### Historical v10 release

The published v10 APK was produced using a reproducible patch of the original v8 APK. The legacy patch tools remain here to reproduce and verify that exact release:

```sh
python -m pip install -r requirements.txt
python tools/patch.py base/lockscreennotificationfix-v8.apk unsigned.apk
python tools/test_patch.py base/lockscreennotificationfix-v8.apk downloads/lockscreennotificationfix-v10.apk
```

## Release pipeline

The release workflow verifies the existing v10 signed APK against its reproduced payload and checks the official signing certificate and version. Successful pushes to `main` publish the version in `release.json` with its APK and SHA-256 checksum. A matching version tag or manual workflow run also works. Pull requests only verify; they never publish. Existing release assets are never overwritten.

For a new source-based release:
1. Increment `android:versionCode` and `android:versionName` in the manifest. Update the Shizuku worker version if the worker changes.
2. Build from Java and test on a physical device.
3. Sign with the owner's existing private signing key and certificate using `tools/sign.py`; place the signed APK in `downloads/`.
4. Set `"build_method": "source"` in `release.json` and update its tag, version fields, APK path and release notes. Add the appropriate notes to `releases/`.
5. Push to `main`. CI rebuilds from Java, compares all APK payload files, verifies the official signing certificate and checks the manifest version before publishing.

The historical v10 release continues to use the legacy patch verification path. No private signing key is needed in Actions.
