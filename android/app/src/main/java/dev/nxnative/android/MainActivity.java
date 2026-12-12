package dev.nxnative.android;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import dev.peanuts.PeanutsPrefs;
import dev.peanuts.build.BuildListener;
import dev.peanuts.build.BuildPipeline;
import dev.peanuts.build.BuildRequest;
import dev.peanuts.build.ImporterPort;

/**
 * Minimal Barebones Engine Shell.
 *
 * Fork this Activity (or replace it with your own UI) while keeping the underlying
 * Switch 1 runtime (GameActivity, Native, Vulkan replay), in-app Android build
 * pipeline (BuildPipeline / BuildService / Importer), and ADB troubleshooting
 * hooks (handleAdbIntent / AdbControl / nxrun / SelftestActivity) intact.
 */
public class MainActivity extends Activity {
    private static final int REQ_KEYS = 101;
    private static final int REQ_NSP = 102;

    private TextView statusView;
    private LinearLayout gamesBox;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        float dp = getResources().getDisplayMetrics().density;
        int pad = Math.round(16 * dp);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF121212);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("Switch 1 Base Engine Shell");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(20);
        root.addView(title);

        TextView info = new TextView(this);
        info.setTextColor(0xFFB0B0B0);
        info.setTextSize(12);
        info.setPadding(0, Math.round(4 * dp), 0, Math.round(12 * dp));
        info.setText("Host: " + (BuildConfig.NX_GENERIC_HOST ? "generic" : "per-game")
                + " | Pack engine: " + BuildConfig.NX_PACK_ENGINE
                + " | Shader chain: " + BuildConfig.NX_DMSH_VK_CHAIN);
        root.addView(info);

        statusView = new TextView(this);
        statusView.setTextColor(0xFFE0E0E0);
        statusView.setTextSize(13);
        statusView.setPadding(0, 0, 0, Math.round(12 * dp));
        root.addView(statusView);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button keysBtn = new Button(this);
        keysBtn.setText("Set prod.keys");
        keysBtn.setOnClickListener(v -> pickFile(REQ_KEYS));
        actions.addView(keysBtn);

        Button buildBtn = new Button(this);
        buildBtn.setText("Build NSP / XCI");
        buildBtn.setOnClickListener(v -> pickFile(REQ_NSP));
        actions.addView(buildBtn);

        Button refreshBtn = new Button(this);
        refreshBtn.setText("Refresh");
        refreshBtn.setOnClickListener(v -> refresh());
        actions.addView(refreshBtn);
        root.addView(actions);

        TextView header = new TextView(this);
        header.setText("Prepared Games");
        header.setTextColor(0xFFFFFFFF);
        header.setTextSize(16);
        header.setPadding(0, Math.round(16 * dp), 0, Math.round(8 * dp));
        root.addView(header);

        gamesBox = new LinearLayout(this);
        gamesBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(gamesBox);

        setContentView(scroll);
        refresh();
        handleAdbIntent(getIntent());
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

    /**
     * Headless ADB troubleshooting & automation hook (gated by AdbControl / Prefs.adbControl).
     * Supports android/tools/nxrun and direct am start commands:
     *   --ez selftest true                  Launch Vulkan SelftestActivity
     *   --es gpu_driver_zip <zip>           Install a custom GPU driver zip
     *   --es gpu_driver <name|system>       Select a GPU driver
     *   --es game <folder|.nup>             Register game (auto-finds pack or uses --es pack)
     *   --es pack <pack folder>             Override pack folder for --es game
     *   --es save <save folder>             Override save folder for --es game
     *   --ez run true                       Immediately launch --es game into GameActivity
     */
    private void handleAdbIntent(Intent raw) {
        Intent i = gated(raw);
        if (i == null) return;
        if (Prefs.adbControl(this) && i.getBooleanExtra("selftest", false)) {
            startActivity(new Intent(this, SelftestActivity.class));
            return;
        }
        GpuDriver.fromIntent(this, i);
        String gamePath = i.getStringExtra("game");
        if (gamePath == null || gamePath.isEmpty()) return;
        File dir = new File(gamePath);
        String id;
        try {
            id = Pack.playableIdOf(dir);
        } catch (IOException e) {
            statusView.setText("ADB launch error: " + e.getMessage());
            Log.e("nxnative", "handleAdbIntent: " + e.getMessage());
            return;
        }
        String p = i.getStringExtra("pack");
        File pack = p != null ? new File(p) : Folders.packFor(this, dir, id);
        if (pack == null) {
            String msg = "No pack found for " + id + " next to " + gamePath;
            statusView.setText(msg);
            Log.e("nxnative", "handleAdbIntent: " + msg);
            return;
        }
        Profile prof = Profile.of(id);
        String name = prof != null && prof.name != null && !prof.name.isEmpty() ? prof.name : id;
        Game g = Game.put(this, new Game(id, name, dir.getPath(), pack.getPath()));
        String save = i.getStringExtra("save");
        if (save != null && !save.isEmpty()) Prefs.folder(this, "save_" + id, new File(save).getPath());
        refresh();
        if (i.getBooleanExtra("run", false)) launchGame(g);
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

    private void pickFile(int req) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, req);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (req == REQ_KEYS) {
            installKeys(uri);
        } else if (req == REQ_NSP) {
            startInAppBuild(uri);
        }
    }

    private void installKeys(Uri uri) {
        try {
            File dst = PeanutsPrefs.keysFile(this);
            if (dst.getParentFile() != null) dst.getParentFile().mkdirs();
            try (InputStream in = getContentResolver().openInputStream(uri);
                 FileOutputStream out = new FileOutputStream(dst)) {
                byte[] buf = new byte[8192];
                for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            }
            boolean ok = ImporterPort.ensureKeys(this);
            statusView.setText(ok ? "prod.keys loaded." : "prod.keys saved, importer reported: " + ImporterPort.get().lastError());
        } catch (Exception e) {
            Toast.makeText(this, "Failed to save prod.keys: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void startInAppBuild(Uri uri) {
        if (!ImporterPort.ensureKeys(this)) {
            Toast.makeText(this, "Set prod.keys first.", Toast.LENGTH_SHORT).show();
            return;
        }
        statusView.setText("Copying dump for in-app build...");
        new Thread(() -> {
            try {
                File dir = new File(getFilesDir(), "engine-imports");
                dir.mkdirs();
                File dst = new File(dir, "input-" + System.currentTimeMillis() + ".nsp");
                try (InputStream in = getContentResolver().openInputStream(uri);
                     FileOutputStream out = new FileOutputStream(dst)) {
                    byte[] buf = new byte[65536];
                    for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
                }
                String probed = ImporterPort.get().probe(dst.getPath());
                String titleId = extractField(probed, "title_id");
                String name = extractField(probed, "name");
                if (titleId == null || titleId.isEmpty()) {
                    runOnUiThread(() -> statusView.setText("Could not identify title ID from file."));
                    return;
                }
                BuildRequest req = new BuildRequest();
                req.titleId = titleId.toUpperCase(java.util.Locale.ROOT);
                req.name = (name == null || name.isEmpty()) ? req.titleId : name;
                req.base = dst;
                req.gameDir = dir;
                runOnUiThread(() -> {
                    statusView.setText("Building " + req.name + " (" + req.titleId + ")...");
                    BuildPipeline.start(this, req, new BuildListener() {
                        @Override public void progress(String step, int percent, String detail) {
                            runOnUiThread(() -> statusView.setText("[" + percent + "%] " + step + ": " + detail));
                        }
                        @Override public void done(boolean ok, String message, String code) {
                            runOnUiThread(() -> {
                                statusView.setText(ok ? "Ready: " + message : "Build failed (" + code + "): " + message);
                                if (ok) refresh();
                            });
                        }
                    });
                });
            } catch (Exception e) {
                runOnUiThread(() -> statusView.setText("Import error: " + e.getMessage()));
            }
        }).start();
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

    private void refresh() {
        boolean hasKeys = PeanutsPrefs.keysFile(this).isFile();
        if (statusView.getText().length() == 0) {
            statusView.setText(hasKeys ? "prod.keys present. Ready to build or launch." : "No prod.keys set yet.");
        }
        gamesBox.removeAllViews();
        List<Game> games = Game.load(this);
        if (games.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setTextColor(0xFF888888);
            empty.setText("No prepared games yet. Tap 'Build NSP / XCI' or push a pack from Linux.");
            gamesBox.addView(empty);
            return;
        }
        for (Game g : games) {
            Button b = new Button(this);
            b.setText("Launch: " + g.name + " (" + g.titleId + ")");
            b.setOnClickListener(v -> launchGame(g));
            gamesBox.addView(b);
        }
    }

    private void launchGame(Game g) {
        Intent i = new Intent(this, GameActivity.class)
                .putExtra("title_id", g.titleId)
                .putExtra("name", g.name)
                .putExtra("game", g.gameDir)
                .putExtra("pack", g.packDir);
        startActivity(i);
    }
}