# Peanuts Engine — Switch 1 Standalone Engine & Generic UI (Linux & Android)

A debloated, fork-ready **Linux & Android-only** Nintendo Switch 1 native runtime, config-driven Jetpack Compose single-game launcher UI, and full on-device + Linux PC game build toolchain derived from [Peanuts Native](https://github.com/Alliance-Sky/peanuts-native).

Non-essential multi-platform bloat (Apple/macOS/iOS, Windows, Nextendo Online, dual-screen companion runtime, local wireless co-op, Mii editor, and pre-bundled per-game profile bloat) has been removed so forks can target any Switch 1 title cleanly by dropping in a game profile (`dm/games/<TITLE_ID>/`) and editing `ui_config.json`.

## What Is Included
- **Base Switch 1 Engine (`dm/host/`, `dm/gfx/vk_android/`, `dm/gfx/nvn/`, `dm/peanuts/profile/`)**: Generic `arm64-v8a` Android Horizon HLE + Vulkan replay (`libnxhost.so`) that loads local per-game runtime profiles (`profile.bin`), plus `libnximport.so` (`dm/peanuts/import/`) for direct NSP/XCI/NUP import and RomFS streaming.
- **In-App Android Build Engine (`android/ondevice/`, `peanuts/scripts/ondevice-stage.sh`, `android/app/src/main/java/dev/peanuts/build/`)**: Stages CPython 3.14, Capstone 5, `python-lz4`, `libnxpack.so`, `libzbicdec.so`, `libcra.so`, `libdmsh_spvn.so`, `libdmsh_rwspin.so`, `libunoodle.so`, `libdmsh_xlate.so`, `libSPIRV-Tools-shared.so`, and `nxpack_worker` into the APK so games can be prepared and built directly on Android.
- **Config-Driven Jetpack Compose Single-Game UI (`android/app/src/main/java/dev/nxnative/android/ui/`)**:
  - **Setup → Building → Ready Flow**: Guided profile-validated setup (`prod.keys`, firmware, game/update/DLC folders, optional `.zip`/folder Pack Import), live build progress, and responsive portrait + landscape/handheld Ready launch screen with Predictive Back (`NavigationBackHandler`).
  - **8-Category Settings Hub**: Graphics (including Online GPU Driver Downloader with Peanuts Turnip + all 6 upstream Turnip/Adreno providers and 11-metric Performance HUD), Controls (on-screen touch & gamepad mapping), System & Audio, Mods, Cheats, Amiibo, Users & Saves, and Game Setup & Files.
  - **Live-Only Compose In-Game Drawer**: Peanuts Native `SidePanel`-style overlay (`Performance`, `Controls`, `Cheats`, `General`) with live `Small`/`Normal`/`Large` panel sizing, cutout-safe insets, and zero restart-required clutter.
- **Game Profiling & Optimization Tools (`dm/games/`, `dm/peanuts/profile/`, `dm/tools/`, `dm/gfx/tools/`)**:
  - `dm/games/profile_guess.py` — Estimates initial profile settings from rewritten Switch 1 modules.
  - `dm/games/game.py` & `dm/peanuts/profile/gen_runtime_profile.py` — Validates `game.tsv` profiles and generates `game_profile.h`, `vk_prewarm_seed.h`, or runtime `.profile.bin` files for the generic host.
  - `dm/tools/patch_nso.py`, `dm/gfx/tools/shader_split.py`, `dm/gfx/tools/vk_android_build.py`, `scripts/optimize_android_shader.py`, `dm/tools/vk_prewarm.py` — NSO rewriting, shader splitting, Vulkan SPIR-V translation/optimization, and pipeline prewarm tooling.
- **Linux PC Builder (`scripts/pack_android.py`, `scripts/pack_dump.py`, `peanuts/scripts/peanuts-build.sh`)**: Prepare game packs and shaders on Linux.

## Quick Start (Linux Host -> Android APK)

1. **Stage the on-device Android build engine** (requires Android NDK, `zsh`, CMake, Ninja, `.NET 10 SDK`):
   ```sh
   export ANDROID_NDK_HOME=~/android-sdk/ndk/28.2.13676358
   peanuts/scripts/ondevice-stage.sh /path/to/ondevice-work all
   ```
2. **Build the Android APK** (with the real on-device builder + generic `libnxhost.so`):
   ```sh
   cd android/app
   ./gradlew assembleDebug -PnxPackStage=/path/to/ondevice-work/stage
   ```
   *(For shell/UI iteration without staging the on-device engine, pass `-PnxPackEngine=fake`.)*

## Targeting & Customizing for a New Game
1. Create `dm/games/<16-HEX-TITLE-ID>/game.tsv` (or generate a starting point with `dm/games/profile_guess.py`).
2. Update `android/app/src/main/assets/ui_config.json` with your app name, target title ID, theme colors, and branding (see [Standalone UI & Reskinning Guide](docs/STANDALONE_UI_GUIDE.md)).
3. Compile a runtime profile with `dm/peanuts/profile/gen_runtime_profile.py` (or build a per-title host with `./gradlew assembleDebug -PnxGames=<TITLE_ID>`).
4. Pack on Linux with `peanuts/scripts/peanuts-build.sh` / `scripts/pack_android.py`, or build directly in-app on Android via `BuildPipeline`.

## Documentation
- [Standalone UI & Reskinning Guide](docs/STANDALONE_UI_GUIDE.md)
- [Android Engine & NDK Build](android/README.md)
- [Game Profiles (`dm/games/`)](dm/games/README.md)
- [Architecture](peanuts-docs/project/ARCHITECTURE.md)
- [On-Device & Host Builder](peanuts-docs/development/BUILDER.md)
- [Incremental Shader & Rewrite Reuse](peanuts-docs/development/INCREMENTAL-BUILD.md)
- [Direct NSP/XCI RomFS Streaming](peanuts-docs/development/NSP-DIRECT.md)
- [Rewriter Reference](peanuts-docs/reference/rewriter.md) · [Shaders Reference](peanuts-docs/reference/shaders.md) · [Packing Reference](peanuts-docs/reference/packing.md)
