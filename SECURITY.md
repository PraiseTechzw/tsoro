# Security Policy

## Reporting a Vulnerability

If you discover a security issue in the Android client, Firestore rules, or `server-arbiter` Cloud Functions, please **do not** open a public GitHub issue with exploit details.

Instead, use GitHub's **Private Vulnerability Reporting** (Security tab) or contact the repository maintainer directly with:
- A clear description of the vulnerability and affected component
- Steps to reproduce or a minimal proof of concept
- Potential impact (e.g., match tampering, Elo manipulation, auth bypass)

## Architecture & Guarantees

- **Zero hardcoded secrets**: Signing keys, API keys, and Play Store service accounts are injected exclusively via AI Studio Secrets or GitHub Actions Secrets.
- **No anonymous Firebase auth**: Online multiplayer requires Google Sign-In via Jetpack Credential Manager.
- **Authoritative move validation**: See [`docs/MULTIPLAYER_SECURITY.md`](docs/MULTIPLAYER_SECURITY.md) for the transition from hardened client-transition Firestore rules (`firestore.rules`) to zero-client-write production rules (`firestore.production.locked.rules`) backed by `server-arbiter/`.
- **Supported versions**: Security fixes are applied to the latest release on `main`.
