package dev.peanuts;

/** The host's Peanuts JNI entry points in libnxlaunch, loaded by Native.load before the game starts. */
public final class Bridge {
    private Bridge() {}

    /** The newest game frame times in ms into out, oldest first: how many were written (0 before the first frame; dm/peanuts/peanuts_frametime.c) */
    public static native int frameTimes(float[] out);
    /** Where the frame-time bars sit in the overlay's top-right bitmap, in its pixels: the host paints a new bar there on every game frame (dm/peanuts/peanuts_graph.c); 0 size = none */
    public static native void graphRect(int x, int y, int w, int h);
    /** The columns the host splits that box into, 1..48 (dm/peanuts/peanuts_graph.c pn_graph_bars): the table's 48, the pill's fewer */
    public static native void graphBars(int n);
    /** On-pace bars light grey (the pill) or green (the table): peanuts_graph.c pn_graph_plain */
    public static native void graphPlain(boolean on);
    /** The table's bars: on pace in the menu's yellow, slow orange, solid (peanuts_graph.c pn_graph_solid) */
    public static native void graphSolid(boolean on);
    /** The corner of the screen for the overlay's stats block (slot 1), as dm/gfx/vk_android/vka_ovl.h: 0 top left, 1 top right, 2 bottom left, 3 bottom right (dm/peanuts/peanuts_graph.c) */
    public static native void overlayCorner(int corner);

    /** The amiibo stand (dm/peanuts/peanuts_amiibo.c) as "key=value" lines: lib, state, search, searching_ms, on, ready, reads, access */
    public static native String amiiboStatus();
    /** Puts an amiibo on the stand (dev.peanuts.amiibo.AmiiboTag.describe): 1 the searching game found it, 2 kept for its next search, 0 refused */
    public static native int amiiboPlace(String desc);
    /** Takes the amiibo off the stand, and the one placed in advance */
    public static native void amiiboRemove();

    /** amiiboStatus(), or "" when the host does not have it or is not loaded */
    public static String amiiboStatusSafe() { try { return amiiboStatus(); } catch (UnsatisfiedLinkError e) { return ""; } }
    /** amiiboPlace(desc), or 0 when the host does not have it */
    public static int amiiboPlaceSafe(String desc) { try { return amiiboPlace(desc); } catch (UnsatisfiedLinkError e) { return 0; } }
    /** amiiboRemove(), nothing when the host does not have it */
    public static void amiiboRemoveSafe() { try { amiiboRemove(); } catch (UnsatisfiedLinkError e) { /* no amiibo in this host */ } }
    /** Sleeps in the host until the game's amiibo library is not in state was any more (nfp's Initialize, Finalize), at most ms: 1 open, 0 closed, AMIIBO_OFF when amiibo is off for this game */
    public static native int amiiboWaitLib(int was, int ms);
    public static final int AMIIBO_OFF = -1, AMIIBO_NO_HOST = -2;
    /** amiiboWaitLib(was, ms), or AMIIBO_NO_HOST when the host is not loaded (yet), does not have it, or has not loaded the game's modules yet (the host says -2) */
    public static int amiiboWaitLibSafe(int was, int ms) { try { return amiiboWaitLib(was, ms); } catch (UnsatisfiedLinkError e) { return AMIIBO_NO_HOST; } }

    /** The host's prewarm list for Smoother next start (dm/peanuts/peanuts_shaderwatch.c, vka_pso.c vka_pso_watch) into out[0..3]: the list (1 kept, 0 none, -1 not read
     *  yet), the pipelines new to it this run, those the next start makes ahead on this driver, its records in all; false when the host cannot say */
    public static native boolean shaderWatch(int[] out);
    /** shaderWatch(out), false when the host does not have it (an older libnxhost) or is not loaded */
    public static boolean shaderWatchSafe(int[] out) { try { return shaderWatch(out); } catch (UnsatisfiedLinkError e) { return false; } }
    /** Smoother next start's learning turned on or off while the game runs (the start reads PN_SHADERWATCH): false when the host cannot */
    public static native boolean shaderWatchLearn(boolean on);
    /** shaderWatchLearn(on), false when the host does not have it or is not loaded */
    public static boolean shaderWatchLearnSafe(boolean on) { try { return shaderWatchLearn(on); } catch (UnsatisfiedLinkError e) { return false; } }
}
