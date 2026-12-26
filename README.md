<div align="center">

# RS Running

**Open-source, 100% local-first running & walking tracker with GPU Liquid Glass UI**

*اپلیکیشن متن‌باز و ۱۰۰٪ لوکال رصد پیاده‌روی و دویدن با رابط کاربری شیشه مایع (Liquid Glass)*

[![License: MIT](https://img.shields.io/badge/License-MIT-white.svg?style=flat-square)](LICENSE)
[![Platform: Android 8.0+](https://img.shields.io/badge/Android-8.0%2B%20(API%2026--35)-14161A?style=flat-square)](#)
[![Privacy: 100% Local](https://img.shields.io/badge/Privacy-100%25%20Local%20%2F%20Zero%20Cloud-7AE5B5?style=flat-square)](#)
[![Bilingual: EN / FA](https://img.shields.io/badge/Language-English%20%7C%20%D9%81%D8%A7%D8%B1%D8%B3%DB%8C-E8C468?style=flat-square)](#)
[![Download APK](https://img.shields.io/badge/Download-v1.0.0%20Signed%20APK%20(1.6%20MB)-14161A?style=flat-square)](releases/RS-Running-v1.0.0-release.apk)

<br/>

**[⬇️ Download Signed Release APK (`RS-Running-v1.0.0-release.apk`)](https://github.com/rs-pouria/RS-Running/raw/main/releases/RS-Running-v1.0.0-release.apk)** · [Checksums (`SHA256SUMS.txt`)](releases/SHA256SUMS.txt)

<br/>

<img src="docs/screenshots/hero-banner.jpg" alt="RS Running Liquid Glass Showcase" width="100%"/>

</div>

---

## Highlights • ویژگی‌های کلیدی

- **Authentic Liquid Glass UI (Not Flat Transparency):**
  - GPU-accelerated **AGSL `RuntimeShader`** specular caustics & optical meniscus rim lighting on Android 13+ (API 33+).
  - Automatic zero-lag multi-layer specular gradient fallback on Android 8–12 & low-power phones.
  - 3 curated dark glass themes: **Slate Quartz**, **Midnight Obsidian**, and **Alpine Frost**.
  - Floating Liquid Glass navigation bar with expanding obsidian active pill.
- **High-Precision Local GPS & Sensor Fusion Engine:**
  - **Adaptive 2D Kalman Filter** weighted by live GPS horizontal accuracy — suppresses indoor drift, multipath noise, and teleport spikes.
  - **Barometric Pressure + GPS Hysteresis Elevation Smoother** for accurate Climb/Gain (`+m`) and grade %.
  - **Hardware Step Counter / Detector Fusion** with low-pass accelerometer peak-detection fallback on phones without a step coprocessor.
  - Live **GNSS Satellite Lock Monitor** showing active/visible satellites & accuracy meters.
  - **Smart Auto-Pause**, rolling smoothed pace, manual/auto splits, MET-based grade-adjusted calories, and 3 battery/precision GPS profiles (**Ultra 1s / Balanced 2s / Eco 4s**).
- **Working Foreground Service, Notifications & Audio Coach:**
  - Android 14/15 compliant `foregroundServiceType="location"` service with safe wake lock.
  - Persistent live notification with real-time distance, duration, pace, calories & interactive **Pause / Resume / Lap** buttons.
  - High-priority **Split & PR Milestone Notifications** with vibration haptics and bilingual **Text-to-Speech Audio Coach**.
  - Scheduled **Daily Streak Reminders** (`AlarmManager` + `BOOT_COMPLETED`).
- **Native Dark Liquid Glass Home Screen Widgets:**
  - **4×2 Daily Glass Widget**: High-DPI anti-aliased circular weekly progress ring, weekly distance, streak pill, run count, and one-tap **START** button.
  - **2×2 Compact Quick Start Widget**: Progress ring, streak counter, and instant live GPS launcher.
- **Strava-Grade Local Analytics & Privacy:**
  - **100% On-Device Room SQLite Database** — zero accounts, zero cloud, zero telemetry, zero ads.
  - Interactive **Route Replay Scrubber**, **Elevation Profile Area Chart**, **Splits Breakdown Table** (fastest split highlighted).
  - **Personal Records (1K, 5K, 10K, Half, Longest Run, Max Climb)**, **9 Achievements**, and **Shoe / Gear Mileage Tracker**.
  - Standards-compliant **GPX 1.1 Export** & **JSON Local Backup** via Android FileProvider.
  - Built-in **Indoor Demo GPS Simulator** for testing live HUD, splits, notifications, and widgets anywhere.
  - Full **English & Persian (فارسی RTL)** bilingual interface.

<br/>

<div align="center">
<img src="docs/screenshots/gps-engine.jpg" alt="RS Running Precision GPS Engine" width="100%"/>
<br/><br/>
<img src="docs/screenshots/widgets-analytics.jpg" alt="RS Running Home Screen Widgets and Local Analytics" width="100%"/>
</div>

---

## Architecture • معماری پروژه

```text
app/src/main/java/com/rsrunning/app/
├── data/
│   ├── Entities.kt            # Room entities (activities, track_points, splits, gear, PRs, notifications)
│   ├── Daos.kt                # Indexed local SQLite queries via Kotlin Flow
│   ├── RsRunningDatabase.kt   # Room singleton database
│   ├── AppPreferences.kt      # Synchronous settings + cached widget snapshots
│   └── SampleDataSeeder.kt    # Optional removable sample workouts on first launch
├── domain/
│   └── Models.kt              # ActivityType, GlassTheme, GpsProfile, PerfMode, LiveTrackingState
├── tracking/
│   ├── KalmanLocationFilter.kt # Adaptive accuracy-weighted 2D Kalman filter + Haversine + bearing
│   ├── ElevationSmoother.kt    # Moving-average hysteresis climb/descent filter
│   ├── SensorFusionManager.kt  # Step detector/counter + accelerometer fallback + barometer
│   ├── MetricsCalculator.kt    # Grade-adjusted MET calories, streaks, achievements, stats
│   └── TrackingStateHolder.kt  # Reactive process-wide live workout state
├── service/
│   ├── TrackingForegroundService.kt # Wake-locked location service, TTS coach, split alerts
│   ├── TrackingActionReceiver.kt    # Pause / Resume / Lap notification actions
│   ├── NotificationChannels.kt      # Tracking, Splits & Daily Reminder channels
│   └── ReminderReceiver.kt          # Daily streak alarm + reboot rescheduling
├── widget/
│   ├── WidgetRenderer.kt            # Anti-aliased progress ring Bitmap & RemoteViews updater
│   ├── RsDailyWidgetProvider.kt     # 4×2 Daily Liquid Glass AppWidget
│   └── RsCompactWidgetProvider.kt   # 2×2 Compact Quick Start AppWidget
└── ui/
    ├── theme/                 # LiquidGlass AGSL shader modifier & 3 dark glass palettes
    ├── components/            # GlassIconButton, FloatingGlassNavBar, RouteMapView, Charts
    └── screens/               # Home, ActivityFeed, LiveTrack HUD, ActivityDetail, Profile/Settings
```

---

## Build & Verify • ساخت و اجرا

```bash
# Run unit tests (Kalman filter, elevation smoother, streaks, MET calories, GPX 1.1)
gradle testDebugUnitTest

# Build signed release APK (requires keystore.properties — never committed to git!)
gradle assembleRelease

# Verify APK signature (V1 + V2 + V3)
$ANDROID_HOME/build-tools/35.0.0/apksigner verify --verbose \
  app/build/outputs/apk/release/app-release.apk
```

### Signing Security Note
Production signing keys (`signing/*.jks` and `keystore.properties`) are strictly excluded via `.gitignore` and never committed to source control. Official release APKs are attached to GitHub Releases.

---

## معرفی فارسی

**RS Running** یک اپلیکیشن کاملاً متن‌باز، سریع و دقیق برای رصد **پیاده‌روی، دویدن، تریل رانینگ، کوهپیمایی و دوچرخه‌سواری** روی گوشی‌های اندروید است که با الهام از طراحی **Liquid Glass** ساخته شده و تمامی داده‌های کاربر را به‌صورت **۱۰۰٪ محلی (Local)** و بدون نیاز به اینترنت یا حساب کاربری روی خود گوشی ذخیره می‌کند.

### امکانات برجسته:
- **رابط کاربری شیشه مایع واقعی** با شیدر GPU (`AGSL RuntimeShader`) روی اندروید ۱۳ به بالا و رندر بهینه چندلایه روی تمام گوشی‌های قدیمی‌تر
- **فیلتر کالمن تطبیقی (Adaptive Kalman Filter)** برای حذف نویز GPS، پرش‌های ناگهانی و خطای ایستادن
- **ترکیب سنسورها** (شمارنده قدم سخت‌افزاری، فال‌بک شتاب‌سنج و ارتفاع‌سنج بارومتریک در صورت وجود)
- **سرویس پس‌زمینه پایدار** با نوتیفیکیشن زنده و دکمه‌های **توقف / ادامه / دور جدید** + مربی صوتی و اعلان هر کیلومتر
- **ویجت‌های صفحه اصلی** (۴×۲ و ۲×۲) با حلقه پیشرفت گرافیکی و شروع سریع تمرین
- **خروجی استاندارد GPX 1.1** و پشتیبان‌گیری کامل JSON روی حافظه گوشی
- **دوزبانه کامل (انگلیسی و فارسی راست‌به‌چپ RTL)** + ۳ تم شیشه مایع + تنظیمات عملکرد و مصرف باتری

---

## License

MIT © 2026 RS Running Contributors
