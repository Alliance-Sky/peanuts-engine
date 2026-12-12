# peanuts-engine — Switch 1 Base Engine (Linux & Android)

A debloated, fork-ready **Linux & Android-only** Nintendo Switch 1 native runtime, minimal barebones Engine Shell, and full on-device + Linux PC game build toolchain derived from [Peanuts Native](https://github.com/Alliance-Sky/peanuts-native).

All consumer launcher UI (`dev.peanuts.ui`, themes, Mii editor, updater, user profiles, artwork), Build Kits, and non-essential features (Apple/macOS/iOS, Windows, Nextendo Online, dual-screen companion runtime, local wireless co-op, GPL LSFG frame generation, and pre-bundled per-game profile bloat) have been removed so forks can start from a clean base engine, build games directly on Android or Linux, add their own game profiles/optimizations, and build their own custom UI from scratch.

## What Is Included
- **Base Switch 1 Engine (`dm/host/`, `dm/gfx/vk_android/`, `dm/gfx/nvn/`, `dm/peanuts/profile/`)**: Generic `arm64-v8a` Android Horizon HLE + Vulkan replay (`libnxhost.so`) that loads local per-game runtime profiles (`profile.bin`), plus `libnximport.so` (`dm/peanuts/import/`) for direct NSP/XCI/NUP import and RomFS streaming.
- **In-App Android Build Engine (`android/ondevice/`, `peanuts/scripts/ondevice-stage.sh`, `android/app/src/main/java/dev/peanuts/build/`)**: Stages CPython 3.14, Capstone 5, `python-lz4`, `libnxpack.so`, `libzbicdec.so`, `libcra.so`, `libdmsh_spvn.so`, `libdmsh_rwspin.so`, `libunoodle.so`, `libdmsh_xlate.so`, `libSPIRV-Tools-shared.so`, and `nxpack_worker` into the APK so games can be prepared and built directly on Android.
- **Game Profiling & Optimization Tools (`dm/games/`, `dm/peanuts/profile/`, `dm/tools/`, `dm/gfx/tools/`)**:
  - `dm/games/profile_guess.py` — Estimates initial profile settings from rewritten Switch 1 modules.
  - `dm/games/game.py` & `dm/peanuts/profile/gen_runtime_profile.py` — Validates `game.tsv` profiles and generates `game_profile.h`, `vk_prewarm_seed.h`, or runtime `.profile.bin` files for the generic host.
  - `dm/tools/patch_nso.py`, `dm/gfx/tools/shader_split.py`, `dm/gfx/tools/vk_android_build.py`, `scripts/optimize_android_shader.py`, `dm/tools/vk_prewarm.py` — NSO rewriting, shader splitting, Vulkan SPIR-V translation/optimization, and pipeline prewarm tooling.
- **Linux PC Builder (`scripts/pack_android.py`, `scripts/pack_dump.py`, `peanuts/scripts/peanuts-build.sh`)**: Prepare game packs and shaders on Linux.
- **Minimal Barebones Engine Shell (`android/app/src/main/java/dev/nxnative/android/MainActivity.java`)**: Zero-branding Activity with three core actions (Set `prod.keys`, Pick NSP/XCI & Build In-App, List & Launch Prepared Games into `GameActivity`). Fork or replace `MainActivity` with your own game-specific UI.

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

## Adding & Optimizing a New Game
1. Create `dm/games/<16-HEX-TITLE-ID>/game.tsv` (or generate a starting point with `dm/games/profile_guess.py`).
2. Compile a runtime profile with `dm/peanuts/profile/gen_runtime_profile.py` (for the generic host, bundled locally in APK assets or loaded from `<pack>/profile.bin`) or build a per-title host with `./gradlew assembleDebug -PnxGames=<TITLE_ID>`.
3. Pack on Linux with `peanuts/scripts/peanuts-build.sh` / `scripts/pack_android.py`, or build directly in-app on Android via `BuildPipeline`.

## Building Your Own UI
- **Entry point**: Replace or extend `android/app/src/main/java/dev/nxnative/android/MainActivity.java`.
- **In-app build API**: `dev.peanuts.build.BuildPipeline`, `BuildRequest`, `BuildListener`, and `ImporterPort`.
- **Game runtime**: Launch `dev.nxnative.android.GameActivity` with `title_id`, `name`, `game`, and `pack` extras (or via `FrontendLaunch`).

## Documentation
- [Android Engine & NDK Build](android/README.md)
- [Game Profiles (`dm/games/`)](dm/games/README.md)
- [Architecture](peanuts-docs/project/ARCHITECTURE.md)
- [On-Device & Host Builder](peanuts-docs/development/BUILDER.md)
- [Incremental Shader & Rewrite Reuse](peanuts-docs/development/INCREMENTAL-BUILD.md)
- [Direct NSP/XCI RomFS Streaming](peanuts-docs/development/NSP-DIRECT.md)
- [Rewriter Reference](peanuts-docs/reference/rewriter.md) · [Shaders Reference](peanuts-docs/reference/shaders.md) · [Packing Reference](peanuts-docs/reference/packing.md)
