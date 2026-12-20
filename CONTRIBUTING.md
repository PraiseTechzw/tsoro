# Contributing to Tsoro

Thank you for helping preserve and polish Zimbabwean traditional board games on Android.

## Development Workflow

1. **Fork & branch** from `main`:
   ```bash
   git checkout -b feat/your-feature-name
   ```
2. **Keep game engines pure & offline-first**:
   - Rules engines live in `engine/` and `games/*/engine/` with zero Android/Firebase imports.
   - Any rule or AI change must include JVM unit tests under `app/src/test/`.
   - Any online move-validation change must be mirrored in `server-arbiter/` with passing `node --test` coverage.
3. **UI & Accessibility Standards**:
   - Use `MaterialTheme.colorScheme` / `LocalNeumorphicColors` instead of hardcoded hex values inside Composables.
   - Enforce `48.dp` minimum touch targets on every clickable control.
   - Provide non-null `contentDescription` on meaningful icons and images.
   - Prefer shared components from `core/components/` and `ui/components/StandardAppParts.kt`.
4. **Never commit secrets**:
   - Do not commit `local.properties`, keystores (`*.jks`, `*.keystore`), or service-account JSON files.
   - Use GitHub Actions Secrets for CI/CD signing and Google Play uploads.

## Checks Before Opening a PR

```bash
./gradlew :app:testDebugUnitTest --no-daemon
./gradlew :app:assembleDebug --no-daemon
node --test server-arbiter/arbiter.test.mjs
```

Open a pull request using the provided PR template and describe how you tested the change.
