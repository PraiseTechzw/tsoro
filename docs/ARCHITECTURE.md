# Architecture Overview

Tsoro follows a clean, offline-first **MVVM + pure Kotlin game engines** architecture in Jetpack Compose.

## Layers

1. **Pure Game Engines** (`engine/`, `games/*/engine/`)
   - Zero Android, UI, or Firebase dependencies.
   - Deterministic immutable board states, legal move generation, capture/win/draw resolution, undo snapshots, and AI search (Minimax, Alpha-Beta Pruning, transposition tables, heuristic evaluation).
   - Independently unit-tested on the JVM via `./gradlew :app:testDebugUnitTest`.

2. **Persistence & Progression** (`data/`, `core/`, `progression/`)
   - Mid-match autosave and restoration across all four games (Tsoro 4-Row, Draft 8×8, Tsoro Yematatu, Tsoro Yemutwelve) with safe guards against corrupted or incomplete saves.
   - Lightweight UI preferences (`SharedPreferences("tsoro_ui_prefs")`) for live SoundPool master volume and configurable daily reminder hour (`StreakReminderScheduler`).
   - Reconciled single-source-of-truth statistics preventing double counting across collection stores.

3. **Online Infrastructure** (`online/`, `server-arbiter/`)
   - Google Sign-In via Jetpack Credential Manager (`GetSignInWithGoogleOption`).
   - Real-time Firestore room snapshots, matchmaking tickets, room-code invites, presence heartbeats (paused automatically on `ON_STOP`), and transactional rematch linking.
   - Server-authoritative validation & Elo calculation live in `server-arbiter/` (Cloud Functions 2nd Gen).

4. **Procedural Audio & Haptics** (`feedback/`)
   - `TsoroAudioSynth` synthesizes 22.05 kHz 16-bit mono PCM waveforms into WAVs cached at startup (zero external audio files).
   - `TsoroFeedback` plays polyphonic clicks, pebble slides, and chimes via `SoundPool`, scaled by the user-persisted `masterVolume`.

5. **UI & Design System** (`ui/`, `core/components/`, `features/`)
   - Material 3 Compose with centralized `LocalNeumorphicColors` light/dark stone palettes.
   - Reusable `StandardAppParts.kt` provides all 16 standard mobile app parts.
   - Shared `GameResultDialog` standardizes win/loss/draw summaries across all four games.
   - Adaptive `widthIn` constraints, edge-to-edge system bar insets, `48.dp` minimum touch targets, and TalkBack semantics throughout.
