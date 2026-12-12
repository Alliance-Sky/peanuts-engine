package dev.nxnative.android;

import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;

import java.nio.charset.StandardCharsets;

/**
 * The controller applet's join screen (nn::hid::ShowControllerSupport; the host's nxhost_ctrl_callback, through nxlaunch.c), drawn as the Players window
 * (dev.peanuts.controllers.JoinScreen): one card per player the game asks for, filled as controllers press L and R together; A on a joined controller ends it
 * once enough have joined, B cancels, as on the console. The host takes the pad keys while it shows (input_android.c), so this is an overlay that never takes the
 * keys' focus: the cards follow the host's state (Native.ctrlState), read every 100 ms. Its own buttons are for touch: Cancel, Continue, and, on a device without
 * controls of its own, Play with touch (the on-screen controls as player 1, kept shown beside the controllers after it: GameActivity.touchPlays). Back cancels it,
 * and so does the game's screen closing for good. The game waits until it ends. A game in handheld mode that asks again right after two or more joined gets the
 * one-tap switch to Docked (JoinScreen.again).
 */
final class CtrlScreen {
    private CtrlScreen() {}

    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static GameActivity screen;   // UI thread
    private static View view;             // the overlay shown, or null
    private static volatile boolean open;

    /** From nxlaunch.c (a thread of its own), when the host's join screen opens (true) and ends (false); returns at once */
    @SuppressWarnings("unused")
    static void changed(boolean on) {
        open = on;
        String end = on ? null : state();   // how it ended, read now: a game that asks again opens the next one before the UI thread runs
        UI.post(() -> { if (end != null) ended(end); sync(); });
    }

    /** A window ended: with OK, the on-screen controls stay shown beside the controllers while they are player 1 */
    private static void ended(String state) {
        int[] end = dev.peanuts.controllers.JoinState.ended(state);   // OK with how many, the on-screen controls on player 1
        if (end != null && end[0] == 1 && screen != null) screen.touchPlays(end[2] == 1);
    }

    static void screen(GameActivity a) { screen = a; open = state().startsWith("open"); sync(); }

    static void gone(GameActivity a) {
        if (screen != a) return;
        hide(); screen = null;
        if (open && a.isFinishing()) { Native.note("[RED] controller applet: the game's screen closed while it was up: the game gets a cancel"); Native.ctrlButton(0); }
    }

    /**
     * A controller key while the screen shows, before the host gets it (GameActivity): true when it is taken here. A held key's repeats are dropped, so only a new
     * press counts (the A held from the menu that opened the screen does not end it); A on a controller without L and R joins it, as L + R together would
     */
    static boolean key(KeyEvent e) {
        if (!open || e.getDevice() == null) return false;
        if (e.getRepeatCount() > 0) return true;
        if (e.getKeyCode() != KeyEvent.KEYCODE_BUTTON_A || e.getAction() != KeyEvent.ACTION_DOWN || last == null || joined(e.getDeviceId())) return false;
        boolean[] lr = e.getDevice().hasKeys(KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1);
        if (lr[0] && lr[1]) return false;
        int id = e.getDeviceId();
        Native.key(id, KeyEvent.KEYCODE_BUTTON_L1, true); Native.key(id, KeyEvent.KEYCODE_BUTTON_R1, true);
        Native.key(id, KeyEvent.KEYCODE_BUTTON_L1, false); Native.key(id, KeyEvent.KEYCODE_BUTTON_R1, false);
        Native.note("controller applet: device " + id + " has no L and R: its A joins it");
        return true;
    }

    private static boolean joined(int device) {
        dev.peanuts.controllers.JoinState s = last;
        if (s != null) for (dev.peanuts.controllers.JoinState.Slot x : s.slots) if (x.device == device) return true;
        return false;
    }

    /** Back: cancels the screen while it shows; false when it does not */
    static boolean back() { if (!open) return false; Native.ctrlButton(0); return true; }

    private static String state() { byte[] b = Native.ctrlState(); return b == null ? "closed" : new String(b, StandardCharsets.UTF_8); }

    private static void sync() {   // UI thread
        if (!open || screen == null || screen.isFinishing() || screen.isDestroyed()) { hide(); return; }
        if (view == null) show(screen);
    }

    private static void hide() {
        if (view == null) return;
        UI.removeCallbacks(TICK);
        if (view.getParent() instanceof FrameLayout) ((FrameLayout) view.getParent()).removeView(view);
        view = null;
        last = null;
    }

    private static dev.peanuts.controllers.JoinState last;   // the state the window shows

    private static void show(GameActivity a) {
        // Standalone build uses direct controller input without the multi-player join overlay.
        Native.ctrlButton(1);
    }

    private static final Runnable TICK = new Runnable() {
        @Override public void run() {
            if (view == null) return;
            UI.postDelayed(this, 100);
        }
    };
}
