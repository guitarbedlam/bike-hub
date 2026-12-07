# Maintainer release procedure

## Usual path: GitHub Actions

Start-page changes (anything in `web/`) need no release: merging to `main` redeploys
GitHub Pages through `.github/workflows/pages.yml`.

For an app change:

1. Raise `versionCode` and `versionName` in `AndroidManifest.xml` in the PR.
2. After merging, tag that commit `v<versionName>` (for example `v1.0.1`) and push the tag.
3. `.github/workflows/release.yml` tests, builds, signs and publishes the APK,
   `update.json` and `SHA256SUMS` as a GitHub release. The bike offers it within six hours.

### One-time setup

1. **Pages:** repository Settings → Pages → Source: **GitHub Actions**.
2. **Signing key**, created once on your own computer and backed up in a password
   manager. Losing it means a manual reinstall on the bike.

   ```sh
   keytool -genkeypair -keystore bikehub-release.p12 -storetype PKCS12 \
     -alias bikehub -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Bike Hub"
   base64 -w0 bikehub-release.p12 > bikehub-release.b64   # macOS: base64 -i bikehub-release.p12
   ```

3. **Secrets** (Settings → Secrets and variables → Actions): `BIKEHUB_KEYSTORE_BASE64`
   with the contents of the `.b64` file, and `BIKEHUB_KEYSTORE_PASSWORD`. Delete the
   `.b64` file afterward.
4. **Optional pin:** after the first release, copy the printed signer SHA-256 into a
   repository *variable* `BIKEHUB_EXPECTED_SIGNER_SHA256`. Later releases signed with any
   other key are then refused.

## Manual path

The default `./build.sh` creates a developer APK and never publishes. Release mode
uses an existing, persistent private key outside this checkout. Never commit that
key, its password, a machine-specific path or generated APKs. Losing the key means
existing installations cannot accept future in-place updates; keep a secure backup.

### Prepare locally

1. Start from reviewed source on the current default branch. Increase both
   `versionCode` and `versionName` in `AndroidManifest.xml` for every release. Use
   a three-part numeric version name, such as `1.0.1`; never reuse a published tag.
2. Run `./scripts/test.sh` and `./build.sh`, then complete the relevant checks in
   [testing](testing.md). Review the final diff and pass the required PR check.
3. Set signing variables in your local environment (or obtain them from a password
   manager). Supply an existing key outside the repository:

   ```sh
   export BIKEHUB_RELEASE_KEYSTORE=/secure/location/bikehub-release.p12
   export BIKEHUB_RELEASE_KEY_ALIAS=bikehub
   # Set BIKEHUB_KEYSTORE_PASSWORD securely in this shell.
   # BIKEHUB_KEY_PASSWORD is optional; defaults to the keystore password.
   ./build.sh --release
   ```

   The build deliberately refuses to generate a replacement release key. Passwords
   are passed to Android's signing tool through environment-variable references,
   not embedded in command-line arguments. Clear them from your shell afterward.
4. Release mode verifies the APK signature and prepares
   `dist/release/v<VERSION>/BikeHub-<VERSION>.apk`, `update.json` and `SHA256SUMS`.
   The preparer checks the APK package and version against the manifest, rejects
   debuggable APKs and, when `BIKEHUB_EXPECTED_SIGNER_SHA256` is set, refuses any
   other signing certificate. Compare the printed fingerprint before publishing. Optionally
   regenerate metadata with short plain-text notes:

   ```sh
   python3 scripts/prepare-release.py dist/BikeHub-release.apk \
     --notes 'What changed in this release.'
   ```

   Set `ANDROID_SDK_ROOT`, or supply `--build-tools` with your SDK's
   `build-tools/35.0.0` directory. Never prepare the developer APK for distribution.
5. Install the signed release with `adb -s SERIAL install -r` on the intended test
   tablet. Check Home, favorites, overlay behavior and the installer flow before
   publishing. Never uninstall or clear app data to resolve signature errors.

### Publish the reviewed release

Merge the reviewed PR through the protected default branch first. Tag that exact
commit `v<VERSION>`, then create a GitHub release in `guitarbedlam/bike-hub` with
**all three prepared files** attached. Review version, checksums, certificate and
release notes together. Use a draft while uploading, then publish once all assets
are present. Do not mark an experimental release as the latest stable release.

The updater reads `releases/latest/download/update.json`. Its `apkUrl` points to the
versioned release tag so the selected APK stays fixed even if a newer release is
published during the download. The SHA-256 in that manifest must match the attached
APK exactly. `SHA256SUMS` supports manual verification of the APK and metadata.

Release metadata contains `versionCode`, `versionName`, `packageName`, `apkUrl`,
`sha256` and optional `notes`. The updater also independently verifies the APK's
package, newer version code and signing certificate against the installed app.
Metadata alone cannot authorize another signing key. Installation requires the
user's explicit Android installer confirmation.

After publishing, download the assets from GitHub, verify checksums/signature and
confirm the release is offered to an older official build. Record what was actually
tested; do not claim physical-device checks that were unavailable. Keep signing
material local and private; ordinary PR CI needs no signing or publication secrets.
