# Standalone Generic UI Guide (`main`)

This branch provides a config-driven Jetpack Compose launcher, 9-category Settings Hub (with all-active multi-profile support and an Active Game header/switcher), Ready swipeable cover-art carousel, Preparing Shaders prewarm overlay, and live-only In-Game Drawer designed so any Switch 1 game fork can ship a clean standalone Android APK with minimal configuration.

## 1. Targeting a Game Profile
1. Add your game profile folder under `dm/games/<TITLE_ID>/` (containing `game.tsv`, `shader_map.tsv`, `shader_pairs.tsv`, etc.).
2. Point `android/app/gradle.properties` to your title ID:
   ```properties
   nxGames=<TITLE_ID>
   ```
   Or override per build on the command line:
   ```bash
   ./gradlew assembleDebug \
     -PnxGames=<TITLE_ID> \
     -PnxPackageId=com.example.mygame \
     -PnxLabel="My Game"
   ```
3. The Setup screen automatically reads the active profile (`ActiveProfileInfo`), displays a `Target: <Game> • Update v<Ver>` pill, and validates your selected `prod.keys`, firmware `.zip`, Base Game folder, required Update version, and optional DLC folder before building.
4. **Runtime Profile Import & All-Active Multi-Profile Support (`ProfileOverride.java`, `ProfilesSettingsScreen.kt`)**: Users can import additional game profiles (`.zip` containing `game.tsv` + optional `.profile.bin`/TSVs, or a standalone `game.tsv`) directly on Setup or in **Settings → Profiles** without rebuilding the APK. Every imported profile lives under `<files>/peanuts/profile_override/data/<TITLE_ID>/` and stays active simultaneously across `Profile.all()`, `GenericProfile`, `PackCheck`, `Prepare`, `RuntimeShaders`, `PackService`, and `overlayIntoRepo()`. Importing a profile or tapping a `Needs Setup` entry navigates directly to **Setup**; tapping a `Ready` entry switches to **Ready** to play. On import, `ProfileOverride` validates `patches.tsv` and rejects profiles referencing observation gates not served by `dm/host` (supported set: `21–27, 38`, blocking upstream Switch 2 or mod-only gates before packing). Per-game preferences (`<key>@<titleId>`), mods, cheats, shaders, pipeline caches, and build reuse remain isolated while sharing the 8-slot console user list.

## 2. Branding & Theme (`android/app/src/main/assets/ui_config.json`)
Edit `ui_config.json` (parsed by `UiConfigLoader` into `LocalUiConfig`) to customize the app without touching Kotlin code:
- `schemaVersion`: Schema revision (`1`).
- `mode`: `"SINGLE_GAME"` (default in `ui_config.json`) or `"MULTI_GAME"`.
- `targetTitleId`: Optional fallback 16-hex Title ID when `nxGames` is not set.
- `brand`:
  - `appName`: Header title shown on Setup and fallback views (default `"Peanuts Engine"`).
  - `subtitle`: Compact subtitle under the header (default `"Native Switch Runtime"`).
  - `showBuildTag`: Toggle displaying the build version tag (`true`/`false`).
- `theme`:
  - `surfaceStyle`: `"charcoal"` | `"slate"` | `"oled"`.
  - `accentHex`: Primary accent color (`#RRGGBB`, default `"#D99B43"`) used across buttons, active drawer tabs, focus rings, and progress bars.
  - `cornerStyle`: `"sharp"` | `"balanced"` | `"rounded"`.
  - `useDynamicColor`: Enable Android 12+ Material You dynamic dark colors (`true`/`false`).
- `layout`: `defaultSort`, `compactGridColumns`, `mediumGridColumns`, `expandedGridColumns`, `enableDualScreenDeck`.
- `features`: Boolean visibility toggles for `mods`, `cheats`, `amiibo`, `drivers`, `onDevicePacker`, `saves`, and `advancedSettings`.
- `gamePresets`: Optional map keyed by uppercase 16-hex Title ID (`recommendedWindow`, `recommendedFpsCap`, `driverHint`).

## 3. Screen Flow & Responsive Layouts
- **Setup**: Centered (`widthIn(max = 680.dp)`) checklist on phones, tablets, and landscape handhelds. Includes optional **Import Pack (`.zip` or folder)** to skip shader building, **Import Game Profile (`.zip` / `game.tsv`)**, automatic Setup Target switching when picking a game folder that matches another installed profile (clearing stale Update/DLC rows), and a back action to **Ready Games** when other games are already built. Folder selection uses an upgraded SAF resolver (with URI permission cleanup) supporting Internal Storage, Downloads, Documents, SD cards, USB OTG, and OEM file managers, while locking rows during active work, preserving setup paths and `forceSetupScreen` state, and showing instant free-storage checks.
- **Upfront Validation & Integrity**: `SetupValidator` blocks wrong-game/wrong-region dumps (exact Title ID / `app_id` match) and unsupported game versions (`game.tsv` `build` rows for NSP/NSZ/XCI/XCZ, `.nup`, and multi-version unpacked dumps). All file importers (profiles, drivers, packs via `PackZip`, mods, cheats, saves, firmware, keys, LSFG DLL) enforce size/format caps, stage atomically before replacing live assets, harden native key parsing (`nx_nca.c`, `nximport.c`) and `.nup`/DLC scanning, and clean up failed/stale staging files. Before shader translation starts, `.nup` builds run full SHA-256 verification on Base, Update, and DLC NCAs (`nx_verify.c`), and Direct NSP/XCI builds verify NCA sizes against CNMT/headers plus ExeFS and Base/Update/DLC RomFS hash layers (`nx_direct.c`).
- **Building**: Live stage progress with Pause/Resume and Cancel controls.
- **Ready**: Portrait centered card layout on phones; automatic 2-column split (cover art left, title + status + Play/Settings actions right) on landscape phones, tablets, and handhelds. When 2+ games are built, the cover art becomes a touch-swipeable **cover-art carousel** (`HorizontalPager`) with peeking neighbors, scale/alpha transitions, tap-to-focus, and dot indicators, and newly finished builds auto-focus the newly built game.
- **Preparing Shaders (`GameActivity.java`)**: Appears automatically during cold Vulkan pipeline prewarm on first launch with a new custom driver or System GPU driver (or after clearing pipeline cache). Displays active driver name, `%`, `done / total pipelines`, elapsed timer + `pipelines/s`, and a **Cancel** button that cleanly terminates the `:game` process.

## 4. Live Performance HUD & In-Game Drawer
- **Cross-Process Live Preferences**: Stored in `launcher` `SharedPreferences` with `MODE_MULTI_PROCESS` + `commit()` so changes from **Settings** and the **In-Game Drawer** stay in sync across processes:
  - HUD style & position (`pn_overlay_style`: `table` | `pill` | `classic`; `pn_overlay_corner`: `tl` | `tc` | `tr` | `bl` | `bc` | `br`) applied live in `Overlay.java`.
  - In-game drawer panel size (`panel_size`: `0` = Small, `1` = Normal, `2` = Large) synced between launcher Settings and `InGameDrawerOverlay.kt`.
- **In-Game Drawer (`InGameDrawerOverlay.kt`)**: Docked right-edge panel with `Small` (340dp / 45%), `Normal` (420dp / 55%), and `Large` (520dp / 70%) width modes, cutout-safe insets, live **Docked / Handheld** switching, and 4 live-only tabs (`Performance`, `Controls`, `Cheats`, `General`).
- **Controller Navigation**:
  - `D-Pad`: Navigate Setup rows, Ready actions, and Settings Hub categories with visible accent focus rings.
  - `L1` / `R1`: Cycle tabs in the In-Game Drawer.
  - `B` / Back gesture: Close the In-Game Drawer or step back through Settings via Predictive Back.

## 5. Online GPU Driver Downloader & Storage Cleanup
- **Online GPU Driver Downloader**: Built into **Settings → Graphics → GPU Driver** with 9 providers (`Alliance-Sky/turnip-peanuts-native` pinned first, `MrPurple666/purple-turnip`, `K11MCH1/AdrenoToolsDrivers`, `whitebelyash/freedreno_turnip-CI`, `Weab-chan/freedreno_turnip-CI`, `crueter/GameHub-8Elite-Drivers`, `StevenMXZ/Adreno-Tools-Drivers`, plus **PanVK for Mali** (`JimVulkan/mali-panvk`) and **PanVK faux123** (`faux123/panvk-faux123-driver-rp4pro`)), live search filtering across fetched releases, and a one-tap **Reset to System** button.
- **Settings Hub Active Game & Storage Cleanup**: The Settings Hub displays an **Active Game** card (persisted across Settings pickers, plus an inline ready-game switcher when 2+ games are built) so per-game categories always show which title they target. **Settings → Game Setup & Files → Storage & Cleanup** guards active paths and labels shared buckets (`Run Logs (Shared)`, `Old Shaders & Leftovers (Shared)`) separately from per-game buckets (`Pipeline Cache & Temp`, `Build Reuse Cache`, `Compiled Shaders (<Game>)`). Pure-JDK invariants for `ProfileOverride` and `SetupValidator` are verified by `peanuts/tests/test_profile_override_and_setup_validator.py`.
