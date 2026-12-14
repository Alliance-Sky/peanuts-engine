# Peanuts Native — Generic UI Design System (`DESIGN.md`)

## 1. Design Philosophy & Atmosphere
- **Identity**: Precision handheld & mobile native game launcher. Quiet, high-craft dark studio surfaces that frame game cover art and live telemetry without competing with them.
- **Anti-Patterns (Forbidden)**:
  - No pure `#000000` backgrounds (except optional explicit OLED surface override).
  - No generic AI purple/cyan neon gradients or glassmorphism clutter.
  - No emoji glyphs in UI chrome—use crisp vector icons (`material-icons-extended` / custom vector drawables).
  - No hardcoded hex colors or hardcoded app names inside composables; every value comes from `LocalPeanutsTheme` and `LocalUiConfig`.

## 2. Color Tokens (Default `charcoal` Dark Surface)
| Token | Hex | Role |
| :--- | :--- | :--- |
| `canvas` | `#0E0F12` | Primary app background |
| `surface` | `#17191E` | Cards, sheets, navigation rail/bar |
| `surfaceElevated` | `#1F222A` | Dialogs, active pills, focused cards |
| `borderSubtle` | `#262A34` | 1dp structural hairlines |
| `textPrimary` | `#F3F4F6` | Primary headings & labels |
| `textSecondary` | `#9CA3AF` | Metadata, subtitles, secondary actions |
| `accent` | `#D99B43` | Primary interactive accent (< 80% saturation, overridable via `ui_config.json`) |
| `onAccent` | `#12100C` | High-contrast ink on accent fills |
| `statusReady` | `#3FB97C` | Verified playable game / pack ready |
| `statusWorking` | `#4C9AFF` | Active on-device pack / shader build |
| `statusWarning` | `#E0A44B` | Missing update/DLC, untested version, or mod build pending |
| `statusError` | `#E05A5A` | Corrupt dump, unsupported driver, or build failure |

## 3. Typography & Tabular Metrics
- **UI Sans**: Geometric sans-serif (system default / optional bundled font via skin overlay) with tight display tracking (`-0.02em`) for titles.
- **Monospace Telemetry**: Monospace with `fontFeatureSettings = "tnum"` for Title IDs (`0100...`), FPS/frame-time HUD, shader counts, build percentages, and storage sizes so numbers never jitter during updates.

## 4. Responsive & Dual-Screen Layout Rules
Every screen adapts dynamically using `currentWindowAdaptiveInfo(supportLargeAndXLargeWidth = true)`, `WindowInfoTracker` (`FoldingFeature`), and `dev.peanuts.Screens` (`ScreenRole`):

| Form Factor / Posture | Navigation | Launcher Layout | In-Game (`GameActivity`) |
| :--- | :--- | :--- | :--- |
| **Compact** (Phone Portrait, `<600dp`) | Bottom Navigation Bar | 2-column cover grid + modal detail/settings sheets | Edge-to-edge slide-over side drawer |
| **Medium** (Landscape Phone / Handheld) | Left Navigation Rail | 3-column grid or compact split; D-pad/gamepad-first focus | Compact side drawer; graphics-layer FPS HUD |
| **Expanded / Large / XLarge** (Tablet / Unfolded) | Permanent Navigation Rail | `ListDetailPaneScaffold` (Library left, Detail/Mods/Saves right) | Floating translucent side panel |
| **Book Posture** (Vertical `FoldingFeature`) | Left-pane rail | Hinge-aware split: Library left of hinge, Detail right of hinge (zero overlap on `FoldingFeature.bounds`) | Drawer snapped to one side of the hinge |
| **Tabletop / Dual-Screen Handheld** (Horizontal `FoldingFeature` OR `dev.peanuts.Screens` second device display) | Bottom-screen tabs/rail | Top screen: Game Hero + Build/Pack Telemetry. Bottom screen: Library controls, settings, search, keyboard | Top/Primary display: 100% unobstructed game `SurfaceView`. Bottom/Secondary display: Dedicated In-Game Control Deck (telemetry, quick toggles, touch controls/macros, cheats, Amiibo) |

## 5. Edge-to-Edge, Motion & Controller Ergonomics
- **Edge-to-Edge**: `enableEdgeToEdge()` in `ComponentActivity`, `adjustResize` IME mode, `Scaffold` `innerPadding` passed to `Lazy*` `contentPadding` + `consumeWindowInsets(innerPadding)`, `window.isNavigationBarContrastEnforced = false` with bottom bars.
- **Predictive Back**: `NavigationBackHandler` with 1:1 `NavigationEventState`; `rememberNavigationEventDispatcherOwner(enabled = isSelected)` for tabs/pagers.
- **Controller-First**: Minimum `48dp` interactive hit targets, explicit focus rings (`2dp` accent outline + subtle scale), full D-pad/stick traversal, and `PadPanel` shortcut parity in-game.
- **Motion**: Spring transitions (`stiffness = 380f`, `dampingRatio = 0.85f`), skeletal shimmer placeholders during background I/O, and zero main-thread disk/prefs blocking.

## 6. Three-Layer Developer Customization Contract
1. **Zero-Code Skin Overlay (`-PnxSkin=<name>`)**: Drop `android/app/src/skins/<name>/assets/ui_config.json` + optional `res/` drawables (`ic_brand_badge`, `hero_banner`) to rebrand app name, switch `MULTI_GAME` / `SINGLE_GAME` mode, change accent/surface/corners, toggle feature visibility, and define game presets.
2. **Token Indirection**: All composables read `LocalPeanutsTheme` and `LocalUiConfig`.
3. **Kotlin Extension Slots (`UiExtensionRegistry`)**: Register optional `gameDetailExtraSections`, `inGamePanelExtraTabs`, or `secondaryDisplayDeck` inside `android/app/src/skins/<name>/java/` without modifying core `main` UI files.
