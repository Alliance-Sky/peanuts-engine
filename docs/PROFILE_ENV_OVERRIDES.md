# Runtime Profile Environment Overrides (`DM_*`)

All per-game profile knobs in `dm/peanuts/profile/profile_rt.c` can be overridden at runtime without editing `game.tsv` or rebuilding `libnxhost.so`.

Set them in `env.txt` or per-game custom environment settings in the Android launcher (`KEY=VALUE`, one per line). Active overrides are logged at startup under `profile: environment overrides`. Invalid or out-of-range values are ignored and keep the profile default.

## Reference Table

| Env Variable | Profile Key | Accepted Values / Range | What It Controls |
| --- | --- | --- | --- |
| `DM_AVC_LOW_LATENCY` | `avc_low_latency` | `0` \| `1` | MediaCodec low-latency H.264 decode for in-order streams (`movie_avc_android.c`). |
| `DM_RENDER_COND` | `render_cond` | `0` \| `1` | Evaluate `SetRenderEnableConditional` / `SetRenderEnable` at Vulkan replay (`vka_exec.c`). |
| `DM_TEX_DIRTY_UPLOAD` | `tex_dirty_upload` | `0` \| `1` | Dirty-page CPU texture upload tracking (`hle_nvn.c`, `vka_tex.c`). |
| `DM_TEX_FLUSH_UPLOAD` | `tex_flush_upload` | `0` \| `1` | Flush-marked CPU texture upload tracking (`hle_nvn.c`, `vka_tex.c`). |
| `DM_PERF_BOOST` | `perf_boost` | `0` \| `1` | Force Boost performance mode while in Handheld mode (`hle_oe.c`). |
| `DM_SWKBD_WORD_GUARD` | `ikb_word_guard` | `0` \| `1` | Inline keyboard user-word guard before firing release (`hle_swkbd.c`). |
| `DM_PUSH_DESC_QCOM_OLD_OFF` | `push_desc_qcom_old_off` | `0` \| `1` | Disable push descriptors on Qualcomm proprietary drivers before `512.800` (`vka_pso.c`). |
| `DM_SB_GW` | `sb_gw` | `0` \| `1` | Storage-buffer GPU-write tracking (`vka_draw.c`). |
| `DM_MOVIE_NV12_COLORSPACE` | `movie_nv12_colorspace` | `0..4` | Override NV12 movie colorspace (`0` = stream VUI / auto; `1..4` = BT.601/709 limited/full; `hle_movie.c`). |
| `DM_VK_BASELINE` | `baseline` | `0..99999999` | Vulkan default-gate epoch (`vka_dgates.h` / `vka_ctl.c`). |
| `DM_STDALLOC_CAP_MB` | `stdalloc_cap` | `0..65536` (MiB) | `nn::mem::StandardAllocator` virtual address cap (`0` = alias room; `hle_svc.c`). |
| `DM_SYS_RESOURCE_MB` | `sys_resource` | `0..4096` (MiB) | `SysResTotal` reported by `GetInfo` (`0` disables VA memory; `hle_svc.c`). |
| `DM_NVN_SHADER_KEY_SKIP` | `shader_key_skip_off`, `shader_key_skip_len` | `<off>,<len>` (dec or `0x` hex; `off + len <= 0x880`) | Byte range inside the `0x880` NVN shader control header skipped when hashing shader keys (`hle_nvn.c`). |
| `DM_MEM_RESERVE_MB` | `mem_reserve` | `256..16384` (MiB) | Total guest virtual address reservation (`hle_svc.c`). Validated jointly with `DM_MEM_STACK_MB` so `mem_alias + mem_stack <= reserve - 256 MiB`. |
| `DM_MEM_STACK_MB` | `mem_stack` | `1..4096` (MiB) | Guest stack region size (`hle_svc.c`). Validated jointly with `DM_MEM_RESERVE_MB`. |
| `DM_UE_FPS_CVAR` | `ue_fps_cvar` | String (`< 32` chars) | Unreal Engine console variable name patched by `hle_fpslock.c` for FPS target control. |
| `DM_ROMFS_SUBST` | `romfs_subst` | String (`< 512` chars) | RomFS path substitution rule(s) applied by `hle_fs.c`. |

> **Related existing switches**: `ikb_appear_delay` is already overridable via `DM_SWKBD_INLINE_DELAY` (`1..120` ticks, `dm/host/hle_swkbd.c`). For the complete list of all engine switches, see [`peanuts-docs/reference/env_switches.tsv`](../peanuts-docs/reference/env_switches.tsv).
