# Rema Digital Games — Shared Game Engine Architecture Specification

**Phase**: Phase 1 Game Systems Design · **Status**: Proposal (awaiting approval)

---

## 1. Architectural Goal

Rema must support **diverse traditional Zimbabwean and African game mechanics** without rewriting existing games (`Tsoro 4-Row`, `Draft 8×8`, `Tsoro Yematatu`, `Tsoro Yemutwelve`) or forcing non-board games (like *Nhodo*, *Pada*, rope games, singing/rhythm games, or hide-and-seek) into an artificial board-game model.

### Strict 8-Layer Separation

```mermaid
flowchart TB
  L1[1. Presentation Layer — Compose / Web UI]
  L2[2. State Management — ViewModel / Store / Orchestrator]
  L3[3. Core Game Logic — Pure Deterministic State Machine]
  L4[4. Rules & Variation Config — Versioned Rulesets & Validation]
  L5[5. AI Opponent — Pluggable Strategy Interface]
  L6[6. Multiplayer Sync — Transport Adapter & Idempotency]
  L7[7. Persistence — Versioned Codec, Save/Resume & Replay]
  L8[8. Analytics & Events — Structured Domain Events]

  L1 --> L2
  L2 --> L3
  L2 --> L5
  L2 --> L6
  L2 --> L7
  L2 --> L8
  L3 --> L4
  L5 --> L3
  L6 --> L4
```

**Hard Invariant**: Layers 3 (`Logic`), 4 (`Rules`), and 5 (`AI`) **must have zero imports** from Android SDK (`android.*`), Jetpack Compose, UI frameworks, Firebase, or network clients. They must execute deterministically on the JVM and mirror contractually inside the server arbiter.

---

## 2. Core Platform Contract (Mechanic-Agnostic)

Every game registers a `GameManifest` + `GameModule` with the platform registry.

```kotlin
// Conceptual target contract (Phase 5 — NOT yet implemented in repo)

enum class MechanicFamily {
    TURN_BASED_BOARD,
    TURN_BASED_GRAPH,
    TIMING_RHYTHM,
    PHYSICS_OBJECT,
    SPATIAL_ZONE,
    MULTI_ACTOR_WORLD,
    NARRATIVE_SOCIAL,
    PUZZLE
}

data class GameCapabilityFlags(
    val supportsSingleAi: Boolean,
    val supportsLocalMulti: Boolean,
    val supportsOnlineMulti: Boolean,
    val supportsPrivateRooms: Boolean,
    val supportsMatchmaking: Boolean,
    val supportsChallenges: Boolean,
    val supportsPractice: Boolean,
    val supportsUndo: Boolean,
    val supportsReplay: Boolean,
    val supportsMidMatchSave: Boolean,
    val supportsHiddenInformation: Boolean = false
)

data class GameManifest(
    val gameId: String,                 // e.g., "tsoro_four_row", "draft", "yematatu", "yemutwelve"
    val slug: String,
    val mechanicFamily: MechanicFamily,
    val defaultVariationId: String,
    val supportedVariations: List<String>,
    val minPlayers: Int,
    val maxPlayers: Int,
    val capabilities: GameCapabilityFlags
)

sealed interface ValidationResult {
    data object Valid : ValidationResult
    data class Invalid(val code: String, val message: String) : ValidationResult
}

data class TransitionOutcome<S, E>(
    val nextState: S,
    val events: List<E>,
    val isTerminal: Boolean,
    val winnerSeats: Set<Int>,          // empty when draw or non-terminal
    val isDraw: Boolean,
    val endReason: String? = null
)

interface GameEngine<S, M, C, E> {
    val manifest: GameManifest
    val codec: StateCodec<S, M, C>

    fun initialize(config: C, seed: Long = 0L): S
    fun validateMove(state: S, actorSeat: Int, move: M): ValidationResult
    fun applyMove(state: S, actorSeat: Int, move: M): TransitionOutcome<S, E>
    fun scores(state: S): Map<Int, Int>
    fun activeSeats(state: S): Set<Int> // Supports turn-based (1 seat) and simultaneous/real-time (N seats)
    fun redactForSeat(state: S, viewerSeat: Int): S = state // Critical for hidden-info games!
}

interface StateCodec<S, M, C> {
    val schemaVersion: Int
    fun encodeState(state: S): String
    fun decodeState(raw: String): S?
    fun encodeMove(move: M): String
    fun decodeMove(raw: String): M?
    fun encodeConfig(config: C): String
    fun decodeConfig(raw: String): C?
}

interface AiStrategy<S, M> {
    fun chooseMove(
        state: S,
        seat: Int,
        difficultyTier: String,
        timeBudgetMs: Long,
        softenFactor: Float = 0f,
        seed: Long = 0L
    ): M?
}
```

### Shared Lifecycle Systems (Provided Once by Platform)
- **Session Coordinator**: Manages `WAITING → PLAYING → PAUSED → FINISHED / CANCELLED / DISPUTED`, turn/round timers, forfeit, abandonment timeout (`90s`), and rematch linking.
- **Undo & Replay Stack**: Stores `(stateVersion, actorSeat, movePayload, snapshot?)` frames. Undo is permitted **only** when `capabilities.supportsUndo && mode in {SINGLE_AI, LOCAL_MULTI, PRACTICE}`. Replays reconstruct deterministically from `initialConfig + seed + orderedMoves[]`.
- **Event Bus**: Emits typed events (`SessionStarted`, `MoveApplied`, `PieceCaptured`, `MillFormed`, `RoundCompleted`, `MatchFinished`, `UndoUsed`, `HintRequested`, `ReconnectSucceeded`) consumed by Audio/Haptics, Analytics, Progression, and Achievements.
- **Save/Resume Store**: Versioned JSON envelopes (`schemaVersion`, `gameId`, `variationId`, `state`, `undoStack`, `elapsedSeconds`, `updatedAt`) with corruption guards and backwards-compatible decoders.

---

## 3. Mechanic-Specific Extension Interfaces (Anti-"Board-Only" Design)

| Mechanic Family | Future Examples | Extension Interface | Server Validation Model |
| :--- | :--- | :--- | :--- |
| **`TURN_BASED_BOARD` / `TURN_BASED_GRAPH`** | Tsoro 4-Row, Draft 8×8, Yematatu, Yemutwelve | `TurnBasedEngine<S, M, C, E>` adds `legalMoves(state, seat)` and `previewMove(state, move)` | Strict transactional turn/version check + full deterministic replay |
| **`PHYSICS_OBJECT`** | *Nhodo* (stone tossing & pickup) | `PhysicsTickEngine` (fixed-timestep `dt`, deterministic seeded RNG, round/stage goals, gesture input vectors) | Validate input sequence/timing bounds + score plausibility; local-first for single-player |
| **`SPATIAL_ZONE`** | *Pada* (hopping grid / zone rules) | `SpatialZoneEngine` (2D grid/zone graph, balance/step sequence events, fault detection) | Validate ordered zone-transition sequence + timing constraints |
| **`TIMING_RHYTHM`** | Rope games, Singing & rhythm games | `RhythmTimingEngine` (BPM clock, beat windows `PERFECT/GOOD/MISS`, combo/call-response patterns) | Validate beat-timestamp deltas against server-synced tempo window |
| **`MULTI_ACTOR_WORLD`** | Hide-and-seek, chasing games | `RealtimeWorldEngine` (authoritative tick loop, spatial bounds, visibility culling via `redactForSeat`) | Authoritative room server (Cloud Run WebSocket) preventing wallhack/position spoofing |

---

## 4. Non-Destructive Integration Strategy for Existing Games

Existing pure engines remain **unchanged in logic** and plug into the platform via lightweight **Adapter Classes** during Phase 5–6:

| Existing Engine | Adapter | Existing State / Move | Key Mapping Notes |
| :--- | :--- | :--- | :--- |
| `TsoroEngine.kt` | `TsoroGameAdapter` | `TsoroBoardState`, `Int` (`pitIdx`), `GameRules` | Unify `Player` → `seatIndex (0/1)`; constrain `startingStones` parity between client & server (`2` or `3`); migrate legacy `TsoroPreferences` counters into unified stats |
| `DraftEngine.kt` | `DraftGameAdapter` | `DraftState`, `DraftMove` (plus `BlowPenalty`), `DraftRules` | Expose `DraftPreset` variations with accurate non-traditional origin metadata; map `lockedJumpSquare` multi-jumps cleanly to sequential `moveId`s |
| `YematatuEngine.kt` | `YematatuGameAdapter` | `YematatuState`, `YematatuMove`, `YematatuRules` | Expose 7-point triangular graph (correcting `docs/GAME_RULES.md` 3×3 typo) |
| `YemutwelveEngine.kt` | `YemutwelveGameAdapter` | `YemutwelveState`, `YemutwelveMove`, `YemutwelveRules` | Handle `pendingCapture` two-step turns inside same `seatIndex` before advancing turn |

### Cross-Runtime Parity Strategy (Kotlin ↔ Node.js Server Arbiter)
Because the Android client runs Kotlin engines and `server-arbiter/` runs mirrored `.mjs` engines:
1. Create a shared **`engine-conformance/vectors/<game>.json`** suite of golden test vectors (initial state, sequence of legal moves, illegal moves, edge captures, draws, wins, rule variants).
2. Run **both** `./gradlew :app:testDebugUnitTest` (Kotlin adapter) and `node --test server-arbiter/arbiter.test.mjs` (Node.js engine) against the **exact same JSON vectors** in CI.
3. Any rule change fails CI immediately if Kotlin and Node diverge by even one stone or turn flag.

---

## 5. AI Opponent Standards

- All AI strategies implement `AiStrategy<S, M>` and run off the main thread (`Dispatchers.Default`).
- Mandatory **time budget** + deterministic **optional seed** so tests never flake on faster/slower CI runners (lesson learned from `YemutwelveAi` test fix).
- **Adaptive pacing** (`softenFactor`) applies strictly to single-player offline/casual play — never in ranked/competitive modes.
- AI opponents never block the UI thread or mutate persisted state directly.

---

## 6. Low-Bandwidth Sync & Reconnection Rules

- Online move payload contains **only** `{ roomCode, moveId, expectedStateVersion, move }`.
- Server broadcasts compact delta/snapshot with monotonic `stateVersion`.
- If a client receives `stateVersion > local + 1`, it fetches the authoritative snapshot and replays missing animations or snaps cleanly.
- If a client submits a stale `expectedStateVersion`, server rejects with `aborted` (client refreshes snapshot and lets user re-evaluate).
- Duplicate `moveId` retries (flaky mobile data!) are **idempotently rejected or return cached result** — never double-applied.
- Presence heartbeat pauses on `ON_STOP`; `90s` stale heartbeat window gates abandonment timeout claims.
