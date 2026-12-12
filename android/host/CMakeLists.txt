# libnxhost.so: the Horizon host (dm/host) and the Vulkan replay (dm/gfx), for Android arm64-v8a, API 33+ (peanuts-docs/development/android/PORTING.md).
# Configure with the NDK's toolchain file:
#   cmake -S android/host -B <build> -G Ninja -DCMAKE_TOOLCHAIN_FILE=$NDK/build/cmake/android.toolchain.cmake -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=33 -DNX_GENERIC_HOST=ON
#   cmake --build <build>
cmake_minimum_required(VERSION 3.22)
project(nxhost C ASM)

if(NOT ANDROID OR NOT CMAKE_ANDROID_ARCH_ABI STREQUAL "arm64-v8a")
  message(FATAL_ERROR "libnxhost is built for Android arm64-v8a only: use the NDK toolchain file with -DANDROID_ABI=arm64-v8a")
endif()
option(NX_GENERIC_HOST "PEANUTS: one libnxhost.so that loads any title's profile at run time (-PnxGenericHost=true), instead of one host per title" OFF)
if(NX_GENERIC_HOST)
  # no GAME / NX_GAMES needed: the generic host is not built for any one title
elseif(NX_GAMES)
  string(REPLACE "," ";" NX_GAME_LIST "${NX_GAMES}")
elseif(NOT GAME)
  message(FATAL_ERROR "GAME is not set: -DGAME=<base game title ID>, -DNX_GAMES=<title ID>,… for one host per game, or -DNX_GENERIC_HOST=ON")
endif()
find_package(Python3 REQUIRED COMPONENTS Interpreter)

get_filename_component(ROOT "${CMAKE_CURRENT_SOURCE_DIR}/../.." ABSOLUTE)
set(HOST ${ROOT}/dm/host)
set(GFX ${ROOT}/dm/gfx)
set(TP ${ROOT}/dm/third_party)
set(GEN ${CMAKE_CURRENT_BINARY_DIR}/gen)

# Mach-O assembly -> ELF assembly (macho_asm_to_elf.py)
set(ASM_IN ${HOST}/entry.S ${GFX}/nvn/nvn_entry.S ${GFX}/nvn/nvn_thunks.S)
set(ASM_OUT)
foreach(s ${ASM_IN})
  get_filename_component(n ${s} NAME_WE)
  set(o ${GEN}/asm/${n}.S)
  add_custom_command(OUTPUT ${o}
    COMMAND ${Python3_EXECUTABLE} ${CMAKE_CURRENT_SOURCE_DIR}/macho_asm_to_elf.py ${s} ${o}
    DEPENDS ${s} ${CMAKE_CURRENT_SOURCE_DIR}/macho_asm_to_elf.py)
  list(APPEND ASM_OUT ${o})
endforeach()

# The host: every C file of dm/host + Android platform/audio/input/codec backends
file(GLOB HOST_C CONFIGURE_DEPENDS ${HOST}/*.c)
list(APPEND HOST_C ${HOST}/plat/plat_android.c ${HOST}/plat/movie_avc_android.c ${HOST}/plat/front_android.c)
set(NX_COOP_VENDOR 0)
file(GLOB HOST_ANDROID_C CONFIGURE_DEPENDS ${HOST}/android/*.c)
list(APPEND HOST_C ${HOST_ANDROID_C})
list(APPEND HOST_C ${ROOT}/dm/peanuts/peanuts_tick.c)        # per-frame tick: frame-time ring, HUD bars, audio sync
list(APPEND HOST_C ${ROOT}/dm/peanuts/peanuts_graph.c)       # overlay graph bars painted on every game frame (Bridge.graphRect)
list(APPEND HOST_C ${ROOT}/dm/peanuts/peanuts_frametime.c)   # frame times between presented frames (Bridge.frameTimes)
list(APPEND HOST_C ${ROOT}/dm/peanuts/peanuts_audiosync.c)   # audio renderer output follows the game's pace
list(APPEND HOST_C ${ROOT}/dm/peanuts/peanuts_audiovoice.c)  # voice play-state changes for the audio follower
list(APPEND HOST_C ${ROOT}/dm/peanuts/peanuts_gpufloor.c)    # GPU clock floor on KGSL kernels
list(APPEND HOST_C ${ROOT}/dm/peanuts/peanuts_amiibo.c)      # amiibo stand (PN_AMIIBO: dm/host/loader.c asks it first)
list(APPEND HOST_C ${ROOT}/dm/peanuts/peanuts_shaderwatch.c) # shader prewarm list counts (Bridge.shaderWatch)

# RomFS read straight from the player's dumps (DM_ROMFS=nsp:..., dm/peanuts/peanuts_nsp.h, DM_NSP_DIRECT)
set(NSP_C ${ROOT}/dm/peanuts/peanuts_nsp.c ${ROOT}/dm/peanuts/import/nx_nca.c ${ROOT}/dm/peanuts/import/nx_crypto.c ${ROOT}/dm/peanuts/import/nx_lz4.c)
set_source_files_properties(${NSP_C} PROPERTIES COMPILE_OPTIONS -O2)
list(APPEND HOST_C ${NSP_C})
set_source_files_properties(${HOST}/hle_mod.c PROPERTIES COMPILE_DEFINITIONS "DM_MOD_LIBS=\"\"")

# dm/gfx: NVN front (hle_nvn.c and C helpers), nn::vi, nvdrv, CPU texture code, and Vulkan replay (dm/gfx/vk_android)
file(GLOB GFX_C CONFIGURE_DEPENDS ${GFX}/*.c ${GFX}/nvn/*.c ${GFX}/tex/*.c ${GFX}/vk_android/*.c)

# libvpx (VP8 / VP9 movies): arm64 NEON C
file(GLOB_RECURSE VPX_C CONFIGURE_DEPENDS ${TP}/libvpx/*.c)
add_library(vpx STATIC ${VPX_C})
target_include_directories(vpx PRIVATE ${TP}/libvpx ${TP}/libvpx/config)
target_compile_options(vpx PRIVATE -O2 -w)

# zstd decompressor (dm/third_party/zstd): SPIR-V shader library & NUP zstd frames
add_library(zstddec STATIC ${TP}/zstd/zstddeclib.c)
target_compile_options(zstddec PRIVATE -O2 -w -fvisibility=hidden)

# dav1d (AV1 movies, dm/third_party/dav1d): C sources, bit-depth wrappers, and arm64 assembly
file(GLOB DAV1D_C CONFIGURE_DEPENDS ${TP}/dav1d/src/*.c ${TP}/dav1d/config/tmpl/*.c)
list(FILTER DAV1D_C EXCLUDE REGEX "_tmpl\\.c$")
list(APPEND DAV1D_C ${TP}/dav1d/src/arm/cpu.c)
file(GLOB DAV1D_S CONFIGURE_DEPENDS ${TP}/dav1d/src/arm/64/*.S)
list(FILTER DAV1D_S EXCLUDE REGEX "(_tmpl|/util)\\.S$")
add_library(dav1d STATIC ${DAV1D_C} ${DAV1D_S})
target_include_directories(dav1d PRIVATE ${CMAKE_CURRENT_SOURCE_DIR}/dav1d_config ${TP}/dav1d ${TP}/dav1d/include ${TP}/dav1d/config)
target_compile_options(dav1d PRIVATE -O2 -w -fvisibility=hidden)
target_compile_definitions(dav1d PRIVATE _GNU_SOURCE)

# Per-game host target <tgt> with the profile of <game> compiled in
function(nxhost_add tgt game)
  set(GAME_H ${GEN}/${game}/game_profile.h)
  add_custom_command(OUTPUT ${GAME_H}
    COMMAND ${Python3_EXECUTABLE} ${ROOT}/dm/games/game.py header ${game} ${GAME_H}
    DEPENDS ${ROOT}/dm/games/${game}/game.tsv ${ROOT}/dm/games/game.py
    COMMENT "game profile ${game}")
  set(SEED_H ${GEN}/${game}/vk_prewarm_seed.h)
  add_custom_target(${tgt}_seed COMMAND ${Python3_EXECUTABLE} ${ROOT}/dm/games/game.py seed ${game} ${SEED_H} BYPRODUCTS ${SEED_H} COMMENT "prewarm seed ${game}")
  add_library(${tgt} SHARED ${HOST_C} ${GFX_C} ${ASM_OUT} ${GAME_H} ${SEED_H})
  add_dependencies(${tgt} ${tgt}_seed)
  target_include_directories(${tgt} PRIVATE ${GEN}/${game} ${GFX}/nvn/include ${TP}/vulkan-headers/include ${TP}/libvpx ${TP}/libvpx/config ${TP}/dav1d/include ${TP}/stb_vorbis ${HOST})
  target_compile_definitions(${tgt} PRIVATE _GNU_SOURCE DM_NUP_ZSTD DM_NSP_DIRECT PN_AMIIBO NX_COOP_VENDOR=0)
  target_compile_options(${tgt} PRIVATE -O1 -g -Wall -Wno-unused-function -Wno-format -fvisibility=hidden)
  file(GLOB VKA_C ${GFX}/vk_android/*.c)
  set_source_files_properties(${VKA_C} PROPERTIES COMPILE_OPTIONS -O2)
  target_link_options(${tgt} PRIVATE -Wl,-Bsymbolic -Wl,--no-undefined -Wl,--error-limit=0 -Wl,--version-script=${CMAKE_CURRENT_SOURCE_DIR}/libnxhost.map)
  set_target_properties(${tgt} PROPERTIES LINK_DEPENDS ${CMAKE_CURRENT_SOURCE_DIR}/libnxhost.map)
  target_link_libraries(${tgt} PRIVATE vpx dav1d zstddec aaudio mediandk android log m dl z)
endfunction()

# Generic host: one libnxhost.so for every title (-PnxGenericHost=true)
function(nxhost_add_generic tgt)
  set(PROFILE_DIR ${ROOT}/dm/peanuts/profile)
  set(GEN_INC ${GEN}/generic)
  configure_file(${PROFILE_DIR}/game_profile_generic.h ${GEN_INC}/game_profile.h COPYONLY)
  configure_file(${PROFILE_DIR}/vk_prewarm_seed_generic.h ${GEN_INC}/vk_prewarm_seed.h COPYONLY)
  set(SCHEMA_H ${GEN}/schema_stamp.h)
  add_custom_command(OUTPUT ${SCHEMA_H}
    COMMAND ${Python3_EXECUTABLE} ${PROFILE_DIR}/gen_runtime_profile.py schema-stamp ${SCHEMA_H}
    DEPENDS ${PROFILE_DIR}/gen_runtime_profile.py ${ROOT}/dm/games/game.py
    COMMENT "generic host schema stamp")
  add_library(${tgt} SHARED ${HOST_C} ${GFX_C} ${ASM_OUT} ${PROFILE_DIR}/profile_rt.c ${SCHEMA_H})
  target_include_directories(${tgt} PRIVATE ${GEN_INC} ${GEN} ${PROFILE_DIR} ${GFX}/nvn/include ${TP}/vulkan-headers/include ${TP}/libvpx ${TP}/libvpx/config ${TP}/dav1d/include ${TP}/stb_vorbis ${HOST})
  target_compile_definitions(${tgt} PRIVATE _GNU_SOURCE DM_NUP_ZSTD DM_NSP_DIRECT PN_AMIIBO NX_COOP_VENDOR=0)
  target_compile_options(${tgt} PRIVATE -O1 -g -Wall -Wno-unused-function -Wno-format -fvisibility=hidden)
  file(GLOB VKA_C ${GFX}/vk_android/*.c)
  set_source_files_properties(${VKA_C} PROPERTIES COMPILE_OPTIONS -O2)
  target_link_options(${tgt} PRIVATE -Wl,-Bsymbolic -Wl,--no-undefined -Wl,--error-limit=0 -Wl,--version-script=${CMAKE_CURRENT_SOURCE_DIR}/libnxhost.map)
  set_target_properties(${tgt} PROPERTIES LINK_DEPENDS ${CMAKE_CURRENT_SOURCE_DIR}/libnxhost.map)
  target_link_libraries(${tgt} PRIVATE vpx dav1d zstddec aaudio mediandk android log m dl z)
endfunction()

if(NX_GENERIC_HOST)
  nxhost_add_generic(nxhost)
elseif(NX_GAMES)
  foreach(g ${NX_GAME_LIST})
    if(NOT g MATCHES "^[0-9A-F]+$" OR NOT EXISTS ${ROOT}/dm/games/${g}/game.tsv)
      message(FATAL_ERROR "NX_GAMES: ${g} is not a profile in dm/games")
    endif()
    nxhost_add(nxhost_${g} ${g})
  endforeach()
else()
  nxhost_add(nxhost ${GAME})
endif()

# Custom GPU drivers (DM_VK_DRIVER, android/README.md): libadrenotools and liblinkernsbypass
enable_language(CXX)
set(ADT ${TP}/libadrenotools)
add_library(nx_linkernsbypass STATIC ${ADT}/lib/linkernsbypass/android_linker_ns.cpp ${ADT}/lib/linkernsbypass/elf_soname_patcher.cpp)
target_include_directories(nx_linkernsbypass PUBLIC ${ADT}/lib/linkernsbypass)
target_compile_options(nx_linkernsbypass PRIVATE -O2 -w -fPIC)
add_library(nxadreno SHARED ${ADT}/src/driver.cpp)
target_include_directories(nxadreno PRIVATE ${ADT}/include ${ADT})
target_compile_options(nxadreno PRIVATE -O2 -w)
target_link_libraries(nxadreno PRIVATE nx_linkernsbypass android log dl)
add_library(hook_impl SHARED ${ADT}/src/hook/hook_impl.cpp ${CMAKE_CURRENT_SOURCE_DIR}/adreno_binder_compat.c)
target_include_directories(hook_impl PRIVATE ${ADT}/include)
target_compile_options(hook_impl PRIVATE -O2 -w)
target_link_options(hook_impl PRIVATE -Wl,-z,global)
set_target_properties(hook_impl PROPERTIES CXX_VISIBILITY_PRESET hidden)
target_link_libraries(hook_impl PRIVATE nx_linkernsbypass android log dl)
add_library(main_hook SHARED ${ADT}/src/hook/main_hook.c)
target_include_directories(main_hook PRIVATE ${ADT}/include)
target_compile_options(main_hook PRIVATE -O2 -w)
target_link_options(main_hook PRIVATE -Wl,-z,global)
target_link_libraries(main_hook PRIVATE hook_impl)

# nxreplay: frame replayer executable for adb shell
if(NOT NX_GAMES)
  add_executable(nxreplay EXCLUDE_FROM_ALL nxreplay.c)
  target_link_libraries(nxreplay PRIVATE nxhost)
endif()
