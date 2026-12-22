# Rema Digital Games — Product Requirements, Cultural Archive, Journeys & Design Direction

**Product**: Rema Digital Games · **Tagline**: *"Preserving Zimbabwean heritage. Reimagining how the world plays."*  
**Phase**: Phase 1 Specification · **Status**: Proposal (awaiting approval)

---

## 1. Product Vision & Principles

Rema Digital Games is a **cultural technology platform** dedicated to preserving, digitising, and sharing Zimbabwean traditional games worldwide—starting with Zimbabwe's communities and languages (including Shona, Ndebele, English, and expandable local languages) before expanding across Africa.

**Core Principles**
1. **Cultural Integrity First**: Never fabricate rules, historical origins, or provincial associations. Every game and variation displays an explicit verification badge (`Documented`, `Community-Submitted`, `Unverified`, or `Digitally Adapted`).
2. **Plural Rulesets, One Home**: Multiple communities may play the same game with different names and rules. Rema models **games** separately from **variations** and **rulesets**.
3. **Offline-First & Low-Bandwidth**: Instructions, rules, and single-player/local games work without data; online sync uses compact move payloads and resilient reconnection.
4. **Authoritative Fairness**: Competitive outcomes, Elo ratings, achievements, and leaderboards are computed solely by the backend.
5. **Accessible to Everyone**: Intuitive for first-time smartphone users, non-technical elders, diaspora families, and competitive players alike.

---

## 2. Target User Segments

| Segment | Primary Goal | Key Constraint |
| :--- | :--- | :--- |
| **Zimbabwean Youth & Mobile Players** | Fast, fun matches vs AI, friends, and local rivals | Expensive mobile data, varied low/mid-tier Android phones, intermittent 3G/4G |
| **Elders & Cultural Keepers** | Share accurate community rules, names, and oral histories | Low tolerance for complex UI; prefers clear language & readable typography |
| **Diaspora & International Players** | Learn and play authentic Zimbabwean games with family globally | Unfamiliar with local terms; needs clear tutorials & English/local glossaries |
| **Competitive Players** | Fair ranked ladders, private tournaments, replays, streaks | Zero tolerance for cheating, laggy disconnects, or forged ratings |
| **Curators, Reviewers & Admins** | Verify submissions, manage catalogue, moderate reports | Needs audit trails and server-enforced RBAC |

---

## 3. Functional Requirements

### 3.1 Public Landing Experience (Web + Pre-Auth Mobile)
- Hero communicating Rema's mission (*"Preserving Zimbabwean heritage. Reimagining how the world plays."*).
- Featured games showcase (with accurate cultural status badges).
- Browse all 14 game categories.
- Cultural stories & archive highlights (only verified/attributed entries).
- Interactive gameplay previews (reusing animation concepts from `AnimatedGameBoardPreview.kt`).
- "How Rema Works" (Discover → Learn → Play → Preserve).
- Low-friction Register / Sign In CTAs + "Play Offline as Guest" on mobile.

### 3.2 Player Authentication
- Email + Password registration & login (Argon2id/bcrypt via managed auth; never plaintext).
- Google Sign-In (existing Credential Manager flow preserved on Android; OAuth on Web).
- Logout (single-device + revoke all sessions).
- Password recovery & email verification flows.
- Unique username selection (`^[a-z0-9_]{3,24}$`, reserved-word & profanity check).
- Avatar selection (curated heritage avatars + optional safe upload with server moderation/content-type checks).
- Account settings (language, privacy visibility, data export, account deletion).
- Session management (active devices/refresh token revocation).
- Strict privacy: never expose email, auth tokens, or private profile fields publicly.

### 3.3 Player Onboarding (Skippable Non-Essential Steps)
1. Display name & username (required for online features; optional for offline guest).
2. Country & preferred language (skippable).
3. Avatar selection (skippable).
4. Favourite game categories (multi-select from 14 categories; skippable).
5. Gameplay preferences: theme, sound, haptics, AI comfort level, low-data mode (skippable).
6. Optional interactive starter tutorial (existing `OnboardingBoardScreen` preserved).

### 3.4 Player Dashboard
- Adaptive welcome header (time/activity-aware).
- **Continue Playing** (unfinished saved matches across devices/local).
- Recently played games & recommended games (based on favourite categories & play history).
- Featured cultural game & daily challenges/puzzles.
- Player statistics summary (per-game + aggregate, zero double-counting).
- Achievements & badges showcase.
- Friends online & pending invitations.
- Active multiplayer sessions (rejoin banner).
- Quick discovery strip.

### 3.5 Game Discovery & Central Catalogue
- Full search by official, local-language, or alternative name.
- Multi-facet filters: **Category (14)**, **Language**, **Region / Province** (only documented associations), **Player count**, **Gameplay type** (turn-based, timing, physical, spatial, social, puzzle), **Origin scope** (`Zimbabwean Traditional`, `Southern African`, `Pan-African`, `International / Existing`), **Availability** (`Playable`, `Prototype`, `Archive Only`).
- Sort/views: Newly Added, Popular, Recently Played, Favourites.
- Dedicated **Game Detail Page** showing all metadata fields below, variation selector, rules/media tabs, source attribution, and "Suggest a Variation" CTA.

---

## 4. Traditional Game Taxonomy & Catalogue Metadata

### 4.1 Initial 14 Categories

| # | Slug | Category Name | Example Mechanic Type |
| :-: | :--- | :--- | :--- |
| 1 | `board-strategy` | Board and strategy games | Turn-based board/graph |
| 2 | `stone-counting` | Stone and counting games | Turn-based / object-interaction |
| 3 | `jumping` | Jumping games | Timing / spatial / coordination |
| 4 | `rope` | Rope games | Timing & rhythm input |
| 5 | `running-chasing` | Running and chasing games | Real-time spatial / multi-actor |
| 6 | `ball` | Ball games | Physics / target / team scoring |
| 7 | `throwing` | Throwing games | Trajectory / physics / accuracy |
| 8 | `hand-finger` | Hand and finger games | Rhythm / gesture / turn-based |
| 9 | `singing-rhythm` | Singing and rhythm games | Audio-visual beat / call-response |
| 10 | `storytelling-roleplay` | Storytelling and role-playing games | Interactive narrative / social |
| 11 | `hide-and-seek` | Hide-and-seek games | Multi-actor hidden world-state |
| 12 | `group-social` | Group and social games | Multi-player social / lobby |
| 13 | `physical-coordination` | Physical coordination games | Dexterity / timing / motion |
| 14 | `logic-puzzle` | Logic and puzzle games | Deterministic single/dual puzzle |

*(Note: Games may belong to a primary category plus optional secondary categories — e.g., Tsoro 4-Row is primarily `board-strategy` with secondary `stone-counting`.)*

### 4.2 Epistemic / Verification Status Enum (Mandatory on Every Claim)
| Status | Meaning | UI Presentation |
| :--- | :--- | :--- |
| `DOCUMENTED` | Backed by cited published/archival source and approved by a Cultural Reviewer | Verified badge + citation link |
| `COMMUNITY_SUBMITTED` | Submitted by a community member; may have reviewer notes, awaiting formal verification | Community badge + contributor credit |
| `UNVERIFIED` | Present in legacy app or seed draft without cited primary source yet | Neutral *"Verification Pending"* label |
| `DIGITALLY_ADAPTED` | Rules modified/constrained for digital play (timers, fixed board sizes, turn limits) | *"Digital Adaptation"* note explaining difference |

**Hard Rule**: An AI-generated description can **never** receive `DOCUMENTED` status automatically. Promotion to `DOCUMENTED` requires a human `CULTURAL_REVIEWER` or `GAME_CURATOR` approval record in the audit log.

### 4.3 Catalogue Record Fields
`game_id`, `slug`, `official_name`, `alternative_names[]`, `local_language_names[]` (`{lang, name, pronunciation_audio_url?}`), `english_name_or_translation`, `description`, `cultural_background`, `origin_classification` (`ZIMBABWEAN_TRADITIONAL` / `SOUTHERN_AFRICAN` / `PAN_AFRICAN` / `INTERNATIONAL_EXISTING`), `community_associations[]`, `provinces_regions[]`, `primary_category`, `secondary_categories[]`, `game_type`, `historical_references[]`, `traditional_equipment[]`, `min_players`, `max_players`, `recommended_age_min`, `traditional_rules`, `variations[]` (each with its own ruleset & verification status), `gameplay_instructions`, `media[]` (images, demo videos, audio explanations), `implementation_status` (`ARCHIVE_ONLY` / `PROTOTYPE` / `BETA` / `PLAYABLE`), `verification_status`, `source_attributions[]`, `community_contributions[]`.

---

## 5. Gameplay Modes Capability Matrix (Existing Games)

| Game | Origin Scope | Single vs AI | Local Multi | Online Multi | Private Room | Matchmaking | Challenges | Practice |
| :--- | :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **Tsoro 4-Row** | Traditional (Zimbabwean, pending citation) | ✅ Live | ✅ Live | ✅ Live (transition) | ✅ Live | ✅ Live | 🟡 Local puzzle | 🟡 Tutorial |
| **Draft 8×8** | **International / Existing** *(house rules tracked separately)* | ✅ Live | ✅ Live | 🔜 Server ready | 🔜 Server ready | 🔜 Server ready | 🟡 Local stages | ✅ Live hints |
| **Tsoro Yematatu** | Traditional (pending citation) | ✅ Live | ✅ Live | 🔜 Server ready | 🔜 Server ready | 🔜 Server ready | 🟡 Local stages | 🟡 Tutorial |
| **Tsoro Yemutwelve** | Traditional / Regional (pending citation) | ✅ Live | ✅ Live | 🔜 Server ready | 🔜 Server ready | 🔜 Server ready | 🟡 Local stages | 🟡 Tutorial |

---

## 6. Social, Competitive & Cultural Preservation Workflows

### 6.1 Social & Competitive
- Friends list, requests, accept/decline/remove, block & report.
- Presence states (`ONLINE`, `IN_MATCH`, `AWAY`, `OFFLINE`) with stale heartbeat cutoff.
- Private room invitations (deep link + 6-char room code).
- Seasonal & all-time Elo rankings per game (server-only updates; zero client writes).
- Structured achievements & badges unlocked solely by verified server events (plus local-only practice badges clearly separated from ranked badges).
- Unified notifications center (friend requests, invites, turn reminders, submission review updates).

### 6.2 Cultural Contribution Workflow (6-Stage State Machine)
1. **Submitted** (`PENDING_REVIEW`) — Contributor submits a new game, local name, regional rule variation, or oral history with optional source notes/media.
2. **Moderator Triage** (`IN_TRIAGE`) — Checks spam, safety, consent/attribution, duplicates.
3. **Expert Review** (`IN_EXPERT_REVIEW`) — Cultural reviewers add structured comments & check regional accuracy.
4. **Decision**: `APPROVED` (published into archive with contributor attribution + version bump), `CHANGES_REQUESTED` (returned to contributor with feedback), or `REJECTED` (archived with reason).
5. **Audit Trail**: Every transition logs `actor_id`, `role`, `previous_state`, `next_state`, `reason`, `timestamp`.

### 6.3 Administration & RBAC Roles (Backend-Enforced)
| Role | Capabilities |
| :--- | :--- |
| `SUPER_ADMIN` | Full platform configuration, role assignment, audit log export, emergency locks |
| `ADMIN` | User moderation, platform settings, analytics, leaderboard resets, content management |
| `GAME_CURATOR` | Manage game catalogue, categories, languages, variations, rules, implementation availability |
| `CULTURAL_REVIEWER` | Review & verify cultural submissions, manage source attributions, set `DOCUMENTED` status |
| `MODERATOR` | Handle user reports, blocks, chat/profile abuse, spam submission triage |
| `PLAYER` | Play games, manage own profile/friends, submit cultural contributions, report abuse |

---

## 7. Complete Page & Navigation Inventory

### 7.1 Existing Android App Screens (Preserve & Map to Rema)
| Current `AppScreen` / Surface | File | Target Rema Route |
| :--- | :--- | :--- |
| `TsoroSplashOverlay` | `TsoroSplashOverlay.kt` | Splash Gate |
| `WELCOME` | `WelcomeAndOnboardingScreens.kt` | `/welcome` (Landing / Guest Entry) |
| `ONBOARDING_CAROUSEL` | `WelcomeAndOnboardingScreens.kt` | `/onboarding/tour` |
| `ONBOARDING_SETUP` | `OnboardingSetupScreen.kt` | `/onboarding/preferences` |
| `ONBOARDING_PLAYABLE` | `OnboardingBoardScreen.kt` | `/onboarding/try/tsoro` |
| `COLLECTION_HUB` (Tab: Games) | `CollectionHubScreen.kt` | `/home` (Dashboard + Discovery) |
| `COLLECTION_HUB` (Tab: Quests) | `ProgressionComponents.kt` | `/challenges` |
| `COLLECTION_HUB` (Tab: Stats) | `StatsScreen.kt` | `/profile/stats` |
| `COLLECTION_HUB` (Tab: Settings) | `CollectionHubScreen.kt` | `/settings` |
| `MENU` | `MainMenuScreen.kt` | `/games/tsoro-4-row` (Game Detail / Mode Select) |
| `GUIDE` | `GuideScreen.kt` | `/archive/rules` |
| `ONLINE_HUB` (+ Auth Gate) | `OnlineScreens.kt` | `/auth/sign-in` & `/multiplayer` |
| `ONLINE_MATCH` | `OnlineScreens.kt` | `/play/online/:roomCode` |
| `GAME` | `GameScreen.kt` | `/play/tsoro-4-row` |
| `DRAFT` | `DraftScreen.kt` | `/play/draft-8x8` |
| `YEMATATU` | `YematatuScreen.kt` | `/play/yematatu` |
| `YEMUTWELVE` | `YemutwelveScreen.kt` | `/play/yemutwelve` |
| Modals: `CustomRulesModal`, `StoneSkinsModal`, `HowToPlayModal`, `PremiumPaywallDialog`, `RewardedHookDialog`, `GameResultDialog`, `GamePreviewModal`, `DailyPuzzleDialog` | Various | Shared sheets/dialogs |

### 7.2 New Target Rema Pages (Phases 2–11, Web & Mobile-Adaptive)
- **Public**: `/` (Landing), `/discover` (Search + 14-category facet filter), `/games/:slug` (Game Detail & Variations), `/archive` (Cultural Archive), `/archive/stories/:slug`, `/how-it-works`.
- **Auth & Account**: `/auth/register`, `/auth/login`, `/auth/forgot-password`, `/auth/verify-email`, `/account/sessions`, `/account/privacy`.
- **Social**: `/friends`, `/invitations`, `/notifications`, `/players/:username` (public profile), `/leaderboards/:gameSlug`.
- **Preservation**: `/contribute` (Submit game / variation / story), `/contribute/my-submissions`.
- **Admin (Role-Gated)**: `/admin`, `/admin/users`, `/admin/games`, `/admin/taxonomy`, `/admin/submissions`, `/admin/reports`, `/admin/challenges`, `/admin/analytics`, `/admin/audit-logs`, `/admin/settings`.
- **Error / Utility**: `/offline`, `/404`, `/403`, `/maintenance`.

---

## 8. User Journey Maps

```mermaid
flowchart LR
  subgraph J1[Journey 1: Visitor to First Match]
    A1[Landing / Welcome] --> A2[Browse Games & Stories]
    A2 --> A3[Game Detail + Variation Info]
    A3 -->|Guest Offline| A4[Practice / vs AI]
    A3 -->|Register / Google| A5[Skippable Onboarding]
    A5 --> A6[Player Dashboard]
    A6 --> A4
  end

  subgraph J2[Journey 2: Private Friend / Ranked Match]
    B1[Dashboard / Lobby] --> B2{Mode}
    B2 -->|Invite Friend / Code| B3[Private Room WAITING]
    B2 -->|Quick Match| B4[Matchmaking Queue]
    B3 --> B5[Authoritative Match Session]
    B4 --> B5
    B5 -->|Disconnect| B6[Reconnect / 90s Timeout Rule]
    B5 -->|Finish| B7[Server Elo + History + Rematch]
  end

  subgraph J3[Journey 3: Cultural Contribution]
    C1[Game Detail: Suggest Variation] --> C2[Submission Form + Source Attribution]
    C2 --> C3[Pending Review Queue]
    C3 --> C4[Moderator Triage]
    C4 --> C5[Cultural Reviewer Verification]
    C5 -->|Approved| C6[Published to Archive + Credit]
    C5 -->|Changes Requested| C2
    C5 -->|Rejected| C7[Archived w/ Audit Reason]
  end
```

---

## 9. Design Direction

- **Visual Identity**: *Contemporary African Digital Craft* — warm carved mukwa wood, soapstone, savanna ochre/amber, muted emerald/malachite, terracotta accents, and deep basalt dark mode. Built directly on the existing `DesignTokens.kt` rhythm (`4.dp` spacing grid, `10–24.dp` radii, restrained `0–12.dp` elevations, `48.dp` minimum touch targets).
- **Avoid**: Generic neon cyber-gaming templates, excessive gradients, random glassmorphism, noisy animations, overcrowded dashboards, inconsistent button variants.
- **Typography**: Retain `Outfit` (display/headers — expressive, architectural) + `Plus Jakarta Sans` (body/UI — crisp legibility at small sizes). Ensure clear scale hierarchy and font-scale resilience.
- **Responsive Layout Strategy**:
  - **Mobile (`< 600.dp`)**: Single-column, bottom pill navigation, thumb-reachable sheets/search.
  - **Tablet / Foldable (`600–839.dp`)**: Two-column catalogue grids, side sheets, adaptive board scaling.
  - **Desktop / Expanded (`>= 840.dp`)**: Navigation rail / top nav bar, list-detail game & archive views, centered max-width content (`1200.dp` web, `600.dp` focused forms).
- **State Design Standards**: Every async view implements explicit **Loading** (lightweight skeleton), **Empty** (cultural illustration + clear next action), **Error** (human explanation + retry), and **Offline** (banner + cached rules/local play CTA) states.
