package dev.nxnative.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import dev.peanuts.PeanutsPrefs;
import dev.peanuts.build.BuildListener;
import dev.peanuts.build.BuildLogProvider;
import dev.peanuts.build.BuildLogShare;
import dev.peanuts.build.BuildPipeline;
import dev.peanuts.build.BuildRequest;
import dev.peanuts.build.ImporterPort;
import dev.peanuts.touch.ControllerSettings;
import android.app.Dialog;
import android.widget.EditText;
import android.widget.FrameLayout;
import dev.peanuts.touch.AutoHide;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import dev.peanuts.build.ModBuild;
import dev.peanuts.build.ModBuildPipeline;
import dev.peanuts.build.ModBuildRequest;
import dev.peanuts.build.ModdedBuild;
import dev.peanuts.mods.ModImporter;
import dev.peanuts.mods.ModRuntime;
import dev.peanuts.mods.ModStore;
import java.io.ByteArrayOutputStream;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Standalone Native Android Switch 1 Launcher Template.
 * Includes full Graphics, Touch/Gamepad Controls, GPU Driver, and Game Data Setup options,
 * while keeping ADB troubleshooting hooks (handleAdbIntent / AdbControl / nxrun / SelftestActivity)
 * intact silently under the hood.
 */
public class MainActivity extends Activity {
    private static final String GAME_TITLE_ID = "0000000000000000";
    private static final String GAME_TITLE = "STANDALONE GAME";
    private static final String GAME_SUBTITLE = "SWITCH EDITION";
    private static final String GAME_NAME = "Standalone Game";
    private static final String PREF_SHELL = "standalone_shell";
    private static final String KEY_AUTO_LAUNCH = "auto_launch";

    private static final int REQ_KEYS = 101;
    private static final int REQ_BASE = 102;
    private static final int REQ_UPDATE = 103;
    private static final int REQ_DRIVER = 104;
    private static final int REQ_FIRMWARE = 105;
    private static final int REQ_DLCS = 106;
    private static final int REQ_CHEAT = 107;
    private static final int REQ_MOD = 108;
    private static final int REQ_LSFG_DLL = 109;
    private static final int REQ_SAVE_EXPORT = 110;
    private static final int REQ_SAVE_IMPORT = 111;

    private static final int[] RES_QUARTERS = {2, 3, 4, 5, 6, 8};
    private static final String[] RES_LABELS = {"0.5x", "0.75x", "1.0x", "1.25x", "1.5x", "2.0x"};
    private static final String[] LEFT_STICK_MODES = {"fixed", "floating", "hidden"};
    private static final String[] LEFT_STICK_LABELS = {"Fixed", "Floating", "Hidden"};
    private static final String[] RIGHT_STICK_MODES = {"fixed", "floating", "swipe", "hidden"};
    private static final String[] RIGHT_STICK_LABELS = {"Fixed", "Floating", "Swipe", "Hidden"};

    // Obsidian, crimson & gold dark launcher palette
    private static final int COL_BG = 0xFF0A0506;
    private static final int COL_CARD = 0xFF170D10;
    private static final int COL_CARD_STROKE = 0xFF3E2026;
    private static final int COL_CRIMSON = 0xFFB82925;
    private static final int COL_CRIMSON_DARK = 0xFF7A1412;
    private static final int COL_GOLD = 0xFFD9A14A;
    private static final int COL_GOLD_DIM = 0xFF8C662E;
    private static final int COL_TEXT = 0xFFF5EDE6;
    private static final int COL_SUBTEXT = 0xFFA8968E;
    private static final int COL_OK = 0xFF56C271;
    private static final int COL_BTN_MUTED = 0xFF251519;
    private static final int COL_TAB_ON = 0xFF3A1A1E;

    private float dp;

    // Top-level panels
    private LinearLayout readyBar;
    private LinearLayout optionsCard;
    private Button optionsToggleBtn;

    // Tabs
    private Button tabGraphicsBtn, tabControlsBtn, tabModsBtn, tabDataBtn;
    private LinearLayout tabGraphics, tabControls, tabMods, tabData;
    private int activeTab = 0;

    // Graphics controls
    private TextView consoleModeVal;
    private TextView fpsCapVal;
    private TextView resScaleVal;
    private TextView upscalerVal;
    private TextView crtFilterVal;
    private TextView driverVal;
    private TextView shaderStatusVal;
    private CheckBox asyncShaderCheck;
    private CheckBox stretchCheck;
    private CheckBox fpsOverlayCheck;
    private CheckBox pinThreadsCheck;
    private CheckBox ramSaverCheck;
    private CheckBox pauseOnBgCheck;
    private TextView lsfgVal;
    private TextView lsfgDllVal;
    private TextView pictureSizeVal;
    private TextView rotationVal;
    private TextView overlayItemsVal;

    // Extra Controls tab widgets
    private TextView autoHideVal;
    private TextView swipeSensVal;
    private TextView gridSizeVal;
    private TextView panelShortcutVal;
    private CheckBox hapticsCheck;
    private CheckBox fitScreenCheck;
    private CheckBox quickHideBtnCheck;
    private CheckBox touchBesideCheck;
    private CheckBox snapGridCheck;

    // Extra Data tab widgets (Saves, Language, Profile, Env)
    private TextView saveStatusVal;
    private TextView gameLangVal;
    private TextView userProfileVal;
    private TextView customEnvVal;
    private File pendingExportBackup;

    // Mods & Cheats tab widgets
    private CheckBox cheatsMasterCheck;
    private LinearLayout cheatsListContainer;
    private LinearLayout modsListContainer;
    private TextView modBuildStatus;
    private ProgressBar modBuildProgress;
    private Button modBuildBtn;
    private boolean modBuilding;

    // Controls
    private TextView touchModeVal;
    private TextView touchOpacityVal;
    private TextView touchSizeVal;
    private SeekBar touchOpacitySeek;
    private SeekBar touchSizeSeek;
    private TextView leftStickVal;
    private TextView rightStickVal;
    private CheckBox rumbleCheck;
    private TextView padLayoutVal;
    private TextView padCustomVal;

    // Data & Setup
    private CheckBox autoLaunchCheck;
    private TextView storageStatus;
    private TextView keysStatus;
    private TextView firmwareStatus;
    private TextView baseStatus;
    private TextView updateStatus;
    private TextView dlcsStatus;
    private TextView buildStatus;
    private ProgressBar progressBar;
    private Button installBtn;

    private Uri pendingBaseUri;
    private String pendingBaseName;
    private Uri pendingUpdateUri;
    private String pendingUpdateName;
    private final List<Uri> pendingDlcUris = new ArrayList<>();
    private final List<String> pendingDlcNames = new ArrayList<>();
    private boolean building;
    private boolean optionsOpen;
    private boolean autoLaunched;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        dp = getResources().getDisplayMetrics().density;

        Window w = getWindow();
        if (w != null) {
            w.setStatusBarColor(COL_BG);
            w.setNavigationBarColor(COL_BG);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        GradientDrawable bgGrad = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF1D090C, COL_BG, 0xFF060304});
        scroll.setBackground(bgGrad);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setGravity(Gravity.CENTER_HORIZONTAL);
        outer.setPadding(px(22), px(36), px(22), px(28));
        scroll.addView(outer);

        // Title
        TextView title = new TextView(this);
        title.setText(GAME_TITLE);
        title.setTextColor(COL_TEXT);
        title.setTextSize(20);
        title.setTypeface(Typeface.SERIF, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        if (Build.VERSION.SDK_INT >= 21) title.setLetterSpacing(0.08f);
        outer.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText(GAME_SUBTITLE);
        subtitle.setTextColor(COL_GOLD);
        subtitle.setTextSize(13);
        subtitle.setTypeface(Typeface.SERIF, Typeface.BOLD);
        subtitle.setGravity(Gravity.CENTER);
        if (Build.VERSION.SDK_INT >= 21) subtitle.setLetterSpacing(0.24f);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = px(3);
        subLp.bottomMargin = px(22);
        outer.addView(subtitle, subLp);

        // Ready-to-play main menu bar (PLAY + OPTIONS)
        readyBar = new LinearLayout(this);
        readyBar.setOrientation(LinearLayout.VERTICAL);
        readyBar.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams readyLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        readyLp.bottomMargin = px(14);
        outer.addView(readyBar, readyLp);

        Button playBtn = makePrimaryButton("PLAY");
        playBtn.setTextSize(18);
        playBtn.setOnClickListener(v -> {
            Game g = findGame();
            if (g != null) launchGame(g);
        });
        LinearLayout.LayoutParams playLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, px(56));
        playLp.bottomMargin = px(10);
        readyBar.addView(playBtn, playLp);

        optionsToggleBtn = makeSecondaryButton("OPTIONS & CONTROLS");
        optionsToggleBtn.setTextSize(13);
        optionsToggleBtn.setOnClickListener(v -> {
            optionsOpen = !optionsOpen;
            refresh();
        });
        readyBar.addView(optionsToggleBtn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, px(44)));

        // Tabbed Options & Setup Card
        optionsCard = new LinearLayout(this);
        optionsCard.setOrientation(LinearLayout.VERTICAL);
        optionsCard.setPadding(px(16), px(16), px(16), px(16));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(COL_CARD);
        cardBg.setCornerRadius(px(14));
        cardBg.setStroke(px(1), COL_CARD_STROKE);
        optionsCard.setBackground(cardBg);
        outer.addView(optionsCard, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // Tab Row
        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, px(38));
        trLp.bottomMargin = px(14);
        optionsCard.addView(tabRow, trLp);

        tabGraphicsBtn = makeTabButton("GRAPHICS", 0);
        tabControlsBtn = makeTabButton("CONTROLS", 1);
        tabModsBtn = makeTabButton("MODS", 2);
        tabDataBtn = makeTabButton("DATA", 3);
        tabRow.addView(tabGraphicsBtn, tabLp(0));
        tabRow.addView(tabControlsBtn, tabLp(px(4)));
        tabRow.addView(tabModsBtn, tabLp(px(4)));
        tabRow.addView(tabDataBtn, tabLp(px(4)));

        // Build all 4 tab bodies
        tabGraphics = new LinearLayout(this);
        tabGraphics.setOrientation(LinearLayout.VERTICAL);
        buildGraphicsTab(tabGraphics);
        optionsCard.addView(tabGraphics);

        tabControls = new LinearLayout(this);
        tabControls.setOrientation(LinearLayout.VERTICAL);
        buildControlsTab(tabControls);
        optionsCard.addView(tabControls);

        tabMods = new LinearLayout(this);
        tabMods.setOrientation(LinearLayout.VERTICAL);
        buildModsTab(tabMods);
        optionsCard.addView(tabMods);

        tabData = new LinearLayout(this);
        tabData.setOrientation(LinearLayout.VERTICAL);
        buildDataTab(tabData);
        optionsCard.addView(tabData);

        // Footer
        TextView footer = new TextView(this);
        footer.setText("ANDROID EDITION  ·  ARM64 VULKAN");
        footer.setTextColor(0xFF5A4945);
        footer.setTextSize(10);
        footer.setGravity(Gravity.CENTER);
        if (Build.VERSION.SDK_INT >= 21) footer.setLetterSpacing(0.14f);
        LinearLayout.LayoutParams ftLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ftLp.topMargin = px(20);
        outer.addView(footer, ftLp);

        setContentView(scroll);

        // Default to Game Data tab if game isn't prepared yet, else Graphics tab
        activeTab = (findGame() == null) ? 3 : 0;
        refresh();

        boolean handledAdb = handleAdbIntent(getIntent());
        SharedPreferences prefs = getSharedPreferences(PREF_SHELL, MODE_PRIVATE);
        if (!handledAdb && !autoLaunched && prefs.getBoolean(KEY_AUTO_LAUNCH, false)) {
            Game g = findGame();
            if (g != null) {
                autoLaunched = true;
                launchGame(g);
            }
        }
    }

    private void buildGraphicsTab(LinearLayout p) {
        consoleModeVal = makeActionRow(p, "Console Mode", "Switch", this::cycleConsoleMode);
        fpsCapVal = makeActionRow(p, "Frame Rate Cap", "Change", this::cycleFpsCap);
        resScaleVal = makeActionRow(p, "Resolution Scale", "Change", this::cycleResScale);
        upscalerVal = makeActionRow(p, "Upscaler Shader", "Switch", this::cycleUpscaler);
        crtFilterVal = makeActionRow(p, "CRT / LCD Shader Filter", "Switch", this::cycleCrtFilter);
        driverVal = makeActionRow(p, "GPU Driver", "Switch", this::cycleGpuDriver);

        Button installDrvBtn = makeSecondaryButton("Install Custom GPU Driver (.zip)");
        installDrvBtn.setOnClickListener(v -> pickFile(REQ_DRIVER));
        LinearLayout.LayoutParams idLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, px(40));
        idLp.bottomMargin = px(10);
        p.addView(installDrvBtn, idLp);

        shaderStatusVal = makeActionRow(p, "Compiled Shaders", "Clear Cache", this::clearShaderCache);

        asyncShaderCheck = makeCheckRow(p, "Background shader pipelines (less stutter)",
                Prefs.psoAsync(this, activeTitleId()),
                on -> Prefs.psoAsync(this, activeTitleId(), on));

        stretchCheck = makeCheckRow(p, "Stretch display to fill screen",
                Prefs.stretch(this, activeTitleId()),
                on -> Prefs.stretch(this, activeTitleId(), on));

        pinThreadsCheck = makeCheckRow(p, "Pin threads to fast CPU cores",
                Prefs.pinThreads(this, activeTitleId()),
                on -> Prefs.pinThreads(this, activeTitleId(), on));

        ramSaverCheck = makeCheckRow(p, "RAM Saver (file-backed texture pools)",
                Prefs.ramSaver(this, activeTitleId()),
                on -> Prefs.ramSaver(this, activeTitleId(), on));

        lsfgVal = makeActionRow(p, "Frame Generation (LSFG)", "Configure", this::openLsfgDialog);
        lsfgDllVal = makeActionRow(p, "LSFG Lossless.dll", "Select DLL", () -> pickFile(REQ_LSFG_DLL));

        pictureSizeVal = makeActionRow(p, "Picture Size", "Change", this::cyclePictureSize);
        rotationVal = makeActionRow(p, "Screen Rotation", "Switch", this::cycleRotation);

        pauseOnBgCheck = makeCheckRow(p, "Pause automatically when backgrounded",
                Prefs.pauseOnReturn(this, activeTitleId()),
                on -> Prefs.pauseOnReturn(this, activeTitleId(), on));

        fpsOverlayCheck = makeCheckRow(p, "Show FPS & performance overlay",
                Prefs.overlay(this),
                on -> Prefs.overlay(this, on));

        overlayItemsVal = makeActionRow(p, "Overlay Telemetry Items", "Customize", this::openOverlayItemsDialog);
    }

    private void buildModsTab(LinearLayout p) {
        // ---- CHEATS ----
        TextView cHdr = new TextView(this);
        cHdr.setText("CHEATS");
        cHdr.setTextColor(COL_GOLD);
        cHdr.setTextSize(11);
        cHdr.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams chLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        chLp.bottomMargin = px(6);
        p.addView(cHdr, chLp);

        cheatsMasterCheck = makeCheckRow(p, "Enable Cheats (Atmosphere format)",
                Prefs.cheats(this, activeTitleId()),
                on -> {
                    Prefs.cheats(this, activeTitleId(), on);
                    refresh();
                });

        LinearLayout cheatBtns = new LinearLayout(this);
        cheatBtns.setOrientation(LinearLayout.HORIZONTAL);
        Button impCheat = makeSecondaryButton("Import Cheat (.txt / .zip)");
        impCheat.setOnClickListener(v -> pickFile(REQ_CHEAT));
        Button clrCheat = makeSecondaryButton("Clear Imported");
        clrCheat.setOnClickListener(v -> clearImportedCheats());
        LinearLayout.LayoutParams cb1 = new LinearLayout.LayoutParams(0, px(38), 1.4f);
        LinearLayout.LayoutParams cb2 = new LinearLayout.LayoutParams(0, px(38), 1f);
        cb2.leftMargin = px(6);
        cheatBtns.addView(impCheat, cb1);
        cheatBtns.addView(clrCheat, cb2);
        LinearLayout.LayoutParams cbrLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cbrLp.bottomMargin = px(8);
        p.addView(cheatBtns, cbrLp);

        cheatsListContainer = new LinearLayout(this);
        cheatsListContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams clLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clLp.bottomMargin = px(14);
        p.addView(cheatsListContainer, clLp);

        // ---- MODS ----
        TextView mHdr = new TextView(this);
        mHdr.setText("MODS (ROMFS & CODE MODS)");
        mHdr.setTextColor(COL_GOLD);
        mHdr.setTextSize(11);
        mHdr.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams mhLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mhLp.bottomMargin = px(6);
        p.addView(mHdr, mhLp);

        Button impMod = makeSecondaryButton("Import Mod (.zip)");
        impMod.setOnClickListener(v -> pickFile(REQ_MOD));
        LinearLayout.LayoutParams imLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, px(40));
        imLp.bottomMargin = px(8);
        p.addView(impMod, imLp);

        modsListContainer = new LinearLayout(this);
        modsListContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams mlLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mlLp.bottomMargin = px(10);
        p.addView(modsListContainer, mlLp);

        modBuildStatus = new TextView(this);
        modBuildStatus.setTextColor(COL_SUBTEXT);
        modBuildStatus.setTextSize(11.5f);
        modBuildStatus.setVisibility(View.GONE);
        LinearLayout.LayoutParams msLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        msLp.bottomMargin = px(6);
        p.addView(modBuildStatus, msLp);

        modBuildProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        modBuildProgress.setMax(100);
        modBuildProgress.setVisibility(View.GONE);
        LinearLayout.LayoutParams mpLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, px(8));
        mpLp.bottomMargin = px(8);
        p.addView(modBuildProgress, mpLp);

        modBuildBtn = makePrimaryButton("BUILD WITH CODE MODS");
        modBuildBtn.setVisibility(View.GONE);
        modBuildBtn.setOnClickListener(v -> startModBuild());
        p.addView(modBuildBtn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, px(44)));
    }

    private void buildControlsTab(LinearLayout p) {
        touchModeVal = makeActionRow(p, "On-Screen Touch Controls", "Change", this::cycleTouchMode);

        // Touch Opacity Slider
        touchOpacityVal = makeSliderLabel(p, "Touch Opacity");
        touchOpacitySeek = new SeekBar(this);
        touchOpacitySeek.setMax(90); // 10..100%
        touchOpacitySeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                int pct = progress + 10;
                touchOpacityVal.setText("Touch Opacity: " + pct + "%");
                if (fromUser) {
                    Prefs.open(MainActivity.this, "touch_controls").edit()
                            .putFloat(ControllerSettings.gameKey("opacity", activeTitleId()), pct / 100f)
                            .commit();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        LinearLayout.LayoutParams s1Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        s1Lp.bottomMargin = px(10);
        p.addView(touchOpacitySeek, s1Lp);

        // Touch Size Slider
        touchSizeVal = makeSliderLabel(p, "Touch Button Size");
        touchSizeSeek = new SeekBar(this);
        touchSizeSeek.setMax(100); // 50..150%
        touchSizeSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                int pct = progress + 50;
                touchSizeVal.setText("Touch Button Size: " + pct + "%");
                if (fromUser) {
                    Prefs.open(MainActivity.this, "touch_controls").edit()
                            .putFloat(ControllerSettings.gameKey("scale", activeTitleId()), pct / 100f)
                            .commit();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        LinearLayout.LayoutParams s2Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        s2Lp.bottomMargin = px(12);
        p.addView(touchSizeSeek, s2Lp);

        leftStickVal = makeActionRow(p, "Left Stick Style", "Change", () -> cycleStick(false));
        rightStickVal = makeActionRow(p, "Right Stick Style", "Change", () -> cycleStick(true));

        rumbleCheck = makeCheckRow(p, "Controller vibration / rumble",
                Prefs.rumble(this, activeTitleId()),
                on -> Prefs.rumble(this, activeTitleId(), on));

        Button editLayoutBtn = makePrimaryButton("OPEN VISUAL TOUCH LAYOUT EDITOR");
        editLayoutBtn.setOnClickListener(v -> openVisualTouchEditor());
        LinearLayout.LayoutParams elLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, px(44));
        elLp.topMargin = px(4);
        elLp.bottomMargin = px(12);
        p.addView(editLayoutBtn, elLp);

        autoHideVal = makeActionRow(p, "Auto-Hide Controls After Idle", "Change", this::cycleAutoHide);
        swipeSensVal = makeActionRow(p, "Right Stick Swipe Sensitivity", "Change", this::cycleSwipeSens);
        gridSizeVal = makeActionRow(p, "Layout Editor Grid Size", "Change", this::cycleGridSize);

        SharedPreferences tp = Prefs.open(this, "touch_controls");
        hapticsCheck = makeCheckRow(p, "Vibrate on touch button press",
                readTouchBool(tp, "haptics", ControllerSettings.HAPTICS),
                on -> writeTouchBool("haptics", on));
        fitScreenCheck = makeCheckRow(p, "Fit touch controls to screen",
                readTouchBool(tp, "fit", ControllerSettings.FIT),
                on -> writeTouchBool("fit", on));
        quickHideBtnCheck = makeCheckRow(p, "Show quick hide/show touch button",
                readTouchBool(tp, "button", ControllerSettings.BUTTON),
                on -> writeTouchBool("button", on));
        touchBesideCheck = makeCheckRow(p, "Touch beside buttons acts as touchscreen",
                readTouchBool(tp, "beside", ControllerSettings.BESIDE),
                on -> writeTouchBool("beside", on));
        snapGridCheck = makeCheckRow(p, "Snap to grid in layout editor",
                tp.getBoolean("grid", ControllerSettings.GRID),
                on -> Prefs.open(this, "touch_controls").edit().putBoolean("grid", on).commit());

        Button resetTouchBtn = makeSecondaryButton("Reset On-Screen Layout & Positions");
        resetTouchBtn.setOnClickListener(v -> resetTouchLayout());
        LinearLayout.LayoutParams rtLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, px(38));
        rtLp.bottomMargin = px(12);
        p.addView(resetTouchBtn, rtLp);

        padLayoutVal = makeActionRow(p, "Gamepad Face Layout", "Switch", this::cyclePadLayout);
        padCustomVal = makeActionRow(p, "Custom Button Mapping", "Remap", this::openButtonRemapper);
        panelShortcutVal = makeActionRow(p, "In-Game Panel Gamepad Shortcut", "Switch", this::cyclePanelShortcut);

        TextView tip = new TextView(this);
        tip.setText("In-game tip: Press Back or L3 + R3 on a controller to open the live quick menu, drag/resize touch controls, toggle cheats, or take screenshots.");
        tip.setTextColor(COL_SUBTEXT);
        tip.setTextSize(11);
        tip.setPadding(0, px(6), 0, 0);
        p.addView(tip);
    }

    private void buildDataTab(LinearLayout p) {
        SharedPreferences prefs = getSharedPreferences(PREF_SHELL, MODE_PRIVATE);
        autoLaunchCheck = makeCheckRow(p, "Launch straight into game on start",
                prefs.getBoolean(KEY_AUTO_LAUNCH, false),
                on -> prefs.edit().putBoolean(KEY_AUTO_LAUNCH, on).apply());

        TextView setupHint = new TextView(this);
        setupHint.setText("Select your legally dumped game files once to install and compile shaders on this device.");
        setupHint.setTextColor(COL_SUBTEXT);
        setupHint.setTextSize(12);
        setupHint.setPadding(0, px(4), 0, px(12));
        p.addView(setupHint);

        storageStatus = makeActionRow(p, "0. All Files Access", "Grant Access", this::openAllFilesAccess);
        keysStatus = makeActionRow(p, "1. Decryption Keys (NSP/XCI)", "Select prod.keys", () -> { if (!building) pickFile(REQ_KEYS); });
        firmwareStatus = makeActionRow(p, "2. System Firmware (.zip, Optional)", "Select Firmware", () -> { if (!building) pickFile(REQ_FIRMWARE); });
        baseStatus = makeActionRow(p, "3. Base Game or Merged .nup", "Select Game", () -> { if (!building) pickFile(REQ_BASE); });
        updateStatus = makeActionRow(p, "4. Update v1.5.2 (NSP/XCI Only)", "Select Update", () -> { if (!building) pickFile(REQ_UPDATE); });
        dlcsStatus = makeActionRow(p, "5. DLCs (NSP/XCI Only, Optional)", "Select DLCs", () -> { if (!building) pickMultipleFiles(REQ_DLCS); });

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgress(0);
        progressBar.setVisibility(View.GONE);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, px(8));
        pbLp.topMargin = px(8);
        p.addView(progressBar, pbLp);

        buildStatus = new TextView(this);
        buildStatus.setTextColor(COL_SUBTEXT);
        buildStatus.setTextSize(12);
        buildStatus.setPadding(0, px(6), 0, px(12));
        p.addView(buildStatus);

        installBtn = makePrimaryButton("INSTALL & PREPARE GAME");
        installBtn.setOnClickListener(v -> startInstall());
        LinearLayout.LayoutParams instLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, px(48));
        instLp.bottomMargin = px(14);
        p.addView(installBtn, instLp);

        LinearLayout logRow = new LinearLayout(this);
        logRow.setOrientation(LinearLayout.HORIZONTAL);
        Button shareBuildBtn = makeSecondaryButton("SHARE BUILD LOG");
        shareBuildBtn.setOnClickListener(v -> shareBuildLog());
        logRow.addView(shareBuildBtn, new LinearLayout.LayoutParams(0, px(40), 1f));
        Button shareGameBtn = makeSecondaryButton("SHARE GAME LOG");
        shareGameBtn.setOnClickListener(v -> shareGameLog());
        LinearLayout.LayoutParams sgLp = new LinearLayout.LayoutParams(0, px(40), 1f);
        sgLp.leftMargin = px(8);
        logRow.addView(shareGameBtn, sgLp);
        LinearLayout.LayoutParams lrLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lrLp.bottomMargin = px(16);
        p.addView(logRow, lrLp);

        // ---- SAVE MANAGEMENT ----
        TextView sHdr = new TextView(this);
        sHdr.setText("SAVE DATA MANAGEMENT");
        sHdr.setTextColor(COL_GOLD);
        sHdr.setTextSize(11);
        sHdr.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams shLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        shLp.bottomMargin = px(6);
        p.addView(sHdr, shLp);

        saveStatusVal = makeActionRow(p, "Local Save Backups", "Back Up Now", this::backupSaveNow);

        LinearLayout saveRow = new LinearLayout(this);
        saveRow.setOrientation(LinearLayout.HORIZONTAL);
        Button restoreBtn = makeSecondaryButton("Restore");
        restoreBtn.setOnClickListener(v -> openRestoreBackupDialog());
        Button exportBtn = makeSecondaryButton("Export .zip");
        exportBtn.setOnClickListener(v -> startExportSaveZip());
        Button importBtn = makeSecondaryButton("Import .zip");
        importBtn.setOnClickListener(v -> pickFile(REQ_SAVE_IMPORT));
        LinearLayout.LayoutParams sb1 = new LinearLayout.LayoutParams(0, px(38), 1f);
        LinearLayout.LayoutParams sb2 = new LinearLayout.LayoutParams(0, px(38), 1f);
        sb2.leftMargin = px(6);
        LinearLayout.LayoutParams sb3 = new LinearLayout.LayoutParams(0, px(38), 1f);
        sb3.leftMargin = px(6);
        saveRow.addView(restoreBtn, sb1);
        saveRow.addView(exportBtn, sb2);
        saveRow.addView(importBtn, sb3);
        LinearLayout.LayoutParams srLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        srLp.bottomMargin = px(16);
        p.addView(saveRow, srLp);

        // ---- SYSTEM & ADVANCED ----
        TextView sysHdr = new TextView(this);
        sysHdr.setText("LANGUAGE, PROFILE & ADVANCED");
        sysHdr.setTextColor(COL_GOLD);
        sysHdr.setTextSize(11);
        sysHdr.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams syLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        syLp.bottomMargin = px(6);
        p.addView(sysHdr, syLp);

        gameLangVal = makeActionRow(p, "Game Language", "Choose", this::openGameLanguageDialog);
        userProfileVal = makeActionRow(p, "Switch User Profile", "Manage", this::openUserProfileDialog);
        customEnvVal = makeActionRow(p, "Advanced Environment Variables", "Edit", this::openCustomEnvDialog);
    }

    private void cycleResScale() {
        int cur = ResScale.quarters(this, activeTitleId());
        int idx = 2;
        for (int i = 0; i < RES_QUARTERS.length; i++) {
            if (RES_QUARTERS[i] == cur) { idx = i; break; }
        }
        int next = RES_QUARTERS[(idx + 1) % RES_QUARTERS.length];
        ResScale.set(this, activeTitleId(), next == ResScale.ONE ? null : next);
        refresh();
    }

    private void cycleGpuDriver() {
        List<GpuDriver.Info> list = GpuDriver.installed(this);
        if (list.isEmpty()) {
            Toast.makeText(this, "No custom drivers installed yet. Tap 'Install Custom GPU Driver (.zip)'.", Toast.LENGTH_SHORT).show();
            return;
        }
        GpuDriver.Info cur = GpuDriver.selected(this, activeTitleId());
        int idx = -1;
        if (cur != null) {
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).dir.getName().equals(cur.dir.getName())) { idx = i; break; }
            }
        }
        int nextIdx = idx + 1;
        if (nextIdx >= list.size()) {
            GpuDriver.choice(this, activeTitleId(), "");
            GpuDriver.select(this, null);
        } else {
            GpuDriver.Info chosen = list.get(nextIdx);
            GpuDriver.choice(this, activeTitleId(), chosen.dir.getName());
            GpuDriver.select(this, chosen);
        }
        refresh();
    }

    private void cycleTouchMode() {
        int cur = TouchControls.mode(this, activeTitleId());
        int next = (cur + 1) % TouchControls.MODE_NAMES.length;
        Prefs.open(this, "touch_controls").edit()
                .putInt(ControllerSettings.gameKey("mode", activeTitleId()), next)
                .commit();
        refresh();
    }

    private void cycleStick(boolean right) {
        String[] modes = right ? RIGHT_STICK_MODES : LEFT_STICK_MODES;
        String cur = TouchControls.stickMode(this, right);
        int idx = 0;
        for (int i = 0; i < modes.length; i++) {
            if (modes[i].equals(cur)) { idx = i; break; }
        }
        TouchControls.stickMode(this, right, modes[(idx + 1) % modes.length]);
        refresh();
    }

    private void cyclePadLayout() {
        String cur = Prefs.padMap(this, activeTitleId());
        String next;
        if (cur == null || cur.isEmpty()) {
            next = Prefs.PEANUTS_PAD_MAP;
        } else if (Prefs.PEANUTS_PAD_MAP.equals(cur)) {
            next = "BUTTON_A=A,BUTTON_B=B";
        } else {
            next = "";
        }
        Prefs.padMap(this, activeTitleId(), next);
        refresh();
    }

    private void openButtonRemapper() {
        PadMap map = PadMap.parse(Prefs.padMap(this, activeTitleId()), 0);
        String[] labels = new String[PadMap.EDIT_ORDER.length];
        for (int i = 0; i < PadMap.EDIT_ORDER.length; i++) {
            int sw = PadMap.EDIT_ORDER[i];
            String bound = "Unbound";
            for (int si = 0; si < PadMap.SOURCES.length; si++) {
                if (map.target[si] == sw) {
                    bound = PadMap.SOURCES[si].replace("BUTTON_", "").replace("DPAD_", "D-Pad ");
                    break;
                }
            }
            labels[i] = PadMap.SWITCH_NAMES[sw] + "  ->  " + bound;
        }
        new AlertDialog.Builder(this)
                .setTitle("Gamepad Button Mapping")
                .setItems(labels, (d, which) -> captureButtonFor(map, PadMap.EDIT_ORDER[which]))
                .setNeutralButton("Reset Default", (d, w) -> {
                    Prefs.padMap(this, activeTitleId(), "");
                    refresh();
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void captureButtonFor(PadMap map, int swTarget) {
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Bind Switch " + PadMap.SWITCH_NAMES[swTarget])
                .setMessage("Press any button on your connected controller...")
                .setNegativeButton("Cancel", null)
                .create();
        dlg.setOnKeyListener((di, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
            int srcIdx = PadMap.sourceOfKey(keyCode);
            if (srcIdx < 0) return false;
            for (int i = 0; i < PadMap.STANDARD; i++) map.set[i] = true;
            map.target[srcIdx] = swTarget;
            map.set[srcIdx] = true;
            Prefs.padMap(this, activeTitleId(), map.spec());
            dlg.dismiss();
            refresh();
            openButtonRemapper();
            return true;
        });
        dlg.show();
    }

    private void shareBuildLog() {
        Toast.makeText(this, "Packaging build logs...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                BuildLogShare.Made made = BuildLogShare.make(this, activeTitleId(), activeGameName(), BuildLogShare.outDir(this));
                if (!made.anything || made.zip == null || !made.zip.isFile()) {
                    runOnUiThread(() -> Toast.makeText(this, "No build logs found yet.", Toast.LENGTH_SHORT).show());
                    return;
                }
                Uri uri = BuildLogProvider.uri(this, made.zip);
                Intent share = new Intent(Intent.ACTION_SEND)
                        .setType("application/zip")
                        .putExtra(Intent.EXTRA_STREAM, uri)
                        .putExtra(Intent.EXTRA_SUBJECT, activeGameName() + " Build Log")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                runOnUiThread(() -> startActivity(Intent.createChooser(share, "Share Build Log")));
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Build log share failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void shareGameLog() {
        File log = LogProvider.newest(this, activeTitleId());
        if (log == null) log = LogProvider.newest(this);
        if (log == null || !log.isFile()) {
            Toast.makeText(this, "No game run logs found yet. Launch the game once first.", Toast.LENGTH_SHORT).show();
            return;
        }
        Uri uri = LogProvider.uri(log);
        Intent share = new Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_SUBJECT, activeGameName() + " Game Run Log (" + log.getName() + ")")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(share, "Share Game Run Log"));
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleAdbIntent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private LinearLayout.LayoutParams tabLp(int leftMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        lp.leftMargin = leftMargin;
        return lp;
    }

    private Button makeTabButton(String label, int index) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(11);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(true);
        b.setPadding(px(4), 0, px(4), 0);
        b.setOnClickListener(v -> {
            activeTab = index;
            refresh();
        });
        return b;
    }

    private void styleTab(Button b, boolean selected) {
        b.setTextColor(selected ? COL_GOLD : COL_SUBTEXT);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(selected ? COL_TAB_ON : COL_BTN_MUTED);
        bg.setCornerRadius(px(8));
        bg.setStroke(px(1), selected ? COL_GOLD_DIM : COL_CARD_STROKE);
        b.setBackground(bg);
    }

    private TextView makeActionRow(LinearLayout parent, String label, String btnText, Runnable onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = px(10);
        parent.addView(row, rlp);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        row.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(this);
        title.setText(label);
        title.setTextColor(COL_TEXT);
        title.setTextSize(13);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        left.addView(title);

        TextView sub = new TextView(this);
        sub.setTextColor(COL_SUBTEXT);
        sub.setTextSize(11);
        left.addView(sub);

        Button b = makeSecondaryButton(btnText);
        b.setOnClickListener(v -> onClick.run());
        row.addView(b, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, px(36)));
        return sub;
    }

    private TextView makeSliderLabel(LinearLayout parent, String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(COL_TEXT);
        tv.setTextSize(12);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        parent.addView(tv);
        return tv;
    }

    private interface BoolConsumer { void accept(boolean v); }

    private CheckBox makeCheckRow(LinearLayout parent, String label, boolean initial, BoolConsumer onToggle) {
        CheckBox cb = new CheckBox(this);
        cb.setText(label);
        cb.setTextColor(COL_TEXT);
        cb.setTextSize(13);
        cb.setChecked(initial);
        cb.setOnCheckedChangeListener((btn, checked) -> onToggle.accept(checked));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = px(8);
        parent.addView(cb, lp);
        return cb;
    }

    private Button makePrimaryButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(COL_TEXT);
        b.setTextSize(14);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(true);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{COL_CRIMSON, COL_CRIMSON_DARK});
        bg.setCornerRadius(px(10));
        bg.setStroke(px(1), COL_GOLD);
        b.setBackground(bg);
        b.setPadding(px(16), 0, px(16), 0);
        return b;
    }

    private Button makeSecondaryButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(COL_TEXT);
        b.setTextSize(12);
        b.setAllCaps(false);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(COL_BTN_MUTED);
        bg.setCornerRadius(px(8));
        bg.setStroke(px(1), COL_CARD_STROKE);
        b.setBackground(bg);
        b.setPadding(px(12), 0, px(12), 0);
        return b;
    }

    private int px(int v) {
        return Math.round(v * dp);
    }

    /**
     * Headless ADB troubleshooting & automation hook (gated by AdbControl / Prefs.adbControl).
     */
    private boolean handleAdbIntent(Intent raw) {
        Intent i = gated(raw);
        if (i == null) return false;
        if (Prefs.adbControl(this) && i.getBooleanExtra("selftest", false)) {
            startActivity(new Intent(this, SelftestActivity.class));
            return true;
        }
        GpuDriver.fromIntent(this, i);
        String gamePath = i.getStringExtra("game");
        if (gamePath == null || gamePath.isEmpty()) return false;
        File dir = new File(gamePath);
        String id;
        try {
            id = Pack.playableIdOf(dir);
        } catch (IOException e) {
            buildStatus.setText("ADB launch error: " + e.getMessage());
            Log.e("nxnative", "handleAdbIntent: " + e.getMessage());
            return true;
        }
        String p = i.getStringExtra("pack");
        File pack = p != null ? new File(p) : Folders.packFor(this, dir, id);
        if (pack == null) {
            String msg = "No pack found for " + id + " next to " + gamePath;
            buildStatus.setText(msg);
            Log.e("nxnative", "handleAdbIntent: " + msg);
            return true;
        }
        Profile prof = Profile.of(id);
        String name = prof != null && prof.name != null && !prof.name.isEmpty() ? prof.name : id;
        Game g = Game.put(this, new Game(id, name, dir.getPath(), pack.getPath()));
        String save = i.getStringExtra("save");
        if (save != null && !save.isEmpty()) Prefs.folder(this, "save_" + id, new File(save).getPath());
        refresh();
        if (i.getBooleanExtra("run", false)) launchGame(g);
        return true;
    }

    private Intent gated(Intent i) {
        if (i == null || Prefs.adbControl(this)) return i;
        List<String> asked = AdbControl.asked(i::hasExtra);
        if (asked.isEmpty()) return i;
        Log.w("nxnative", "launcher intent with " + asked + " ignored: ADB control is off");
        Intent out = new Intent(i);
        for (String k : asked) out.removeExtra(k);
        return out;
    }

    private boolean hasAllFilesAccess() {
        return Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager();
    }

    private void openAllFilesAccess() {
        if (Build.VERSION.SDK_INT < 30) return;
        try {
            Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            } catch (Exception ignored) {
                Toast.makeText(this, "Enable All files access in Android Settings.", Toast.LENGTH_LONG).show();
            }
        }
    }

    private File resolveOrCopy(Uri uri, File fallbackDir, String fallbackName, String copyMsg) throws IOException {
        String local = PathUtil.documentToPath(uri);
        if (local != null) {
            File f = new File(local);
            if (f.isFile() && f.canRead()) return f;
        }
        if (copyMsg != null) runOnUiThread(() -> buildStatus.setText(copyMsg));
        fallbackDir.mkdirs();
        File dst = new File(fallbackDir, fallbackName);
        copyUriToFile(uri, dst);
        return dst;
    }

    private void pickFile(int req) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(i, req);
    }

    private void pickMultipleFiles(int req) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(i, req);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;
        if (req == REQ_DLCS) {
            pendingDlcUris.clear();
            pendingDlcNames.clear();
            ClipData clip = data.getClipData();
            if (clip != null) {
                for (int i = 0; i < clip.getItemCount(); i++) {
                    Uri u = clip.getItemAt(i).getUri();
                    if (u != null) {
                        pendingDlcUris.add(u);
                        String n = queryDisplayName(u);
                        pendingDlcNames.add(n != null ? n : ("dlc_" + i + ".nsp"));
                    }
                }
            } else if (data.getData() != null) {
                Uri u = data.getData();
                pendingDlcUris.add(u);
                String n = queryDisplayName(u);
                pendingDlcNames.add(n != null ? n : "dlc_0.nsp");
            }
            refresh();
            return;
        }
        if (data.getData() == null) return;
        Uri uri = data.getData();
        String displayName = queryDisplayName(uri);
        if (req == REQ_KEYS) {
            installKeys(uri);
        } else if (req == REQ_BASE) {
            pendingBaseUri = uri;
            pendingBaseName = displayName != null ? displayName : "base.nsp";
            refresh();
        } else if (req == REQ_UPDATE) {
            pendingUpdateUri = uri;
            pendingUpdateName = displayName != null ? displayName : "update.nsp";
            refresh();
        } else if (req == REQ_DRIVER) {
            installDriverZip(uri);
        } else if (req == REQ_FIRMWARE) {
            installFirmwareZip(uri);
        } else if (req == REQ_CHEAT) {
            importCheatUri(uri, displayName);
        } else if (req == REQ_MOD) {
            importModUri(uri, displayName);
        } else if (req == REQ_LSFG_DLL) {
            installLsfgDll(uri);
        } else if (req == REQ_SAVE_EXPORT) {
            finishExportSaveZip(uri);
        } else if (req == REQ_SAVE_IMPORT) {
            importSaveZip(uri);
        }
    }

    private void installDriverZip(Uri uri) {
        Toast.makeText(this, "Installing GPU driver...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                GpuDriver.Info info = GpuDriver.install(this, uri);
                GpuDriver.choice(this, activeTitleId(), info.dir.getName());
                GpuDriver.select(this, info);
                runOnUiThread(() -> {
                    Toast.makeText(this, "Active GPU driver: " + info.label(), Toast.LENGTH_LONG).show();
                    refresh();
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Driver install failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private String queryDisplayName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (Exception ignored) {
        }
        return null;
    }

    private void installKeys(Uri uri) {
        try {
            File dst = PeanutsPrefs.keysFile(this);
            if (dst.getParentFile() != null) dst.getParentFile().mkdirs();
            copyUriToFile(uri, dst);
            boolean ok = ImporterPort.ensureKeys(this);
            buildStatus.setText(ok ? "Keys verified." : "Keys saved, check failed: " + ImporterPort.get().lastError());
            refresh();
        } catch (Exception e) {
            Toast.makeText(this, "Failed to save keys: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void installFirmwareZip(Uri uri) {
        if (!ImporterPort.ensureKeys(this)) {
            Toast.makeText(this, "Select prod.keys first before installing firmware.", Toast.LENGTH_LONG).show();
            return;
        }
        buildStatus.setText("Extracting firmware fonts...");
        new Thread(() -> {
            File tmp = null;
            try {
                String local = PathUtil.documentToPath(uri);
                File fwFile = (local != null && new File(local).isFile() && new File(local).canRead())
                        ? new File(local) : null;
                if (fwFile == null) {
                    tmp = new File(getCacheDir(), "firmware-import.zip");
                    copyUriToFile(uri, tmp);
                    fwFile = tmp;
                }
                File out = PeanutsPrefs.fontsDir(this);
                out.mkdirs();
                ImporterPort imp = ImporterPort.get();
                int r = imp.firmwareFonts(fwFile.getPath(), out.getPath());
                String err = imp.lastError();
                if (r == 0) PeanutsPrefs.firmwareRead(this, 3);
                runOnUiThread(() -> {
                    buildStatus.setText(r == 0
                            ? "Firmware shared fonts installed."
                            : "Firmware install failed: " + (err != null ? err : "code " + r));
                    refresh();
                });
            } catch (Exception e) {
                runOnUiThread(() -> buildStatus.setText("Firmware error: " + e.getMessage()));
            } finally {
                if (tmp != null) tmp.delete();
            }
        }).start();
    }

    private void startInstall() {
        if (building || BuildPipeline.running() != 0) return;
        if (!hasAllFilesAccess()) {
            Toast.makeText(this, "Grant All files access first, then return and tap Install.", Toast.LENGTH_LONG).show();
            openAllFilesAccess();
            return;
        }
        if (pendingBaseUri == null) {
            Toast.makeText(this, "Select a base game file or merged .nup first.", Toast.LENGTH_SHORT).show();
            return;
        }
        final String rawBaseName = pendingBaseName != null ? pendingBaseName : "base.nsp";
        final boolean isNup = rawBaseName.toLowerCase(java.util.Locale.ROOT).endsWith(".nup");
        if (isNup && !rawBaseName.endsWith(".nup")) {
            Toast.makeText(this, "Rename the file to end in lowercase .nup, then pick it again.", Toast.LENGTH_LONG).show();
            return;
        }
        if (!isNup && !ImporterPort.ensureKeys(this)) {
            Toast.makeText(this, "Select prod.keys first (not required for .nup).", Toast.LENGTH_SHORT).show();
            return;
        }
        building = true;
        installBtn.setEnabled(false);
        installBtn.setAlpha(0.45f);
        installBtn.setText("PREPARING GAME...");
        progressBar.setVisibility(View.VISIBLE);
        progressBar.setIndeterminate(true);
        buildStatus.setText(isNup ? "Opening .nup directly (zero copy)..." : "Checking game files...");

        final Uri baseUri = pendingBaseUri;
        final String baseName = safeFileName(pendingBaseName, "base.nsp");
        final Uri updUri = pendingUpdateUri;
        final String updName = safeFileName(pendingUpdateName, "update.nsp");
        final List<Uri> dlcUris = new ArrayList<>(pendingDlcUris);
        final List<String> dlcNames = new ArrayList<>(pendingDlcNames);

        new Thread(() -> {
            try {
                File importDir = new File(getFilesDir(), "game-imports");
                File baseDst = resolveOrCopy(baseUri, importDir, baseName, "Copying base game file...");
                File updDst = null;
                List<File> dlcDsts = new ArrayList<>();
                File gameDir = (baseDst.getParentFile() != null && baseDst.getParentFile().canWrite())
                        ? baseDst.getParentFile() : importDir;
                String titleId = null;

                if (isNup) {
                    try {
                        titleId = Pack.playableIdOf(baseDst);
                    } catch (Exception ignored) {
                    }
                } else {
                    if (updUri != null) {
                        updDst = resolveOrCopy(updUri, importDir, updName, "Copying update file...");
                    }
                    for (int i = 0; i < dlcUris.size(); i++) {
                        String dn = safeFileName(i < dlcNames.size() ? dlcNames.get(i) : null, "dlc_" + i + ".nsp");
                        File dlcFile = resolveOrCopy(dlcUris.get(i), importDir, "dlc_" + i + "_" + dn,
                                "Copying DLC " + (i + 1) + "/" + dlcUris.size() + "...");
                        dlcDsts.add(dlcFile);
                    }
                    String probed = ImporterPort.get().probe(baseDst.getPath());
                    titleId = extractField(probed, "title_id");
                }

                if (titleId == null || titleId.isEmpty()) {
                    titleId = GAME_TITLE_ID;
                } else {
                    titleId = titleId.toUpperCase(java.util.Locale.ROOT);
                }

                BuildRequest req = new BuildRequest();
                req.titleId = titleId;
                req.name = GAME_TITLE_ID.equals(titleId) ? GAME_NAME : titleId;
                req.base = baseDst;
                req.update = updDst;
                req.dlcs = dlcDsts;
                req.gameDir = gameDir;

                runOnUiThread(() -> {
                    progressBar.setIndeterminate(false);
                    progressBar.setProgress(0);
                    buildStatus.setText("Preparing " + activeGameName() + "...");
                    BuildPipeline.start(this, req, new BuildListener() {
                        @Override public void progress(String step, int percent, String detail) {
                            runOnUiThread(() -> {
                                progressBar.setVisibility(View.VISIBLE);
                                progressBar.setIndeterminate(false);
                                progressBar.setProgress(Math.max(0, Math.min(100, percent)));
                                String label = humanStep(step);
                                buildStatus.setText(percent + "% — " + label + (detail != null && !detail.isEmpty() ? " (" + detail + ")" : ""));
                            });
                        }

                        @Override public void done(boolean ok, String message, String code) {
                            runOnUiThread(() -> {
                                building = false;
                                installBtn.setEnabled(true);
                                progressBar.setProgress(ok ? 100 : 0);
                                if (ok) {
                                    optionsOpen = false;
                                    buildStatus.setText("Installation complete. Ready to play.");
                                    refresh();
                                } else {
                                    buildStatus.setText("Setup failed: " + message);
                                }
                            });
                        }
                    });
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    building = false;
                    installBtn.setEnabled(true);
                    progressBar.setVisibility(View.GONE);
                    buildStatus.setText("Setup error: " + e.getMessage());
                });
            }
        }).start();
    }

    private static String humanStep(String step) {
        if (step == null) return "Preparing";
        switch (step) {
            case "import": return "Importing game archive";
            case "prepare": return "Compiling game assets & shaders";
            case "capture": return "Optimizing shaders";
            case "done": return "Complete";
            default: return "Preparing";
        }
    }

    private void copyUriToFile(Uri uri, File dst) throws IOException {
        try (InputStream in = getContentResolver().openInputStream(uri);
             FileOutputStream out = new FileOutputStream(dst)) {
            if (in == null) throw new IOException("Could not open selected file");
            byte[] buf = new byte[65536];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
        }
    }

    private static String safeFileName(String name, String fallback) {
        if (name == null || name.trim().isEmpty()) return fallback;
        String cleaned = name.replaceAll("[^A-Za-z0-9._-]", "_");
        return cleaned.isEmpty() ? fallback : cleaned;
    }

    private static String extractField(String json, String key) {
        if (json == null) return null;
        String needle = "\"" + key + "\":\"";
        int i = json.indexOf(needle);
        if (i < 0) return null;
        int start = i + needle.length();
        int end = json.indexOf('"', start);
        return end > start ? json.substring(start, end) : null;
    }

    private Game findGame() {
        List<Game> games = Game.load(this);
        for (Game g : games) {
            if (GAME_TITLE_ID.equalsIgnoreCase(g.titleId)) return g;
        }
        return games.isEmpty() ? null : games.get(0);
    }

    private String activeTitleId() {
        Game g = findGame();
        if (g != null && g.titleId != null && !g.titleId.isEmpty()) return g.titleId;
        return GAME_TITLE_ID;
    }

    private String activeGameName() {
        Game g = findGame();
        if (g != null && g.name != null && !g.name.isEmpty()) return g.name;
        return GAME_NAME;
    }

    private void cycleConsoleMode() {
        int cur = ScreenMode.mode(this, activeTitleId());
        int next = cur == 0 ? 1 : 0;
        ScreenMode.set(this, activeTitleId(), next);
        Toast.makeText(this, "Console mode: " + ScreenMode.SHORT[next], Toast.LENGTH_SHORT).show();
        refresh();
    }

    private void cycleFpsCap() {
        if (Prefs.limited(activeTitleId())) {
            int[] allowed = Prefs.paceOffered(this, activeTitleId());
            if (allowed.length == 0) return;
            int cur = Prefs.paceCap(this, activeTitleId());
            int idx = 0;
            for (int i = 0; i < allowed.length; i++) if (allowed[i] == cur) { idx = i; break; }
            int next = allowed[(idx + 1) % allowed.length];
            Prefs.fpsCap(this, activeTitleId(), next);
            Toast.makeText(this, "Frame rate cap: " + Prefs.paceLabel(next), Toast.LENGTH_SHORT).show();
        } else {
            int[] allowed = Prefs.offeredCaps(this, activeTitleId());
            if (allowed.length == 0) return;
            int cur = Prefs.fpsCap(this, activeTitleId());
            int idx = 0;
            for (int i = 0; i < allowed.length; i++) if (allowed[i] == cur) { idx = i; break; }
            int next = allowed[(idx + 1) % allowed.length];
            Prefs.fpsCap(this, activeTitleId(), next);
            Toast.makeText(this, "Frame rate cap: " + (next <= 0 ? "Game owned" : next + " fps"), Toast.LENGTH_SHORT).show();
        }
        refresh();
    }

    private void cycleUpscaler() {
        int cur = GameUpscaler.mode(this, activeTitleId());
        int next = (cur + 1) % GameUpscaler.MODES.length;
        GameUpscaler.mode(this, activeTitleId(), next);
        refresh();
    }

    private void cycleCrtFilter() {
        int cur = CrtFilter.mode(this, activeTitleId());
        int next = (cur + 1) % CrtFilter.MODES.length;
        CrtFilter.mode(this, activeTitleId(), next);
        refresh();
    }

    private void clearShaderCache() {
        int removed = 0;
        File[] dirs = {getCacheDir(), getExternalCacheDir()};
        for (File d : dirs) {
            if (d == null || !d.isDirectory()) continue;
            File[] files = d.listFiles();
            if (files == null) continue;
            for (File f : files) {
                String n = f.getName().toLowerCase(Locale.ROOT);
                if (n.contains("shader") || n.contains("pipeline") || n.contains("vk_cache") || n.endsWith(".bin") || n.endsWith(".cache")) {
                    if (f.isFile() && f.delete()) removed++;
                }
            }
        }
        Toast.makeText(this, removed > 0 ? "Cleared " + removed + " Vulkan shader cache file(s)." : "Shader cache is already clean.", Toast.LENGTH_SHORT).show();
        refresh();
    }

    private File cheatsFolder() { return new File(getFilesDir(), "cheats/" + activeTitleId()); }

    private File modHomeDir() {
        Game g = findGame();
        File built = (g != null && g.gameDir != null) ? new File(g.gameDir) : null;
        File home = ModRuntime.home(this, activeTitleId(), built, new File(getFilesDir(), "mods-home/" + activeTitleId()));
        return home != null ? home : new File(getFilesDir(), "mods-home/" + activeTitleId());
    }

    private Set<String> currentBuildIds() {
        Game g = findGame();
        if (g == null || g.packDir == null) return Collections.emptySet();
        try {
            Pack pk = Pack.read(new File(g.packDir));
            if (pk != null && pk.builds != null) return Cheats.builds16(String.join(" ", pk.builds));
        } catch (Exception ignored) {}
        return Collections.emptySet();
    }

    private String primaryBuildId() {
        Set<String> b = currentBuildIds();
        return b.isEmpty() ? null : b.iterator().next();
    }

    private void importCheatUri(Uri uri, String displayName) {
        final String name = displayName != null ? displayName : "cheats.txt";
        Toast.makeText(this, "Importing cheats...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                File folder = cheatsFolder();
                Set<String> builds = currentBuildIds();
                if (name.toLowerCase(Locale.ROOT).endsWith(".zip")) {
                    try (InputStream in = getContentResolver().openInputStream(uri)) {
                        if (in == null) throw new IOException("Could not read zip file");
                        Cheats.ZipContent zc = Cheats.readZip(in, activeTitleId(), builds);
                        int count = Cheats.takeZip(folder, zc, builds);
                        Prefs.cheats(this, activeTitleId(), true);
                        runOnUiThread(() -> {
                            Toast.makeText(this, "Imported " + count + " cheat file(s).", Toast.LENGTH_LONG).show();
                            refresh();
                        });
                    }
                } else {
                    byte[] data;
                    try (InputStream in = getContentResolver().openInputStream(uri)) {
                        if (in == null) throw new IOException("Could not read cheat file");
                        ByteArrayOutputStream bos = new ByteArrayOutputStream();
                        byte[] buf = new byte[16384];
                        int n;
                        while ((n = in.read(buf)) > 0) {
                            bos.write(buf, 0, n);
                            if (bos.size() > Cheats.MAX_FILE) throw new IOException("Cheat file exceeds 256 KB limit");
                        }
                        data = bos.toByteArray();
                    }
                    File saved = Cheats.importFile(folder, data, name, builds);
                    Prefs.cheats(this, activeTitleId(), true);
                    runOnUiThread(() -> {
                        Toast.makeText(this, "Imported cheat: " + saved.getName(), Toast.LENGTH_LONG).show();
                        refresh();
                    });
                }
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Cheat import failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void clearImportedCheats() {
        File folder = cheatsFolder();
        int n = 0;
        for (File f : Cheats.importedFiles(folder)) {
            if (Cheats.remove(folder, f.getName())) n++;
        }
        Toast.makeText(this, n > 0 ? "Removed " + n + " imported cheat file(s)." : "No imported cheats to clear.", Toast.LENGTH_SHORT).show();
        refresh();
    }

    private void importModUri(Uri uri, String displayName) {
        final String name = ModImporter.nameFromPickedDisplayName(displayName != null ? displayName : "mod.zip");
        Toast.makeText(this, "Extracting mod: " + name + "...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            File staging = new File(getCacheDir(), "mod-stage-" + System.currentTimeMillis());
            try {
                staging.mkdirs();
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new IOException("Could not open mod archive");
                    ModImporter.extractZip(in, staging, 0L, (d, total, f) -> {});
                }
                File modsRoot = ModRuntime.modsRoot(modHomeDir());
                Game g = findGame();
                Map<String, String> gameBuilds = (g != null && g.packDir != null)
                        ? ModdedBuild.buildIds(new File(g.packDir)) : Collections.emptyMap();
                ModImporter.Result res = ModImporter.importFrom(staging, modsRoot, activeTitleId(), name, gameBuilds, (d, total, f) -> {});
                runOnUiThread(() -> {
                    if (res.ok) {
                        Toast.makeText(this, "Mod installed: " + res.modName + " (" + res.kind + ")", Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(this, "Mod import failed: " + res.error, Toast.LENGTH_LONG).show();
                    }
                    refresh();
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Mod import error: " + e.getMessage(), Toast.LENGTH_LONG).show());
            } finally {
                ModStore.deleteQuietly(staging);
            }
        }).start();
    }

    private void startModBuild() {
        if (modBuilding || ModBuildPipeline.running() != 0 || building || BuildPipeline.running() != 0) return;
        Game g = findGame();
        if (g == null || g.packDir == null || g.gameDir == null) {
            Toast.makeText(this, "Install and prepare the base game first.", Toast.LENGTH_LONG).show();
            return;
        }
        File home = modHomeDir();
        List<ModStore.Mod> mods = ModRuntime.mods(home, activeTitleId());
        List<ModStore.Mod> codeMods = ModStore.enabledCodeMods(mods);
        if (codeMods.isEmpty()) {
            Toast.makeText(this, "No code mods are enabled.", Toast.LENGTH_SHORT).show();
            return;
        }
        File normalPack = new File(g.packDir);
        List<String> normalMods = ModdedBuild.normalModules(normalPack);
        if (normalMods == null) {
            Toast.makeText(this, "Base pack is missing module list. Rebuild the base game first.", Toast.LENGTH_LONG).show();
            return;
        }
        ModBuild.Plan plan = ModBuild.compose(normalMods, codeMods, BuildConfig.NX_GENERIC_HOST);
        if (plan.refusal != null) {
            Toast.makeText(this, plan.refusal, Toast.LENGTH_LONG).show();
            return;
        }
        String variantId = ModStore.variantId(activeTitleId(), codeMods);
        ModBuildRequest req = new ModBuildRequest();
        req.titleId = GAME_TITLE_ID;
        req.name = activeGameName();
        req.variantId = variantId;
        req.dump = new File(g.gameDir);
        req.normalPack = normalPack;
        req.workDir = ModdedBuild.workDir(home, variantId);
        req.packDir = AppStorage.pack(this, variantId);
        req.modArgs = ModdedBuild.rewriteArgvJoined(plan);

        modBuilding = true;
        modBuildBtn.setEnabled(false);
        modBuildBtn.setAlpha(0.45f);
        modBuildBtn.setText("BUILDING MODDED VARIANT...");
        modBuildProgress.setVisibility(View.VISIBLE);
        modBuildProgress.setProgress(0);
        modBuildStatus.setVisibility(View.VISIBLE);
        modBuildStatus.setText("Starting code-mod build...");

        ModBuildPipeline.start(this, req, new BuildListener() {
            @Override public void progress(String step, int percent, String detail) {
                runOnUiThread(() -> {
                    modBuildProgress.setProgress(Math.max(0, Math.min(100, percent)));
                    modBuildStatus.setText(percent + "% — " + (detail != null && !detail.isEmpty() ? detail : step));
                });
            }

            @Override public void done(boolean ok, String message, String code) {
                runOnUiThread(() -> {
                    modBuilding = false;
                    modBuildProgress.setProgress(ok ? 100 : 0);
                    modBuildStatus.setText(ok ? "Code-mod build ready!" : "Code-mod build failed: " + message);
                    refresh();
                });
            }
        });
    }

    private void refreshModsAndCheatsUI() {
        // ---- Cheats list ----
        cheatsListContainer.removeAllViews();
        cheatsMasterCheck.setChecked(Prefs.cheats(this, activeTitleId()));
        File cFolder = cheatsFolder();
        Game g = findGame();
        String build = primaryBuildId();
        List<Cheats.Entry> entries = Collections.emptyList();
        if (build != null && g != null && g.packDir != null) {
            try {
                File shipped = Cheats.packFile(new File(g.packDir), build);
                List<File> modCheats = ModRuntime.cheatsDirs(modHomeDir(), activeTitleId(), new File(g.packDir));
                List<Cheats.Entry> parsed = ModCheats.install(shipped, cFolder, build, Prefs.cheatsOn(this, activeTitleId()), modCheats, null);
                if (parsed != null) entries = parsed;
            } catch (Exception ignored) {}
        }
        List<File> imported = Cheats.importedFiles(cFolder);
        if (entries.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(imported.isEmpty()
                    ? "No cheat files loaded. Import an Atmosphere .txt or .zip cheat file."
                    : imported.size() + " cheat file(s) imported (will load when game pack matches build ID).");
            empty.setTextColor(COL_SUBTEXT);
            empty.setTextSize(11.5f);
            cheatsListContainer.addView(empty);
        } else {
            Set<String> onSet = Prefs.cheatsOn(this, activeTitleId());
            int shown = 0;
            for (Cheats.Entry e : entries) {
                if (!e.toggles()) continue;
                CheckBox cb = new CheckBox(this);
                cb.setText(e.name);
                cb.setTextColor(COL_TEXT);
                cb.setTextSize(12.5f);
                cb.setChecked(onSet.contains(e.key));
                cb.setOnCheckedChangeListener((b, isOn) -> Prefs.cheatOn(this, activeTitleId(), e.key, isOn));
                cheatsListContainer.addView(cb);
                if (++shown >= 40) {
                    TextView more = new TextView(this);
                    more.setText("...and more available in the in-game side panel.");
                    more.setTextColor(COL_SUBTEXT);
                    more.setTextSize(11);
                    cheatsListContainer.addView(more);
                    break;
                }
            }
        }

        // ---- Mods list ----
        modsListContainer.removeAllViews();
        File home = modHomeDir();
        File modsRoot = ModRuntime.modsRoot(home);
        List<ModStore.Mod> mods = ModRuntime.mods(home, activeTitleId());
        if (mods.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No mods installed. Tap Import Mod (.zip) to add RomFS, ExeFS, or IPS mods.");
            empty.setTextColor(COL_SUBTEXT);
            empty.setTextSize(11.5f);
            modsListContainer.addView(empty);
        } else {
            for (ModStore.Mod m : mods) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                String tag = m.hasCode() ? " [Code]" : (m.hasRomfs() ? " [RomFS]" : (m.hasCheats() ? " [Cheats]" : ""));
                CheckBox cb = new CheckBox(this);
                cb.setText(m.name + tag);
                cb.setTextColor(COL_TEXT);
                cb.setTextSize(12.5f);
                cb.setChecked(m.enabled);
                cb.setOnCheckedChangeListener((b, isOn) -> {
                    try {
                        ModStore.setEnabled(modsRoot, activeTitleId(), m.dir.getName(), isOn);
                        refresh();
                    } catch (IOException ex) {
                        Toast.makeText(this, "Could not update mod: " + ex.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
                Button del = makeSecondaryButton("✕"); del.setPadding(0, 0, 0, 0); del.setMinWidth(0); del.setMinHeight(0);
                del.setOnClickListener(v -> {
                    try {
                        ModStore.remove(modsRoot, activeTitleId(), m.dir.getName());
                        Toast.makeText(this, "Removed mod: " + m.name, Toast.LENGTH_SHORT).show();
                        refresh();
                    } catch (IOException ex) {
                        Toast.makeText(this, "Remove failed: " + ex.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
                row.addView(cb, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(del, new LinearLayout.LayoutParams(px(40), px(34)));
                modsListContainer.addView(row);
            }
        }

        // Code-mod build bar
        boolean needsBuild = ModStore.needsBuild(mods);
        if (needsBuild) {
            List<ModStore.Mod> codeMods = ModStore.enabledCodeMods(mods);
            String variantId = ModStore.variantId(activeTitleId(), codeMods);
            File variantPack = AppStorage.pack(this, variantId);
            String prob = ModdedBuild.variantProblem(variantPack);
            boolean ready = prob == null;
            boolean mBusy = modBuilding || ModBuildPipeline.running() != 0;
            modBuildStatus.setVisibility(View.VISIBLE);
            modBuildStatus.setTextColor(ready ? COL_OK : COL_GOLD);
            if (!mBusy) {
                modBuildStatus.setText(ready
                        ? "Code-mod build ready — active on next PLAY."
                        : "Enabled code mod(s) need a quick variant build before launching.");
                modBuildProgress.setVisibility(View.GONE);
            }
            modBuildBtn.setVisibility(ready && !mBusy ? View.GONE : View.VISIBLE);
            modBuildBtn.setEnabled(!mBusy);
            modBuildBtn.setAlpha(mBusy ? 0.45f : 1f);
            modBuildBtn.setText(mBusy ? "BUILDING MODDED VARIANT..." : "BUILD WITH CODE MODS");
        } else {
            modBuildStatus.setVisibility(View.GONE);
            modBuildProgress.setVisibility(View.GONE);
            modBuildBtn.setVisibility(View.GONE);
        }
    }

    private boolean readTouchBool(SharedPreferences tp, String key, boolean def) {
        String k = ControllerSettings.gameKey(key, activeTitleId());
        return tp.contains(k) ? tp.getBoolean(k, def) : tp.getBoolean(key, def);
    }

    private void writeTouchBool(String key, boolean on) {
        Prefs.open(this, "touch_controls").edit().putBoolean(ControllerSettings.gameKey(key, activeTitleId()), on).commit();
    }

    private void openVisualTouchEditor() {
        Dialog d = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF0A0506);
        TouchControls tc = TouchControls.withoutHost(this);
        tc.setGame(activeTitleId());
        tc.setMode(TouchControls.MODE_ON);
        tc.setPicture(Prefs.stretch(this, activeTitleId()), Prefs.pictureSize(this, activeTitleId()));
        tc.onEditEnd = () -> {
            d.dismiss();
            refresh();
        };
        root.addView(tc, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        d.setContentView(root);
        d.show();
        tc.post(tc::startEditLayout);
    }

    private void resetTouchLayout() {
        new AlertDialog.Builder(this)
                .setTitle("Reset On-Screen Controls?")
                .setMessage("Reset button positions, sizes, colors, and hidden buttons back to defaults?")
                .setPositiveButton("Reset", (d, w) -> {
                    SharedPreferences tp = Prefs.open(this, "touch_controls");
                    SharedPreferences.Editor e = tp.edit();
                    for (String k : new ArrayList<>(tp.getAll().keySet())) {
                        if (k.startsWith("layout") || k.startsWith("picture@") || k.endsWith("@" + activeTitleId())) {
                            e.remove(k);
                        }
                    }
                    e.commit();
                    Toast.makeText(this, "On-screen controls reset to defaults.", Toast.LENGTH_SHORT).show();
                    refresh();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void cycleAutoHide() {
        SharedPreferences tp = Prefs.open(this, "touch_controls");
        String k = ControllerSettings.gameKey("hide_after", activeTitleId());
        int cur = tp.getInt(k, ControllerSettings.HIDE_AFTER);
        int idx = 0;
        for (int i = 0; i < AutoHide.AFTER.length; i++) if (AutoHide.AFTER[i] == cur) { idx = i; break; }
        int next = AutoHide.AFTER[(idx + 1) % AutoHide.AFTER.length];
        tp.edit().putInt(k, next).commit();
        refresh();
    }

    private void cycleSwipeSens() {
        float[] vals = {0.5f, 1.0f, 1.5f, 2.0f};
        SharedPreferences tp = Prefs.open(this, "touch_controls");
        String k = ControllerSettings.gameKey("swipe", activeTitleId());
        float cur = tp.getFloat(k, ControllerSettings.SWIPE);
        int idx = 1;
        for (int i = 0; i < vals.length; i++) if (Math.abs(vals[i] - cur) < 0.1f) { idx = i; break; }
        tp.edit().putFloat(k, vals[(idx + 1) % vals.length]).commit();
        refresh();
    }

    private void cycleGridSize() {
        SharedPreferences tp = Prefs.open(this, "touch_controls");
        int cur = tp.getInt("grid_size", ControllerSettings.GRID_DP);
        int idx = 2;
        for (int i = 0; i < ControllerSettings.GRID_SIZES.length; i++) {
            if (ControllerSettings.GRID_SIZES[i] == cur) { idx = i; break; }
        }
        int next = ControllerSettings.GRID_SIZES[(idx + 1) % ControllerSettings.GRID_SIZES.length];
        tp.edit().putInt("grid_size", next).commit();
        refresh();
    }

    private void cyclePanelShortcut() {
        int cur = Prefs.panelPad(this);
        Prefs.panelPad(this, (cur + 1) % PadPanel.OPEN_NAMES.length);
        refresh();
    }

    private void cyclePictureSize() {
        int cur = Prefs.pictureSize(this, activeTitleId());
        int next = cur - 10;
        if (next < PictureFit.SIZE_MIN) next = PictureFit.SIZE_MAX;
        Prefs.pictureSize(this, activeTitleId(), next);
        refresh();
    }

    private void cycleRotation() {
        Prefs.rotationAuto(this, !Prefs.rotationAuto(this));
        refresh();
    }

    private void openLsfgDialog() {
        if (!BuildConfig.NX_LSFG) {
            Toast.makeText(this, "LSFG is not enabled in this build.", Toast.LENGTH_LONG).show();
            return;
        }
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(px(18), px(12), px(18), px(12));
        Lsfg.find(this);
        Lsfg.rows(this, box, Lsfg.note, () -> {});
        sv.addView(box);
        new AlertDialog.Builder(this)
                .setTitle("Frame Generation (LSFG)")
                .setView(sv)
                .setPositiveButton("Done", (d, w) -> refresh())
                .show();
    }

    private void installLsfgDll(Uri uri) {
        String err = Lsfg.install(this, uri);
        Toast.makeText(this, err == null ? "Lossless.dll installed!" : "DLL error: " + err, Toast.LENGTH_LONG).show();
        refresh();
    }

    private void openOverlayItemsDialog() {
        String[] labels = new String[Overlay.ITEMS.length];
        boolean[] checked = new boolean[Overlay.ITEMS.length];
        for (int i = 0; i < Overlay.ITEMS.length; i++) {
            labels[i] = Overlay.ITEMS[i][1];
            checked[i] = Prefs.overlayItem(this, Overlay.ITEMS[i][0]);
        }
        new AlertDialog.Builder(this)
                .setTitle("Overlay Telemetry Items")
                .setMultiChoiceItems(labels, checked, (d, which, isChecked) -> {
                    Prefs.overlayItem(this, Overlay.ITEMS[which][0], isChecked);
                })
                .setPositiveButton("Done", (d, w) -> refresh())
                .show();
    }

    private File activeSaveDir() {
        String p = Prefs.folder(this, "save_" + activeTitleId());
        File base = p != null ? new File(p) : AppStorage.save(this, activeTitleId());
        return Users.saveDir(base, Users.defaultUid(this));
    }

    private File activeBackupsDir() {
        Game g = findGame();
        File shared = g != null && g.gameDir != null ? Prefs.backupsDir(new File(g.gameDir), activeTitleId()) : null;
        return (shared != null && !SaveZip.export(shared, AppStorage.root(this), SaveZip.writable(shared)))
                ? shared : SaveZip.appBackups(AppStorage.root(this), activeTitleId());
    }

    private void backupSaveNow() {
        Toast.makeText(this, "Backing up save...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                File save = activeSaveDir();
                File backups = activeBackupsDir();
                String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(new Date());
                SaveStore.Backup b = SaveStore.backup(save, backups, stamp);
                runOnUiThread(() -> {
                    Toast.makeText(this, "Save backed up: " + b.name + " (" + b.files + " files)", Toast.LENGTH_LONG).show();
                    refresh();
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Backup failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void openRestoreBackupDialog() {
        List<SaveStore.Backup> list = SaveStore.list(activeBackupsDir());
        if (list.isEmpty()) {
            Toast.makeText(this, "No save backups found yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] items = new String[list.size()];
        for (int i = 0; i < list.size(); i++) {
            SaveStore.Backup b = list.get(i);
            items[i] = b.name + " (" + b.files + " files)";
        }
        new AlertDialog.Builder(this)
                .setTitle("Restore Save Backup")
                .setItems(items, (d, which) -> {
                    SaveStore.Backup pick = list.get(which);
                    new AlertDialog.Builder(this)
                            .setTitle("Restore " + pick.name + "?")
                            .setMessage("Your current save will be automatically backed up first.")
                            .setPositiveButton("Restore", (d2, w2) -> {
                                new Thread(() -> {
                                    try {
                                        String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(new Date());
                                        SaveStore.restore(pick.dir, activeSaveDir(), activeBackupsDir(), stamp);
                                        runOnUiThread(() -> {
                                            Toast.makeText(this, "Restored backup: " + pick.name, Toast.LENGTH_LONG).show();
                                            refresh();
                                        });
                                    } catch (Exception e) {
                                        runOnUiThread(() -> Toast.makeText(this, "Restore failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
                                    }
                                }).start();
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void startExportSaveZip() {
        new Thread(() -> {
            try {
                String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(new Date());
                SaveStore.Backup b = SaveStore.backup(activeSaveDir(), activeBackupsDir(), stamp);
                pendingExportBackup = b.dir;
                runOnUiThread(() -> {
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("application/zip");
                    i.putExtra(Intent.EXTRA_TITLE, SaveZip.zipName(activeTitleId(), b.name));
                    startActivityForResult(i, REQ_SAVE_EXPORT);
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Export prepare failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void finishExportSaveZip(Uri uri) {
        File dir = pendingExportBackup;
        pendingExportBackup = null;
        if (dir == null) return;
        new Thread(() -> {
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                if (out == null) throw new IOException("Cannot write destination file");
                SaveZip.write(dir, out);
                runOnUiThread(() -> {
                    Toast.makeText(this, "Save exported to .zip!", Toast.LENGTH_LONG).show();
                    refresh();
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void importSaveZip(Uri uri) {
        Toast.makeText(this, "Importing save .zip...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            File stage = new File(getCacheDir(), "save-import-" + System.currentTimeMillis());
            try {
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new IOException("Cannot read zip");
                    SaveZip.unpack(in, stage);
                }
                File root = SaveZip.importRoot(stage);
                String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(new Date());
                SaveStore.restore(root, activeSaveDir(), activeBackupsDir(), stamp);
                runOnUiThread(() -> {
                    Toast.makeText(this, "Save imported! Previous save was backed up automatically.", Toast.LENGTH_LONG).show();
                    refresh();
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Save import failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            } finally {
                ModStore.deleteQuietly(stage);
            }
        }).start();
    }

    private void openGameLanguageDialog() {
        String[] labels = new String[GameLanguage.NAMES.length + 1];
        labels[0] = "Phone's language (Default)";
        System.arraycopy(GameLanguage.NAMES, 0, labels, 1, GameLanguage.NAMES.length);
        new AlertDialog.Builder(this)
                .setTitle("Game Language")
                .setItems(labels, (d, which) -> {
                    Prefs.gameLang(this, activeTitleId(), which == 0 ? null : GameLanguage.CODES[which - 1]);
                    refresh();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openUserProfileDialog() {
        List<Users.User> users = Users.list(this);
        String defUid = Users.defaultUid(this);
        String[] items = new String[users.size() + 2];
        for (int i = 0; i < users.size(); i++) {
            Users.User u = users.get(i);
            items[i] = u.name + (u.uid.equals(defUid) ? " (Active)" : "");
        }
        items[users.size()] = "+ Rename Active Profile";
        items[users.size() + 1] = "+ Add New Profile";
        new AlertDialog.Builder(this)
                .setTitle("Switch User Profiles")
                .setItems(items, (d, which) -> {
                    if (which < users.size()) {
                        Users.setDefault(this, users.get(which).uid);
                        Toast.makeText(this, "Active profile: " + users.get(which).name, Toast.LENGTH_SHORT).show();
                        refresh();
                    } else if (which == users.size()) {
                        EditText et = new EditText(this);
                        for (Users.User u : users) if (u.uid.equals(defUid)) et.setText(u.name);
                        new AlertDialog.Builder(this)
                                .setTitle("Rename Active Profile")
                                .setView(et)
                                .setPositiveButton("Save", (d2, w2) -> {
                                    String nm = Users.clean(et.getText().toString());
                                    if (!nm.isEmpty()) Users.rename(this, defUid, nm);
                                    refresh();
                                })
                                .setNegativeButton("Cancel", null)
                                .show();
                    } else {
                        EditText et = new EditText(this);
                        et.setHint("Profile name");
                        new AlertDialog.Builder(this)
                                .setTitle("Add New Profile")
                                .setView(et)
                                .setPositiveButton("Add", (d2, w2) -> {
                                    String nm = Users.clean(et.getText().toString());
                                    if (!nm.isEmpty()) {
                                        Users.User created = Users.add(this, nm);
                                        if (created != null) Users.setDefault(this, created.uid);
                                    }
                                    refresh();
                                })
                                .setNegativeButton("Cancel", null)
                                .show();
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void openCustomEnvDialog() {
        EditText et = new EditText(this);
        et.setMinLines(4);
        et.setHint("KEY=VALUE (one per line, e.g. DM_VK_CRT=2)");
        et.setText(Prefs.gameEnv(this, activeTitleId()));
        new AlertDialog.Builder(this)
                .setTitle("Advanced Environment Variables")
                .setView(et)
                .setPositiveButton("Save", (d, w) -> {
                    Prefs.gameEnv(this, activeTitleId(), et.getText().toString());
                    refresh();
                })
                .setNeutralButton("Clear", (d, w) -> {
                    Prefs.gameEnv(this, activeTitleId(), "");
                    refresh();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void refresh() {
        // Graphics values
        int cm = ScreenMode.mode(this, activeTitleId());
        consoleModeVal.setText(ScreenMode.SHORT[cm] + (cm == 0 ? " (up to 1080p)" : " (up to 720p)"));

        if (Prefs.limited(activeTitleId())) {
            fpsCapVal.setText(Prefs.paceLabel(Prefs.paceCap(this, activeTitleId())));
        } else {
            int fc = Prefs.fpsCap(this, activeTitleId());
            fpsCapVal.setText(fc <= 0 ? "Game owned" : fc + " fps");
        }

        int q = ResScale.quarters(this, activeTitleId());
        String rl = "1.0x";
        for (int i = 0; i < RES_QUARTERS.length; i++) if (RES_QUARTERS[i] == q) rl = RES_LABELS[i];
        resScaleVal.setText(rl);

        int up = GameUpscaler.mode(this, activeTitleId());
        String upName = GameUpscaler.MODES[up];
        int paren = upName.indexOf(" (");
        upscalerVal.setText(paren > 0 ? upName.substring(0, paren) : upName);

        crtFilterVal.setText(CrtFilter.label(CrtFilter.mode(this, activeTitleId())));

        GpuDriver.Info drv = GpuDriver.selected(this, activeTitleId());
        driverVal.setText(drv != null ? drv.label() : "System Vulkan Driver");

        Game readyGame = findGame();
        if (readyGame != null && readyGame.packDir != null) {
            File lib = ShaderLibs.playable(new File(readyGame.packDir), activeTitleId(),
                    BuildConfig.NX_DMSH_VK_CHAIN, BuildConfig.NX_DMSH_VK_ABI, BuildConfig.NX_DMSH_VK_ABI_COMPAT);
            if (lib != null && lib.isFile()) {
                long mb = Math.max(1L, lib.length() / (1024L * 1024L));
                shaderStatusVal.setText("Ready (" + mb + " MB · v-" + BuildConfig.NX_DMSH_VK_CHAIN + ")");
                shaderStatusVal.setTextColor(COL_OK);
            } else {
                shaderStatusVal.setText("Needs shader preparation");
                shaderStatusVal.setTextColor(COL_GOLD);
            }
        } else {
            shaderStatusVal.setText("Not built yet");
            shaderStatusVal.setTextColor(COL_SUBTEXT);
        }
        asyncShaderCheck.setChecked(Prefs.psoAsync(this, activeTitleId()));
        stretchCheck.setChecked(Prefs.stretch(this, activeTitleId()));
        fpsOverlayCheck.setChecked(Prefs.overlay(this));
        pinThreadsCheck.setChecked(Prefs.pinThreads(this, activeTitleId()));
        ramSaverCheck.setChecked(Prefs.ramSaver(this, activeTitleId()));
        pauseOnBgCheck.setChecked(Prefs.pauseOnReturn(this, activeTitleId()));

        if (!BuildConfig.NX_LSFG) {
            lsfgVal.setText("Disabled in build");
        } else if (Lsfg.on(this)) {
            int tgt = Lsfg.target(this);
            lsfgVal.setText("On (" + (tgt == 0 ? Lsfg.multiplier(this) + "x" : tgt + " fps target") + ", " + Lsfg.flow(this) + "% flow)");
        } else {
            lsfgVal.setText("Off");
        }
        File dll = Lsfg.find(this);
        lsfgDllVal.setText(dll != null ? "Installed" : "Not found (select Lossless.dll)");
        lsfgDllVal.setTextColor(dll != null ? COL_OK : COL_SUBTEXT);

        pictureSizeVal.setText(Prefs.pictureSize(this, activeTitleId()) + "%");
        rotationVal.setText(Prefs.ROTATION_NAMES[Prefs.rotationAuto(this) ? 1 : 0]);
        int ovCount = 0;
        for (String[] it : Overlay.ITEMS) if (Prefs.overlayItem(this, it[0])) ovCount++;
        overlayItemsVal.setText(ovCount + " of " + Overlay.ITEMS.length + " items enabled");

        // Controls values
        int tm = TouchControls.mode(this, activeTitleId());
        touchModeVal.setText(TouchControls.MODE_NAMES[tm]);
        SharedPreferences tp = Prefs.open(this, "touch_controls");
        float op = tp.getFloat(ControllerSettings.gameKey("opacity", activeTitleId()), ControllerSettings.OPACITY);
        float sc = tp.getFloat(ControllerSettings.gameKey("scale", activeTitleId()), ControllerSettings.SIZE);
        int opPct = Math.max(10, Math.min(100, Math.round(op * 100)));
        int scPct = Math.max(50, Math.min(150, Math.round(sc * 100)));
        touchOpacitySeek.setProgress(opPct - 10);
        touchOpacityVal.setText("Touch Opacity: " + opPct + "%");
        touchSizeSeek.setProgress(scPct - 50);
        touchSizeVal.setText("Touch Button Size: " + scPct + "%");

        String ls = TouchControls.stickMode(this, false);
        String lsLabel = "Fixed";
        for (int i = 0; i < LEFT_STICK_MODES.length; i++) if (LEFT_STICK_MODES[i].equals(ls)) lsLabel = LEFT_STICK_LABELS[i];
        leftStickVal.setText(lsLabel);

        String rs = TouchControls.stickMode(this, true);
        String rsLabel = "Fixed";
        for (int i = 0; i < RIGHT_STICK_MODES.length; i++) if (RIGHT_STICK_MODES[i].equals(rs)) rsLabel = RIGHT_STICK_LABELS[i];
        rightStickVal.setText(rsLabel);

        int ah = tp.getInt(ControllerSettings.gameKey("hide_after", activeTitleId()), ControllerSettings.HIDE_AFTER);
        autoHideVal.setText(ah == 0 ? "Off" : ah + " seconds");
        float sw = tp.getFloat(ControllerSettings.gameKey("swipe", activeTitleId()), ControllerSettings.SWIPE);
        swipeSensVal.setText(String.format(Locale.US, "%.1fx", sw));
        int gs = tp.getInt("grid_size", ControllerSettings.GRID_DP);
        gridSizeVal.setText(gs + " dp");
        hapticsCheck.setChecked(readTouchBool(tp, "haptics", ControllerSettings.HAPTICS));
        fitScreenCheck.setChecked(readTouchBool(tp, "fit", ControllerSettings.FIT));
        quickHideBtnCheck.setChecked(readTouchBool(tp, "button", ControllerSettings.BUTTON));
        touchBesideCheck.setChecked(readTouchBool(tp, "beside", ControllerSettings.BESIDE));
        snapGridCheck.setChecked(tp.getBoolean("grid", ControllerSettings.GRID));
        panelShortcutVal.setText(PadPanel.OPEN_NAMES[Prefs.panelPad(this)]);

                String pm = Prefs.padMap(this, activeTitleId());
        if (pm == null || pm.isEmpty()) {
            padLayoutVal.setText("Nintendo (By Position)");
            padCustomVal.setText("Default layout");
        } else if (Prefs.PEANUTS_PAD_MAP.equals(pm)) {
            padLayoutVal.setText("Xbox / PS (By Label: A=A, B=B, X=X, Y=Y)");
            padCustomVal.setText("Xbox / PS preset");
        } else if ("BUTTON_A=A,BUTTON_B=B".equals(pm)) {
            padLayoutVal.setText("Swap A / B Only");
            padCustomVal.setText("A/B swapped");
        } else {
            padLayoutVal.setText("Custom");
            padCustomVal.setText("Custom mapping active");
        }

        // Data values
        boolean hasStorage = hasAllFilesAccess();
        storageStatus.setText(hasStorage ? "Granted (direct zero-copy storage)" : "Required — tap Grant Access");
        storageStatus.setTextColor(hasStorage ? COL_OK : COL_GOLD);

        boolean hasKeys = PeanutsPrefs.keysFile(this).isFile();
        keysStatus.setText(hasKeys ? "Installed" : "Not needed for .nup (required for NSP/XCI)");
        keysStatus.setTextColor(hasKeys ? COL_OK : COL_SUBTEXT);

        boolean hasFw = new File(PeanutsPrefs.fontsDir(this), "standard.ttf").isFile();
        firmwareStatus.setText(hasFw ? "Installed (Switch shared fonts ready)" : "Optional (.zip, requires prod.keys)");
        firmwareStatus.setTextColor(hasFw ? COL_OK : COL_SUBTEXT);

        baseStatus.setText(pendingBaseName != null ? pendingBaseName : "Required (.nup in-place, or .nsp/.xci/.nsz/.xcz)");
        baseStatus.setTextColor(pendingBaseName != null ? COL_OK : COL_SUBTEXT);

        boolean pickedNup = pendingBaseName != null && pendingBaseName.toLowerCase(java.util.Locale.ROOT).endsWith(".nup");
        updateStatus.setText(pickedNup
                ? "Skipped (already inside .nup)"
                : (pendingUpdateName != null ? pendingUpdateName : "Optional (skip if merged or using .nup)"));
        updateStatus.setTextColor(pendingUpdateName != null ? COL_OK : COL_SUBTEXT);

        if (pickedNup) {
            dlcsStatus.setText("Skipped (already inside .nup)");
            dlcsStatus.setTextColor(COL_SUBTEXT);
        } else if (!pendingDlcUris.isEmpty()) {
            dlcsStatus.setText(pendingDlcUris.size() + " DLC file(s) selected");
            dlcsStatus.setTextColor(COL_OK);
        } else {
            dlcsStatus.setText("Optional (multi-select supported)");
            dlcsStatus.setTextColor(COL_SUBTEXT);
        }

        // Saves, Language, Profile, Env
        List<SaveStore.Backup> bkps = SaveStore.list(activeBackupsDir());
        saveStatusVal.setText(bkps.isEmpty() ? "No backups yet" : bkps.size() + " backup(s) · latest: " + bkps.get(0).name);
        saveStatusVal.setTextColor(bkps.isEmpty() ? COL_SUBTEXT : COL_OK);

        String langChoice = Prefs.gameLang(this, activeTitleId());
        gameLangVal.setText(GameLanguage.label(langChoice, Locale.getDefault().toLanguageTag()));

        String activeUid = Users.defaultUid(this);
        String activeName = "Player";
        for (Users.User u : Users.list(this)) if (u.uid.equals(activeUid)) activeName = u.name;
        userProfileVal.setText(activeName + " (" + Users.list(this).size() + " profile(s))");

        String envText = Prefs.gameEnv(this, activeTitleId());
        if (envText == null || envText.isEmpty()) {
            customEnvVal.setText("None");
        } else {
            int lines = envText.split("\n").length;
            customEnvVal.setText(lines + " custom line(s) active");
        }

                // Tabs visibility
        styleTab(tabGraphicsBtn, activeTab == 0);
        styleTab(tabControlsBtn, activeTab == 1);
        styleTab(tabModsBtn, activeTab == 2);
        styleTab(tabDataBtn, activeTab == 3);
        tabGraphics.setVisibility(activeTab == 0 ? View.VISIBLE : View.GONE);
        tabControls.setVisibility(activeTab == 1 ? View.VISIBLE : View.GONE);
        tabMods.setVisibility(activeTab == 2 ? View.VISIBLE : View.GONE);
        tabData.setVisibility(activeTab == 3 ? View.VISIBLE : View.GONE);
        refreshModsAndCheatsUI();

        boolean busy = building || BuildPipeline.running() != 0;
        installBtn.setEnabled(!busy);
        installBtn.setAlpha(busy ? 0.45f : 1f);
        installBtn.setText(busy ? "PREPARING GAME..." : "INSTALL & PREPARE GAME");

        // Main menu vs first-time setup
        Game ready = findGame();
        if (ready != null) {
            readyBar.setVisibility(View.VISIBLE);
            optionsCard.setVisibility((optionsOpen || busy) ? View.VISIBLE : View.GONE);
            optionsToggleBtn.setText(optionsOpen ? "HIDE OPTIONS" : "OPTIONS & CONTROLS");
        } else {
            readyBar.setVisibility(View.GONE);
            optionsCard.setVisibility(View.VISIBLE);
        }
    }

    private void launchGame(Game g) {
        String packPath = g.packDir;
        try {
            File home = modHomeDir();
            List<ModStore.Mod> codeMods = ModStore.enabledCodeMods(ModRuntime.mods(home, g.titleId));
            if (!codeMods.isEmpty()) {
                File variantPack = AppStorage.pack(this, ModStore.variantId(g.titleId, codeMods));
                if (ModdedBuild.variantProblem(variantPack) == null) {
                    packPath = variantPack.getPath();
                } else {
                    Toast.makeText(this, "Code mods not built yet — launching without code mods.", Toast.LENGTH_LONG).show();
                }
            }
        } catch (Exception ignored) {}
        Intent i = new Intent(this, GameActivity.class)
                .putExtra("title_id", g.titleId)
                .putExtra("name", activeGameName())
                .putExtra("game", g.gameDir)
                .putExtra("pack", packPath);
        startActivity(i);
    }
}
