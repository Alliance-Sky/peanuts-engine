# Graphics (`dm/gfx`) — NVN HLE & Android Vulkan Replay

`dm/gfx` intercepts Nintendo's NVN/NVN2 graphics API (`nvnBootstrapLoader`) and replays recorded commands on Android Vulkan 1.3 (`dm/gfx/vk_android/`). Apple Metal (`nvn_mtl.m`, `dm/ios`, `dm/mac`) has been removed from this Linux & Android-only repository.

## Layout
- `nvn/`: In-process NVN/NVN2 HLE (`hle_nvn.c`, `nvn_entry.S`, `nvn_thunks.S`, `nvn_obj.h`, `nvn_protos.h`, `nvn_tex.{c,h}`, `nvn_dirty.{c,h}`, `nvn_capture.{c,h}`, `nvn_mtl.h`, `dmsh_abi*.h`, `dmsh_chain*.h`).
- `vk_android/`: Vulkan 1.3 replay backend implementing the `mtl_*` interface (`vka_dev.c`, `vka_exec.c`, `vka_draw.c`, `vka_bind.c`, `vka_pso.c`, `vka_shader.c`, `vka_tex.c`, `vka_mem.c`, `vka_present.c`, `vka_enc.c`, `vka_worker.c`, `vka_sparse.c`, `vka_memu.c`, `vka_tf.c`, `vka_dlss.c`, `vka_fsr3.c`, `vka_framegen.c`, `vka_driver.c`).
- `tex/`: CPU block-linear texture deswizzling and swizzling; see [tex/README.md](tex/README.md).
- `tools/`: Offline and on-device shader extraction (`shader_split.py`, `ssr_*.py`), Ryujinx Maxwell/Ampere → SPIR-V translation (`dmsh_xlate/`, `dmsh_xlate_android/`), SPIR-V Vulkan ABI patching (`vk_android_spv.py`, `vk_android_spv_native/`, `vk_android_build.py`), TBDR analysis (`tbdr_*.py`), and NVN prototype generation (`gen_protos.py`).
- `tests/`: Unit tests for NVN HLE, dirty-page tracking, texture layouts, shader readers, and SPIR-V passes.

## Further Docs
- Vulkan replay bring-up and architecture: `peanuts-docs/development/android/PORTING.md`
- Offline/on-device shader pipeline and ABI: `peanuts-docs/development/android/SHADERS.md`
- Active runtime environment switches: `peanuts-docs/reference/env_switches.tsv`
