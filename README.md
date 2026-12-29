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

## Build and verify

Only the original v8 APK was available for this revision, so the repository includes a reproducible bytecode patch rather than the original Android Java source.

Requirements: Python 3.10+ and the `cryptography` package.

```sh
python -m pip install -r requirements.txt
python tools/patch.py base/lockscreennotificationfix-v8.apk unsigned.apk
python tools/sign.py unsigned.apk lockscreennotificationfix-v10.apk signing-key.pem
python tools/test_patch.py base/lockscreennotificationfix-v8.apk lockscreennotificationfix-v10.apk
```

Signing requires the owner's private signing key for compatible updates; it is not included here. If a new signing key is generated, the resulting build cannot update the official v9/v10 installations in place.

The verification script checks DEX method preservation, simulated call and keyguard states, the deferred retry and interrupted snooze handling, and the APK v2 signature. It is not an Android device test.

## Release pipeline

GitHub Actions rebuilds the unsigned APK, verifies the pre-signed release APK against the rebuilt manifest and DEX, checks its signing certificate and release version, and runs the regression tests. A successful push to `main` publishes the version in `release.json` as a GitHub Release (with an APK and SHA-256 checksum). Pushing a matching version tag or manually running the workflow also works. Pull requests only verify; they never publish.

For a new version, update the patch and regression tests, increment the manifest version, sign the new APK using the private key kept outside the repository, place the signed APK in `downloads/`, update `release.json`, and add matching release notes in `releases/`. Commit the changes to `main`. The workflow refuses a different APK for an existing release tag.

The private signing key is **never** committed, uploaded to GitHub, or needed by Actions. If another person builds locally with their own key, they must uninstall the official build before installing their independently signed build.
