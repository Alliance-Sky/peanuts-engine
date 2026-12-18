# Upstream Sync Ledger (`igawa6/peanuts-native`)

Tracks the exact commits and watermarks reviewed and cherry-picked from upstream into `peanuts-engine` (`main`).

> **Mandatory Rule:** Update this file **every time** you sync or cherry-pick commits from `upstream/main` or `upstream/dev`. Always bump the **Last Synced / Reviewed Date**, update both **Watermark SHAs**, and log every newly picked or intentionally skipped commit/PR (including its touched files) in the same commit/PR so future syncs know the exact starting point.

## Current Watermarks
- **Upstream Repo**: `https://github.com/igawa6/peanuts-native.git`
- **Last Synced / Reviewed Date**: `2026-12-18`
- **`upstream/main` Watermark**: `f96bf82a` (`2026-12-18` — selectively audited for strictly general core-engine improvements across all games/GPUs; skipped all game-specific hacks/profiles and SoC-name tables)
- **`upstream/dev` Watermark**: `e3757a34` (`2026-12-17` — skipped `dm/ -> engine/` repo restructure and legacy View UI commits)

## How to Check for New Upstream Commits Next Time
```bash
git fetch upstream main dev
git log f96bf82a..upstream/main --oneline
git log e3757a34..upstream/dev --oneline
```

## Curated Upstream Commits (Synced / Reviewed)

| Commit | Branch | Date | Area | Status | Summary |
|---|---|---|---|---|---|
| `85214082` | `main` | 2026-12-12 | Vulkan | **EMPTY_AFTER_STRIP** | Disable pinned compute subgroup sizes by default on Qualcomm system driver (#2705) |
| `bd22f946` | `main` | 2026-12-11 | Vulkan | **PICKED** | Copy oversized read-only texel buffers that exceed view limits (#2730) |
| `0cfd21d9` | `dev` | 2026-12-07 | Vulkan | **PICKED** | Recreate Vulkan swapchain after 3 consecutive acquire timeouts |
| `23a01c33` | `dev` | 2026-12-06 | Vulkan | **PICKED** | Add DM_VK_NO_FB_LOOP=1 alias for game.tsv options |
| `8d163b31` | `dev` | 2026-12-03 | Build/DLC | **PICKED (ported 2026-12-17)** | Find imported DLC shaders during Android Prepare |
| `374121c7` | `dev` | 2026-12-13 | Build/DLC | **PICKED (ported 2026-12-17)** | Keep DLC argument in shader_split reuse key (#1570) |
| `fb115554` | `main` | 2026-12-11 | Importer | **PICKED** | Skip orphan update programs with no base so program 0 builds (#2632) |
| `793600e8` | `main` | 2026-12-12 | Importer | **PICKED (ported 2026-12-15)** | Probe NSP/XCI files holding >32/64 titles without truncation (#2679) |
| `a530ba29` | `main` | 2026-12-12 | Host/FS | **PICKED** | Fix RAM disk remounts in shared filesystem host (#1871) |
| `1bb1fc0e` | `dev` | 2026-12-03 | Host/FS | **PICKED** | MountSaveDataReadOnly mounts title's own committed save |
| `76dc6462` | `dev` | 2026-12-06 | NVN | **PICKED** | Implement nvnEventGetMemoryPool and nvnEventGetMemoryOffset |
| `d6de1025` | `dev` | 2026-12-09 | NVN | **PICKED** | Pass NULL sync object safely in the three NVN sync calls |
| `938f8ac4` | `dev` | 2026-12-10 | Host/HLE | **PICKED** | Handle nn::friends::GetPlayHistoryRegistrationKey without Uid |
| `114fd7f5` | `dev` | 2026-12-11 | Host/HLE | **PICKED (ported 2026-12-15)** | Stub nn::friends::CheckBlockedUserListAvailability |
| `cd1464b1` | `dev` | 2026-12-10 | Host/Mem | **PICKED** | Allocate guest thread stack from virtual address memory when malloc returns NULL |
| `3fab60ef` | `dev` | 2026-12-02 | Host/Mem | **PICKED** | Relocate legacy SDK thread-stack allocator on Android |
| `29df2575` | `dev` | 2026-12-08 | Host/Mem | **PICKED** | Recognize legacy stack allocator by its initialized layout |
| `3f06da11` | `dev` | 2026-12-12 | Host/Mem | **PICKED** | Exercise bounds and guard on legacy SDK stack layout |
| `feb1e091` | `dev` | 2026-12-08 | Host/UE | **PICKED** | Include stdbool.h in hle_uemalloc.c and fix lockspin case g (#2029) |
| `94231555` | `dev` | 2026-12-09 | Host/Mem | **PICKED** | Log refused address-region requests |
| `c46b9449` | `dev` | 2026-12-03 | Shaders | **PICKED** | Read MonoGame MGFX version 10 effects in shader_split |
| `c149a92a` | `dev` | 2026-12-13 | Shaders | **PICKED** | MGFX v10 review fixes and tests |
| `ea4f6904` | `main` | 2026-12-11 | Vulkan/Display | **PICKED (2026-12-17)** | Vote 120 Hz when fps cap has no exact panel mode (`vka_present`) |
| `ec43119c` | `main` | 2026-12-11 | Host/FS | **PICKED (2026-12-17)** | Held save mount refuses duplicate mount until `Unmount` (`hle_fs`) |
| `b35bfff5` | `main` | 2026-12-15 | Build/Packer | **PICKED (2026-12-17)** | Pass phone `nvn_shdump` folder to `shader_split` (`DM_NVN_SHDUMP_DIR`) |
| `86411684` | `main` | 2026-12-15 | Display/LSFG | **PICKED (ported 2026-12-17)** | Request generated refresh rate while LSFG frame generation is active |
| `fb24e7da` | `main` | 2026-12-11 | Host/Audio | **PICKED (2026-12-17)** | Clear event signal of held audio renderer update (fixes Xenoblade 2 lock stalls) |
| `133ccfae` | `main` | 2026-12-11 | NVN | **PICKED (2026-12-17)** | Preserve live NVN command tails across disjoint guest grants |
| `e1d39f5a` | `main` | 2026-12-15 | Vulkan/DCVS | **PICKED (ported 2026-12-17 in `c3d38c3`)** | Host-DCVS present/GPU-busy `floor_auto` gating while keeping thermal headroom `>= 0.95` release (`6fb89cd`) and 1200-frame backoff cap (`908f26f`) |
| `dfa15b40` | `dev` | 2026-12-16 | Build/Prepare | **PICKED (2026-12-17)** | Drop unfinished build jobs left by another app's `Android/data` folder |
| `PR #3326` | `dev` | 2026-12-16 | NVN | **PICKED (2026-12-17)** | Relocate copied command-list inline snapshot pointers (`cap_rec_moved`) |
| `PR #2975` | `dev` | 2026-12-17 | Host/Thread | **PICKED (2026-12-17)** | O(1) `wait_unlink` under scheduler lock and defer `SignalToAddress` waiter count |
| `PR #2967` | `dev` | 2026-12-17 | Vulkan/Present | **PICKED (2026-12-17)** | Preserve Vulkan present slot and readback after failed fence wait |

| `acf753de` | `main` | 2026-12-12 | Touch | **CONFLICT (android/app/src/jvmtest/java/dev/peanuts/touch/ControlsDocJvmTest.java, android/app/src/jvmtest/java/dev/peanuts/touch/EditorModelJvmTest.java, android/app/src/jvmtest/java/dev/peanuts/touch/PncJvmTest.java) (2026-12-15)** | Each button its own opacity and color |
| `a289b8be` | `main` | 2026-12-12 | Touch | **CONFLICT (android/app/src/main/java/dev/nxnative/android/TouchColors.java, android/app/src/main/java/dev/nxnative/android/TouchPage.java, android/app/src/main/java/dev/peanuts/touch/ControlsDoc.java) (2026-12-15)** | .pnc keeps newer fields and adapts across screen sizes |
| `dfaa004f` | `main` | 2026-12-12 | Touch | **CONFLICT (android/app/src/jvmtest/java/dev/peanuts/touch/PncJvmTest.java, android/app/src/jvmtest/java/dev/peanuts/touch/PncRoundTripJvmTest.java, android/app/src/main/java/dev/nxnative/android/TouchPage.java) (2026-12-15)** | .pnc carries picture placement and color designs |
| `2b337444` | `main` | 2026-12-12 | Touch | **CONFLICT (android/app/src/main/java/dev/nxnative/android/GameActivity.java, android/app/src/main/java/dev/nxnative/android/TouchPage.java, peanuts/tests/test_touch_controls.py) (2026-12-15)** | Place controls over live game frame instead of dark sample |
| `e80d5411` | `main` | 2026-12-12 | Touch | **CONFLICT (android/app/src/jvmtest/java/dev/peanuts/touch/PncJvmTest.java, android/app/src/main/java/dev/nxnative/android/EditorBackdrop.java, android/app/src/main/java/dev/nxnative/android/TouchPage.java) (2026-12-15)** | .pnc carries editor background |
| `fac0a251` | `main` | 2026-12-12 | Touch | **CONFLICT (android/app/src/jvmtest/java/dev/peanuts/touch/PncJvmTest.java, android/app/src/jvmtest/java/dev/peanuts/touch/PncRoundTripJvmTest.java, android/app/src/main/java/dev/peanuts/touch/Pnc.java) (2026-12-15)** | Multiple named layouts |
| `b145bbe9` | `main` | 2026-12-12 | Touch | **CONFLICT (android/app/src/main/java/dev/nxnative/android/TouchControls.java, peanuts/tests/test_touch_controls.py) (2026-12-15)** | Look sheet leaves the game in view |
| `76adb36f` | `main` | 2026-12-12 | Touch | **CONFLICT (dm/host/tests/t_peanuts_host.c, dm/peanuts/peanuts.c, peanuts/tests/test_touch_controls.py) (2026-12-15)** | Held button stays held while companion pad moves |
| `60dfb5de` | `main` | 2026-12-12 | Touch | **CONFLICT (peanuts/tests/test_touch_controls.py) (2026-12-15)** | In Auto mode, a touch brings controls back and counts |

## Intentionally Skipped Upstream Commits

| Commit(s) | Branch | Date | Reason Skipped |
|---|---|---|---|
| `5acca05b` | `dev` | 2026-12-14 | License switch to GPL-3.0 (separate project policy decision) |
| `7e014202` | `dev` | 2026-12-06 | Mods on NSP/XCI touches legacy ModsSection.java (port manually to Compose Mods if needed) |
| `3dc6e6f9` | `dev` | 2026-12-10 | Local Wireless hook (local wireless is intentionally stripped from peanuts-engine) |
| `a5ff1590 / 8d8214e7` | `main` | 2026-12-13 | Upstream game catalog, credits, and Thor-specific README/FAQ |
| `525b8dec`, `72830b31`, `9909a8f0`, `23f745cd`, `3f2142f2`, `a66cece1`, `75de0315`, `f55afd16` | `main` | 2026-12-11..15 | Batch of 8 Vulkan/NVN hot-path caching rewrites from 0.2.2 (skipped to preserve clean 0.2.1 perf baseline) |
| `c9a57f1a` | `main` | 2026-12-15 | 0.2.2.1 revert of `6108630c` shader chain bump (not needed since `6108630c` was skipped) |
| `fce364ed` | `main` | 2026-12-15 | `test_uepak_zstd.py` requires unported `uepak.zstd_mod()` Zstd block reader |
| `1c2588bd` | `main` | 2026-12-16 | Touches stripped legacy `ControllersActivity.java` (replaced by Compose `ControlsSettingsScreens.kt`) |
| `b208b0cc`, `e89029eb`, `e6d83b13`, `7ee9f0c9`, `296c6813`, `83e48a87`, `a7d0b1a1`, `b1413d7c`, `6d6b8445`, `5bbb326c` | `main` | 2026-12-15..16 | Upstream 0.2.2 / 0.2.2.1 release badges, catalogs, credits, and Thor README/FAQ |
| `29adaf55..e3757a34` | `dev` | 2026-12-16..17 | Upstream `dm/ -> engine/` / `android/ -> app/` repo restructure and `repo_move.py` churn |
| `PR #3305`, `PR #3356` | `dev` | 2026-12-16..17 | Fixes for `9909a8f0` (`vka_spanix.h`) draw-path regression (not needed since `9909a8f0` was skipped) |
| `PR #3134`, `PR #1590` | `dev` | 2026-12-17 | Global per-pass push-descriptor reset (Turnip overhead) and HUD partial-row ABI churn |

## Notes on Stripped Paths
When cherry-picking upstream commits, changes under `peanuts-docs/`, `android/README.md`, and legacy View-based settings/UI classes (`dev/peanuts/settings/`, `LibraryScanner.java`) are intentionally omitted to keep `peanuts-engine` debloated and Compose-only.

## Touched Files Map (Recent Picks & Skips — Quick Conflict Reference)
- **Picked (`0.2.2` / `dev` / PRs):**
  - `ea4f6904`: `vka_panel.h`, `vka_present.c`, `t_android_panel.c`
  - `ec43119c`: `dm/host/hle_fs.c`, `dm/host/tests/t_fs.c`
  - `b35bfff5`: `PackService.java`
  - `86411684`: `GameActivity.java`, `RunningDisplayMode.java`, `RunningDisplayPolicy.java`, `test_running_display.py`
  - `fb24e7da`: `hle_audren.c`, `t_audren_hold.c`, `t_audren_layout.c`, `t_audren_work.c`
  - `133ccfae`: `dm/gfx/nvn/hle_nvn.c`, `dm/gfx/tests/t_nvn.c`
  - `e1d39f5a` (`c3d38c3`): `dm/gfx/vk_android/vka_dev.c`, `dm/gfx/vk_android/vka_present.c`, `dm/tools/tests/test_vk_floor_auto.py`, `dm/tools/tests/test_vk_floor_latch.py`
  - `dfa15b40`: `OtherApp.java`, `Prepare.java`, `OtherAppJvmTest.java`, `test_other_app_job.py`
  - `PR #3326`: `dm/gfx/nvn/hle_nvn.c`, `nvn_capture.c`, `nvn_capture.h`
  - `PR #2975`: `dm/host/hle_thread.c`
  - `PR #2967`: `dm/gfx/vk_android/vka_present.c`
- **Skipped (Diverged / Regression-Prone Files):**
  - `9909a8f0` + 9 DOOM Eternal commits: `vka_spanix.h`, `vka_tex.c`, `vka_mem.c`, `vka_draw.c`, `hle_nvn.c`
  - `PR #3305`, `PR #3356`: `vka_spanix.h`, `vka_tex.c`, `vka_draw.c` (fixes for skipped `9909a8f0`)
  - `PR #3134`: `vka_draw.c` (`ds_forget` Turnip overhead)
  - `PR #1590`: `vk_android.h`, `vka_present.c`, `peanuts_graph.c` (HUD ABI churn)
  - `29adaf55..e3757a34`: `dm/ -> engine/`, `android/ -> app/` restructure

### Open Runtime PRs Picked (2026-12-17)

| PR | Area | Touched Files | Status | Summary |
|---|---|---|---|---|
| `#3229` | Vulkan/Perf | `dm/gfx/vk_android/vka_draw.c` | **PICKED** | Cap 4096-slot diagnostic shader class-note table at 3072 to prevent long-session FPS drop |
| `#2958` | Vulkan/Perf | `dm/gfx/vk_android/vka_draw.c` | **PICKED** | Cache absent `DM_VK_DISPATCH_SKIP*` env vars per generation instead of 2 `getenv()` calls/dispatch |
| `#2978` | Vulkan/Mem | `dm/gfx/vk_android/vka_enc.c` | **PICKED** | Reserve exact attachment/vertex-buffer slots in command ring |
| `#2954` | Host/Threads | `dm/host/hle_thread.c` | **PICKED** | Guard `now < last` in `yield_report()` against uint64 underflow |
| `#3008` | Video/Movies | `dm/host/hle_movie.c` | **PICKED** | Pump late H.264 decoded pictures on output release |
| `#3106` | Host/Display | `dm/host/hle_oe.c` | **PICKED** | Bind `GetDefaultDisplayResolutionChangeEvent` as `EventClearMode_AutoClear` |
| `#3177` | Audio/Codec | `dm/host/hle_codec.c` | **PICKED** | Hook direct-call `HardwareOpusDecoder::Finalize` |
| `#2845` | Audio/Timing | `dm/host/hle_audio.c` | **PICKED** | Implement `GetAudioOutPlayedSampleCount` from host queue |
| `#3188` | Host/Offline | `dm/host/hle_misc.c` | **PICKED** | Allow offline shop service accessor `Initialize` to succeed |
| `#3226` | Host/Saves | `dm/host/hle_fs.c` | **PICKED** | Report blocked save journal once while retries continue |
| `#3325` | Input/Gyro | `dm/host/android/input_android.c`, `input_map.c/h` | **PICKED** | Keep phone gyroscope working after deep sleep |
| `#2920` | Cheats | `GameActivity.java`, `ModCheats.java` | **PICKED** | Allow master-code-only cheat files to reach the game |
| `#3134` | Vulkan/Qcom | `dm/gfx/vk_android/vka_draw.c` | **SKIPPED** | Resets push-descriptor cache every render pass (unneeded overhead on Turnip) |
| `#2904` | Host/Sync | `dm/host/hle_thread.c` | **SKIPPED** | Unmerged multi-waiter `WaitSynchronization` change; wait for upstream merge |

### General Core-Engine Ports from `upstream/main` (`b208b0cc..f96bf82a`, 2026-12-18)

| Item | Area | Touched Files | Status | Summary |
|---|---|---|---|---|
| `vka_compwake.h` | Vulkan/Sync | `vka_compwake.h`, `vka_dev.c`, `t_android_compwake.c` | **PICKED** | Elide redundant `pthread_cond_broadcast(&g_scv)` futex wakeups in `vka_fence_post` |
| `nvn_shpcache.h` | NVN/Perf | `nvn_shpcache.h`, `hle_nvn.c`, `t_nvn_shpcache.c` | **PICKED** | 64-slot lock-free per-thread direct-mapped cache for `shp_find` |
| `vka_memu_ahead.h` | Vulkan/Mesh | `vka_memu_ahead.h`, `hle_nvn.c`, `vka_exec.c`, `t_android_memuahead.c`, `env_switches.tsv` | **PICKED** | Skip mesh look-ahead scans until first `NVN_PRIM_MESH` draw (`DM_VK_MESH_SCAN_ALWAYS`, default 0) |
| `nvn_progsnap.h` | NVN/Vulkan | `nvn_progsnap.h`, `nvn_obj.h`, `hle_nvn.c`, `vka.h`, `vka_{worker,exec,draw,shader,capture}.c`, `t_nvn_progsnap.c` | **PICKED** | Snapshot `prog_t` + SetShaders stage keys in `OP_BIND_PROGRAM` records and `vka_dstate` |
| `vka_spanix.h` | NVN/Vulkan | `vka_spanix.h`, `hle_nvn.c`, `vka_tex.c`, `t_android_spanix.c`, `t_nvn_ftix.c` | **PICKED** | Spatial cell hash index replacing linear scans over `g_ft` and `g_gw` |
| `vka_cmdhandle.h` | Vulkan/Safety | `vka_cmdhandle.h`, `vka_worker.c`, `vka_exec.c`, `t_android_cmdhandle.c` | **PICKED** | Validate submitted command handles and `OP_JUMP`/`OP_CALL` targets |
| `vka_pwquiesce.h` | Vulkan/PSO | `vka_pwquiesce.h`, `vka_pso.c`, `t_android_pwquiesce.c` | **PICKED** | Pause detached `pw_main` and `cw_main` (`g_pp_busy`) during `pp_prepare()` with strict `pwq -> gate` lock order |
