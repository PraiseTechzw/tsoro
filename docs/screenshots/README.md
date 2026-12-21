# Screenshots

This directory contains device screenshots and animated GIFs used in the project README.

## Adding Screenshots

Capture screenshots from a physical device or emulator and place them here:

| File | Description | Suggested Size |
| :--- | :--- | :--- |
| `splash.png` | Animated Tsoro splash screen (emblem spring + shimmer ring) | 1080 × 2400 |
| `main-menu.png` | Main menu with game carousel and progression strip | 1080 × 2400 |
| `gameplay-tsoro.png` | Tsoro 4-Row gameplay with flying stone arc | 1080 × 2400 |
| `gameplay-draft.png` | Draft 8×8 checkers gameplay | 1080 × 2400 |
| `gameplay-yematatu.png` | Tsoro Yematatu alignment game | 1080 × 2400 |
| `gameplay-yemutwelve.png` | Tsoro Yemutwelve mill game | 1080 × 2400 |
| `result-dialog.png` | Match result dialog with confetti burst | 1080 × 2400 |
| `settings.png` | Settings with volume slider and reminder picker wheel | 1080 × 2400 |
| `online-lobby.png` | Online multiplayer lobby with room codes | 1080 × 2400 |

## Capturing from Emulator

```bash
# Start an emulator
emulator -avd <avd_name> -wipe-data

# Install debug APK
./gradlew :app:installDebug --no-daemon

# Capture screenshot via adb
adb exec-out screencap -p > docs/screenshots/gameplay-tsoro.png

# Record a GIF/MP4 of an animation
adb shell screenrecord --size 1080x2400 --time-limit 5 /sdcard/demo.mp4
adb pull /sdcard/demo.mp4 docs/screenshots/demo.mp4
# Convert MP4 to GIF with ffmpeg:
# ffmpeg -i demo.mp4 -vf "fps=15,scale=480:-1:flags=lanczos" demo.gif
```

## Screenshot Test (Compose UI)

Instrumented Compose screenshot tests live in `app/src/androidTest/`. Add a screenshot test that:

1. Launches each screen
2. Waits for animations to settle (`idlingResource` or `advanceTimeBy`)
3. Captures a screenshot via `captureToImage()`

Run with:
```bash
./gradlew :app:connectedDebugAndroidTest --no-daemon
```

> ⚠️ Screenshots are **not** committed to this repository. The README references placeholder paths. Replace them with real captures before releasing.
