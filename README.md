<p align="center">
  <img src="docs/assets/tsoro_hero_banner.jpg" alt="Tsoro carved wooden board showcase" width="100%" />
</p>

<h1 align="center">TSORO — Zimbabwean Traditional Board Games</h1>

<p align="center">
  <strong>Four authentic Southern African board games in one tactile Material 3 Jetpack Compose collection.</strong>
</p>

<p align="center">
  <a href="https://github.com/PraiseTechzw/tsoro/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/PraiseTechzw/tsoro/ci.yml?label=CI&labelColor=2E7D32&color=white&logo=githubactions" alt="CI Status" /></a>
  <a href="https://github.com/PraiseTechzw/tsoro/actions/workflows/release.yml"><img src="https://img.shields.io/github/actions/workflow/status/PraiseTechzw/tsoro/release.yml?label=Release&labelColor=1565C0&color=white&logo=githubactions" alt="Release Status" /></a>
  <img src="https://img.shields.io/badge/Kotlin-2.x-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Firebase-Firestore%20%2B%20Functions-FFCA28?logo=firebase&logoColor=black" alt="Firebase" />
  <img src="https://img.shields.io/badge/License-MIT-blue.svg" alt="MIT License" />
  <img src="https://img.shields.io/badge/minSdk-24-6DB33F?logo=android&logoColor=white" alt="minSdk 24" />
  <img src="https://img.shields.io/badge/targetSdk-37-6DB33F?logo=android&logoColor=white" alt="targetSdk 37" />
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

## Screenshots

<p align="center">
  <img src="docs/screenshots/splash.png" alt="Animated Tsoro splash screen" width="32%" />
  <img src="docs/screenshots/main-menu.png" alt="Main menu with game carousel" width="32%" />
  <img src="docs/screenshots/gameplay-tsoro.png" alt="Tsoro 4-Row gameplay with flying stone arc" width="32%" />
</p>

<p align="center">
  <img src="docs/screenshots/gameplay-draft.png" alt="Draft 8×8 checkers gameplay" width="32%" />
  <img src="docs/screenshots/gameplay-yematatu.png" alt="Tsoro Yematatu alignment game" width="32%" />
  <img src="docs/screenshots/gameplay-yemutwelve.png" alt="Tsoro Yemutwelve mill game" width="32%" />
</p>

<p align="center">
  <img src="docs/screenshots/result-dialog.png" alt="Match result dialog with confetti" width="32%" />
  <img src="docs/screenshots/settings.png" alt="Settings with volume slider and reminder picker" width="32%" />
  <img src="docs/screenshots/online-lobby.png" alt="Online multiplayer lobby with room codes" width="32%" />
</p>

> 📸 **Screenshots are rendered from Compose UI previews and device captures. Add your own to `docs/screenshots/` and reference them above.**

---

## Animation Showcase

Every screen and interaction in Tsoro is animated with Jetpack Compose — no static placeholders.

| Animation | Where | Feel |
| :--- | :--- | :--- |
| **Splash emblem spring** | Launch screen | Carved mukwa crest scales up with spring physics, rotating gold shimmer ring, orbiting heritage color dots |
| **Flying stone arcs** | GameScreen | Nhodo pebbles fly on a parabolic arc with ground shadow, trailing glow halo, and scale-on-lift |
| **Ripple shockwave** | GamePit | Expanding ring on stone landing or capture, theme-colored (emerald/terracotta) |
| **Pebble settle bounce** | GamePit | Spring physics bounce when stone count changes (stiffness 460, damping 0.52) |
| **Capture counter** | GameScreen | Floating `+N Captured!` pill rises and scales with sine ease-out |
| **Particle burst** | GameResultDialog | 28 celebratory emerald/gold/terracotta sparks on match win |
| **Animated board preview** | MainMenu / Guide | Infinite loop showing sowing, capture, and mill mechanics per game |
| **Turn pulse dot** | TsoroPlayerBanner | Active player indicator pulses 0.85→1.28 scale with reverse repeat |
| **Guided tour pills** | GuidedTourOverlay | Progress pills fill with spring scale as tips advance |
| **Stone selection** | CarvedNaturalStonePiece | 1.15× spring scale + slight rotation when selected |
| **Modal entry/exit** | GameResultDialog, ActionSheet | Slide-in vertically + fade, scale-out on dismiss |
| **Tab icon bounce** | CollectionHubScreen | Active tab icons bounce and tilt with spring animation |
| **Count badge** | GamePit | AnimatedContent scale-in/fade-in + scale-out/fade-out for pit stone counts |

All animations respect `androidx.core.animation` duration scales and can be gated by system "Remove animation scale" accessibility settings.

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
│   ├── src/main/
│   │   ├── java/com/example/
│   │   │   ├── core/         # Shared game chrome, outcome dialogs, models, particles, animations
│   │   │   ├── engine/       # Pure Kotlin Tsoro 4-Row rules engine & AI
│   │   │   ├── games/        # Draft 8x8, Yematatu & Yemutwelve engines, AI & UI
│   │   │   ├── features/     # Hub, Stats, Progression
│   │   │   ├── online/       # Firebase Auth, Firestore repository, Elo & ViewModel
│   │   │   ├── feedback/     # Offline 22.05kHz PCM SoundPool synthesizer + haptics
│   │   │   ├── ui/           # Screens, theme tokens, reusable standard app parts
│   │   │   ├── viewmodel/    # UI state holders
│   │   │   ├── notifications/# Streak reminder receivers
│   │   │   ├── ads/          # AdMob banner placeholder
│   │   │   └── billing/      # Play Billing subscription
│   │   ├── res/              # Drawables, values, mipmap icons, XML configs
│   │   └── AndroidManifest.xml
│   ├── src/test/             # JVM unit tests (engine, AI, audio, persistence, progression)
│   └── src/androidTest/      # Instrumented Compose UI tests
├── server-arbiter/           # Cloud Functions 2nd Gen authoritative move validator + tests
├── firestore.rules           # Hardened Firestore rules (current dev/transition rules)
├── firestore.production.locked.rules  # Zero-client-write rules for cutover after arbiter deploy
├── docs/                     # Architecture, rules, security, UI parts audit & release guide
│   ├── assets/               # Hero banner, collection grid
│   └── screenshots/          # Device screenshots (add your own)
├── .github/                  # CI & Release/Play Store workflows, issue & PR templates
│   └── workflows/
│       ├── ci.yml            # Tests + debug APK on push/PR
│       └── release.yml       # Signed APK/AAB + GitHub Release + Play Store
├── gradle/
│   └── libs.versions.toml    # Version catalog (Kotlin 2.x, Compose BOM 2026.06, AGP 9.1)
├── build.gradle.kts          # Root build (plugins only)
├── settings.gradle.kts       # Module includes + plugin resolution
├── CHANGELOG.md              # Keep a Changelog format
├── CONTRIBUTING.md           # Contribution guidelines
├── SECURITY.md               # Security policy
├── LICENSE                   # MIT
└── README.md                 # This file
```

---

## Quick Start

### Prerequisites
- **Android Studio** (Koala/Ladybug or newer) with **JDK 17**
- **Node.js 20+** (for `server-arbiter` and Firestore rules tests)
- **Android SDK** API 24–37 installed

### Run Android Tests & Build Debug APK
```bash
# Clone the repository
git clone https://github.com/PraiseTechzw/tsoro.git
cd tsoro

# Run JVM unit tests (70+ engine, AI, audio, persistence, progression tests)
./gradlew :app:testDebugUnitTest --no-daemon

# Build debug APK
./gradlew :app:assembleDebug --no-daemon

# Install on connected device/emulator
./gradlew :app:installDebug --no-daemon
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

## CI/CD

Automated builds and releases live in `.github/workflows/`:

| Workflow | Triggers | What it does |
| :--- | :--- | :--- |
| **`ci.yml`** | Push/PR to `main`/`master`, `workflow_dispatch` | Runs Android JVM unit tests, builds debug APK, runs server-arbiter unit tests, uploads APK artifact |
| **`release.yml`** | Tag push (`v*`), `workflow_dispatch` | Builds signed APK & AAB, generates SHA-256 checksums, publishes GitHub Release with release notes from CHANGELOG, optionally uploads AAB to Google Play Internal Testing |

### CI Status Badges
- [CI Pipeline](https://github.com/PraiseTechzw/tsoro/actions/workflows/ci.yml)
- [Release Pipeline](https://github.com/PraiseTechzw/tsoro/actions/workflows/release.yml)

See [`docs/RELEASE_GUIDE.md`](docs/RELEASE_GUIDE.md) for the exact secrets checklist (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`, `PLAY_SERVICE_ACCOUNT_JSON`, `GOOGLE_SERVICES_JSON_BASE64`).

---

## Documentation

| Doc | Description |
| :--- | :--- |
| [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) | Clean modular design, state flow, persistence & audio synthesis |
| [`docs/GAME_RULES.md`](docs/GAME_RULES.md) | Authentic rules and house variants for all four games |
| [`docs/MULTIPLAYER_SECURITY.md`](docs/MULTIPLAYER_SECURITY.md) | Threat model, Firestore rules, arbiter functions & cutover guide |
| [`docs/UI_PARTS_AUDIT.md`](docs/UI_PARTS_AUDIT.md) | 16-part mobile UI audit table & top 5 ranked improvements |
| [`docs/RELEASE_GUIDE.md`](docs/RELEASE_GUIDE.md) | Signing, GitHub Releases, tags & Google Play Internal Testing |
| [`CHANGELOG.md`](CHANGELOG.md) | Version history (Keep a Changelog format) |
| [`CONTRIBUTING.md`](CONTRIBUTING.md) | How to contribute |
| [`SECURITY.md`](SECURITY.md) | Security policy & disclosure |

---

## License

Licensed under the [MIT License](LICENSE).
