# Upstream Sync Ledger (`igawa6/peanuts-native`)

Tracks the exact commits and watermarks reviewed and cherry-picked from upstream into `peanuts-engine` (`generic-ui`).

> **Mandatory Rule:** Update this file **every time** you sync or cherry-pick commits from `upstream/main` or `upstream/dev`. Always bump the **Last Synced / Reviewed Date**, update both **Watermark SHAs**, and log every newly picked or intentionally skipped commit in the same commit/PR so future syncs know the exact starting point.

## Current Watermarks
- **Upstream Repo**: `https://github.com/igawa6/peanuts-native.git`
- **Last Synced / Reviewed Date**: `2026-12-15`
- **`upstream/main` Watermark**: `a5ff1590ba` (`2026-12-13`)
- **`upstream/dev` Watermark**: `5acca05bd8` (`2026-12-14`)

## How to Check for New Upstream Commits Next Time
```bash
git fetch upstream main dev
git log a5ff1590ba..upstream/main --oneline
git log 5acca05bd8..upstream/dev --oneline
```

## Curated Upstream Commits (Synced / Reviewed)

| Commit | Branch | Date | Area | Status | Summary |
|---|---|---|---|---|---|
| `85214082` | `main` | 2026-12-12 | Vulkan | **EMPTY_AFTER_STRIP** | Disable pinned compute subgroup sizes by default on Qualcomm system driver (#2705) |
| `bd22f946` | `main` | 2026-12-11 | Vulkan | **PICKED** | Copy oversized read-only texel buffers that exceed view limits (#2730) |
| `0cfd21d9` | `dev` | 2026-12-07 | Vulkan | **PICKED** | Recreate Vulkan swapchain after 3 consecutive acquire timeouts |
| `23a01c33` | `dev` | 2026-12-06 | Vulkan | **PICKED** | Add DM_VK_NO_FB_LOOP=1 alias for game.tsv options |
| `8d163b31` | `dev` | 2026-12-03 | Build/DLC | **CONFLICT (dm/gfx/tools/shader_split.py, dm/tools/tests/test_split_path_list.py)** | Find imported DLC shaders during Android Prepare |
| `374121c7` | `dev` | 2026-12-13 | Build/DLC | **CONFLICT (dm/gfx/tools/shader_split.py)** | Keep DLC argument in shader_split reuse key (#1570) |
| `fb115554` | `main` | 2026-12-11 | Importer | **PICKED** | Skip orphan update programs with no base so program 0 builds (#2632) |
| `793600e8` | `main` | 2026-12-12 | Importer | **CONFLICT (peanuts/tests/test_library_walk.py)** | Probe NSP/XCI files holding >32/64 titles without truncation (#2679) |
| `a530ba29` | `main` | 2026-12-12 | Host/FS | **PICKED** | Fix RAM disk remounts in shared filesystem host (#1871) |
| `1bb1fc0e` | `dev` | 2026-12-03 | Host/FS | **PICKED** | MountSaveDataReadOnly mounts title's own committed save |
| `76dc6462` | `dev` | 2026-12-06 | NVN | **PICKED** | Implement nvnEventGetMemoryPool and nvnEventGetMemoryOffset |
| `d6de1025` | `dev` | 2026-12-09 | NVN | **PICKED** | Pass NULL sync object safely in the three NVN sync calls |
| `938f8ac4` | `dev` | 2026-12-10 | Host/HLE | **PICKED** | Handle nn::friends::GetPlayHistoryRegistrationKey without Uid |
| `114fd7f5` | `dev` | 2026-12-11 | Host/HLE | **CONFLICT (dm/host/tests/t_net_coop.c)** | Stub nn::friends::CheckBlockedUserListAvailability |
| `cd1464b1` | `dev` | 2026-12-10 | Host/Mem | **PICKED** | Allocate guest thread stack from virtual address memory when malloc returns NULL |
| `3fab60ef` | `dev` | 2026-12-02 | Host/Mem | **PICKED** | Relocate legacy SDK thread-stack allocator on Android |
| `29df2575` | `dev` | 2026-12-08 | Host/Mem | **PICKED** | Recognize legacy stack allocator by its initialized layout |
| `3f06da11` | `dev` | 2026-12-12 | Host/Mem | **PICKED** | Exercise bounds and guard on legacy SDK stack layout |
| `feb1e091` | `dev` | 2026-12-08 | Host/UE | **PICKED** | Include stdbool.h in hle_uemalloc.c and fix lockspin case g (#2029) |
| `94231555` | `dev` | 2026-12-09 | Host/Mem | **PICKED** | Log refused address-region requests |
| `c46b9449` | `dev` | 2026-12-03 | Shaders | **PICKED** | Read MonoGame MGFX version 10 effects in shader_split |
| `c149a92a` | `dev` | 2026-12-13 | Shaders | **PICKED** | MGFX v10 review fixes and tests |

## Intentionally Skipped Upstream Commits

| Commit(s) | Branch | Date | Reason Skipped |
|---|---|---|---|
| `5acca05b` | `dev` | 2026-12-14 | License switch to GPL-3.0 (separate project policy decision) |
| `7e014202` | `dev` | 2026-12-06 | Mods on NSP/XCI touches legacy ModsSection.java (port manually to Compose Mods if needed) |
| `3dc6e6f9` | `dev` | 2026-12-10 | Local Wireless hook (local wireless is intentionally stripped from peanuts-engine) |
| `acf753de..60dfb5de` | `main` | 2026-12-12 | On-screen touch controller overhaul (parked until Touch Controls milestone) |
| `a5ff1590 / 8d8214e7` | `main` | 2026-12-13 | Upstream game catalog, credits, and Thor-specific README/FAQ |

## Notes on Stripped Paths
When cherry-picking upstream commits, changes under `peanuts-docs/`, `android/README.md`, and legacy View-based settings/UI classes (`dev/peanuts/settings/`, `LibraryScanner.java`) are intentionally omitted to keep `peanuts-engine` debloated and Compose-only.
