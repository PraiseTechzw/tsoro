# Rema Digital Games — Repository Audit & Existing Game Integration Spec

**Phase**: Phase 0 (Discovery & Audit) · **Date**: 2026-12-22 · **Status**: Complete (awaiting approval for Phase 2+)

---

## 1. Executive Summary

The repository currently houses **Tsoro**, an offline-first **Android (Kotlin + Jetpack Compose)** collection containing **four playable board games** (`Tsoro 4-Row`, `Draft 8×8`, `Tsoro Yematatu`, and `Tsoro Yemutwelve`), backed by **Firebase Auth (Google Sign-In)**, **Cloud Firestore**, **Google AdMob + UMP**, **Google Play Billing**, a **Node.js Cloud Functions 2nd Gen server arbiter (`server-arbiter/`)**, and **GitHub Actions CI/Release workflows**.

The codebase is substantial and well-structured at the pure-engine level (**35,133 lines of Kotlin across 72 main files**, **2,051 lines of JVM/Robolectric tests**, and **2,216 lines in `server-arbiter/`**). However, it is currently a **single-platform Android collection**, not yet the full Rema Digital Games ecosystem (missing a web landing/archive client, relational PostgreSQL backend, email/password auth, cultural archive with moderation workflow, RBAC admin panel, friends/social graph, and multi-mechanic engine interfaces).

No existing source files were modified, renamed, or deleted during Phase 0.

---

## 2. Technology Stack & Codebase Inventory

| Layer | Current Technology | Key Locations | Status |
| :--- | :--- | :--- | :--- |
| **Client Platform** | Android (`minSdk = 24`, `targetSdk = 37`, `compileSdk = 37`), `applicationId = com.aistudio.tsorogame.zqmkvr`, `versionName = "1.0"` | `app/build.gradle.kts`, `AndroidManifest.xml` | Implemented (portrait-locked) |
| **Language / Build** | Kotlin `2.4.21`, AGP `9.1.1`, Gradle Kotlin DSL, KSP `2.3.14`, Compose BOM `2026.06.01`, Detekt `1.23.4` | `gradle/libs.versions.toml`, `build.gradle.kts` | Implemented (CI/Detekt issues noted below) |
| **UI Framework** | Jetpack Compose + Material 3 + custom `LocalNeumorphicColors` + `DesignTokens.kt` + `StandardAppParts.kt` | `app/src/main/java/com/example/ui/`, `core/components/`, `features/` | Implemented |
| **Navigation** | Custom `when (state.screen)` enum router (`AppScreen`, 13 destinations) + `HorizontalPager` inside `CollectionHubScreen` | `MainActivity.kt`, `TsoroViewModel.kt`, `HubNavigationChrome.kt` | Implemented (`navigation-compose` commented out) |
| **Game Engines (Client)** | Pure Kotlin immutable engines + Alpha-Beta AI with transposition tables | `engine/`, `games/draft/`, `games/yematatu/`, `games/yemutwelve/` | Implemented & unit-tested |
| **Game Engines (Server)** | Mirrored Node.js ESM engines (`>= 20`) inside Cloud Functions 2nd Gen | `server-arbiter/engines/*.mjs`, `server-arbiter/arbiter.mjs` | Implemented & tested locally; **not wired to Android client** |
| **Persistence (Local)** | Jetpack DataStore (`tsoro_offline_prefs`, `tsoro_collection_store`, progression store) + `SharedPreferences("tsoro_ui_prefs")` | `data/`, `core/persistence/`, `progression/`, `feedback/` | Implemented (Room commented out) |
| **Persistence (Cloud)** | Firebase Firestore (named DB `ai-studio-android-tsoro-7d1fb997-8664-47c7-93b1-88085b0b5fad`) | `firebase-blueprint.json`, `firestore.rules`, `firestore.production.locked.rules` | Transition rules active; locked rules not deployed |
| **Authentication** | Firebase Auth + Google Sign-In via Jetpack Credential Manager (`GetSignInWithGoogleOption`) | `online/GoogleAuthHelper.kt`, `ui/screens/OnlineScreens.kt` | Google Sign-In only (no email/password, recovery, verification) |
| **Audio & Haptics** | Procedural 22.05 kHz 16-bit mono PCM WAV synthesizer + `SoundPool` + Android haptics | `feedback/TsoroAudioSynth.kt`, `feedback/TsoroFeedback.kt` | Implemented (100% offline) |
| **Monetization & Consent** | Google Play Billing (`billing-ktx:9.2.1`) + Google AdMob (`play-services-ads:25.6.0`) + UMP (`user-messaging-platform:4.0.0`) | `billing/`, `ads/`, `ui/components/AdBannerPlaceholder.kt` | Implemented |
| **Notifications & Diagnostics** | `AlarmManager` daily streak reminders + boot receiver + uncaught exception hook | `notifications/`, `diagnostics/ProductionDiagnostics.kt` | Implemented |
| **CI/CD & Governance** | GitHub Actions (`ci.yml`, `release.yml`), `CODEOWNERS`, `dependabot.yml`, Detekt config, docs | `.github/`, `detekt/`, `docs/` | `release.yml` auto-releases on `main`; `ci.yml` has broken tasks (see §5) |

### Largest Source Files (Modularity Watchlist)
| File | Lines | Notes |
| :--- | ---: | :--- |
| `ui/screens/OnlineScreens.kt` | 2,129 | Auth gate, lobby, waiting room, match, leaderboard, history in one file |
| `progression/ProgressionComponents.kt` | 1,420 | Quests, campaign, weekly league, achievements, XP widgets |
| `features/home/CollectionHubScreen.kt` | 1,393 | 4-tab hub shell + drawer + quick search + settings |
| `core/components/SharedGameComponents.kt` | 1,358 | Shared board chrome, banners, result dialog, confetti |
| `ui/screens/GameScreen.kt` | 1,324 | Tsoro 4-Row gameplay screen |
| `ui/screens/WelcomeAndOnboardingScreens.kt` | 1,283 | Welcome + onboarding carousel |
| `viewmodel/TsoroViewModel.kt` | 1,166 | Central app state, navigation, Tsoro match engine, progression hooks |
| `games/draft/ui/DraftScreen.kt` | 1,032 | Draft 8×8 gameplay + house rules screen |
| `online/OnlineTsoroRepository.kt` | 968 | Direct Firestore multiplayer CRUD + Elo + leaderboard writes |

---

## 3. Existing Functionality Classification

| Capability | Status | Evidence |
| :--- | :--- | :--- |
| Tsoro 4-Row (4×6 & 4×8, vs AI, Pass & Play, autosave, preview, undo) | **Verified working** | `TsoroEngine.kt`, `TsoroAi.kt`, `TsoroEngineTest.kt`, `GameScreen.kt` |
| Draft 8×8 (3 presets, flying/short kings, backward capture, *Kufuridza*, hints, autosave) | **Verified working** | `DraftEngine.kt`, `DraftAi.kt`, `DraftEngineTest.kt`, `DraftScreen.kt` |
| Tsoro Yematatu (7-point triangle, placement + slide/jump, no-capture, autosave) | **Verified working** | `YematatuEngine.kt`, `YematatuAi.kt`, `YematatuEngineTest.kt` |
| Tsoro Yemutwelve (24-node concentric squares, 9/12 stones, 16/20 mills, flying at 3) | **Verified working** | `YemutwelveEngine.kt`, `YemutwelveAi.kt`, `YemutwelveEngineTest.kt` |
| Tsoro 4-Row Online Multiplayer (rooms, quick match, leaderboard, presence, rematch) | **Partial (transition security)** | Writes directly via `OnlineTsoroRepository.kt`; not routed through `server-arbiter/` |
| Draft / Yematatu / Yemutwelve Online Multiplayer | **Server engine ready, client missing** | Present in `server-arbiter/engines/*.mjs`; `OnlineTsoroRepository.kt` & UI lock to `TSORO_FOUR_ROW` |
| Server-authoritative Arbiter (`server-arbiter/`) | **Implemented, un-deployed / un-wired** | `arbiter.mjs` (864 LOC) + `index.js` + 8/8 unit tests; Android lacks `firebase-functions` dependency |
| Progression (XP, ranks, quests, weekly challenges, achievements, campaign stages, daily puzzle) | **Verified local-only** | `ProgressionEngine.kt`, `ProgressionStore.kt`; not synced to cloud |
| Google Sign-In | **Implemented** | `GoogleAuthHelper.kt` (Credential Manager, runtime `default_web_client_id` lookup) |
| Email/Password auth, recovery, email verification, username handle, avatar upload | **Not implemented** | Absent from codebase |
| Public web landing page & SEO game catalogue | **Not implemented** | Android app only |
| Cultural archive, provenance tags, regional variations, community submissions | **Not implemented** | Only short static descriptions in `CollectionModels.kt` & `GuideScreen.kt` |
| Admin / Moderation portal & RBAC | **Not implemented** | No admin roles in Firestore rules, arbiter, or UI |
| Friends, friend requests, invitations, blocking/reporting | **Not implemented** | Only 6-char room-code sharing & public lobby exist |
| Notifications | **Local only** | Daily streak `AlarmManager` reminder; no push/FCM/social notifications |
| PostgreSQL relational database | **Not implemented** | Currently Firestore (cloud) + DataStore (local) |

---

## 4. Deep Audit of Existing Games (Integration Focus: Tsoro & Draughts + Siblings)

### 4.1 Tsoro 4-Row (`engine/`, `viewmodel/TsoroViewModel.kt`, `ui/screens/GameScreen.kt`)
- **Language / Architecture**: Pure Kotlin `object TsoroEngine` + immutable `TsoroBoardState` + `TsoroSavedMatch` (versioned JSON wrapper with 12-step undo stack) + `TsoroAi` (`CASUAL`, `TACTICAL` 2-ply, `GRANDMASTER` iterative deepening up to depth 5, TT size 16,384, 700ms budget).
- **Rules Implemented**:
  - 4 rows × 6 or 8 pits (`ALLOWED_PITS_PER_ROW = {6, 8}`), `startingStones = 2` default (JSON validation allows `1..6`; Firestore rules restrict to `[2, 3]`).
  - Counter-clockwise sowing within player's own 2 rows (`toLoopIndex`).
  - Cascading continuation when landing in an occupied pit (safety cap `MAX_CASCADE_SOW_STEPS = 120`).
  - Column capture when landing in an empty inner pit opposite an occupied opponent inner pit (captures both opponent inner and outer pits).
  - End condition: either side empty, or `noCaptureMoves >= 120`.
- **UI & Feedback**: `GameScreen.kt` (1,324 LOC), `GamePit.kt`, `StonePebble.kt`, flying stone arcs, press-and-hold move preview, 180° rotated top player banner in Pass & Play, guided tour overlay, `HeritageOverflowMenu`, `GameResultDialog`.
- **Persistence**: Split across **two** DataStore stores (`TsoroPreferences` for settings/skins/legacy counters + `CollectionStore` for `SAVE_TSORO_FOUR_ROW`, unified stats, and match history).
- **Multiplayer**: Wired directly to Firestore via `OnlineTsoroRepository.kt` with client-side replay verification (`LocalDeterministicMoveVerifier` in `MoveAuthority.kt`).
- **Bugs / Debt to Address in Integration**:
  1. Legacy counters (`gamesPlayed`, `gamesWon`, `totalCapturedAllTime`) still live in `TsoroPreferences.kt` alongside `CollectionStore.kt` — risk of drift/double-counting.
  2. `TsoroBoardState.fromJsonObject` allows `startingStones in 1..6`, while `firestore.rules` and `server-arbiter` only allow `2` or `3`.
  3. `TsoroViewModel.kt` is 1,166 LOC mixing app-level navigation, modal flags, progression rewards, and Tsoro game state.
  4. `GameRules` does not yet carry a variation ID or cultural provenance reference (e.g., documenting which Zimbabwean community rule variant 4×6/4×8 sowing-and-capture represents).
  5. Uses `org.json.JSONObject` instead of `kotlinx.serialization`, coupling state codecs slightly to Android stubs (Robolectric tests work, but pure JVM KMP reuse would prefer `kotlinx.serialization`).
  6. **Parity gap**: `TsoroEngine.kt` and `server-arbiter/engines/tsoroEngine.mjs` are maintained separately with no automated cross-language conformance test.

### 4.2 Draft 8×8 / Draughts (`games/draft/`)
- **Language / Architecture**: Pure Kotlin `object DraftEngine` (713 LOC) + `DraftState` + `DraftSavedMatch` (v2 wrapper, 12-step undo stack) + `DraftAi` (337 LOC: `BEGINNER` random, `INTERMEDIATE` 2-ply Alpha-Beta, `EXPERT` iterative deepening up to depth 6, quiescence search, TT size 24,576, 850ms budget) + `DraftViewModel` (436 LOC) + `DraftScreen.kt` (1,032 LOC).
- **Rules Implemented**:
  - Standard 8×8 dark squares, 12 pieces per player.
  - 3 presets: `ZIMBABWE_STREET` (mandatory + max capture, backward capture for men, flying kings, stop-and-crown), `STREET_KUFURIDZA` (flying kings, crown-and-continue, *Kufuridza* blow penalty), `CLASSIC_SHORT` (short kings, no backward capture, touch-move).
  - Multi-jump chaining via `lockedJumpSquare`, threefold repetition, 40-ply no-progress limit, 20/24-ply ≤4-piece endgame limit.
  - Practice mode hints (`requestPracticeHint`).
- **Persistence**: Uses `CollectionStore` (`SAVE_DRAFT`).
- **Multiplayer**: Node engine exists in `server-arbiter/engines/draftEngine.mjs` (344 LOC); **no Android online UI or repository wiring**.
- **Cultural Classification Issue (CRITICAL)**:
  - `CollectionModels.kt` line 47 currently describes Draft as *"Zimbabwean street & household draughts..."*. Per Rema's cultural integrity mandate, **Draughts must NOT be classified as a Zimbabwean traditional game**. It must be kept available as an **existing international/adapted board game** (e.g., origin: *International / Historical European–global draughts family*, with *Zimbabwean street/household house rules such as Kufuridza* separately recorded as `COMMUNITY_SUBMITTED` or `DIGITALLY_ADAPTED` regional play variations, pending human cultural review).
- **Bugs / Debt to Address in Integration**:
  1. Separate `DraftMove` / `DraftState` / `DraftViewModel` contracts (no shared `GameEngine` interface yet).
  2. `maxCaptureLengthAfter` hard-caps depth at 14 (safe, adequate for 12-piece board).
  3. `pendingBlow` penalty in `DraftEngine.applyMove`: `offenderSq` logic prefers the moved piece when a capture was available from it, otherwise picks `allCaptures.first().from` — should be verified against community rules when multiple pieces missed captures.
  4. Duplicate `CollectionPlayMode` / `CollectionDifficulty` enums vs Tsoro's `GameMode` / `AiDifficulty`.
  5. `server-arbiter/engines/draftEngine.mjs` parity not continuously cross-tested against `DraftEngine.kt`.

### 4.3 Sibling Existing Games (Preserve — Do Not Discard)
- **Tsoro Yematatu** (`games/yematatu/`): **7-point triangular graph** (apex `0`, mid `1–3`, base `4–6`, 5 winning lines, 3 stones per side, placement + adjacent slide or straight-line jump with no capture).
  - **Doc Bug Found**: `docs/GAME_RULES.md` line 23 incorrectly states *"3×3 grid with orthogonal and diagonal lines connected through the center"*. The actual engine and tests implement the **7-point triangular board**. Must be corrected when creating Rema's game catalogue.
- **Tsoro Yemutwelve** (`games/yemutwelve/`): **24-node concentric-square mill game** (9 or 12 stones per side, 16 base or 20 diagonal mill lines, protected mills toggle, flying at 3 stones, 50-ply no-capture limit).

---

## 5. Bugs, Inconsistencies & Technical Debt Found

| Severity | Finding | Location | Impact |
| :--- | :--- | :--- | :--- |
| **High** | Client writes online moves/Elo/leaderboards directly to Firestore instead of calling `server-arbiter` HTTPS callables | `OnlineTsoroRepository.kt`, `app/build.gradle.kts` | Real competitive integrity gap until cutover |
| **High** | `ci.yml` runs `./gradlew :app:composeMetrics --no-daemon`, which does not exist in Gradle config | `.github/workflows/ci.yml:65` | PR CI fails immediately |
| **High** | `detekt 1.23.4` (Kotlin 1.9 era) configured with Kotlin `2.4.21` and non-standard YAML schema (`disabled-rules`, `rule-sets`, `activation`) + `maxIssues: 0` | `app/build.gradle.kts`, `gradle/libs.versions.toml`, `detekt/detekt-config.yml` | PR CI `:app:detekt` step likely fails |
| **High** | Cultural mislabeling of Draft as a Zimbabwean traditional game + Yematatu 3×3 vs 7-point doc mismatch | `CollectionModels.kt:47`, `docs/GAME_RULES.md:23` | Violates Rema's cultural accuracy standard |
| **Medium** | `OnlineTsoroRepository.kt` hardcoded to `TSORO_FOUR_ROW` for matchmaking/moves/queries | `OnlineTsoroRepository.kt:436,552,625` | Other 3 games cannot play online yet |
| **Medium** | No automated parity test between Kotlin engines and `server-arbiter/engines/*.mjs` | `app/src/test/`, `server-arbiter/` | Rule drift risk on updates |
| **Medium** | `README.md` references 9 `docs/screenshots/*.png` images that do not exist | `README.md:42-57`, `docs/screenshots/` | Broken images on GitHub repo page |
| **Medium** | `release` buildType has `isMinifyEnabled = false` and `isCrunchPngs = false` | `app/build.gradle.kts:62-64` | Larger APK/AAB than needed for low-bandwidth users |
| **Medium** | `AndroidManifest.xml` hard-locks `screenOrientation="portrait"` | `AndroidManifest.xml:41` | Reduces tablet/foldable ergonomics |
| **Medium** | Duplicate enum hierarchies (`Player` vs `PlayerSide`, `GameMode` vs `CollectionPlayMode`, `AiDifficulty` vs `CollectionDifficulty`) & duplicate Tsoro stats keys | `engine/TsoroEngine.kt`, `core/models/CollectionModels.kt`, `data/TsoroPreferences.kt` | Maintenance overhead |
| **Medium** | God-files exceeding 1,000–2,100 LOC | `OnlineScreens.kt`, `ProgressionComponents.kt`, `CollectionHubScreen.kt`, `SharedGameComponents.kt`, `GameScreen.kt`, `TsoroViewModel.kt` | Harder reviews and testing |
| **Low** | Local progression/XP/achievements/daily puzzles are not cloud-synced or server-verified | `progression/ProgressionStore.kt` | Lost on reinstall/device switch |
| **Low** | External deprecation warnings in `PlayBillingManager.kt`, `StandardAppParts.kt`, `ExampleRobolectricTest.kt` | Noted in previous builds | Upgrade during maintenance |

---

## 6. Existing Functionality That MUST Be Preserved

1. **All 4 pure Kotlin game engines & AI opponents** (`TsoroEngine`/`TsoroAi`, `DraftEngine`/`DraftAi`, `YematatuEngine`/`YematatuAi`, `YemutwelveEngine`/`YemutwelveAi`) and all 70+ JVM/Robolectric unit tests.
2. **All 4 mirrored Node.js arbiter engines** and `arbiter.mjs` (8/8 unit tests), plus `firestore.production.locked.rules`.
3. **Offline-first local playability**: autosave/resume with corruption guards, `SoundPool` procedural audio synthesizer (`TsoroAudioSynth`), haptics, dark/light stone themes, daily puzzles, and streak reminders.
4. **Google Sign-In via Jetpack Credential Manager** (and runtime `default_web_client_id` resolution).
5. **Existing accessibility & responsiveness work**: `displayCutoutPadding()`, compact-height scroll fallbacks, dynamic board sizing, density-independent pebble scaling, `48.dp` minimum touch targets, TalkBack descriptions, and Robolectric `testTag` contracts.
6. **Existing monetization & privacy compliance**: AdMob + UMP consent flow, Google Play Billing subscription integration, and AI Studio signing configs (`signingConfigs`, `debug.keystore.base64`, `applicationId`, `MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API`).
7. **Existing UI craft**: `DesignTokens.kt`, `StandardAppParts.kt` (all 16 standard app parts), unified `GameResultDialog`, `HeritageStickers.kt`, `OnboardingSetupScreen.kt`, and `StatsScreen.kt`.

---

## 7. Cultural Accuracy Baseline (Phase 0 Audit)

> **Policy**: Zero fabricated historical claims, origins, or regional attributions. Until reviewed by named cultural contributors/moderators, descriptions currently in the app carry `UNVERIFIED` or `DIGITALLY_ADAPTED` provenance in Rema's catalogue.

| Existing Game | Current Code Label | Proposed Initial Rema Category | Proposed Initial Origin / Provenance Status |
| :--- | :--- | :--- | :--- |
| **Tsoro 4-Row** | Zimbabwean tactical pit & pebble | Board & strategy / Stone & counting | Traditional mancala-family game associated with Zimbabwe (`UNVERIFIED` pending cited cultural/academic source attribution; ruleset digitally adapted for 4×6 / 4×8 fixed loops) |
| **Tsoro Yematatu** | 7-point triangular Shona alignment | Board & strategy / Logic & puzzle | Documented in code as 7-point triangular Shona alignment game (`UNVERIFIED` pending cited source & Shona/Ndebele/regional variation review) |
| **Tsoro Yemutwelve** | 3 concentric squares mill game | Board & strategy / Logic & puzzle | Mill/Morabaraba-family 24-node alignment game (`UNVERIFIED` pending regional Zimbabwean name & rule-source verification) |
| **Draft 8×8** | *"Zimbabwean street & household draughts"* (**needs correction**) | Board & strategy *(International / Existing)* | **Not a Zimbabwean traditional game**; international draughts/checkers family (`DOCUMENTED` generic category). Household/street variations such as *Kufuridza* tracked separately as `COMMUNITY_SUBMITTED` / `UNVERIFIED` regional house rules. |
