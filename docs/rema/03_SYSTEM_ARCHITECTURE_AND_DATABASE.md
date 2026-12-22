# Rema Digital Games — System Architecture & Database Proposal

**Phase**: Phase 1 Technical Architecture · **Status**: Proposal (awaiting approval)

---

## 1. Architecture Decision Records (ADRs)

### ADR-01: Keep Existing Android Kotlin/Compose App, Add Web Client Gradually
- **Context**: The repo already contains 35k lines of working Android Kotlin/Compose code with 4 games and 70+ tests. Rema also requires a public web landing page, cultural archive, discovery, and RBAC admin portal.
- **Decision**: Preserve the Android app as the **primary mobile client** (zero rewrite). Introduce a **responsive Web application** (recommended: TypeScript + React/Next.js + Tailwind or design-token CSS) in a separate workspace directory (`apps/web/`) during Phases 3–10, sharing API contracts (OpenAPI / JSON Schema) and game engine rules specs.
- **Rationale**: Protects working product investment while enabling SEO-indexed public discovery, browser-based cultural contributions, and desktop admin workflows.

### ADR-02: Hybrid / Strangler-Fig Data Strategy — PostgreSQL (Platform Core) + Firestore (Real-Time Rooms)
- **Context**: Existing online multiplayer uses **Cloud Firestore** (`firebase-blueprint.json`, `firestore.rules`, `server-arbiter/`). Rema's long-term requirements (relational game taxonomy, 14 categories, many-to-many provinces/languages, cultural submissions + review audit trails, RBAC, complex discovery queries, analytics, and competitive integrity) strongly favor **PostgreSQL**.
- **Decision**: Adopt **PostgreSQL** as the **authoritative relational system of record** for Rema's platform domain (catalogue, taxonomy, variations, archive, submissions, reviews, RBAC, users, friends, matches, results, rankings, audit logs). Keep **Firestore** as the low-latency real-time room transport for active multiplayer sessions during transition (synced strictly by the authoritative server — never client-writable under locked rules).
- **Migration Path**:
  1. Phase 2: Provision PostgreSQL (e.g., Cloud SQL / managed Postgres) + migration tool (Prisma/Drizzle/Flyway) + backend API (Node.js/TypeScript or Cloud Run).
  2. Phase 2–7: Wire Android online client to call the authoritative backend (first closing the current `OnlineTsoroRepository` direct-write gap via `server-arbiter/`).
  3. Phase 9–11: Store archive, RBAC, social graph, leaderboards, and completed match records in PostgreSQL; mirror lightweight real-time snapshots to Firestore (or WebSockets) only for live turn delivery.
- **Alternative Considered**: Pure Firestore for everything — rejected for Rema's multi-facet cultural search, relational joins, strict FK integrity, and audit-heavy moderation workflows. Pure PostgreSQL replacing Firestore on day 1 — rejected because it would disrupt working real-time room logic prematurely.

### ADR-03: Authoritative Backend Engine Service
- **Decision**: Evolve `server-arbiter/` (already pure Node.js ESM with injected store adapter and 8/8 tests) into a reusable **authoritative match-validation module** hosted on Cloud Functions 2nd Gen or Cloud Run (`europe-west2`, matching the existing Firebase region).
- **Invariant**: Clients send **only** `{ roomCode, moveId, expectedStateVersion, moveInput }`. The server validates auth, membership, turn, version, idempotency, and legal move rules, persists the move + new state + completed results/Elo transactionally, and ignores any client-supplied board/score/winner.

### ADR-04: Authentication & Backend-Enforced RBAC
- **Decision**: Keep **Firebase Auth** (Google Sign-In via Credential Manager already works) and extend it with **Email/Password, email verification, and password recovery** (or verify JWTs in the backend API against Firebase Admin SDK). Map `auth_uid` to PostgreSQL `users` and enforce **all 6 RBAC roles** (`SUPER_ADMIN`, `ADMIN`, `GAME_CURATOR`, `CULTURAL_REVIEWER`, `MODERATOR`, `PLAYER`) via PostgreSQL `user_roles` checks inside backend middleware — never trusting client claims alone.

---

## 2. System Architecture Diagrams

### 2.1 High-Level Platform Architecture

```mermaid
flowchart TB
  subgraph Clients[Clients]
    AND[Android App<br/>Kotlin + Compose<br/>Offline-First + DataStore]
    WEB[Web App — Planned<br/>Landing / Catalogue / Archive<br/>Admin Portal]
  end

  subgraph Edge[Auth & Edge Security]
    AUTH[Firebase Auth<br/>Google + Email/Password<br/>Verification & Recovery]
    APPCHK[App Check / Rate Limiting / WAF]
  end

  subgraph Backend[Authoritative Backend — Node.js / TS on Cloud Run or Functions 2nd Gen]
    API[Platform REST/RPC API<br/>Catalogue · Archive · Social · Admin · RBAC]
    ARB[Server Arbiter<br/>Move Validation · Matchmaking · Elo · Timeouts]
    ENG[Shared Rules Engine Modules<br/>tsoro · draft · yematatu · yemutwelve · future]
  end

  subgraph Data[Data & Media]
    PG[(PostgreSQL<br/>Users · Catalogue · Archive · Social<br/>Matches · Rankings · Audit Logs)]
    FS[(Firestore<br/>Real-Time Room Snapshots<br/>Locked Rules — Read-Only for Clients)]
    OBJ[(Object Storage / CDN<br/>Optimized Images · Audio · Video)]
  end

  AND --> AUTH
  WEB --> AUTH
  AND --> APPCHK
  WEB --> APPCHK
  APPCHK --> API
  APPCHK --> ARB
  ARB --> ENG
  API --> PG
  ARB --> PG
  ARB --> FS
  AND -. Real-Time Snapshot Listen .-> FS
  WEB -. Real-Time Snapshot Listen .-> FS
  API --> OBJ
```

### 2.2 Authoritative Multiplayer Move Sequence

```mermaid
sequenceDiagram
  participant P as Player Client
  participant S as Server Arbiter
  participant DB as PostgreSQL / Firestore Tx
  participant O as Opponent Client

  P->>S: submitMove(roomCode, moveId, expectedStateVersion, moveInput)
  S->>S: Verify Auth JWT + App Check + Rate Limit
  S->>DB: Begin Atomic Transaction
  DB-->>S: Room + existing moves/moveId check
  S->>S: Check membership, status=PLAYING, turn, stateVersion, idempotency
  S->>S: Run pure rules engine(room.state, moveInput)
  alt Invalid / Replay / Stale Version
    S-->>P: Error (invalid-argument / already-exists / aborted)
  else Valid Move
    S->>DB: Save move row + bump stateVersion + update state
    opt Game Finished
      S->>DB: Compute Elo + write results + update leaderboards + unlock badges
    end
    DB-->>S: Commit OK
    S-->>P: Updated room snapshot + rating delta (if finished)
    DB-->>O: Real-time room snapshot update
  end
```

---

## 3. Proposed PostgreSQL Relational Schema

All primary keys use `UUID` (generated server-side). Timestamps use `TIMESTAMPTZ`. Soft-deletes use `deleted_at` where audit history matters.

### 3.1 Core Identity & RBAC
| Table | Key Columns & Constraints | Indexes |
| :--- | :--- | :--- |
| `users` | `id PK`, `auth_provider_uid UNIQUE NOT NULL`, `email UNIQUE`, `email_verified BOOL`, `status ENUM('ACTIVE','SUSPENDED','DELETED')`, `created_at`, `updated_at`, `deleted_at` | `(auth_provider_uid)`, `(status)` |
| `profiles` | `user_id PK FK->users`, `username UNIQUE NOT NULL CHECK (username ~ '^[a-z0-9_]{3,24}$')`, `display_name VARCHAR(50)`, `avatar_url`, `country_code CHAR(2)`, `preferred_language_id FK->languages`, `bio`, `privacy_level ENUM`, `onboarding_completed BOOL`, `preferences_json JSONB`, `created_at`, `updated_at` | `(username)`, `(country_code)`, `(preferred_language_id)` |
| `roles` | `id PK`, `code UNIQUE` (`SUPER_ADMIN`,`ADMIN`,`GAME_CURATOR`,`CULTURAL_REVIEWER`,`MODERATOR`,`PLAYER`), `description` | `(code)` |
| `user_roles` | `user_id FK->users`, `role_id FK->roles`, `granted_by FK->users`, `granted_at`, `PRIMARY KEY (user_id, role_id)` | `(role_id)` |

### 3.2 Taxonomy, Catalogue & Cultural Archive
| Table | Key Columns & Constraints | Indexes |
| :--- | :--- | :--- |
| `categories` | `id PK`, `slug UNIQUE`, `name`, `description`, `sort_order INT`, `icon_key`, `is_active BOOL` | `(slug, sort_order)` |
| `languages` | `id PK`, `iso_code UNIQUE` (`sn`,`nd`,`en`,...), `name`, `native_name`, `is_active BOOL` | `(iso_code)` |
| `regions` | `id PK`, `country_code CHAR(2)`, `code UNIQUE`, `name`, `parent_region_id FK->regions NULL` | `(country_code, parent_region_id)` |
| `games` | `id PK`, `slug UNIQUE`, `official_name`, `english_name`, `primary_category_id FK->categories`, `origin_classification ENUM('ZIMBABWEAN_TRADITIONAL','SOUTHERN_AFRICAN','PAN_AFRICAN','INTERNATIONAL_EXISTING')`, `mechanic_type ENUM('TURN_BASED_BOARD','TURN_BASED_GRAPH','TIMING_RHYTHM','PHYSICS_OBJECT','SPATIAL_ZONE','MULTI_ACTOR_WORLD','NARRATIVE_SOCIAL','PUZZLE')`, `description`, `cultural_background`, `traditional_equipment JSONB`, `min_players INT CHECK (>=1)`, `max_players INT CHECK (>=min_players)`, `recommended_age_min INT`, `implementation_status ENUM('ARCHIVE_ONLY','PROTOTYPE','BETA','PLAYABLE')`, `verification_status ENUM('DOCUMENTED','COMMUNITY_SUBMITTED','UNVERIFIED','DIGITALLY_ADAPTED')`, `capabilities_json JSONB`, `is_published BOOL`, `created_at`, `updated_at` | GIN full-text on names/desc, `(primary_category_id, is_published)`, `(implementation_status)`, `(origin_classification)` |
| `game_names` | `id PK`, `game_id FK->games`, `language_id FK->languages NULL`, `name`, `name_type ENUM('OFFICIAL','LOCAL','ALTERNATIVE','ENGLISH')`, `pronunciation_media_id FK->media_assets NULL` | `(game_id)`, GIN trigram on `name` |
| `game_categories` | `game_id FK->games`, `category_id FK->categories`, `PRIMARY KEY (game_id, category_id)` | `(category_id)` |
| `game_regions` | `game_id FK->games`, `region_id FK->regions`, `verification_status ENUM`, `source_note`, `PRIMARY KEY (game_id, region_id)` | `(region_id)` |
| `game_variations` | `id PK`, `game_id FK->games`, `slug`, `name`, `region_id FK->regions NULL`, `language_id FK->languages NULL`, `is_default BOOL`, `verification_status ENUM`, `summary`, `UNIQUE (game_id, slug)` | `(game_id, is_default)` |
| `game_rules` | `id PK`, `variation_id FK->game_variations`, `version INT`, `traditional_rules_md`, `digital_adaptation_notes_md`, `engine_config_json JSONB`, `is_active BOOL`, `created_by FK->users`, `UNIQUE (variation_id, version)` | `(variation_id, is_active)` |
| `cultural_sources` | `id PK`, `game_id FK->games NULL`, `variation_id FK->game_variations NULL`, `citation_text`, `author`, `publication_year INT`, `url`, `source_type ENUM('ORAL_HISTORY','BOOK','ACADEMIC_PAPER','ARCHIVE','COMMUNITY_ELDER','DIGITAL_ADAPTATION')` | `(game_id)`, `(variation_id)` |
| `media_assets` | `id PK`, `owner_user_id FK->users NULL`, `game_id FK->games NULL`, `variation_id FK->game_variations NULL`, `asset_type ENUM('IMAGE','VIDEO','AUDIO','AVATAR')`, `storage_key UNIQUE`, `mime_type`, `byte_size BIGINT`, `width INT`, `height INT`, `duration_ms INT`, `alt_text`, `attribution`, `status ENUM('PENDING','APPROVED','REJECTED')`, `created_at` | `(game_id, asset_type, status)` |

### 3.3 Gameplay Sessions, Moves, Results & Stats
| Table | Key Columns & Constraints | Indexes |
| :--- | :--- | :--- |
| `game_sessions` | `id PK`, `room_code CHAR(6) UNIQUE NULL`, `game_id FK->games`, `variation_id FK->game_variations`, `rules_version INT`, `mode ENUM('SINGLE_AI','LOCAL_MULTI','ONLINE_PRIVATE','ONLINE_MATCHMAKING','CHALLENGE','PRACTICE')`, `status ENUM('WAITING','PLAYING','FINISHED','CANCELLED','DISPUTED')`, `is_public BOOL`, `state_version INT NOT NULL DEFAULT 0`, `move_count INT NOT NULL DEFAULT 0`, `current_turn_user_id FK->users NULL`, `state_snapshot_json JSONB`, `created_by FK->users`, `started_at`, `ended_at`, `end_reason ENUM('NORMAL','FORFEIT','ABANDON_TIMEOUT','DRAW','TAMPER_DETECTED','CANCELLED')`, `created_at`, `updated_at` | `(room_code)`, `(status, is_public, game_id)`, `(current_turn_user_id, status)` |
| `session_players` | `id PK`, `session_id FK->game_sessions`, `user_id FK->users NULL`, `seat_index INT CHECK (>=0)`, `role_label`, `is_ai BOOL`, `ai_tier`, `rating_before INT`, `rating_after INT`, `is_ready BOOL`, `last_seen_at`, `UNIQUE (session_id, seat_index)` | `(user_id, session_id)` |
| `game_moves` | `id PK`, `session_id FK->game_sessions`, `move_id VARCHAR(128) NOT NULL`, `actor_user_id FK->users NULL`, `seat_index INT`, `expected_state_version INT`, `resulting_state_version INT`, `move_number INT`, `payload_json JSONB NOT NULL`, `created_at`, `UNIQUE (session_id, move_id)`, `UNIQUE (session_id, resulting_state_version)` | `(session_id, move_number)` |
| `game_results` | `id PK`, `session_id FK->game_sessions`, `user_id FK->users`, `outcome ENUM('WIN','LOSS','DRAW')`, `score INT`, `rating_before INT`, `rating_after INT`, `season_id`, `xp_awarded INT`, `created_at`, `UNIQUE (session_id, user_id)` | `(user_id, created_at DESC)`, `(season_id)` |
| `player_statistics` | `user_id FK->users`, `game_id FK->games`, `games_played INT`, `wins INT`, `losses INT`, `draws INT`, `current_streak INT`, `longest_streak INT`, `elo_rating INT DEFAULT 1200 CHECK (BETWEEN 100 AND 4000)`, `total_play_seconds BIGINT`, `last_played_at`, `CHECK (wins + losses + draws = games_played)`, `PRIMARY KEY (user_id, game_id)` | `(game_id, elo_rating DESC)` |
| `saved_games` | `id PK`, `user_id FK->users`, `game_id FK->games`, `variation_id FK->game_variations`, `schema_version INT`, `state_json JSONB`, `updated_at`, `UNIQUE (user_id, game_id)` | `(user_id)` |

### 3.4 Social, Competitive, Submissions, Notifications & Audit
| Table | Key Columns & Constraints | Indexes |
| :--- | :--- | :--- |
| `friends` | `requester_id FK->users`, `addressee_id FK->users`, `status ENUM('PENDING','ACCEPTED','BLOCKED')`, `created_at`, `updated_at`, `CHECK (requester_id <> addressee_id)`, `PRIMARY KEY (requester_id, addressee_id)` | `(addressee_id, status)` |
| `invitations` | `id PK`, `session_id FK->game_sessions`, `sender_id FK->users`, `recipient_id FK->users`, `status ENUM('PENDING','ACCEPTED','DECLINED','EXPIRED')`, `expires_at`, `created_at` | `(recipient_id, status, expires_at)` |
| `achievements` | `id PK`, `code UNIQUE`, `game_id FK->games NULL`, `title`, `description`, `badge_media_id FK->media_assets NULL`, `criteria_json JSONB`, `xp_reward INT`, `is_active BOOL` | `(game_id, is_active)` |
| `user_achievements` | `user_id FK->users`, `achievement_id FK->achievements`, `session_id FK->game_sessions NULL`, `unlocked_at`, `PRIMARY KEY (user_id, achievement_id)` | `(user_id, unlocked_at DESC)` |
| `cultural_submissions` | `id PK`, `submitter_id FK->users`, `target_game_id FK->games NULL`, `target_variation_id FK->game_variations NULL`, `submission_type ENUM('NEW_GAME','VARIATION','RULE_CORRECTION','LOCAL_NAME','ORAL_HISTORY','MEDIA')`, `payload_json JSONB`, `source_notes`, `status ENUM('PENDING_REVIEW','IN_TRIAGE','IN_EXPERT_REVIEW','CHANGES_REQUESTED','APPROVED','REJECTED')`, `created_at`, `updated_at` | `(status, created_at)`, `(submitter_id)` |
| `submission_reviews` | `id PK`, `submission_id FK->cultural_submissions`, `reviewer_id FK->users`, `decision ENUM('COMMENT','TRIAGE_PASS','REQUEST_CHANGES','APPROVE','REJECT')`, `comment`, `created_at` | `(submission_id, created_at)` |
| `moderation_reports` | `id PK`, `reporter_id FK->users`, `target_type ENUM('USER','SUBMISSION','MEDIA','SESSION')`, `target_id UUID`, `reason`, `status ENUM('OPEN','INVESTIGATING','RESOLVED','DISMISSED')`, `resolved_by FK->users NULL`, `created_at` | `(status, created_at)` |
| `notifications` | `id PK`, `user_id FK->users`, `type`, `title`, `body`, `deep_link`, `read_at TIMESTAMPTZ NULL`, `created_at` | `(user_id, read_at, created_at DESC)` |
| `audit_logs` | `id PK`, `actor_user_id FK->users NULL`, `actor_role`, `action`, `entity_type`, `entity_id`, `before_json JSONB`, `after_json JSONB`, `ip_hash`, `created_at` | `(entity_type, entity_id, created_at DESC)`, `(actor_user_id, created_at DESC)` |

### 3.5 Mapping From Existing Firestore Collections
| Current Firestore Path | Target PostgreSQL Table(s) | Migration Note |
| :--- | :--- | :--- |
| `/users/{userId}` | `users`, `profiles`, `player_statistics` | Keep `auth_provider_uid` mapping; split per-game Elo columns into rows |
| `/users/{userId}/matches/{matchId}` | `game_results` + `game_sessions` | Deduplicate by `(session_id, user_id)` |
| `/rooms/{roomId}` | `game_sessions` + `session_players` (real-time snapshot stays in Firestore) | Replace `hostPits`/`guestPits` specific fields with `state_snapshot_json` |
| `/rooms/{roomId}/moves/{moveId}` | `game_moves` | Enforce unique `(session_id, move_id)` and `(session_id, resulting_state_version)` |
| `/matchmaking_queue/{userId}` | Ephemeral queue (Redis / Firestore / PG `SKIP LOCKED`) | Supports any `game_id` + `variation_id` |
| `/leaderboards/{boardKey}/entries/{userId}` | Materialized view / indexed query over `player_statistics` + `game_results` | Computed server-side only |
| `/seasons/{seasonId}` | `seasons` table (added in Phase 11) | Read-only to clients |

---

## 4. Security, Performance, Connectivity & Operations

- **Security**: Never store plaintext passwords; never expose secrets/service-role keys in Android/Web bundles; validate all inputs with strict schemas; rate-limit auth, search, room creation, and submissions; enforce App Check + server-side RBAC + parameterized SQL queries; sign media uploads and strip EXIF metadata.
- **Low-Bandwidth / Zimbabwe Optimization**:
  - Target move payload `< 512 B` JSON (action coordinates + `moveId` + `expectedStateVersion`).
  - Serve WebP/AVIF thumbnails with lazy loading & CDN caching; compress audio cues; keep rules/instructions cached offline (`DataStore` on Android, Service Worker/IndexedDB on Web).
  - Reconnect cleanly using `stateVersion` cursor + snapshot resync.
  - Enable R8 shrinking (`isMinifyEnabled = true`) & PNG crunching / WebP conversion in Android release builds (Phase 12).
- **Observability & Deployment**: Structured JSON logs with correlation `requestId` / `sessionId`, crash reporting (replace bare `ProductionDiagnostics` hook with Crashlytics/Sentry), uptime alerts, automated backups with point-in-time recovery for PostgreSQL, staging vs production environments, and zero-downtime DB migrations.
