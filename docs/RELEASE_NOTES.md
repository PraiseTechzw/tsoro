# Tsoro v1.0.0 — Release Notes

## Google Play Store — "What's New" (≤ 500 chars)

```text
Welcome to Tsoro v1.0.0!
• Play 4 authentic Zimbabwean board games offline: Tsoro 4-Row, Draft 8×8, Tsoro Yematatu & Tsoro Yemutwelve.
• New onboarding flow, guided tours & refreshed Stats dashboard.
• Sculpted neumorphic UI, custom heritage stickers & smooth match animations.
• Improved real-phone responsiveness across all screen sizes and cutouts.
• Online multiplayer with Google Sign-In, room codes, leaderboards & hardened security.
```

---

## GitHub Release Highlights

**Tsoro v1.0.0** brings four traditional Southern African board games together in one tactile Material 3 Jetpack Compose app, verified by 70/70 JVM unit & Robolectric tests and 8/8 server-arbiter tests.

### What's New
- **Four Complete Games**: Tsoro 4-Row, Draft 8×8, Tsoro Yematatu, and Tsoro Yemutwelve with offline AI, Pass & Play, house rules, procedural SoundPool acoustics, and haptics.
- **Onboarding & Guided Tours**: Welcome screen, carousel, interactive board walkthrough, preference setup, and selectable guided tours.
- **Polished Visuals & Stats**: Dual-shadow neumorphism in light/dark themes, custom vector heritage stickers, upgraded Stats dashboard, animated victory/outcome modal with mastery stars and native sharing, and a refined Google Sign-In modal.
- **Real-Phone Responsiveness**: Cutout-safe insets, dynamic board/node/stone sizing, density-independent pebble scaling, compact-height scroll fallbacks, and overflow guards.
- **Security & Online Reliability**: Server-authoritative Cloud Functions 2nd Gen arbiter (`server-arbiter/`), hardened Firestore rules, Google Sign-In via Credential Manager, and lifecycle-aware AdMob + UMP consent.

### Installing the APK
1. Download the `.apk` file attached below (`tsoro-<tag>-release.apk` for production-signed builds, or `tsoro-<tag>-debug-signed.apk` if repository signing secrets are not yet configured).
2. Optional checksum verification:
   ```bash
   sha256sum -c SHA256SUMS.txt
   ```
3. On Android, open the downloaded APK and allow installation from your browser/file manager if prompted.

Full technical history is maintained in [`CHANGELOG.md`](../CHANGELOG.md).
