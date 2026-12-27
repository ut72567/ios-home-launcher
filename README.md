# iOS 27 Liquid Glass Home Launcher

An open-source Android Home Launcher (minimum **Android 11 / API 30**, targeting **Android 15 / API 35**) crafted around the **iOS 27 Liquid Glass** visual language — built with zero external runtime dependencies for instant cold starts, silky 60/120fps glass refraction, and fast GitHub Actions APK builds.

## Highlights

- **Liquid Glass Optical Engine**: Real-time cached multi-pass Stack Blur, subtle convex magnification lensing, dual-lobe specular bevel rims, and low-pass filtered gyroscope/gravity parallax reflections across every icon, widget, pill, and the floating Dock.
- **iOS 27 Liquid Glass Slider**: Smoothly adjust glass translucency from *crystal clear* to *heavily frosted* live from the Customize sheet.
- **5 Universal Icon Styles**:
  - **Clear** — Translucent glass squircles with crisp extracted monochrome white glyphs & frosted capsule notification badges.
  - **Light** — Classic bright iOS squircles.
  - **Dark** — Deep charcoal dark-mode squircles with vibrant artwork.
  - **Tinted** — Single-hue glass icons powered by the wallpaper-sampled **Tinted Eyedropper**.
  - **Black Crystal** — Smoked obsidian glass with brushed silver specular rims.
- **5 Native Liquid Glass Widgets**:
  - **Tick Digital Clock** (2×2) — Perimeter rounded-square ticks with live moving second marker and bold translucent digits.
  - **Live Weather** (2×2) — Powered by Open-Meteo (free HTTPS, zero API key required) with graceful offline fallback and configurable city.
  - **Browser / Search Card** (2×2) — Frosted glass card opening Spotlight / web search.
  - **Battery Ring** (2×2) — Live battery % circular arc gauge & charging indicator.
  - **Now Playing** (2×2) — Translucent media card with playback state.
- **Floating Liquid Glass Dock & Search Pill** — Pinned 4-app capsule Dock plus centered `Q Search` pill.
- **Swipe-Right App Library** — Automatic category pods (`Suggestions`, `Social`, `Communication`, `Entertainment`, `Productivity`, `Creativity`, `Utilities`, etc.).
- **Spotlight Search Overlay** — Instant app filtering, inline arithmetic evaluator (`24*18`), and direct web/URL launch.
- **Pull-Down Control Center** — Quick connectivity tiles, real camera flashlight toggle, Display Brightness slider, and granular **Media / Alarm / Ringer** volume sliders.
- **Edit Mode with Undo / Redo** — Long-press any icon to jiggle & drag-reorder, long-press empty space to customize, and undo/redo layout changes.
- **3 Original High-Res Wallpapers** — Procedurally rendered 1080×2340 sculptural curved-sheet wallpapers (`Silk Bronze`, `Black Crystal`, `Iridescent Glass`) included in `res/drawable-nodpi/`, plus System Wallpaper support.
- **Real Notification Badges** — Optional `NotificationListenerService` displaying live frosted pill counts.

## Requirements

- **Minimum Android Version**: Android 11 (`minSdk = 30`)
- **Compile / Target SDK**: API 35 (`compileSdk = 35`, `targetSdk = 35`)
- **Java**: JDK 17
- **Build System**: Gradle 8.10.2 / Android Gradle Plugin 8.7.3

## Building APKs via GitHub Actions

This repository is pre-configured for automated CI builds in [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml):

1. Push this repository to GitHub.
2. Open the **Actions** tab — every push/PR to `main`/`master` (or manual **Run workflow** trigger) builds and uploads **`ios27-launcher-debug-apk`**.
3. Push a version tag (e.g., `git tag v1.0.0 && git push --tags`) to automatically publish a **GitHub Release** with attached Debug & Release APKs.
4. *(Optional)* To sign Release APKs automatically on tag pushes, add these Repository Secrets in **Settings → Secrets and variables → Actions**:
   - `KEYSTORE_BASE64` (base64-encoded `.jks` keystore)
   - `KEYSTORE_PASSWORD`
   - `KEY_ALIAS`
   - `KEY_PASSWORD`

## Local Build

```bash
gradle --no-daemon assembleDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Project Structure

```text
.
├── .github/workflows/build-apk.yml   # GitHub Actions CI + Release workflow
├── scripts/generate_wallpapers.py    # Procedural 3D curved-sheet wallpaper renderer
├── settings.gradle.kts
├── build.gradle.kts
└── app/
    ├── build.gradle.kts
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/com/apex/ios27launcher/
        │   ├── LauncherActivity.java
        │   ├── model/                # AppEntry, HomeItem, LauncherPrefs, WidgetWeatherData
        │   ├── graphics/             # SquirclePath, GlassEngine, LiquidGlassRenderer, IconRenderer, GyroParallax
        │   ├── data/                 # AppRepository, LayoutStore, BadgeListenerService, SystemStatusProvider
        │   └── ui/                   # HomeGridView, DockView, SearchPillView, WidgetRenderer,
        │                             # AppLibraryView, SpotlightOverlayView, ControlCenterView, CustomizeSheetView
        └── res/
            ├── drawable-nodpi/       # Bundled iOS 27 sculptural wallpapers
            ├── drawable/             # Vector launcher icon
            └── values/               # colors, strings, styles
```

## License

Released under the [MIT License](LICENSE). Independent open-source project inspired by modern Liquid Glass design aesthetics; not affiliated with Apple Inc.
