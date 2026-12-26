# zReach

A modern Material 3 **round thumb mouse & reachability trackpad** built for the **Samsung Galaxy Z Fold 7** and Android foldables. When you unfold your device, **zReach** automatically brings up a customizable floating circular thumb touchpad and precision cursor so you can comfortably reach the entire 8-inch inner display with one thumb.

---

## Features

### Foldable-Aware Activation
- **Automatic Fold Posture Detection** using Jetpack WindowManager (`FoldingFeature`), display metrics (`DisplayManager` / `WindowManager`), and hardware hinge angle sensor (`Sensor.TYPE_HINGE_ANGLE` on API 30+).
- **4 Activation Modes**:
  - **Unfolded Only** (auto-enables on inner screen & flex postures; hides automatically when folded to the cover display)
  - **Flat Unfolded Only** (pauses in tabletop/flex mode)
  - **Always Active** (works on both inner and cover screens)
  - **Manual Toggle** (controlled via app, notification, or Quick Settings tile)
- **Live Posture Visualizer** & configurable DP threshold (`minUnfoldedWidthDp`) in the Overview and Fold & System tabs.

### Circular Thumb Pad Customization
- **Position**: 6 quick thumb-zone presets (*Bottom Right*, *Bottom Left*, *Mid Right*, *Mid Left*, *Top Right*, *Top Left*), fine X/Y sliders, drag-to-reposition mode, **Lock Position**, **Snap to Edges**, **Separate Landscape Coordinates**, and a collapsible **Edge Pill Handle**.
- **Size & Tracking**: Pad diameter (`96–260 dp`), cursor size (`14–56 dp`), pointer speed (`0.5x–4.5x`), **Linear / Gentle / Dynamic** acceleration curves, tap deadzone, and **Rim Continuous Glide** for crossing wide screens in one motion.
- **Opacity & AMOLED Protection**: Independent active opacity, idle dimmed opacity, cursor opacity, idle auto-fade timer, and optional cursor hide on idle.
- **Colors & Visual Styles**: 4 circular pad styles (*Frosted Ring*, *Solid Tonal*, *Neon Halo*, *Minimal Ring*), 4 cursor shapes (*Pointer Arrow*, *Precision Ring*, *Crosshair*, *Minimal Dot*), curated swatches + full **HSV Custom Color Picker**.
- **Orbit Quick Pills**: Optional 3 customizable capsule buttons orbiting the pad arc (e.g., *Minimize*, *Back*, *Scroll Mode*).

### Click, Double Click, Tap & Hold & Scroll
- **Single Tap (Click)**: Assignable to Cursor Click, Double Click, Long Press, Drag Lock, Scroll Mode, Back, Home, Recents, Notifications, Quick Settings, Screenshot, Lock Screen, Radial Quick Menu, Minimize, or Move Pad — with **Instant** vs **Double-Tap-Disambiguated** timing.
- **Double Tap (Double Click) & Drag**: Assignable double-tap action, configurable detection window (`140–400 ms`), plus **Double-Tap & Hold to Drag** (ideal for dragging split-screen handles, highlighting text, or pulling down notifications).
- **Tap & Hold (Long Press)**: Configurable delay (`220–900 ms`) and custom action (Long Press at cursor, Drag Lock, Radial Quick Menu, Reposition Pad, etc.).
- **Rim Edge Scroll & Haptics**: Drag along the outer dashed 20% ring to smoothly scroll at the cursor, with natural/reverse toggle and customizable haptic intensity.

### Smart System Extras
- **Live Interactive Playground** inside the Overview tab to test your pad size, colors, opacity, speed, and taps immediately.
- **Keyboard Avoidance**: Automatically shifts the thumb pad above the open keyboard or collapses it to an edge pill.
- **Auto-Pause in Excluded Apps**: Searchable app picker to pause zReach in games or camera apps.
- **Quick Settings Tile** (`zReach Mouse`) & **Persistent Status Notification** with *Pause/Resume* and *Move Pad* actions.
- **Material 3 Expressive UI** with pill tabs, Dynamic Color (Material You), Light/Dark/System theme override, and **JSON Config Export/Import**.

---

## Setup on Android Foldables & Tablets

1. Install the signed release APK (`zReach-v*.apk` from **GitHub Releases** or **GitHub Actions** `zReach-release-signed-apk` artifact), or build locally with `./gradlew assembleRelease`.
2. Open **zReach** and follow the initial permission prompt (or navigate to **Fold & System**).
3. **If Android 13–17 grays out the Accessibility toggle** for a sideloaded APK:
   - Tap **Open App Info** → tap the **⋮** menu (top right) → **Allow restricted settings**.
4. Enable **zReach Thumb Mouse** in Accessibility Settings.
5. Recommended across One UI, Pixel, ColorOS, and HyperOS:
   - Grant **Display over other apps**
   - Set **Battery** to **Unrestricted** (prevents OEM sleeping apps from stopping the service)
   - Add the **zReach Mouse** Quick Settings tile from the notification shade editor.

---

## Build & CI (GitHub Actions)

This repository includes [`.github/workflows/android.yml`](.github/workflows/android.yml), which automatically runs on every push/PR to `main`/`master`, version tag push (`v*`), and manual `workflow_dispatch` (automatically skipping the duplicate `main` build whenever a `v*` release tag points to the same commit):
1. Runs unit tests (`./gradlew testDebugUnitTest`)
2. Runs Android Lint (`./gradlew lintDebug`)
3. Builds Debug APK (`./gradlew assembleDebug`)
4. Signs the Release APK (`./gradlew assembleRelease`) using `key.properties` locally or GitHub Actions signing secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`), falling back to unsigned release on unprivileged PRs
5. Verifies the v1/v2/v3 APK signature with `apksigner verify` and publishes the signed APK to **GitHub Releases** when tagging `v*`

### Local Build Commands
```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
./gradlew assembleRelease
```
