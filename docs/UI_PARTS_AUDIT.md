# UI Parts Audit — 16 Standard Mobile App Parts

Every part below uses a platform-native **Material 3 Jetpack Compose** implementation (`ui/components/StandardAppParts.kt` + shared components), with real working behavior, `48.dp` minimum touch targets, TalkBack semantics, and zero placeholder stubs.

## Complete 16-Part Audit Table

| # | App Part | Screen(s) | Implementation / Swap | Why It Improves UX |
| :-: | :--- | :--- | :--- | :--- |
| 1 | **Action Sheet** | `GameScreen`, `StatsScreen`, `OnlineMatchScreen` | Replaced abrupt confirm dialogs with `HeritageActionSheet` (`ModalBottomSheet` + explicit Cancel + destructive tint) | Safer, thumb-reachable confirmation for Restart, Reset Stats, and Forfeit actions. |
| 2 | **Context Menu** | `StatsScreen` (`MatchHistoryRow`) | Added long-press `combinedClickable` menu (*Share Result*, *Filter Game*) **plus** a visible `MoreVert` button | Power users get fast shortcuts without hiding actions from users who never long-press. |
| 3 | **Picker Wheel** | `CollectionHubScreen` (Settings) | Added `HeritageWheelPicker` (`LazyColumn` + `rememberSnapFlingBehavior`) inside a bottom sheet for Daily Reminder Time (6 AM – 10 PM), persisted via `StreakReminderScheduler` | Natural scrolling wheel for an ordered short list of hours instead of hardcoding 7:00 PM. |
| 4 | **Slider** | `CollectionHubScreen` (Settings) | Added `HeritageSliderRow` for **Effects Volume** (0–100%), persisted and applied live inside `TsoroFeedback.masterVolume` | Lets players fine-tune SoundPool wood clicks and pebble slides smoothly. |
| 5 | **Switch** | `CollectionHubScreen` (Settings), `OnlineHubScreen` | `NeumorphicToggleRow` & Material 3 `Switch` for Theme, Sound, Haptics, Adaptive AI, Reminders, and Public/Private room toggle | Instant on/off feedback with zero extra confirmation clicks. |
| 6 | **Accordion** | `GuideScreen` | Converted flat rule sections into animated `HeritageAccordionItem` rows (first item expanded by default; auto-expands on search) | Cuts scrolling fatigue and makes long rulebooks easy to scan. |
| 7 | **Tooltip** | `CollectionHubScreen` header | Wrapped Guide and Theme icons in `HeritageTooltipIconButton` (`TooltipBox` + `PlainTooltip`) | Clarifies icon-only header actions on long-press/hover without cluttering the bar. |
| 8 | **Avatar Stack** | `OnlineHubScreen` (Open Rooms) | Added `HeritageAvatarStack` displaying active host initials plus `+N` overflow badge | Instant visual proof of live multiplayer activity. |
| 9 | **Search Bar** | `StatsScreen`, `GuideScreen`, `OnlineHubScreen` (Rooms & Leaderboard) | Added live `HeritageSearchBar` with magnifying glass icon and clear button | Rapidly filters match history, rules text, room codes, and ranked players. |
| 10 | **Modal** | All 4 games (`GameResultDialog`) | Unified duplicate `PostMatchSummaryModal` (Tsoro) and `GameResultDialog` (Draft/Yematatu/Yemutwelve) into one scroll-safe celebratory modal with distinct WIN/LOSS/DRAW icons, confetti, and Android Share Result | Eliminates duplicated code, stops clipping on short/landscape screens, and makes outcomes feel rewarding across all 4 games. |
| 11 | **Breadcrumbs** | `MainMenuScreen`, `GuideScreen`, `OnlineHubScreen` | Added clickable `HeritageBreadcrumbs` (`Hub > Tsoro 4-Row`, `Hub > Rules Guide > Game`, `Hub > Online Arena`) | Removes navigation ambiguity across nested multi-level flows. |
| 12 | **Rating Stars** | `GameResultDialog` (all 4 games) | Added `HeritageRatingStars` strictly for **in-game match mastery (1–3 stars)** — never for custom Play Store review prompts | Celebrates player skill while respecting Google Play In-App Review policy. |
| 13 | **Tab Bar** | `CollectionHubScreen`, `OnlineHubScreen`, `GuideScreen` | Consistent 4-tab Hub bottom bar (`Games`, `Quests`, `Stats`, `Settings`), 3-tab Online switcher (`Play`, `Leaderboard`, `History`), and scrollable Guide game tabs | Clear peer switching inside every major area. |
| 14 | **Banner** | `MainMenuScreen`, `OnlineHubScreen` | Added `HeritageBanner` for resumable saved Tsoro matches and dismissible online error/status notices | Keeps critical context visible without blocking interaction like a modal. |
| 15 | **Grabber** | `HeritageActionSheet`, Reminder Time sheet | Built-in `BottomSheetDefaults.DragHandle()` grabber on every bottom sheet | Clearly signals sheets can be dragged or tapped down to dismiss. |
| 16 | **Overflow Menu** | `GameScreen` top bar | Grouped How to Play, Audio, Haptics, Theme, and Restart into `HeritageOverflowMenu` (`MoreVert`) | Frees header room and keeps player attention focused on the carved 4-row board. |

---

## Top 5 Ranked Improvements (Highest Impact)

1. **Unified, scroll-safe `GameResultDialog` across all 4 games** — Killed duplicate Tsoro modal code, added distinct WIN/LOSS/DRAW icons, unclipped full-bounds confetti, transparent XP breakdown, mastery stars, and native Android sharing.
2. **Action Sheets with Grabbers for destructive actions** — Restart, Reset Stats, Reset All, and Forfeit Active Match now slide up within thumb reach with unmistakable destructive styling and an explicit Cancel row.
3. **Real Settings controls (Volume Slider + Reminder Picker Wheel)** — Both are genuinely wired to persisted `TsoroFeedback.masterVolume` and `StreakReminderScheduler` hour scheduling, not decorative mockups.
4. **Live Search Bars + Accordions across dense screens** — Searching rules, match history, open lobbies, and leaderboards is now instant, and rule sections collapse cleanly.
5. **Calmer Tsoro Gameplay Header + Navigation Breadcrumbs** — Overflow menu reduces header crowding around the board, and breadcrumbs make `Hub → Tsoro 4-Row / Guide / Online Arena` hierarchy effortless to follow.

---

## 15-Point Navigation & Tab-Bar Audit

| # | Check | Status | Notes |
| :-: | :--- | :---: | :--- |
| 1 | **Shrinks on scroll** | Yes | Shared `NestedScrollConnection` shrinks `FloatingPillTabBar` height/labels on scroll down and restores on scroll up. |
| 2 | **Floating pill** | Yes (frosted) | Rounded translucent pill (`RoundedCornerShape(32.dp)`) with luminous hairline rim & soft shadow (cross-API frosted surface rather than live backdrop blur on pre-API-31). |
| 3 | **Grows into a menu** | Yes | `+` Quick Play FAB rotates to `×` and expands an overlay `QuickPlayMorphMenu` (`Resume`, all 4 games, `Rules Guide`) without squishing the tab pill. |
| 4 | **Swipe between tabs** | Yes | `HorizontalPager` with `beyondViewportPageCount = 1` switches smoothly between Games, Quests, Stats, and Settings. |
| 5 | **Animated icons** | Yes | Active/tapped tab icons bounce and tilt with spring animation. |
| 6 | **Search at the bottom** | Yes | Search button embedded in the floating pill opens a bottom-anchored `HubQuickSearchSheet`; `GuideScreen` search bar also sits in thumb reach at the bottom. |
| 7 | **Push-over drawer** | Yes | Header emblem opens `HubPushOverDrawer` behind the shifted, scaled, rounded Hub canvas instead of covering it. |
| 8 | **Hold for shortcuts** | Yes | Long-press on any Hub tab opens a contextual `DropdownMenu` with quick actions (all actions also remain reachable normally). |
| 9 | **Collapsing title** | Yes | Large `"TSORO"` title shrinks smoothly (`28.sp → 20.sp`) and fades its subtitle on scroll. |
| 10 | **Swipe back anywhere** | Edge Predictive Back | System-edge Predictive Back + prioritized `BackHandler` stack (`Drawer → Quick Play → Search → Games tab → exit`). Full-width mid-screen swipe-back is intentionally disabled on the Hub pager and game boards to avoid conflicting with tab swipes and piece drags. |
| 11 | **Tap to top** | Yes | Tapping the already-active tab scrolls its `LazyColumn` back to item 0 and clears expanded menus. |
| 12 | **Tabs remember** | Yes | Hoisted `LazyListState` instances and `beyondViewportPageCount = 1` preserve each tab's scroll position and state. |
| 13 | **Focus mode** | Yes | Floating pill only lives in `CollectionHubScreen` and stays hidden on onboarding, all 4 live games, Online Match, Paywall/checkout, Stone Skins, and Guide. |
| 14 | **Badges** | Yes | Live Quests claim count, new-save dot on Games, and unseen-history dot on Stats — all cleared automatically once seen. |
| 15 | **Haptics** | Yes | Light haptic feedback (`TextHandleMove` / `LongPress`) on tab taps, pager settles, search, and long-press menus, honoring `prefs.hapticsEnabled`. |

