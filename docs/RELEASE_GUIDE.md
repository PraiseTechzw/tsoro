# Release Guide — APK, AAB & Google Play Publishing

Tsoro ships with two GitHub Actions workflows in `.github/workflows/`:

1. **`ci.yml`** — Runs on every push and pull request (`testDebugUnitTest`, `assembleDebug`, and `server-arbiter` tests).
2. **`release.yml`** — Runs when pushing a version tag (`v*`, e.g., `v1.0.0`) or triggering manually via **Actions → Release APK/AAB → Run workflow**.

## Required GitHub Secrets

Configure these under **Repository → Settings → Secrets and variables → Actions**:

| Secret Name | Required For | Description |
| :--- | :--- | :--- |
| `KEYSTORE_BASE64` | Signed APK / AAB | Base64-encoded upload keystore (`base64 -w 0 my-upload-key.jks`) |
| `STORE_PASSWORD` | Signed APK / AAB | Keystore password |
| `KEY_ALIAS` | Signed APK / AAB | Signing key alias |
| `KEY_PASSWORD` | Signed APK / AAB | Signing key password |
| `PLAY_SERVICE_ACCOUNT_JSON` | Play Store Upload | Google Play Console API service account JSON with release permissions |

> If signing secrets are absent, `release.yml` still builds and uploads an unsigned verification APK/AAB and skips signing and Play upload gracefully.

## Creating a Release Tag

```bash
git tag v1.0.0
git push origin v1.0.0
```

This triggers:
- Full JVM unit test suite & `server-arbiter` test suite
- Release APK (`app-release.apk`) and Android App Bundle (`app-release.aab`) build
- `SHA256SUMS.txt` checksum generation
- Automated **GitHub Release** with attached APK, AAB, and checksums
- Optional upload to **Google Play Internal Testing** track when `PLAY_SERVICE_ACCOUNT_JSON` is configured

## Local Release Verification

```bash
./gradlew :app:testDebugUnitTest --no-daemon
./gradlew :app:assembleRelease :app:bundleRelease --no-daemon
```

> Never commit `*.jks`, `*.keystore`, `local.properties`, or service account JSON files to Git.
