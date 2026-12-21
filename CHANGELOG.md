# Changelog

All notable changes to **Tsoro — Zimbabwean Traditional Board Games** are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [1.0.0] - 2026-12-21

### Added
- **Four Authentic Traditional Games** — **Tsoro 4-Row** (4×6 & 4×8 rulesets, sowing preview, flying stone arcs), **Draft 8×8** (short/flying kings, backward captures, *Kufuridza* house rule), **Tsoro Yematatu** (place & slide/jump phases), and **Tsoro Yemutwelve** (16/20 mill lines, protected mills, 9 or 12 stones), all playable offline vs AI or Pass & Play.
- **First-Run Onboarding & Guided Tours** — Added welcome showcase, onboarding carousel, interactive onboarding board, profile/preference setup flow, and selectable step-by-step guided tours.
- **Tactile Neumorphism & Visual Craft** — Sculpted dual-shadow surfaces across light and dark stone themes, custom vector heritage stickers, crafted game-piece and board polish, and animated match transitions.
- **Refreshed Stats & Online Sign-In** — Upgraded Stats dashboard with clearer mastery metrics and a floating Google Sign-In modal featuring the official 4-color Google mark and Tsoro crest.
- **Unified Match Outcome & 16 Standard App Parts** — Scroll-safe `GameResultDialog` across all four games with outcome-distinct icons (`WIN`, `LOSS`, `DRAW`), mastery stars (`HeritageRatingStars`), transparent XP breakdown, confetti burst, and native Android Share Result action, plus `StandardAppParts.kt` (`HeritageActionSheet`, `HeritageOverflowMenu`, `HeritageTooltipIconButton`, `HeritageAccordionItem`, `HeritageSearchBar`, `HeritageBanner`, `HeritageBreadcrumbs`, `HeritageAvatarStack`, `HeritageWheelPicker`, `HeritageSliderRow`).
- **Settings, Search & Audio** — Persisted SoundPool master **Effects Volume** slider, configurable **Daily Reminder Time** picker wheel (6:00 AM – 10:00 PM), live search bars across Match History, Rules Guide, Open Rooms, and Online Leaderboard, and long-press context menus (with visible `MoreVert` triggers) on Match History rows.
- **Documentation & GitHub Workflows** — Added `docs/` guides, issue/PR templates, `CHANGELOG.md`, `docs/RELEASE_NOTES.md`, and GitHub Actions CI + Release/Play Store workflows (`ci.yml`, `release.yml`).

### Changed
- **Real-Phone Responsiveness** — Added display-cutout safe insets across gameplay, online, onboarding, hub, menu, and guide screens; dynamic height-aware board/node/stone sizing and compact-height scroll fallbacks across all four games and Online Match; ellipsis overflow guards on action labels and banners.
- **Gameplay Clarity & Navigation** — Replaced duplicate `PostMatchSummaryModal` with the shared `GameResultDialog`, converted destructive restart/reset/forfeit confirmations to bottom-anchored `HeritageActionSheet` sheets, condensed Tsoro 4-Row secondary toolbar actions into `HeritageOverflowMenu`, and turned Rules Guide sections into searchable accordions.
- **Release Automation** — Updated `release.yml` to run on JDK 21 & Node 20, restore `debug.keystore` cleanly, support optional `GOOGLE_SERVICES_JSON_BASE64`, publish real GitHub tags and Releases from both `v*` tag pushes and manual `workflow_dispatch`, attach SHA-256 checksums, and pull release notes directly from `CHANGELOG.md`.

### Fixed
- **Density-Independent Tsoro Pebbles** — Replaced raw pixel pebble sizing and hardcoded radial shading center/radius in `GamePit.kt` with dp-based responsive scaling so pebbles render consistently across screen densities.
- **Google Auth CI Build Error** — Switched `default_web_client_id` lookup in `GoogleAuthHelper.kt` to runtime resource resolution so CI/release builds succeed cleanly even when `app/google-services.json` is omitted from Git.
- **Deterministic AI Unit Test** — Isolated the `YemutwelveAi` high-node mill completion test in `Phase3EngineRulesAndAiTest.kt` so deeper searches on faster CI runners pass consistently (70/70 JVM tests green).
- **Compiler Warning Cleanup** — Replaced deprecated `LocalClipboardManager`, `quadraticBezierTo`, and `Icons.Rounded.VolumeUp` usages and removed redundant null-safe calls.

### Security
- **Server-Authoritative Multiplayer Arbiter** — Added Cloud Functions 2nd Gen arbiter (`server-arbiter/`) covering all four game engines, atomic turn/version validation, and server-side Elo updates (8/8 unit tests green).
- **Hardened Firestore Rules & Lifecycle** — Enforced 90-second timeout checks, room ownership guards, and pit bounds validation in `firestore.rules`, prepared `firestore.production.locked.rules` for post-deploy cutover, added `ProductionDiagnostics` crash/lifecycle hooks, and paused online presence heartbeats on `ON_STOP`.
