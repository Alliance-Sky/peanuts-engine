# Texture Deswizzling (`dm/gfx/tex`)

Pure-C Tegra X1 and Switch 2 block-linear GOB deswizzling/swizzling used by the Android Vulkan replay backend (`dm/gfx/vk_android/vka_tex.c`), paired with layout math in `../nvn/nvn_tex.c`.

## Files
- `nvn_deswizzle.h`, `nvn_deswizzle.c`: CPU block-linear ↔ linear conversion for 2D, 2D-array, cube, 3D, mipmapped, and block-compressed textures (including Switch 2 GOB permutation).
- `tests/Makefile`, `tests/t_tex.c`: Standalone C test suite (`make -C dm/gfx/tex/tests run`).
