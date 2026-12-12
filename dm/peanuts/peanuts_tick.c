// Per-frame tick called by the Vulkan present path (vka_present.c, vka_guest.c):
// records frame timing (Bridge.frameTimes), updates the live HUD histogram (Bridge.graphRect),
// and feeds the game's pace to the audio output follower (peanuts_audiosync.c).
#include "../host/dm.h"
#include "../host/hle.h"   // dm_fps_elapsed_step
#include "peanuts_frametime.h"
#include "peanuts_graph.h"
#include "peanuts_audiosync.h"
#include <stdlib.h>
#include <string.h>
#include <time.h>

__attribute__((weak)) int nvn_game_fps(void);
__attribute__((weak)) int dm_fps_lock_unreal(void);
__attribute__((weak)) int nxhost_fps_limit_get(void);

static int audio_clock_own(void) {
    static int v = -1;
    if (v < 0) {
        const char *e = getenv("DM_AUDIO_CLOCK");
        v = e && *e ? !strcmp(e, "own") : DM_GAME_AUDIO_CLOCK_OWN;
    }
    return v;
}

void peanuts_tick(void) {
    pn_ft_note();
    pn_graph_frame();
    static uint64_t last;
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    uint64_t now = (uint64_t)ts.tv_sec * 1000000000ull + (uint64_t)ts.tv_nsec;
    if (audio_clock_own() || dm_fps_elapsed_step() || (dm_fps_lock_unreal && dm_fps_lock_unreal())) {
        uint64_t dt = last && now > last ? now - last : 0;
        pn_as_frame_ns(now, dt < 66666667ull ? dt : 66666667ull);
    } else {
        int gfps = nvn_game_fps ? nvn_game_fps() : 60;
        int lim = nxhost_fps_limit_get ? nxhost_fps_limit_get() : 0;
        pn_as_frame(now, lim > 0 && lim < gfps ? lim : gfps);
    }
    last = now;
}
