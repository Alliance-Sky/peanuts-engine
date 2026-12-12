package dev.nxnative.android;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;

import java.util.List;

/** Headless process-exit inspection helper for PackService. */
final class ExitWatch {
    private ExitWatch() {}

    static ApplicationExitInfo exitInfo(Context c, String process, int pid, long start) {
        ActivityManager am = c.getSystemService(ActivityManager.class);
        if (am == null || pid <= 0 || start <= 0) return null;
        try {
            ApplicationExitInfo first = null;
            for (ApplicationExitInfo e : am.getHistoricalProcessExitReasons(c.getPackageName(), pid, 0)) {
                if (e.getTimestamp() < start) break;   // Android returns the newest exit first
                if (process.equals(e.getProcessName())) first = e;
            }
            return first;
        } catch (RuntimeException ignored) { /* not available: the record alone */ }
        return null;
    }
}
