<p align="center">
  <img src="docs/assets/tsoro_hero_banner.jpg" alt="Tsoro carved wooden board showcase" width="100%" />
</p>

<h1 align="center">TSORO — Zimbabwean Traditional Board Games</h1>

<p align="center">
  <strong>Four authentic Southern African board games in one tactile Material 3 Jetpack Compose collection.</strong>
</p>

<p align="center">
  <a href="https://github.com/OWNER/REPO/actions/workflows/ci.yml"><img src="https://img.shields.io/badge/CI-Android%20%2B%20Arbiter-2E7D32?logo=githubactions&logoColor=white" alt="CI Status" /></a>
  <img src="https://img.shields.io/badge/Kotlin-2.x-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Firebase-Firestore%20%2B%20Functions%202nd%20Gen-FFCA28?logo=firebase&logoColor=black" alt="Firebase" />
  <img src="https://img.shields.io/badge/License-MIT-blue.svg" alt="MIT License" />
</p>

---

## Collection Showcase

<p align="center">
  <img src="docs/assets/tsoro_collection_grid.jpg" alt="Tsoro four-game carved wood collection" width="100%" />
</p>

| Game | Family | Players & Modes | AI Intelligence | Key Features |
| :--- | :--- | :--- | :--- | :--- |
| **Tsoro 4-Row** | Mancala / Sowing | vs AI, Pass & Play, Online Ranked | Minimax + Alpha-Beta, transposition table, difficulty tiers | 4×6 & 4×8 rulesets, press-and-hold move preview, flying stone arcs, mid-match autosave |
| **Draft 8×8** | Draughts / Checkers | vs AI, Pass & Play | Alpha-Beta with king & capture heuristics | Short vs Flying Kings, backward captures, *Kufuridza* (blowing) house rules |
| **Tsoro Yematatu** | 3-in-a-Row Alignment | vs AI, Pass & Play | Exact/heuristic search with threat blocking | Place + Slide/Jump phases, authentic no-capture jumping rule |
| **Tsoro Yemutwelve** | 12-Piece Mill / Alignment | vs AI, Pass & Play | Alpha-Beta mill & mobility evaluation | 16 vs 20 mill lines, protected mills, 9 or 12 starting stones |

---

## Highlights

- **Offline-first gameplay**: All four games, SoundPool procedural acoustics (carved mukwa wood clicks, soapstone pebble slides, mbira chimes), haptics, autosave, statistics, and daily puzzles work without an internet connection.
- **Tactile UI polish**: Unified celebratory match-outcome modal with mastery stars, transparent XP breakdown, confetti burst, and native Android sharing (`Intent.ACTION_SEND`), plus all 16 standard mobile app parts audited in [`docs/UI_PARTS_AUDIT.md`](docs/UI_PARTS_AUDIT.md).
- **Online Multiplayer & Security**: Google Sign-In via Jetpack Credential Manager, private 6-character room codes, public lobbies, quick matchmaking, reconnection handling, seasonal Elo leaderboards, and a server-authoritative Cloud Functions 2nd Gen arbiter in [`server-arbiter/`](server-arbiter/).
- **Adaptive & Accessible**: `48.dp` minimum touch targets, TalkBack labels across controls, dark & light stone themes, edge-to-edge system bar insets, and responsive `widthIn` layouts for phones and tablets.

---

## Repository Structure

```text
.
├── app/                      # Android Kotlin + Jetpack Compose application
│   └── src/main/java/com/example/
│       ├── core/             # Shared game chrome, outcome dialogs, models, particles
│       ├── engine/           # Pure Kotlin Tsoro 4-Row rules engine & AI
│       ├── games/            # Draft 8x8, Yematatu & Yemutwelve engines, AI & UI
│       ├── features/         # Hub, Stats, Progression
│       ├── online/           # Firebase Auth, Firestore repository, Elo & ViewModel
│       ├── feedback/         # Offline 22.05kHz PCM SoundPool synthesizer + haptics
│       └── ui/               # Screens, theme tokens, reusable standard app parts
├── server-arbiter/           # Cloud Functions 2nd Gen authoritative move validator + tests
├── firestore.rules           # Hardened Firestore rules (current dev/transition rules)
├── firestore.production.locked.rules  # Zero-client-write rules for cutover after arbiter deploy
├── docs/                     # Architecture, rules, security, UI parts audit & release guide
└── .github/                  # CI & Release/Play Store workflows, issue & PR templates
```

---

## Quick Start

### Prerequisites
- **Android Studio** (Koala/Ladybug or newer) with **JDK 17**
- **Node.js 20+** (for `server-arbiter` and Firestore rules tests)

### Run Android Tests & Build Debug APK
```bash
./gradlew :app:testDebugUnitTest --no-daemon
./gradlew :app:assembleDebug --no-daemon
```

### Run Server Arbiter Unit Tests
```bash
node --test server-arbiter/arbiter.test.mjs
```

### Run Firestore Rules Emulator Tests
```bash
FIRESTORE_EMULATOR_HOST=127.0.0.1:8085 node --test firestore.test.js
```

---

## Releases, APK/AAB & Google Play Publishing

Automated builds and releases live in `.github/workflows/`:

1. **`ci.yml`** runs on every push and pull request: executes Android JVM unit tests, builds the debug APK, and runs `server-arbiter` unit tests.
2. **`release.yml`** runs on version tags (`v*`) or manual `workflow_dispatch`:
   - Builds **APK** (`app-release.apk`) and **AAB** (`app-release.aab`)
   - Signs artifacts when `KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` GitHub Secrets are configured
   - Generates `SHA256SUMS.txt` and publishes a **GitHub Release** with attached binaries
   - Optionally uploads the signed AAB to **Google Play Internal Testing** when `PLAY_SERVICE_ACCOUNT_JSON` is configured

See [`docs/RELEASE_GUIDE.md`](docs/RELEASE_GUIDE.md) for the exact secrets checklist and cutover steps.

---

## Documentation

- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) — Clean modular design, state flow, persistence & audio synthesis
- [`docs/GAME_RULES.md`](docs/GAME_RULES.md) — Authentic rules and house variants for all four games
- [`docs/MULTIPLAYER_SECURITY.md`](docs/MULTIPLAYER_SECURITY.md) — Threat model, Firestore rules, arbiter functions & cutover guide
- [`docs/UI_PARTS_AUDIT.md`](docs/UI_PARTS_AUDIT.md) — 16-part mobile UI audit table & top 5 ranked improvements
- [`docs/RELEASE_GUIDE.md`](docs/RELEASE_GUIDE.md) — Signing, GitHub Releases, tags & Google Play Internal Testing
- [`CONTRIBUTING.md`](CONTRIBUTING.md) · [`SECURITY.md`](SECURITY.md) · [`CHANGELOG.md`](CHANGELOG.md)

---

## License

Licensed under the [MIT License](LICENSE).
