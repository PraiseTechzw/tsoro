# Release Guide — APK, AAB & Google Play Publishing

Tsoro ships with two GitHub Actions workflows in `.github/workflows/`:

1. **`ci.yml`** — Runs on pull requests to `main`/`master` and manual dispatch (`JDK 21`, restores `debug.keystore` from `debug.keystore.base64`, runs `testDebugUnitTest`, builds `assembleDebug`, and runs `server-arbiter` tests).
2. **`release.yml`** — Runs **automatically on every push to `main`/`master`**, on version tag pushes (`v*`, e.g., `v1.0.0`), and via manual **Actions → Release APK/AAB & Play Store → Run workflow**.

## Required GitHub Secrets

Configure these under **Repository → Settings → Secrets and variables → Actions**:

| Secret Name | Required For | Description |
| :--- | :--- | :--- |
| `KEYSTORE_BASE64` | Signed APK / AAB | Base64-encoded upload keystore (`base64 -w 0 my-upload-key.jks`) |
| `STORE_PASSWORD` | Signed APK / AAB | Keystore password |
| `KEY_ALIAS` | Optional (defaults to `upload`) | Signing key alias |
| `KEY_PASSWORD` | Signed APK / AAB | Signing key password |
| `PLAY_SERVICE_ACCOUNT_JSON` | Play Store Upload | Google Play Console API service account JSON with release permissions |
| `ADMOB_APP_ID` / `ADMOB_BANNER_ID` / `ADMOB_REWARDED_ID` / `ADMOB_INTERSTITIAL_ID` | Optional | Production AdMob IDs (defaults to Google test IDs if omitted) |
| `GOOGLE_SERVICES_JSON_BASE64` | Optional (Firebase / Google Sign-In) | Base64-encoded `app/google-services.json` (`base64 -w 0 app/google-services.json`) if excluded from Git. Builds still succeed without it, though Google Sign-In and Firebase require it at runtime. |

> If signing secrets are absent, `release.yml` automatically restores the debug keystore, builds an installable debug-signed fallback APK (`tsoro-<tag>-debug-signed.apk`), generates `SHA256SUMS.txt`, and still publishes the GitHub Release cleanly.

## How Releases & Tags Are Created

Option 1 — **Automatic on push to `main`/`master`**:
Every push to `main` automatically creates a version tag (`v<versionName>.<run_number>`, e.g., `v1.0.1`), extracts release notes from `CHANGELOG.md`, and publishes the **Latest** GitHub Release with the downloadable APK (and AAB if signing secrets are configured).

Option 2 — Push a specific version tag:

```bash
git tag v1.0.0
git push origin v1.0.0
```

Option 3 — Trigger manually from GitHub:
Open **Actions → Release APK/AAB & Play Store → Run workflow**, optionally enter a `release_tag` (e.g. `v1.0.0`), and click **Run workflow**.

All three options run:
- Full JVM unit test suite & `server-arbiter` test suite (on JDK 21 & Node 20)
- Keystore validation (`keytool -list`) when signing secrets are configured
- Production-signed Release APK (`tsoro-<tag>-release.apk`) and Android App Bundle (`tsoro-<tag>-release.aab`), or debug-signed fallback APK when secrets are absent
- `SHA256SUMS.txt` checksum generation and `BUILD_INFO.txt`
- Automated **GitHub Release** (and Git tag if not already present) under the repository's **Releases** page with changelog release notes — pre-release flags set automatically for tags containing `-`, e.g., `v1.0.0-beta.1`
- Optional upload to **Google Play Internal Testing** track when `PLAY_SERVICE_ACCOUNT_JSON` is configured and pushing a `v*` tag or checking `publish_play_internal`

## Local Release Verification

```bash
./gradlew :app:testDebugUnitTest --no-daemon
./gradlew :app:assembleDebug --no-daemon
./gradlew :app:assembleRelease :app:bundleRelease --no-daemon
```

> Never commit `*.jks`, `debug.keystore`, `local.properties`, or service account JSON files to Git.
