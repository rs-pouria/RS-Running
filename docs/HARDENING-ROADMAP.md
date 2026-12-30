# RS Running — Hardening & Next-Phase Upgrade Roadmap

This document tracks the hardening completed in this cycle and the exact compatibility
requirements for the larger toolchain migrations.

## Completed in this Hardening Cycle
- **Phase 1 (Build & CI):**
  - Added official Gradle `8.9` Wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/*`).
  - Stopped tracking APKs in git (`releases/*.apk` added to `.gitignore`).
  - Replaced the upload-only workflow with `.github/workflows/ci-release.yml`:
    - PRs / `main`: `detekt lintDebug testDebugUnitTest assembleDebug`
    - Tags `v*`: decodes signing keystore from GitHub Secrets, builds signed release APK, generates `SHA256SUMS.txt`, and uploads to GitHub Releases.
  - Enabled release lint (`abortOnError = true`, `checkReleaseBuilds = true`, `app/lint-baseline.xml`).
  - Added `detekt` (`1.23.7`) with `config/detekt/detekt.yml` and `app/detekt-baseline.xml`.
- **Phase 2 (Data Safety):**
  - Room `exportSchema = true`, committed `app/schemas/.../3.json`, explicit `MIGRATION_1_2` and `MIGRATION_2_3`, removed `fallbackToDestructiveMigration()`.
  - Added full versioned JSON v2 export **and transactional SAF restore** (`BackupManager.kt`) covering `activities`, `track_points`, `splits`, `gear`, `personal_records`, `daily_steps`, and `settings`.
  - Added optional weekly local SAF auto-backup via WorkManager (`WeeklyBackupWorker.kt`).
  - Added explicit `backup_rules.xml` & `data_extraction_rules.xml` (blocks cloud backup; allows cable device-transfer of DB + DataStore).
  - Migrated `AppPreferences` from `SharedPreferences` to Jetpack `DataStore` (Preferences) with automatic one-time `SharedPreferencesMigration`.
- **Phase 3 (Tracking Engine Correctness):**
  - Upgraded `KalmanLocationFilter` to a real **4-state constant-velocity ENU Kalman filter** (`[x, y, vx, vy]`) with monotonic `elapsedRealtimeNanos`, Doppler velocity vector fusion, IMU-adaptive noise, spike rejection, and ZUPT.
  - Crash/kill-safe tracking: creates `IN_PROGRESS` row at start, batches track points under a `Mutex` every 10 s or 20 points, handles `START_STICKY` restarts, and shows a Resume/Save/Discard recovery banner on app restart.
  - Single authoritative location source per session (`GPS_PROVIDER` outdoor, `FUSED_PROVIDER` fallback only; `NETWORK_PROVIDER` never fed into distance).
  - True moving time (only accumulates when moving).
  - Throttled route list publishing (5 s) vs fast stats (1 Hz).
  - Android 10–15 compliant `foregroundServiceType="location|health"` with runtime permission checks before `startForeground`.
  - WakeLock without fixed 6 h cutoff, strictly released on every exit path.
  - Full Persian TTS split announcements (lap, distance, pace) with one-time missing-voice notice.
- **Phase 4 (Coach Engine):**
  - Replaced UTC day bucketing with device timezone `java.time.LocalDate` (fixes Iran `20:30+` shifts and DST transitions).
  - Added best-effort rolling 1 km / 5 km VDOT estimation ignoring `effortRating <= 2`.
  - Expanded unit tests covering ENU Kalman accuracy, monotonic clock jumps, `Asia/Tehran` evening runs, DST streaks, Daniels tables, and backup JSON v2.
- **Phase 5 (Maps Policy):**
  - Updated OSMDroid `User-Agent` to dynamic `RS-Running/${BuildConfig.VERSION_NAME} (https://github.com/rs-pouria/RS-Running)`.
  - Added `MapCacheManager` for local cache size & cleanup (zero bulk prefetch).

## Required GitHub Secrets for Tag Releases
Add these 4 repository secrets in **Settings → Secrets and variables → Actions** before pushing a new `v*` tag:
- `KEYSTORE_BASE64`: `base64 -w0 signing/rs-running-release.jks`
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

## Optional History Cleanup (Owner Local Action)
Old APKs are no longer tracked on `main`. To shrink historical `.git` clone size (rewrites commit hashes — requires force-push coordination):
```bash
git filter-repo --path-glob 'releases/*.apk' --invert-paths
```

## Toolchain-Gated Upgrades (Dedicated Future PRs)
| Upgrade | Current | Target | Requirement / Blocker Checked on Maven Central |
| :--- | :--- | :--- | :--- |
| **Haze 2 + `haze-glass`** | `1.1.1` | `2.3.0` | Requires `kotlin-stdlib 2.4.21`, Compose `1.13.0`, `compileSdk 36/37`, AGP `8.9+` (current repo is Kotlin `2.0.21` / AGP `8.5.2`) |
| **AndroidLiquidGlass (Backdrop)** | Layered glass | `backdrop` | Requires Kotlin `2.2+` / Compose `1.9+` |
| **Cloudy (API < 31 CPU blur)** | Fallback obsidian | `0.2.7+` | Requires Kotlin `2.1.10+` |
| **MapLibre Native + offline PMTiles** | `osmdroid 6.1.20` | `maplibre-android` | Separate migration PR replacing `RouteMapView` + offline region downloader |
| **Health Connect local export** | Local Room | `androidx.health.connect` | Optional opt-in permission flow (`READ/WRITE_EXERCISE`) |
| **UI/ViewModel split** | `MainViewModel` | Feature VMs + Repositories | Incremental refactor without altering Liquid Glass visuals |
| **AGSL Shaders & Lottie** | Canvas/Compose | API 33+ guarded | Strictly gated by `SDK_INT >= 33`, disabled during active runs / Battery Saver |
