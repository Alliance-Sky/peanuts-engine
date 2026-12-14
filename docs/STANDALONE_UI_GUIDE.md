# Peanuts Engine — Generic Standalone UI Guide

This branch (`generic-ui`) replaces the legacy View-based launcher, settings, and in-game panels with a single-game Jetpack Compose UI driven by `ui_config.json` and Gradle properties.

## Re-targeting to Any Switch 1 Game

1. **Add or verify the game profile** under `dm/games/<TITLE_ID>/` (16-hex uppercase title ID).
2. **Select the target game in `android/app/gradle.properties`** (or pass via `-P` on the Gradle command line):
   ```properties
   nxGames=<TITLE_ID>
   ```
   Optional reverse-domain package ID & app label overrides:
   ```bash
   ./gradlew assembleDebug -PnxGames=<TITLE_ID> -PnxPackageId=com.example.mygame -PnxLabel="My Game"
   ```
3. **Customize branding & theme in `android/app/src/main/assets/ui_config.json`**:
   - `appTitle` / `appSubtitle`: Header title and subtitle (defaults to `Peanuts Engine`).
   - `accentHex` / `canvasHex` / `surfaceHex`: Accent and surface colors for both the Launcher and the Live In-Game Drawer.
   - `targetTitleId`: Optional fallback title ID when `nxGames` is not set.

## Architecture Overview

- **Setup → Building → Ready Flow** (`ui/screens/LauncherRoot.kt`, `SetupValidator.java`, `MainActivity.java`):
  - Profile-driven validation for `prod.keys`, optional Switch firmware, base game / `.nup` / dump, required update, optional DLC, and optional pre-built **Pack Import** (`.zip` or folder).
  - Automatic reuse of existing ready packs and `.nup` files.
- **8-Category Settings Hub** (`SettingsHubScreen.kt`, `GraphicsSettingsScreens.kt`, `ControlsSettingsScreens.kt`, `SystemSettingsScreen.kt`, `ContentSettingsScreens.kt`, `UsersSavesSetupScreens.kt`):
  - Graphics (including online GPU driver downloads with `Alliance-Sky/turnip-peanuts-native` on top + 11-metric Performance Overlay HUD), Controls, System & Audio, Mods, Cheats, Amiibo, Users & Saves, and Game Setup & Files.
- **Live-Only In-Game Drawer** (`ui/ingame/InGameDrawerOverlay.kt`, `InGameDrawerHost.kt`, `InGameBridge.kt`):
  - Strictly live runtime controls that apply immediately without restarting (Pause/Resume, Mute Game Audio, Screenshot, Live Save Backup, Share Run Log, FPS Cap, Live Docked/Handheld, Frame Generation, DRS, HUD metrics, Display Fit, Touch Controls + Layout Editor + Touch Tune, HD Rumble, Gyro, Player 1 Picker, Live Cheats, Amiibo NFC, Pin CPU Threads, Auto-Rotate, Pause on Return, Live Engine Log).
