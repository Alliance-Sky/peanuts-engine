# Peanuts Engine — Switch 1 Standalone Engine & Generic UI (Linux & Android)

A debloated, fork-ready **Linux & Android-only** Nintendo Switch 1 native runtime, config-driven Jetpack Compose single-game launcher UI, and full on-device + Linux PC game build toolchain derived from [Peanuts Native](https://github.com/igawa6/peanuts-native).

Non-essential multi-platform bloat (Apple/macOS/iOS, Windows, Nintendo Online, dual-screen companion runtime, local wireless co-op, Mii editor, and pre-bundled per-game profile bloat) has been removed so forks can target any Switch 1 title cleanly by dropping in a game profile (`dm/games/<TITLE_ID>/`) and editing `ui_config.json` + `android/app/gradle.properties`.

## What Is Included
- **Base Switch 1 Engine (`dm/host/`, `dm/gfx/vk_android/`, `dm/gfx/nvn/`, `dm/peanuts/profile/`)**: Generic `arm64-v8a` Android Horizon HLE + Vulkan replay (`libnxhost.so`) targeting Adreno, Turnip, Arm Mali, and PanVK (including Mali/PanVK AHB dmabuf alias fallback, TBDR chunking/timeline/hang defaults, Mali Erratum 3786926 RT view retention, AFBC control, guarded present/timeline/framegen fence waits, low-memory prewarm skip, shader library race/twin fallback, FSR error cleanup, and sparse `qsort` hardening), loading local per-game runtime profiles (`profile.bin`), plus `libnximport.so` (`dm/peanuts/import/`) for direct NSP/XCI/NUP import and RomFS streaming.
- **In-App Android Build Engine (`android/ondevice/`, `peanuts/scripts/ondevice-stage.sh`, `android/app/src/main/java/dev/peanuts/build/`)**: Stages CPython 3.14, Capstone 5, `python-lz4`, `libnxpack.so`, `libzbicdec.so`, `libcra.so`, `libdmsh_spvn.so`, `libdmsh_rwspin.so`, `libunoodle.so`, `libdmsh_xlate.so`, `libSPIRV-Tools-shared.so`, and `nxpack_worker`, including TAFS v3 `.tiger` shader extraction (`dm/gfx/tools/tiger_reader.py`).
- **Setup → Building → Ready Flow (`LauncherRoot.kt`, `MainActivity.java`)**:
  - Guided, profile-validated Setup (`prod.keys`, firmware `.zip`, Game/Update/DLC folders, optional `.zip`/folder Pack Import, and optional runtime **Game Profile Import** via `.zip` or `game.tsv`) with a Target Game & Update pill, automatic Setup Target switching when picking a game folder that matches another installed profile, centered `680dp` tablet/handheld layout, and de-duplicated inline row errors.
  - Upfront region, version, and integrity validation (`SetupValidator.java`, `ProfileOverride.java`, `nx_verify.c`, `nx_direct.c`): enforces exact Title ID / region and `game.tsv` supported build versions across NSP/NSZ/XCI/XCZ/`.nup`/unpacked dumps, stages imported files atomically with stale-file cleanup, verifies NCA sizes + IVFC/ExeFS checksums before shader building starts, and rejects imported profiles whose `patches.tsv` uses observation gates not served by `dm/host` (supported: `21–27, 38`).
  - Universal Android SAF folder resolver supporting Internal Storage, **Downloads** (`raw:`, `downloads`, `msd:`/`msf:`), **Documents** (`home:`), external SD cards / USB OTG (`StorageManager`), and third-party/OEM document providers.
  - Responsive Portrait + Landscape/Handheld 2-column Ready screen with a touch-swipeable **cover-art carousel** (`HorizontalPager` with peeking neighbors, tap-to-focus, and dot indicators when 2+ games are built), Predictive Back (`NavigationBackHandler`), and D-Pad focus highlights.
- **Preparing Shaders Overlay (`GameActivity.java`)**: Centered cold Vulkan pipeline prewarm screen for both custom Turnip and System GPU drivers on first run or after clearing pipeline cache, showing active driver name, `%`, `done / total pipelines`, elapsed timer + `pipelines/s` rate, and a safe **Cancel** button that cleanly terminates the `:game` process.
- **9-Category Settings Hub** (with an **Active Game** banner and inline ready-game switcher when 2+ games are built):
  - **Profiles**: All-active multi-profile library (`ProfilesSettingsScreen.kt`) where every imported game profile (`.zip` / `game.tsv`) stays active simultaneously by Title ID with isolated per-game settings/mods/cheats/shaders; importing a profile or tapping a `Needs Setup` entry opens **Setup**, tapping a `Ready` entry opens **Play**, and saved overrides can be deleted anytime.
  - **Graphics**: Resolution, live **Docked / Handheld** mode toggle, upscaling, frame rate caps, LSFG, Online GPU Driver Downloader (9 providers: Peanuts Turnip + 6 Turnip/Adreno providers + **PanVK for Mali** and **PanVK faux123**, live release search filter, and one-tap **Reset to System**), and live **11-Metric Performance Overlay (HUD)** with hardened SoC temperature sensor scanning and **Full Table**, **Compact 1-Line Pill**, and **Classic** styles across 6 screen corners (`TL`/`TC`/`TR`/`BL`/`BC`/`BR`).
  - **Controls**, **System & Audio**, **Mods**, **Cheats**, **Amiibo**, **Users & Saves** (shared console profiles + game-labeled save backups), and **Game Setup & Files** (including game-labeled **Storage & Cleanup** buckets for shared logs/old shaders and per-game pipeline cache, build reuse, and compiled shaders), backed by pure-JDK JVM tests (`ProfileOverrideJvmTest`, `SetupValidatorJvmTest`).
- **Live-Only Compose In-Game Drawer (`InGameDrawerOverlay.kt`)**: Peanuts Native `SidePanel`-style overlay (`Performance`, `Controls`, `Cheats`, `General`) with live `Small` / `Normal` / `Large` panel sizing, cutout-safe insets, live HUD style & corner toggles, and full controller support (`L1`/`R1` tab cycling, `B` to close, zero restart-required clutter).
- **Bundled Test Profiles (`dm/games/`)**:
  - `0100E21011446000` — Monster Hunter Stories 2: Wings of Ruin
  - `0100092021C80000` — Tomb Raider: Definitive Edition (Update `1.0.1` / `v65536`)
- **Linux PC Builder (`scripts/pack_android.py`, `scripts/pack_dump.py`, `peanuts/scripts/peanuts-build.sh`)**: Prepare game packs and shaders on Linux.

## Quick Start (Linux Host → Android APK)
1. **Stage the on-device Android build engine** (requires Android NDK, `zsh`, CMake, Ninja, `.NET 10 SDK`):
   ```bash
   export ANDROID_NDK_HOME=~/android-sdk/ndk/28.2.13676358
   peanuts/scripts/ondevice-stage.sh /path/to/ondevice-work all
   ```
2. **Choose your target game profile** in `android/app/gradle.properties` (or pass `-PnxGames=<TITLE_ID>`):
   ```properties
   nxGames=0100E21011446000
   ```
   *(Use `0100092021C80000` for Tomb Raider: Definitive Edition, or drop your own profile into `dm/games/<TITLE_ID>/`.)*
3. **Build the standalone Android APK**:
   ```bash
   cd android/app
   ./gradlew assembleDebug -PnxGenericHost=true -PnxPackStage=/path/to/ondevice-work/stage
   ```
   GitHub Actions CI builds the standalone APK automatically via `.github/workflows/build-standalone-apk.yml`.

## Customizing for Your Own Game Fork
For runtime per-game tuning without rebuilding the engine, see [`docs/PROFILE_ENV_OVERRIDES.md`](docs/PROFILE_ENV_OVERRIDES.md).

See [`docs/STANDALONE_UI_GUIDE.md`](docs/STANDALONE_UI_GUIDE.md) for the complete fork checklist (`ui_config.json`, Gradle properties, custom cover art, accent themes, controller navigation, and profile wiring).
