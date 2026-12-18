package dev.peanuts.build;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.AssetFileDescriptor;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.List;

import dev.nxnative.android.BuildConfig;
import dev.nxnative.android.ProfileOverride;

/** Makes the generic host's per-title APK assets, and the game's pairs and recorded programs from tools.zip, available as ordinary files to the game and pack processes. */
public final class GenericProfile {
    private GenericProfile() {}

    private static final String TOOLS = "pack/tools.zip";

    public static List<String> envLines(Context c, String titleId) throws IOException {
        return envLines(c, titleId, null);
    }

    /** A pack can supply its own profile.bin; otherwise load from APK assets/profiles/. */
    public static List<String> envLines(Context c, String titleId, File packDir) throws IOException {
        if (!BuildConfig.NX_GENERIC_HOST || titleId == null || titleId.isEmpty()) return Collections.emptyList();
        File dir = new File(c.getFilesDir(), "peanuts/profiles");
        Files.createDirectories(dir.toPath());
        long installed;
        try {
            installed = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).lastUpdateTime;
        } catch (PackageManager.NameNotFoundException e) {
            installed = 0;
        }

        ProfileOverride.init(c.getFilesDir());
        boolean runtimeOverride = ProfileOverride.isActive(titleId);
        long overrideStamp = runtimeOverride ? ProfileOverride.versionStamp() : 0L;

        File override = packDir == null ? null : new File(packDir, "profile.bin");
        File profile;
        if (override != null && override.isFile()) {
            try (InputStream in = new FileInputStream(override)) {
                profile = install(in, new File(dir, titleId + ".mod.profile.bin"), 0);
            }
        } else if (runtimeOverride) {
            File ovBin = ProfileOverride.findProfileBin(titleId);
            if (ovBin != null) {
                File dest = new File(dir, titleId + ".override.profile.bin");
                if (overrideStamp > 0 && dest.isFile() && dest.lastModified() == overrideStamp) {
                    profile = dest;
                } else {
                    try (InputStream in = new FileInputStream(ovBin)) {
                        profile = install(in, dest, overrideStamp);
                    }
                }
            } else {
                File fallback = asset(c, new File(dir, titleId + ".profile.bin"), installed, false);
                if (fallback == null) {
                    throw new IOException("Imported profile for " + titleId + " has no compiled profile.bin yet. Run Setup & Build (or include profile.bin in the profile zip).");
                }
                profile = fallback;
            }
        } else {
            profile = asset(c, new File(dir, titleId + ".profile.bin"), installed, true);
        }

        File seed;
        File ovSeed = runtimeOverride ? ProfileOverride.seedFile(titleId) : null;
        if (ovSeed != null) {
            File dest = new File(dir, titleId + ".override.seed");
            if (overrideStamp > 0 && dest.isFile() && dest.lastModified() == overrideStamp) {
                seed = dest;
            } else {
                try (InputStream in = new FileInputStream(ovSeed)) {
                    seed = install(in, dest, overrideStamp);
                }
            }
        } else {
            seed = asset(c, new File(dir, titleId + ".seed"), installed, false);
        }

        File pairs = runtimeOverride
                ? overridePairs(c, new File(dir, titleId + ".override.pairs"), overrideStamp, installed, titleId, packDir)
                : pairs(c, new File(dir, titleId + ".pairs"), installed, titleId, packDir);

        File programs;
        File ovPrograms = runtimeOverride ? ProfileOverride.programsFile(titleId) : null;
        if (ovPrograms != null) {
            File dest = new File(dir, titleId + ".override.programs");
            if (overrideStamp > 0 && dest.isFile() && dest.lastModified() == overrideStamp) {
                programs = dest;
            } else {
                try (InputStream in = new FileInputStream(ovPrograms)) {
                    programs = install(in, dest, overrideStamp);
                }
            }
        } else {
            programs = asset(c, new File(dir, titleId + ".programs"), installed, false);
        }

        File manifest = runtimeOverride
                ? overrideManifest(c, new File(dir, titleId + ".override.manifest"), overrideStamp, installed, titleId)
                : manifest(c, new File(dir, titleId + ".manifest"), installed, titleId);
        return java.util.Arrays.asList("DM_PROFILE_PATH=" + profile.getPath(),
                "DM_PROFILE_SEED=" + (seed != null && seed.length() > 0 ? seed.getPath() : ""),
                "DM_PROFILE_PAIRS=" + (pairs != null && pairs.length() > 0 ? pairs.getPath() : ""),
                "DM_PROFILE_PROGRAMS=" + (programs != null && programs.length() > 0 ? programs.getPath() : ""),
                "DM_PROFILE_MANIFEST=" + (manifest != null && manifest.length() > 0 ? manifest.getPath() : ""));
    }

    static void forget(File pack) {}

    private static File asset(Context c, File dest, long installed, boolean required) throws IOException {
        if (installed > 0 && dest.isFile() && dest.lastModified() == installed) return dest;
        String path = "profiles/" + dest.getName();
        InputStream stream;
        try {
            stream = c.getAssets().open(path);
        } catch (FileNotFoundException e) {
            if (!required) return null;
            throw new IOException("Missing generic host profile at assets/" + path, e);
        }
        try (InputStream in = stream) {
            return install(in, dest, installed);
        }
    }

    private static File overridePairs(Context c, File dest, long overrideStamp, long installed, String titleId, File packDir) throws IOException {
        File sp = ProfileOverride.file(titleId, "shader_pairs.tsv");
        File pp = ProfileOverride.file(titleId, "pso_pairs.tsv");
        if (sp == null && pp == null) {
            return pairs(c, new File(dest.getParentFile(), titleId + ".pairs"), installed, titleId, packDir);
        }
        if (overrideStamp > 0 && dest.isFile() && dest.lastModified() == overrideStamp) return dest;
        byte[] bytes;
        try (InputStream s1 = sp != null ? new FileInputStream(sp) : null;
             InputStream s2 = pp != null ? new FileInputStream(pp) : null) {
            bytes = ProfilePairs.of(s1, s2);
        }
        return install(new ByteArrayInputStream(bytes), dest, overrideStamp);
    }

    private static File overrideManifest(Context c, File dest, long overrideStamp, long installed, String titleId) throws IOException {
        File mf = ProfileOverride.file(titleId, "pso_manifest.tsv");
        if (mf == null) {
            return manifest(c, new File(dest.getParentFile(), titleId + ".manifest"), installed, titleId);
        }
        if (overrideStamp > 0 && dest.isFile() && dest.lastModified() == overrideStamp) return dest;
        byte[] bytes;
        try (InputStream in = new FileInputStream(mf)) {
            bytes = ProfileManifest.of(in, null);
        }
        return install(new ByteArrayInputStream(bytes), dest, overrideStamp);
    }

    private static File pairs(Context c, File dest, long installed, String titleId, File packDir) throws IOException {
        if (installed > 0 && dest.isFile() && dest.lastModified() == installed) return dest;
        byte[] bytes;
        try (AssetFileDescriptor fd = c.getAssets().openFd(TOOLS); FileInputStream in = fd.createInputStream()) {
            bytes = ProfilePairs.fromZip(in.getChannel(), fd.getStartOffset(), fd.getLength(), titleId);
        } catch (FileNotFoundException notStored) {
            try (InputStream in = c.getAssets().open(TOOLS)) {
                bytes = ProfilePairs.fromStream(in, titleId);
            } catch (FileNotFoundException none) {
                return null;
            }
        }
        return install(new ByteArrayInputStream(bytes), dest, installed);
    }

    private static File manifest(Context c, File dest, long installed, String titleId) throws IOException {
        if (installed > 0 && dest.isFile() && dest.lastModified() == installed) return dest;
        byte[] bytes;
        try (AssetFileDescriptor fd = c.getAssets().openFd(TOOLS); FileInputStream in = fd.createInputStream()) {
            bytes = ProfileManifest.fromZip(in.getChannel(), fd.getStartOffset(), fd.getLength(), titleId);
        } catch (FileNotFoundException notStored) {
            try (InputStream in = c.getAssets().open(TOOLS)) {
                bytes = ProfileManifest.fromStream(in, titleId);
            } catch (FileNotFoundException none) {
                return null;
            }
        }
        return install(new ByteArrayInputStream(bytes), dest, installed);
    }

    private static File install(InputStream in, File dest, long installed) throws IOException {
        File tmp = File.createTempFile(dest.getName(), ".tmp", dest.getParentFile());
        try {
            Files.copy(in, tmp.toPath(), StandardCopyOption.REPLACE_EXISTING);
            if (installed > 0) tmp.setLastModified(installed);
            Files.move(tmp.toPath(), dest.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return dest;
        } finally {
            Files.deleteIfExists(tmp.toPath());
        }
    }
}
