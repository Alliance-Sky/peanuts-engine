package dev.nxnative.android;

import android.content.Context;

import java.io.File;

/**
 * Headless on-device build helper.
 * Preserves {@link Panel#programDue(DumpCheck.Result, Context)} for multi-program .nup builds
 * (called by {@code dev.peanuts.build.Upstream}).
 */
final class Ondevice {
    private Ondevice() {}

    static final class Panel {
        private Panel() {}

        static Job programDue(DumpCheck.Result r, Context c) {
            if (!Nup.isNup(r.dump)) return null;
            try {
                Nup n = Nup.open(r.dump);
                for (int q = 1; q < 16; q++) {
                    if (n.newestOf(q) == null) continue;
                    DumpCheck.Result pr = DumpCheck.checkProgram(r.dump, q, true);
                    if (!pr.ok()) continue;
                    File own = AppStorage.pack(c, pr.titleId);
                    File beside = new File(r.dump.getAbsoluteFile().getParentFile(), pr.titleId + "-work/android-pack");
                    if (new File(own, "pack.tsv").isFile() || new File(beside, "pack.tsv").isFile()) continue;
                    Job j = Job.createProgram(pr, q, own);
                    j.save();
                    return j;
                }
            } catch (Exception e) {
                android.util.Log.w("Ondevice", "program build: " + e.getMessage());
            }
            return null;
        }
    }
}
