# Changelog

All notable changes to Tsoro are documented in this file.

## [Unreleased]

### Added
- Unified scroll-safe `GameResultDialog` across all four games with outcome-distinct icons (`WIN`, `LOSS`, `DRAW`), in-game mastery stars (`HeritageRatingStars`), transparent XP breakdown, full-bounds confetti burst, and native Android Share Result action.
- Reusable Material 3 `StandardAppParts.kt` library implementing all 16 standard app parts (`HeritageActionSheet` with grabber, `HeritageOverflowMenu`, `HeritageTooltipIconButton`, `HeritageAccordionItem`, `HeritageSearchBar`, `HeritageBanner`, `HeritageBreadcrumbs`, `HeritageAvatarStack`, `HeritageRatingStars`, `HeritageWheelPicker`, `HeritageSliderRow`).
- Persisted SoundPool master **Effects Volume** slider and configurable **Daily Reminder Time** picker wheel (6:00 AM – 10:00 PM) in Settings.
- Live search bars in Match History, Rules Guide, Open Rooms, and Online Leaderboard.
- Long-press context menu (with visible `MoreVert` button) on Match History rows for sharing results and filtering by game.
- Showcase artwork, full documentation suite (`docs/`), issue/PR templates, and GitHub Actions CI + Release/Play Store workflows.

### Changed
- Replaced duplicate `PostMatchSummaryModal` in Tsoro 4-Row with the shared `GameResultDialog`.
- Replaced destructive restart/reset/forfeit popups with bottom-anchored `HeritageActionSheet` components with grabber handles and explicit Cancel rows.
- Condensed Tsoro 4-Row gameplay top bar secondary controls into a single `HeritageOverflowMenu` to prioritize board space.
- Converted Rules Guide detail sections into live-searchable expandable accordions.

### Security (Phase 5)
- Added Cloud Functions 2nd Gen server-authoritative arbiter (`server-arbiter/`) covering all four game engines, atomic turn/version validation, and server-side Elo updates.
- Hardened `firestore.rules` with 90s timeout checks, room ownership guards, and pit bounds validation; prepared `firestore.production.locked.rules` for post-deploy cutover.
- Added `ProductionDiagnostics` crash/lifecycle diagnostics hook and paused online presence heartbeats on `ON_STOP`.
