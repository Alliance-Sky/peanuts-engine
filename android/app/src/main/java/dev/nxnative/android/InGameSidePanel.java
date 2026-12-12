package dev.nxnative.android;

import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import dev.peanuts.mods.ModRuntime;
import dev.peanuts.mods.ModStore;
import dev.peanuts.touch.AutoHide;
import dev.peanuts.touch.ControllerSettings;

/**
 * Standalone in-game side panel for standalone Switch 1 ports: slides in from the right over the running game.
 * Supports right-edge swipe/tap handle, Back button, and gamepad shortcuts (Home / - + hold, L1/R1 tabs, D-pad/A/B).
 */
final class InGameSidePanel extends FrameLayout {

    private static final int COL_SCRIM = 0x88000000;
    private static final int COL_SHEET = 0xF2140B0E;
    private static final int COL_STROKE = 0xFF4A252C;
    private static final int COL_CRIMSON = 0xFFB82925;
    private static final int COL_GOLD = 0xFFD9A14A;
    private static final int COL_TEXT = 0xFFF5EDE6;
    private static final int COL_SUBTEXT = 0xFFA8968E;
    private static final int COL_OK = 0xFF56C271;
    private static final int COL_BTN = 0xFF28161B;
    private static final int COL_TAB_ON = 0xFF3E1C21;

    private static final String[] TABS = {"PERF", "SHADERS", "CHEATS", "MODS", "CTRL"};
    private static final int TAB_PERF = 0, TAB_SHADERS = 1, TAB_CHEATS = 2, TAB_MODS = 3, TAB_CTRL = 4;

    private static final int[] RES_QUARTERS = {2, 3, 4, 5, 6, 8};
    private static final String[] RES_LABELS = {"0.5x", "0.75x", "1.0x", "1.25x", "1.5x", "2.0x"};
    private static final float[] SWIPE_VALS = {0.5f, 1.0f, 1.5f, 2.0f};
    private static final String[] SWIPE_LABELS = {"0.5x", "1.0x", "1.5x", "2.0x"};

    private final GameActivity act;
    private final float dp;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private final LinearLayout sheet;
    private final LinearLayout tabBar;
    private final ScrollView scroll;
    private final LinearLayout body;
    private View handle;

    private boolean open;
    private int tab = TAB_PERF;
    private TextView liveFpsText;
    private TextView thermalText;
    private TextView fgStatusText;
    private Button pauseBtn;

    private final Runnable liveTick = new Runnable() {
        @Override public void run() {
            if (!open) return;
            refreshLiveStats();
            ui.postDelayed(this, 500);
        }
    };

    InGameSidePanel(GameActivity a) {
        super(a);
        this.act = a;
        this.dp = a.getResources().getDisplayMetrics().density;

        setBackgroundColor(COL_SCRIM);
        setVisibility(View.GONE);
        setClickable(true);
        setOnClickListener(v -> close());

        int screenW = a.getResources().getDisplayMetrics().widthPixels;
        int sheetW = Math.min(px(360), Math.round(screenW * 0.88f));

        sheet = new LinearLayout(a);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setClickable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(COL_SHEET);
        bg.setStroke(px(1), COL_STROKE);
        sheet.setBackground(bg);

        LayoutParams slp = new LayoutParams(sheetW, LayoutParams.MATCH_PARENT);
        slp.gravity = Gravity.END;
        addView(sheet, slp);

        // Header bar
        LinearLayout hdr = new LinearLayout(a);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setPadding(px(14), px(12), px(10), px(8));
        TextView title = new TextView(a);
        title.setText("IN-GAME MENU");
        title.setTextColor(COL_GOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLetterSpacing(0.14f);
        hdr.addView(title, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        Button closeBtn = new Button(a);
        closeBtn.setText("✕");
        closeBtn.setTextColor(COL_TEXT);
        closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        closeBtn.setPadding(px(10), px(4), px(10), px(4));
        closeBtn.setMinWidth(0);
        closeBtn.setMinHeight(0);
        closeBtn.setBackground(roundRect(COL_BTN, COL_STROKE, 6));
        closeBtn.setOnClickListener(v -> close());
        hdr.addView(closeBtn, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        sheet.addView(hdr, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // Tab bar
        tabBar = new LinearLayout(a);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBar.setPadding(px(8), px(0), px(8), px(8));
        sheet.addView(tabBar, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // Scrollable tab content
        scroll = new ScrollView(a);
        scroll.setFillViewport(true);
        body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(px(14), px(4), px(14), px(22));
        scroll.addView(body, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        sheet.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
    }

    void attach(FrameLayout root) {
        root.addView(this, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        // Subtle right-edge grab/swipe handle
        FrameLayout hWrap = new FrameLayout(act);
        View pill = new View(act);
        GradientDrawable pd = new GradientDrawable();
        pd.setColor(0x88D9A14A);
        pd.setCornerRadius(px(3));
        pill.setBackground(pd);
        LayoutParams plp = new LayoutParams(px(4), px(46));
        plp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        plp.rightMargin = px(3);
        hWrap.addView(pill, plp);

        final float[] downX = new float[1];
        hWrap.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                downX[0] = e.getRawX();
                return true;
            }
            if (e.getAction() == MotionEvent.ACTION_MOVE) {
                if (downX[0] - e.getRawX() > px(18)) {
                    open(false);
                    return true;
                }
            }
            if (e.getAction() == MotionEvent.ACTION_UP) {
                if (Math.abs(downX[0] - e.getRawX()) < px(14)) open(false);
                return true;
            }
            return true;
        });

        LayoutParams hlp = new LayoutParams(px(22), px(96));
        hlp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        root.addView(hWrap, hlp);
        handle = hWrap;
    }

    boolean isOpen() { return open; }

    void toggle(boolean fromPad) {
        if (open) close(); else open(fromPad);
    }

    void open(boolean fromPad) {
        if (open) return;
        open = true;
        act.releaseInputForPanel();
        if (handle != null) handle.setVisibility(View.GONE);
        setVisibility(View.VISIBLE);
        bringToFront();
        rebuildTab();
        sheet.setTranslationX(px(360));
        sheet.animate().translationX(0f).setDuration(180).start();
        ui.removeCallbacks(liveTick);
        ui.post(liveTick);
        if (fromPad) post(this::focusFirst);
    }

    void close() {
        if (!open) return;
        open = false;
        ui.removeCallbacks(liveTick);
        sheet.animate().translationX(px(360)).setDuration(150).withEndAction(() -> {
            if (!open) {
                setVisibility(View.GONE);
                if (handle != null) handle.setVisibility(View.VISIBLE);
            }
        }).start();
    }

    boolean onGamepadKey(KeyEvent e) {
        if (!open) return false;
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (k == KeyEvent.KEYCODE_BACK) return false;
        if (!down) return true;
        int[] cb = PadPanel.confirmBack(Prefs.padMap(act, titleId()), 0);
        int role = PadPanel.role(cb, k);
        if (role == -1 || k == KeyEvent.KEYCODE_BUTTON_B) {
            close();
            return true;
        }
        if (k == KeyEvent.KEYCODE_BUTTON_L1) {
            selectTab(PadPanel.tab(tab, -1, TABS.length));
            return true;
        }
        if (k == KeyEvent.KEYCODE_BUTTON_R1) {
            selectTab(PadPanel.tab(tab, 1, TABS.length));
            return true;
        }
        if (role == 1 || k == KeyEvent.KEYCODE_BUTTON_A) {
            View f = findFocus();
            if (f != null && f.isClickable()) f.performClick();
            return true;
        }
        if (k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN
                || k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) {
            int dir = k == KeyEvent.KEYCODE_DPAD_UP ? View.FOCUS_UP
                    : k == KeyEvent.KEYCODE_DPAD_DOWN ? View.FOCUS_DOWN
                    : k == KeyEvent.KEYCODE_DPAD_LEFT ? View.FOCUS_LEFT : View.FOCUS_RIGHT;
            View f = findFocus();
            View next = f != null ? f.focusSearch(dir) : null;
            if (next != null && isDescendant(next, sheet)) next.requestFocus();
            else focusFirst();
            return true;
        }
        return true;
    }

    private static boolean isDescendant(View child, View parent) {
        View cur = child;
        while (cur != null) {
            if (cur == parent) return true;
            cur = cur.getParent() instanceof View ? (View) cur.getParent() : null;
        }
        return false;
    }

    private void focusFirst() {
        for (int i = 0; i < body.getChildCount(); i++) {
            View v = body.getChildAt(i);
            if (v.isFocusable() && v.getVisibility() == View.VISIBLE) {
                v.requestFocus();
                return;
            }
        }
    }

    private void selectTab(int idx) {
        if (tab == idx) return;
        tab = idx;
        rebuildTab();
        scroll.scrollTo(0, 0);
    }

    private String titleId() { return act.gameTitleId(); }

    private void rebuildTab() {
        tabBar.removeAllViews();
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            Button b = new Button(act);
            b.setText(TABS[i]);
            b.setAllCaps(true);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            b.setTypeface(Typeface.DEFAULT_BOLD);
            b.setPadding(px(2), px(6), px(2), px(6));
            b.setMinWidth(0);
            b.setMinHeight(0);
            boolean on = i == tab;
            b.setTextColor(on ? COL_GOLD : COL_SUBTEXT);
            b.setBackground(roundRect(on ? COL_TAB_ON : COL_BTN, on ? COL_GOLD : COL_STROKE, 6));
            b.setOnClickListener(v -> selectTab(idx));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = px(4);
            tabBar.addView(b, lp);
        }

        body.removeAllViews();
        liveFpsText = null;
        thermalText = null;
        fgStatusText = null;
        pauseBtn = null;

        if (tab == TAB_PERF) buildPerfTab();
        else if (tab == TAB_SHADERS) buildShadersTab();
        else if (tab == TAB_CHEATS) buildCheatsTab();
        else if (tab == TAB_MODS) buildModsTab();
        else buildControlsTab();
    }

    // ==================== TAB 0: PERFORMANCE ====================
    private void buildPerfTab() {
        String id = titleId();

        liveFpsText = addNote("FPS: --");
        liveFpsText.setTextColor(COL_OK);
        liveFpsText.setTypeface(Typeface.DEFAULT_BOLD);
        thermalText = addNote("");
        thermalText.setVisibility(View.GONE);
        refreshLiveStats();

        addHeading("SESSION");
        LinearLayout actions1 = new LinearLayout(act);
        actions1.setOrientation(LinearLayout.HORIZONTAL);
        pauseBtn = makeActionBtn(act.isPaused() ? "Resume" : "Pause", COL_BTN, COL_STROKE, v -> {
            act.togglePause();
            pauseBtn.setText(act.isPaused() ? "Resume" : "Pause");
        });
        Button shotBtn = makeActionBtn("Screenshot", COL_BTN, COL_STROKE, v -> {
            close();
            ui.postDelayed(act::takeScreenshot, 220);
        });
        Button bkpBtn = makeActionBtn("Backup Save", COL_BTN, COL_STROKE, v -> backupSaveInGame());
        actions1.addView(pauseBtn, weightLp(0));
        actions1.addView(shotBtn, weightLp(px(5)));
        actions1.addView(bkpBtn, weightLp(px(5)));
        body.addView(actions1, topLp(px(4)));

        Button exitBtn = makeActionBtn("Exit Game", COL_CRIMSON, COL_GOLD, v -> {
            close();
            act.exitGame();
        });
        body.addView(exitBtn, topLp(px(6)));

        // Console Mode (Docked / Handheld)
        if (ScreenMode.fixed(id) == null) {
            addHeading("CONSOLE MODE (LIVE)");
            RadioGroup rg = new RadioGroup(act);
            int curMode = ScreenMode.mode(act, id);
            for (int i = 0; i < 2; i++) {
                RadioButton rb = makeRadio(ScreenMode.NAMES[i]);
                rb.setId(5100 + i);
                if (i == curMode) rb.setChecked(true);
                rg.addView(rb);
            }
            rg.setOnCheckedChangeListener((g, checkedId) -> {
                int m = checkedId - 5100;
                if (m < 0 || m > 1) return;
                ScreenMode.set(act, id, m);
                if (!Native.graphicsModeSet(-1, 1 - m)) {
                    Toast.makeText(act, "Console mode saved (applies on next launch)", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(act, "Switched to " + ScreenMode.SHORT[m] + " mode", Toast.LENGTH_SHORT).show();
                }
            });
            body.addView(rg);
        }

        // Frame Rate Cap
        addHeading("FRAME RATE CAP");
        RadioGroup capGroup = new RadioGroup(act);
        if (Prefs.limited(id)) {
            int[] choices = FrameRateCaps.menu();
            int[] allowed = Prefs.paceOffered(act, id);
            int cur = Prefs.paceCap(act, id);
            int hz = Prefs.displayMaxHz(act);
            for (int i = 0; i < choices.length; i++) {
                RadioButton rb = makeRadio(Prefs.paceLabel(choices[i]));
                rb.setId(5200 + i);
                boolean ok = FrameRateCaps.contains(allowed, choices[i]);
                rb.setEnabled(ok);
                if (!ok) rb.setAlpha(0.4f);
                if (choices[i] == cur) rb.setChecked(true);
                capGroup.addView(rb);
            }
            capGroup.setOnCheckedChangeListener((g, checkedId) -> {
                int idx = checkedId - 5200;
                if (idx < 0 || idx >= choices.length) return;
                int v = choices[idx];
                Prefs.fpsCap(act, id, v);
                boolean startedOwned = act.gameOwnedAtStart();
                boolean restart = act.fpsRestartRequired(v);
                if (v != FrameRateCaps.GAME_OWNED && !startedOwned && !restart) {
                    Native.fpsLimitSet(FrameRateCaps.limitRate(v, hz));
                    Profile p = Profile.of(id);
                    if (p != null && p.usesFpsModeTarget()) {
                        Native.fpsCapSet(p.fpsModeTarget(FrameRateCaps.onScreen(v, hz)));
                    }
                    Toast.makeText(act, "FPS cap: " + Prefs.paceLabel(v), Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(act, "FPS cap saved (applies on next launch)", Toast.LENGTH_SHORT).show();
                }
            });
            body.addView(capGroup);
            String note = Prefs.screenNote(act, id);
            addNote((note != null ? note + " " : "") + "Switching to/from Game owned applies on next launch.");
        } else {
            int live = -1;
            try { live = Integer.parseInt(Native.fpsCapStatus().split(" ")[0]); } catch (Exception ignored) {}
            int cur = live >= 0 ? live : Prefs.fpsCap(act, id);
            if (Prefs.ownRate(act, id)) cur = 0;
            int[] choices = FrameRateCaps.targetMenu();
            int[] allowed = Prefs.offeredCaps(act, id, GameActivity.liveRates());
            for (int i = 0; i < choices.length; i++) {
                int v = choices[i];
                RadioButton rb = makeRadio(v == 0 ? "Game owned" : v + " fps");
                rb.setId(5300 + i);
                boolean ok = FrameRateCaps.contains(allowed, v);
                rb.setEnabled(ok);
                if (!ok) rb.setAlpha(0.4f);
                if (v == cur || (v == 0 && cur < 0)) rb.setChecked(true);
                capGroup.addView(rb);
            }
            capGroup.setOnCheckedChangeListener((g, checkedId) -> {
                int idx = checkedId - 5300;
                if (idx < 0 || idx >= choices.length) return;
                int v = choices[idx];
                Prefs.fpsCap(act, id, v);
                Native.fpsCapSet(v);
                Toast.makeText(act, "FPS cap: " + (v == 0 ? "Game owned" : v + " fps"), Toast.LENGTH_SHORT).show();
            });
            body.addView(capGroup);
        }

        // Frame Generation (LSFG)
        addHeading("FRAME GENERATION (LSFG)");
        if (!BuildConfig.NX_LSFG) {
            addNote("LSFG is disabled in this APK build.");
        } else {
            CheckBox fgOn = makeCheck("Enable Frame Generation (live)", Lsfg.on(act));
            fgOn.setOnCheckedChangeListener((b, on) -> {
                Prefs.of(act).edit().putBoolean("lsfg", on).commit();
                Lsfg.push(act);
                rebuildTab();
            });
            body.addView(fgOn);
            fgStatusText = addNote("");
            if (Lsfg.on(act)) {
                addNote("Target FPS");
                LinearLayout tRow = new LinearLayout(act);
                tRow.setOrientation(LinearLayout.HORIZONTAL);
                String[] tLabels = {"Fixed", "60", "90", "120"};
                int curT = Lsfg.target(act);
                for (int i = 0; i < Lsfg.TARGETS.length; i++) {
                    final int tv = Lsfg.TARGETS[i];
                    boolean sel = tv == curT;
                    Button tb = makeActionBtn(tLabels[i], sel ? COL_TAB_ON : COL_BTN, sel ? COL_GOLD : COL_STROKE, v -> {
                        Prefs.of(act).edit().putInt("lsfg_target", tv).commit();
                        Lsfg.push(act);
                        rebuildTab();
                    });
                    tb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
                    tRow.addView(tb, weightLp(i == 0 ? 0 : px(4)));
                }
                body.addView(tRow, topLp(px(3)));

                if (curT == 0) {
                    addNote("Multiplier");
                    LinearLayout mRow = new LinearLayout(act);
                    mRow.setOrientation(LinearLayout.HORIZONTAL);
                    int curM = Lsfg.multiplier(act);
                    for (int i = 0; i < Lsfg.MULTS.length; i++) {
                        final int mv = Lsfg.MULTS[i];
                        boolean sel = mv == curM;
                        Button mb = makeActionBtn(mv + "x", sel ? COL_TAB_ON : COL_BTN, sel ? COL_GOLD : COL_STROKE, v -> {
                            Prefs.of(act).edit().putInt("lsfg_mult", mv).commit();
                            Lsfg.push(act);
                            rebuildTab();
                        });
                        mb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
                        mRow.addView(mb, weightLp(i == 0 ? 0 : px(4)));
                    }
                    body.addView(mRow, topLp(px(3)));
                }

                addNote("Flow Scale (lower = faster)");
                LinearLayout fRow = new LinearLayout(act);
                fRow.setOrientation(LinearLayout.HORIZONTAL);
                int curF = Lsfg.flow(act);
                for (int i = 0; i < Lsfg.FLOWS.length; i++) {
                    final int fv = Lsfg.FLOWS[i];
                    boolean sel = fv == curF;
                    Button fb = makeActionBtn(fv + "%", sel ? COL_TAB_ON : COL_BTN, sel ? COL_GOLD : COL_STROKE, v -> {
                        Prefs.of(act).edit().putInt("lsfg_flow", fv).commit();
                        Lsfg.push(act);
                        rebuildTab();
                    });
                    fb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
                    fRow.addView(fb, weightLp(i == 0 ? 0 : px(4)));
                }
                body.addView(fRow, topLp(px(3)));
            }
            refreshLiveStats();
        }

        // Performance Tuning
        addHeading("PERFORMANCE TUNING");
        CheckBox pinCb = makeCheck("Pin threads to fast CPU cores (live)", Prefs.pinThreads(act, id));
        pinCb.setOnCheckedChangeListener((b, on) -> {
            Prefs.pinThreads(act, id, on);
            if (on) Native.pinThreads(false); else Native.unpinThreads();
        });
        body.addView(pinCb);

        CheckBox ramCb = makeCheck("RAM Saver (file-backed textures, next launch)", Prefs.ramSaver(act, id));
        ramCb.setOnCheckedChangeListener((b, on) -> Prefs.ramSaver(act, id, on));
        body.addView(ramCb);

        CheckBox pauseBg = makeCheck("Pause automatically when backgrounded", Prefs.pauseOnReturn(act, id));
        pauseBg.setOnCheckedChangeListener((b, on) -> Prefs.pauseOnReturn(act, id, on));
        body.addView(pauseBg);
    }

    private void backupSaveInGame() {
        Toast.makeText(act, "Backing up save...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                File save = act.activeSaveDir();
                File backups = act.activeBackupsDir();
                String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(new Date());
                SaveStore.Backup b = SaveStore.backupRunning(save, backups, stamp);
                ui.post(() -> Toast.makeText(act, "Save backed up: " + b.name + " (" + b.files + " files)", Toast.LENGTH_LONG).show());
            } catch (Exception e) {
                ui.post(() -> Toast.makeText(act, "Backup failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void refreshLiveStats() {
        if (liveFpsText != null) {
            float[] fps = new float[6];
            if (Native.fps(fps)) {
                String gpu = fps[5] >= 0 ? String.format(Locale.US, " · GPU %.1f ms", fps[5]) : "";
                String fg = fps[3] == 1 ? String.format(Locale.US, " · Out %.0f FPS", fps[1]) : "";
                liveFpsText.setText(String.format(Locale.US, "Game %.1f FPS · %.1f ms%s%s", fps[0], fps[2], gpu, fg));
            } else {
                liveFpsText.setText(act.isPaused() ? "Paused" : "Running...");
            }
        }
        if (thermalText != null) {
            boolean hot = GameActivity.heldForHeat();
            thermalText.setVisibility(hot ? View.VISIBLE : View.GONE);
            if (hot) {
                thermalText.setText(Prefs.HEAT_TEXT);
                thermalText.setTextColor(COL_GOLD);
            }
        }
        if (fgStatusText != null) {
            String st = Native.frameGenStatus();
            if (st != null && !st.isEmpty()) {
                int sp = st.indexOf(' ');
                fgStatusText.setText("Status: " + (sp > 0 ? st.substring(sp + 1) : st));
            } else {
                fgStatusText.setText("Status: waiting for Lossless.dll");
            }
        }
    }

    // ==================== TAB 1: SHADERS & DISPLAY ====================
    private void buildShadersTab() {
        String id = titleId();

        addHeading("POST-PROCESS SHADER FILTER (LIVE)");
        RadioGroup crtGroup = new RadioGroup(act);
        int curCrt = CrtFilter.mode(act, id);
        for (int i = 0; i < CrtFilter.MODES.length; i++) {
            RadioButton rb = makeRadio(CrtFilter.MODES[i]);
            rb.setId(5400 + i);
            if (i == curCrt) rb.setChecked(true);
            crtGroup.addView(rb);
        }
        crtGroup.setOnCheckedChangeListener((g, checkedId) -> {
            int m = checkedId - 5400;
            if (m >= 0 && m < CrtFilter.MODES.length) CrtFilter.mode(act, id, m);
        });
        body.addView(crtGroup);

        addHeading("UPSCALER SHADER (LIVE)");
        RadioGroup upGroup = new RadioGroup(act);
        int curUp = GameUpscaler.mode(act, id);
        for (int i = 0; i < GameUpscaler.MODES.length; i++) {
            RadioButton rb = makeRadio(GameUpscaler.MODES[i]);
            rb.setId(5500 + i);
            if (i == curUp) rb.setChecked(true);
            upGroup.addView(rb);
        }
        upGroup.setOnCheckedChangeListener((g, checkedId) -> {
            int m = checkedId - 5500;
            if (m >= 0 && m < GameUpscaler.MODES.length) GameUpscaler.mode(act, id, m);
        });
        body.addView(upGroup);

        addHeading("UPSCALER SHARPNESS (LIVE)");
        RadioGroup shGroup = new RadioGroup(act);
        shGroup.setOrientation(LinearLayout.HORIZONTAL);
        int curSh = GameUpscaler.sharpIndex(GameUpscaler.sharp(act, id));
        for (int i = 0; i < GameUpscaler.SHARP_NAMES.length; i++) {
            RadioButton rb = makeRadio(GameUpscaler.SHARP_NAMES[i]);
            rb.setId(5600 + i);
            rb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            if (i == curSh) rb.setChecked(true);
            shGroup.addView(rb);
        }
        shGroup.setOnCheckedChangeListener((g, checkedId) -> {
            int idx = checkedId - 5600;
            if (idx >= 0 && idx < GameUpscaler.SHARPS.length) GameUpscaler.sharp(act, id, GameUpscaler.SHARPS[idx]);
        });
        body.addView(shGroup);

        // Picture Size & Placement
        addHeading("PICTURE SIZE & PLACEMENT (LIVE)");
        int curPic = Prefs.pictureSize(act, id);
        TextView picLbl = addNote("Picture Size: " + curPic + "%");
        SeekBar picSeek = new SeekBar(act);
        picSeek.setMax(PictureFit.steps());
        picSeek.setProgress(PictureFit.stepOfSize(curPic));
        picSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                int pct = PictureFit.sizeOfStep(progress);
                picLbl.setText("Picture Size: " + pct + "%");
                if (fromUser) {
                    Prefs.pictureSize(act, id, pct);
                    act.picture(Prefs.stretch(act, id), pct);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        body.addView(picSeek, topLp(px(2)));

        LinearLayout posRow = new LinearLayout(act);
        posRow.setOrientation(LinearLayout.HORIZONTAL);
        float curY = act.picturePosition();
        String[] posNames = {"Top", "Centre", "Bottom"};
        float[] posVals = {0f, 0.5f, 1f};
        for (int i = 0; i < 3; i++) {
            final float pv = posVals[i];
            boolean sel = Math.abs(curY - pv) < 0.15f;
            Button pb = makeActionBtn(posNames[i], sel ? COL_TAB_ON : COL_BTN, sel ? COL_GOLD : COL_STROKE, v -> {
                act.setPicturePosition(pv);
                rebuildTab();
            });
            posRow.addView(pb, weightLp(i == 0 ? 0 : px(4)));
        }
        body.addView(posRow, topLp(px(4)));

        CheckBox stretch = makeCheck("Stretch to fill screen (live)", Prefs.stretch(act, id));
        stretch.setOnCheckedChangeListener((b, on) -> {
            Prefs.stretch(act, id, on);
            act.picture(on, Prefs.pictureSize(act, id));
        });
        body.addView(stretch);

        CheckBox asyncPso = makeCheck("Background shader pipelines (next launch)", Prefs.psoAsync(act, id));
        asyncPso.setOnCheckedChangeListener((b, on) -> Prefs.psoAsync(act, id, on));
        body.addView(asyncPso);

        addHeading("RESOLUTION SCALE (NEXT LAUNCH)");
        LinearLayout resRow = new LinearLayout(act);
        resRow.setOrientation(LinearLayout.HORIZONTAL);
        int curQ = ResScale.quarters(act, id);
        for (int i = 0; i < RES_QUARTERS.length; i++) {
            final int q = RES_QUARTERS[i];
            boolean sel = q == curQ;
            Button rb = makeActionBtn(RES_LABELS[i], sel ? COL_TAB_ON : COL_BTN, sel ? COL_GOLD : COL_STROKE, v -> {
                ResScale.set(act, id, q);
                Toast.makeText(act, "Resolution scale set to " + (q * 25) + "% (applies next launch)", Toast.LENGTH_SHORT).show();
                rebuildTab();
            });
            rb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            resRow.addView(rb, weightLp(i == 0 ? 0 : px(3)));
        }
        body.addView(resRow, topLp(px(4)));

        // Overlay Telemetry Customization
        addHeading("PERFORMANCE OVERLAY (LIVE)");
        CheckBox overlay = makeCheck("Show performance overlay", Prefs.overlay(act));
        overlay.setOnCheckedChangeListener((b, on) -> {
            Prefs.overlay(act, on);
            rebuildTab();
        });
        body.addView(overlay);
        if (Prefs.overlay(act)) {
            for (String[] item : Overlay.ITEMS) {
                final String key = item[0];
                CheckBox icb = makeCheck("  " + item[1], Prefs.overlayItem(act, key));
                icb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                icb.setOnCheckedChangeListener((b, on) -> Prefs.overlayItem(act, key, on));
                body.addView(icb);
            }
        }
    }

    // ==================== TAB 2: CHEATS ====================
    private void buildCheatsTab() {
        String id = titleId();
        boolean master = Prefs.cheats(act, id);

        CheckBox masterCb = makeCheck("Enable Cheats (master switch)", master);
        masterCb.setOnCheckedChangeListener((b, on) -> {
            Prefs.cheats(act, id, on);
            Toast.makeText(act, on ? "Cheats enabled (restart game to load cheats)" : "Cheats disabled (next launch)", Toast.LENGTH_SHORT).show();
        });
        body.addView(masterCb);

        List<Cheats.Entry> list = act.cheats();
        if (list == null || list.isEmpty()) {
            addNote(master
                    ? "No cheats loaded for this game build. Import a cheat .txt or .zip in the launcher's MODS tab, then relaunch."
                    : "Turn on Enable Cheats and import a cheat file in the launcher's MODS tab, then relaunch.");
            return;
        }

        Map<String, String> liveState = new HashMap<>();
        String statusStr = Native.cheatStatus();
        if (statusStr != null) {
            for (String line : statusStr.split("\n")) {
                String[] parts = line.split("\t");
                if (parts.length >= 2) liveState.put(parts[0], parts[1] + (parts.length >= 4 && !parts[3].isEmpty() ? " (" + parts[3] + ")" : ""));
            }
        }

        Button reloadBtn = makeActionBtn("Reload Cheats Live", COL_BTN, COL_STROKE, v -> {
            int n = Native.cheatsReload();
            Toast.makeText(act, n >= 0 ? "Reloaded " + n + " cheats" : "Reload unavailable", Toast.LENGTH_SHORT).show();
            rebuildTab();
        });
        body.addView(reloadBtn, topLp(px(4)));

        Set<String> onSet = Prefs.cheatsOn(act, id);
        String lastSec = null;
        for (Cheats.Entry e : list) {
            if (e.section != null && !e.section.isEmpty() && !e.section.equals(lastSec)) {
                lastSec = e.section;
                addHeading(e.section.toUpperCase(Locale.ROOT));
            }
            if (!e.toggles()) {
                addNote(e.name + (e.master ? " [Master]" : ""));
                continue;
            }
            String st = liveState.get(e.key);
            boolean checked = st != null ? st.startsWith("on") : onSet.contains(e.key);
            String label = e.name + (st != null && (st.startsWith("refused") || st.startsWith("unsupported")) ? " [" + st + "]" : "");
            CheckBox cb = makeCheck(label, checked);
            cb.setOnCheckedChangeListener((btn, isOn) -> {
                Prefs.cheatOn(act, id, e.key, isOn);
                int res = Native.cheatSet(e.key, isOn);
                if (res < 0) Toast.makeText(act, "Saved (applies on next launch)", Toast.LENGTH_SHORT).show();
            });
            body.addView(cb);
        }
    }

    // ==================== TAB 3: MODS ====================
    private void buildModsTab() {
        String id = titleId();
        Game g = act.game();
        File gameFile = g != null && g.gameDir != null ? new File(g.gameDir) : null;
        File home = ModRuntime.home(act, id, gameFile, null);
        File modsRoot = home != null ? ModRuntime.modsRoot(home) : null;
        List<ModStore.Mod> mods = ModRuntime.mods(home, id);

        if (mods.isEmpty()) {
            addNote("No mods installed yet. Add Atmosphere / RomFS / Code mod .zip files in the launcher's MODS tab.");
            return;
        }

        addNote("Toggle mods below. Changes take effect on the next game launch (Code Mods require Build with Mods in the launcher).");
        for (ModStore.Mod m : mods) {
            String badge = m.hasCode() ? " [Code Mod]" : (m.hasRomfs() ? " [RomFS]" : (m.hasCheats() ? " [Cheats]" : ""));
            CheckBox cb = makeCheck(m.name + badge, m.enabled);
            cb.setOnCheckedChangeListener((btn, isOn) -> {
                if (modsRoot == null) return;
                try {
                    ModStore.setEnabled(modsRoot, id, m.dir.getName(), isOn);
                    Toast.makeText(act, m.name + (isOn ? " enabled" : " disabled") + " (next launch)", Toast.LENGTH_SHORT).show();
                } catch (IOException ex) {
                    Toast.makeText(act, "Could not update mod: " + ex.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
            body.addView(cb);
        }
    }

    // ==================== TAB 4: CONTROLS ====================
    private void buildControlsTab() {
        String id = titleId();
        SharedPreferences tp = Prefs.open(act, "touch_controls");

        Button editLayout = makeActionBtn("Edit On-Screen Layout (Drag, Resize, Hide, Colors)", COL_CRIMSON, COL_GOLD, v -> {
            close();
            ui.postDelayed(act::editTouchLayout, 200);
        });
        body.addView(editLayout, topLp(px(4)));

        addHeading("ON-SCREEN CONTROLS (LIVE)");
        RadioGroup tmGroup = new RadioGroup(act);
        tmGroup.setOrientation(LinearLayout.HORIZONTAL);
        int curTm = TouchControls.mode(act, id);
        for (int i = 0; i < TouchControls.MODE_NAMES.length; i++) {
            RadioButton rb = makeRadio(TouchControls.MODE_NAMES[i]);
            rb.setId(5700 + i);
            if (i == curTm) rb.setChecked(true);
            tmGroup.addView(rb);
        }
        tmGroup.setOnCheckedChangeListener((g, checkedId) -> {
            int m = checkedId - 5700;
            if (m >= 0 && m < TouchControls.MODE_NAMES.length) act.setTouchMode(m);
        });
        body.addView(tmGroup);

        // Live Opacity & Size sliders
        float curOp = tp.getFloat(ControllerSettings.gameKey("opacity", id), ControllerSettings.OPACITY);
        int opPct = Math.max(10, Math.min(100, Math.round(curOp * 100)));
        TextView opLbl = addNote("Touch Opacity: " + opPct + "%");
        SeekBar opSeek = new SeekBar(act);
        opSeek.setMax(90);
        opSeek.setProgress(opPct - 10);
        opSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                int p = progress + 10;
                opLbl.setText("Touch Opacity: " + p + "%");
                if (fromUser) {
                    tp.edit().putFloat(ControllerSettings.gameKey("opacity", id), p / 100f).commit();
                    act.refreshTouchControls();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        body.addView(opSeek);

        float curSc = tp.getFloat(ControllerSettings.gameKey("scale", id), ControllerSettings.SIZE);
        int scPct = Math.max(60, Math.min(150, Math.round(curSc * 100)));
        TextView scLbl = addNote("Button Size: " + scPct + "%");
        SeekBar scSeek = new SeekBar(act);
        scSeek.setMax(90);
        scSeek.setProgress(scPct - 60);
        scSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                int p = progress + 60;
                scLbl.setText("Button Size: " + p + "%");
                if (fromUser) {
                    tp.edit().putFloat(ControllerSettings.gameKey("scale", id), p / 100f).commit();
                    act.refreshTouchControls();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        body.addView(scSeek);

        // Auto-hide after idle
        addNote("Auto-Hide After No Touch");
        LinearLayout ahRow = new LinearLayout(act);
        ahRow.setOrientation(LinearLayout.HORIZONTAL);
        int curAh = tp.getInt(ControllerSettings.gameKey("hide_after", id), ControllerSettings.HIDE_AFTER);
        for (int i = 0; i < AutoHide.AFTER.length; i++) {
            final int sec = AutoHide.AFTER[i];
            boolean sel = sec == curAh;
            Button ab = makeActionBtn(sec == 0 ? "Off" : sec + "s", sel ? COL_TAB_ON : COL_BTN, sel ? COL_GOLD : COL_STROKE, v -> {
                tp.edit().putInt(ControllerSettings.gameKey("hide_after", id), sec).commit();
                act.refreshTouchControls();
                rebuildTab();
            });
            ab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            ahRow.addView(ab, weightLp(i == 0 ? 0 : px(4)));
        }
        body.addView(ahRow, topLp(px(3)));

        // Left & Right Stick modes
        addNote("Left Stick Mode");
        LinearLayout lsRow = new LinearLayout(act);
        lsRow.setOrientation(LinearLayout.HORIZONTAL);
        String curLs = tp.getString(ControllerSettings.gameKey("stick_l", id), TouchControls.stickMode(act, false));
        String[] lsKeys = {"fixed", "floating", "hidden"};
        String[] lsNames = {"Fixed", "Floating", "Hidden"};
        for (int i = 0; i < lsKeys.length; i++) {
            final String k = lsKeys[i];
            boolean sel = k.equals(curLs);
            Button lb = makeActionBtn(lsNames[i], sel ? COL_TAB_ON : COL_BTN, sel ? COL_GOLD : COL_STROKE, v -> {
                tp.edit().putString(ControllerSettings.gameKey("stick_l", id), k).commit();
                TouchControls.stickMode(act, false, k);
                act.refreshTouchControls();
                rebuildTab();
            });
            lsRow.addView(lb, weightLp(i == 0 ? 0 : px(4)));
        }
        body.addView(lsRow, topLp(px(3)));

        addNote("Right Stick Mode");
        LinearLayout rsRow = new LinearLayout(act);
        rsRow.setOrientation(LinearLayout.HORIZONTAL);
        String curRs = tp.getString(ControllerSettings.gameKey("stick_r", id), TouchControls.stickMode(act, true));
        String[] rsKeys = {"fixed", "floating", "swipe", "hidden"};
        String[] rsNames = {"Fixed", "Float", "Swipe", "Hide"};
        for (int i = 0; i < rsKeys.length; i++) {
            final String k = rsKeys[i];
            boolean sel = k.equals(curRs);
            Button rb = makeActionBtn(rsNames[i], sel ? COL_TAB_ON : COL_BTN, sel ? COL_GOLD : COL_STROKE, v -> {
                tp.edit().putString(ControllerSettings.gameKey("stick_r", id), k).commit();
                TouchControls.stickMode(act, true, k);
                act.refreshTouchControls();
                rebuildTab();
            });
            rb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            rsRow.addView(rb, weightLp(i == 0 ? 0 : px(3)));
        }
        body.addView(rsRow, topLp(px(3)));

        if ("swipe".equals(curRs)) {
            addNote("Swipe Sensitivity");
            LinearLayout swRow = new LinearLayout(act);
            swRow.setOrientation(LinearLayout.HORIZONTAL);
            float curSw = tp.getFloat(ControllerSettings.gameKey("swipe", id), ControllerSettings.SWIPE);
            for (int i = 0; i < SWIPE_VALS.length; i++) {
                final float sv = SWIPE_VALS[i];
                boolean sel = Math.abs(curSw - sv) < 0.1f;
                Button sb = makeActionBtn(SWIPE_LABELS[i], sel ? COL_TAB_ON : COL_BTN, sel ? COL_GOLD : COL_STROKE, v -> {
                    tp.edit().putFloat(ControllerSettings.gameKey("swipe", id), sv).commit();
                    act.refreshTouchControls();
                    rebuildTab();
                });
                swRow.addView(sb, weightLp(i == 0 ? 0 : px(4)));
            }
            body.addView(swRow, topLp(px(3)));
        }

        // Touch behavior toggles
        addTouchCheck(tp, id, "haptics", ControllerSettings.HAPTICS, "Vibrate on button press");
        addTouchCheck(tp, id, "fit", ControllerSettings.FIT, "Fit controls to screen");
        addTouchCheck(tp, id, "button", ControllerSettings.BUTTON, "Show quick hide/show button");
        addTouchCheck(tp, id, "beside", ControllerSettings.BESIDE, "Touch beside buttons -> touchscreen");
        CheckBox gridCb = makeCheck("Snap to grid in layout editor", tp.getBoolean("grid", ControllerSettings.GRID));
        gridCb.setOnCheckedChangeListener((b, on) -> {
            tp.edit().putBoolean("grid", on).commit();
            act.refreshTouchControls();
        });
        body.addView(gridCb);

        addHeading("GAMEPAD & SHORTCUTS");
        CheckBox rumble = makeCheck("Controller rumble", Prefs.rumble(act, id));
        rumble.setOnCheckedChangeListener((b, on) -> Prefs.rumble(act, id, on));
        body.addView(rumble);

        addNote("Motion sensitivity (live)");
        LinearLayout mRow = new LinearLayout(act);
        mRow.setOrientation(LinearLayout.HORIZONTAL);
        int curSens = Prefs.motionSens(act, id);
        int[] picks = {2, 4, 6, 7, 9};
        for (int i = 0; i < picks.length; i++) {
            final int pIdx = picks[i];
            boolean sel = pIdx == curSens;
            Button mb = makeActionBtn(Prefs.MOTION_NAMES[pIdx], sel ? COL_TAB_ON : COL_BTN, sel ? COL_GOLD : COL_STROKE, v -> {
                Prefs.motionSens(act, id, pIdx);
                Native.motionSens(Prefs.motionFactor(act, id));
                rebuildTab();
            });
            mb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            mRow.addView(mb, weightLp(i == 0 ? 0 : px(3)));
        }
        body.addView(mRow, topLp(px(4)));

        addNote("Panel Controller Shortcut");
        LinearLayout scRow = new LinearLayout(act);
        scRow.setOrientation(LinearLayout.HORIZONTAL);
        int curScMode = Prefs.panelPad(act);
        String[] scShort = {"Both", "Home", "− & +", "Off"};
        for (int i = 0; i < scShort.length; i++) {
            final int sm = i;
            boolean sel = sm == curScMode;
            Button sb = makeActionBtn(scShort[i], sel ? COL_TAB_ON : COL_BTN, sel ? COL_GOLD : COL_STROKE, v -> {
                Prefs.panelPad(act, sm);
                act.refreshPanelCombo();
                rebuildTab();
            });
            sb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            scRow.addView(sb, weightLp(i == 0 ? 0 : px(3)));
        }
        body.addView(scRow, topLp(px(3)));

        addNote("Gamepad Face Buttons (next launch)");
        String curMap = Prefs.padMap(act, id);
        LinearLayout pRow = new LinearLayout(act);
        pRow.setOrientation(LinearLayout.HORIZONTAL);
        boolean isNin = curMap == null || curMap.isEmpty();
        boolean isXbox = Prefs.PEANUTS_PAD_MAP.equals(curMap);
        boolean isAb = "BUTTON_A=A,BUTTON_B=B".equals(curMap);
        pRow.addView(makeActionBtn("Nintendo", isNin ? COL_TAB_ON : COL_BTN, isNin ? COL_GOLD : COL_STROKE, v -> {
            Prefs.padMap(act, id, "");
            rebuildTab();
        }), weightLp(0));
        pRow.addView(makeActionBtn("Xbox / PS", isXbox ? COL_TAB_ON : COL_BTN, isXbox ? COL_GOLD : COL_STROKE, v -> {
            Prefs.padMap(act, id, Prefs.PEANUTS_PAD_MAP);
            rebuildTab();
        }), weightLp(px(4)));
        pRow.addView(makeActionBtn("Swap A/B", isAb ? COL_TAB_ON : COL_BTN, isAb ? COL_GOLD : COL_STROKE, v -> {
            Prefs.padMap(act, id, "BUTTON_A=A,BUTTON_B=B");
            rebuildTab();
        }), weightLp(px(4)));
        body.addView(pRow, topLp(px(4)));
    }

    private void addTouchCheck(SharedPreferences tp, String id, String key, boolean def, String label) {
        String k = ControllerSettings.gameKey(key, id);
        boolean cur = tp.contains(k) ? tp.getBoolean(k, def) : tp.getBoolean(key, def);
        CheckBox cb = makeCheck(label, cur);
        cb.setOnCheckedChangeListener((b, on) -> {
            tp.edit().putBoolean(k, on).commit();
            act.refreshTouchControls();
        });
        body.addView(cb);
    }

    // ==================== UI HELPERS ====================
    private void addHeading(String text) {
        TextView tv = new TextView(act);
        tv.setText(text);
        tv.setTextColor(COL_GOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLetterSpacing(0.10f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = px(12);
        lp.bottomMargin = px(4);
        body.addView(tv, lp);
    }

    private TextView addNote(String text) {
        TextView tv = new TextView(act);
        tv.setText(text);
        tv.setTextColor(COL_SUBTEXT);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = px(4);
        body.addView(tv, lp);
        return tv;
    }

    private RadioButton makeRadio(String text) {
        RadioButton rb = new RadioButton(act);
        rb.setText(text);
        rb.setTextColor(COL_TEXT);
        rb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        rb.setButtonTintList(ColorStateList.valueOf(COL_GOLD));
        rb.setPadding(px(4), px(4), px(4), px(4));
        return rb;
    }

    private CheckBox makeCheck(String text, boolean checked) {
        CheckBox cb = new CheckBox(act);
        cb.setText(text);
        cb.setTextColor(COL_TEXT);
        cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        cb.setButtonTintList(ColorStateList.valueOf(COL_GOLD));
        cb.setChecked(checked);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = px(2);
        cb.setLayoutParams(lp);
        return cb;
    }

    private Button makeActionBtn(String label, int fill, int stroke, OnClickListener click) {
        Button b = new Button(act);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(COL_TEXT);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setPadding(px(6), px(8), px(6), px(8));
        b.setMinWidth(0);
        b.setMinHeight(0);
        b.setBackground(roundRect(fill, stroke, 7));
        b.setOnClickListener(click);
        return b;
    }

    private GradientDrawable roundRect(int fill, int stroke, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setStroke(px(1), stroke);
        d.setCornerRadius(px(radiusDp));
        return d;
    }

    private LinearLayout.LayoutParams topLp(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = top;
        return lp;
    }

    private LinearLayout.LayoutParams weightLp(int left) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = left;
        return lp;
    }

    private int px(int d) { return Math.round(d * dp); }
}
