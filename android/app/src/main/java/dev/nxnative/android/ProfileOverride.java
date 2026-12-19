package dev.nxnative.android;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Runtime game profile override stored under <filesDir>/peanuts/profile_override/.
 * Pure Java (no android.* imports) so Profile.java stays compatible with host jvmtest.
 */
public final class ProfileOverride {
    private ProfileOverride() {}

    private static final long MAX_IMPORT_BYTES = 128L * 1024L * 1024L;
    private static final long MAX_EXTRACTED_BYTES = 256L * 1024L * 1024L;
    private static final int MAX_EXTRACTED_FILES = 5000;
    private static final long MAX_GAME_TSV_BYTES = 8L * 1024L * 1024L;
    private static final int DM_PROFILE_MAGIC = 0x504E5052;
    private static final Pattern TITLE_ID_EXACT = Pattern.compile("[0-9A-Fa-f]{16}");
    private static final Pattern TITLE_ID_FIND = Pattern.compile("(?<![0-9A-Fa-f])(0100[0-9A-Fa-f]{12})(?![0-9A-Fa-f])");
    private static final Pattern DIGITS = Pattern.compile("\\d+");
    private static final Pattern DISPLAY_VER = Pattern.compile("\\d+(?:\\.\\d+)+");
    private static final Pattern RES_PRESET_MODE = Pattern.compile("^(floor|fixed):(\\d+)$");
    private static final Pattern HEX16_PREFIX = Pattern.compile("^[0-9a-f]{16}.*");
    private static final Pattern HEX32 = Pattern.compile("[0-9a-f]{32}");
    private static final Set<String> VSYNC_KINDS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "vsyncs_i32", "min_vsyncs_i32", "extra_vsyncs_u8", "mode_u32",
            "ticks_u32", "interval_i32", "interval_mode_u32"
    )));
    // Observation gates served by dm/host (dm/host/dm.h):
    // 21=UE_MALLOC, 22..24=REGION_*, 25=STDALLOC_INIT, 26=UE_REGION, 27=SEAD_RATE, 38=GUEST_LOCK.
    private static final Set<Integer> SUPPORTED_OBS_GATES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            21, 22, 23, 24, 25, 26, 27, 38
    )));

    private static volatile File rootDir;

    public static final class ImportResult {
        public final String titleId;
        public final String name;
        public final int fileCount;

        public ImportResult(String titleId, String name, int fileCount) {
            this.titleId = titleId;
            this.name = name;
            this.fileCount = fileCount;
        }
    }

    public static final class SavedProfile {
        public final String titleId;
        public final String name;
        public final boolean active;
        public final boolean hasCompiledBin;

        public SavedProfile(String titleId, String name, boolean active, boolean hasCompiledBin) {
            this.titleId = titleId;
            this.name = name;
            this.active = active;
            this.hasCompiledBin = hasCompiledBin;
        }
    }

    public static void init(File filesDir) {
        if (filesDir == null) return;
        rootDir = new File(filesDir, "peanuts/profile_override");
    }

    private static File root() {
        return rootDir;
    }

    public static String activeTitleId() {
        File r = root();
        if (r == null) return "";
        File f = new File(r, "active.id");
        if (!f.isFile()) return "";
        try {
            String id = readUtf8(f).trim().toUpperCase(Locale.ROOT);
            return TITLE_ID_EXACT.matcher(id).matches() ? id : "";
        } catch (IOException e) {
            return "";
        }
    }

    /** Returns all saved imported Title IDs under data/<TITLE_ID>/ (sorted uppercase). */
    public static List<String> enabledTitleIds() {
        File r = root();
        if (r == null) return Collections.emptyList();
        File dataRoot = new File(r, "data");
        File[] dirs = dataRoot.listFiles();
        if (dirs == null || dirs.length == 0) return Collections.emptyList();
        List<String> ids = new ArrayList<>();
        for (File d : dirs) {
            if (!d.isDirectory()) continue;
            String id = d.getName().toUpperCase(Locale.ROOT);
            if (!TITLE_ID_EXACT.matcher(id).matches()) continue;
            if (!new File(d, "game.tsv").isFile()) continue;
            ids.add(id);
        }
        Collections.sort(ids);
        return ids;
    }

    public static boolean hasOverride() {
        return !enabledTitleIds().isEmpty();
    }

    /** True if titleId is currently selected as the Setup target override. */
    public static boolean isSetupTarget(String titleId) {
        if (titleId == null || titleId.isEmpty()) return false;
        String target = activeTitleId();
        return !target.isEmpty() && target.equalsIgnoreCase(titleId.trim());
    }

    /** True for every saved imported profile (all imported profiles remain active simultaneously). */
    public static boolean isActive(String titleId) {
        if (titleId == null || titleId.isEmpty()) return false;
        File r = root();
        if (r == null) return false;
        String id = titleId.trim().toUpperCase(Locale.ROOT);
        if (!TITLE_ID_EXACT.matcher(id).matches()) return false;
        return new File(new File(new File(r, "data"), id), "game.tsv").isFile();
    }

    public static long versionStamp() {
        File r = root();
        if (r == null) return 0L;
        File f = new File(r, "active.stamp");
        if (!f.isFile()) return 0L;
        try {
            return Long.parseLong(readUtf8(f).trim());
        } catch (IOException | NumberFormatException e) {
            return 0L;
        }
    }

    private static long bumpStamp(File r) throws IOException {
        long next = Math.max(versionStamp() + 1L, System.currentTimeMillis());
        writeUtf8Atomic(new File(r, "active.stamp"), String.valueOf(next));
        return next;
    }

    public static String activeProfileRow() {
        File r = root();
        if (r == null) return "";
        File f = new File(r, "active.row");
        if (!f.isFile()) return "";
        try {
            String row = readUtf8(f).replace("\r", "").trim();
            int nl = row.indexOf('\n');
            return nl >= 0 ? row.substring(0, nl) : row;
        } catch (IOException e) {
            return "";
        }
    }

    public static String mergeTable(String apkTable) {
        File r = root();
        if (r == null) return apkTable == null ? "" : apkTable;
        List<String> ids = enabledTitleIds();
        if (ids.isEmpty()) return apkTable == null ? "" : apkTable;

        File dataRoot = new File(r, "data");
        Map<String, String> rowsById = new LinkedHashMap<>();
        for (String id : ids) {
            File dir = new File(dataRoot, id);
            try {
                String row = loadOrBuildSavedRow(id, dir);
                if (!row.isEmpty()) rowsById.put(id, row);
            } catch (IOException ignored) {}
        }
        if (rowsById.isEmpty()) return apkTable == null ? "" : apkTable;

        String setupTarget = activeTitleId();
        StringBuilder sb = new StringBuilder();
        Set<String> emitted = new HashSet<>();

        // Keep selected Setup target first so Profile.all().get(0) matches the Setup target.
        if (!setupTarget.isEmpty() && rowsById.containsKey(setupTarget)) {
            sb.append(rowsById.get(setupTarget));
            emitted.add(setupTarget);
        }

        if (apkTable != null && !apkTable.isEmpty()) {
            for (String line : apkTable.split("\n")) {
                if (line.isEmpty()) continue;
                int tab = line.indexOf('\t');
                String lineId = tab > 0 ? line.substring(0, tab).trim().toUpperCase(Locale.ROOT) : "";
                if (!lineId.isEmpty() && emitted.contains(lineId)) continue;
                if (sb.length() > 0) sb.append('\n');
                if (!lineId.isEmpty() && rowsById.containsKey(lineId)) {
                    sb.append(rowsById.get(lineId));
                } else {
                    sb.append(line);
                }
                if (!lineId.isEmpty()) emitted.add(lineId);
            }
        }

        for (Map.Entry<String, String> entry : rowsById.entrySet()) {
            if (emitted.contains(entry.getKey())) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(entry.getValue());
            emitted.add(entry.getKey());
        }
        return sb.toString();
    }

    public static File activeDir(String titleId) {
        if (!isActive(titleId)) return null;
        File r = root();
        if (r == null) return null;
        File d = new File(new File(r, "data"), titleId.trim().toUpperCase(Locale.ROOT));
        return d.isDirectory() ? d : null;
    }

    public static File file(String titleId, String relName) {
        File d = activeDir(titleId);
        if (d == null || relName == null || relName.isEmpty()) return null;
        File f = new File(d, relName);
        return f.isFile() ? f : null;
    }

    public static File profileBinFile(String titleId) {
        File d = activeDir(titleId);
        if (d == null) return null;
        return new File(d, titleId.trim().toUpperCase(Locale.ROOT) + ".profile.bin");
    }

    public static File findProfileBin(String titleId) {
        if (!isActive(titleId)) return null;
        String id = titleId.trim().toUpperCase(Locale.ROOT);
        File a = file(id, id + ".profile.bin");
        if (a != null && a.length() > 0) return a;
        File b = file(id, "profile.bin");
        return (b != null && b.length() > 0) ? b : null;
    }

    public static File seedFile(String titleId) {
        if (!isActive(titleId)) return null;
        String id = titleId.trim().toUpperCase(Locale.ROOT);
        File a = file(id, id + ".seed");
        if (a != null && a.length() > 0) return a;
        File b = file(id, "vk_prewarm.bin");
        return (b != null && b.length() > 0) ? b : null;
    }

    public static File programsFile(String titleId) {
        if (!isActive(titleId)) return null;
        String id = titleId.trim().toUpperCase(Locale.ROOT);
        File a = file(id, id + ".programs");
        if (a != null && a.length() > 0) return a;
        File b = file(id, "vk_programs.bin");
        return (b != null && b.length() > 0) ? b : null;
    }

    public static synchronized void overlayIntoRepo(File repoDir) throws IOException {
        if (repoDir == null || !repoDir.isDirectory()) return;
        File gamesDir = new File(repoDir, "dm/games");
        File stampFile = new File(gamesDir, ".override_stamp");
        File backupRoot = new File(gamesDir, ".override_backup");

        List<String> ids = enabledTitleIds();
        long stamp = versionStamp();
        String expected = ids.isEmpty() ? "" : ("v2:" + stamp + ":" + String.join(",", ids));
        String prev = "";
        if (stampFile.isFile()) {
            try { prev = readUtf8(stampFile).trim(); } catch (IOException ignored) {}
        }
        if (expected.equals(prev)) return;

        // Parse previously overlaid Title IDs (supports both v2 multi-ID and legacy single-ID stamps)
        Set<String> prevIds = new HashSet<>();
        if (!prev.isEmpty()) {
            if (prev.startsWith("v2:")) {
                int secondColon = prev.indexOf(':', 3);
                if (secondColon > 0 && secondColon + 1 < prev.length()) {
                    for (String tok : prev.substring(secondColon + 1).split(",")) {
                        String t = tok.trim().toUpperCase(Locale.ROOT);
                        if (TITLE_ID_EXACT.matcher(t).matches()) prevIds.add(t);
                    }
                }
            } else {
                int colon = prev.indexOf(':');
                String prevId = (colon > 0 ? prev.substring(0, colon) : prev).trim().toUpperCase(Locale.ROOT);
                if (TITLE_ID_EXACT.matcher(prevId).matches()) prevIds.add(prevId);
            }
        }

        // Restore any previously overlaid title directories no longer in the enabled set
        Set<String> currentSet = new HashSet<>(ids);
        for (String prevId : prevIds) {
            if (currentSet.contains(prevId)) continue;
            File prevDst = new File(gamesDir, prevId);
            File prevBackup = new File(backupRoot, prevId);
            File prevNone = new File(backupRoot, prevId + ".none");
            deleteTree(prevDst);
            if (prevBackup.isDirectory()) {
                copyTree(prevBackup, prevDst);
                deleteTree(prevBackup);
            }
            prevNone.delete();
        }

        if (ids.isEmpty()) {
            stampFile.delete();
            return;
        }

        for (String id : ids) {
            File srcDir = activeDir(id);
            if (srcDir == null) continue;
            File dstDir = new File(gamesDir, id);
            File backupDir = new File(backupRoot, id);
            File backupNone = new File(backupRoot, id + ".none");
            if (!backupDir.exists() && !backupNone.exists()) {
                if (dstDir.isDirectory()) {
                    copyTree(dstDir, backupDir);
                } else {
                    writeUtf8Atomic(backupNone, "1");
                }
            }
            deleteTree(dstDir);
            copyTree(srcDir, dstDir);
        }
        writeUtf8Atomic(stampFile, expected);
    }

    /** Lists all saved imported profiles under data/<TITLE_ID>/ sorted alphabetically by game name. */
    public static synchronized List<SavedProfile> listSaved(File filesDir) {
        init(filesDir);
        File r = root();
        if (r == null) return Collections.emptyList();
        new File(r, "import.tmp").delete();
        deleteTree(new File(r, "stage"));
        File dataRoot = new File(r, "data");
        File[] dirs = dataRoot.listFiles();
        if (dirs == null || dirs.length == 0) return Collections.emptyList();
        String activeId = activeTitleId();
        List<SavedProfile> out = new ArrayList<>();
        for (File d : dirs) {
            if (!d.isDirectory()) continue;
            String id = d.getName().toUpperCase(Locale.ROOT);
            if (!TITLE_ID_EXACT.matcher(id).matches()) continue;
            File gameTsv = new File(d, "game.tsv");
            if (!gameTsv.isFile()) continue;
            String name = id;
            try {
                String row = loadOrBuildSavedRow(id, d);
                List<Profile> parsed = Profile.parse(row);
                if (!parsed.isEmpty()) name = parsed.get(0).name;
            } catch (IOException ignored) {}
            boolean hasBin = new File(d, id + ".profile.bin").isFile() || new File(d, "profile.bin").isFile();
            out.add(new SavedProfile(id, name, id.equalsIgnoreCase(activeId), hasBin));
        }
        out.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
        return out;
    }

    /** Activates an already-saved imported profile from data/<TITLE_ID>/. */
    public static synchronized SavedProfile activate(File filesDir, String titleId) throws IOException {
        if (titleId == null || !TITLE_ID_EXACT.matcher(titleId.trim()).matches()) {
            throw new IOException("Invalid Title ID.");
        }
        init(filesDir);
        File r = root();
        String id = titleId.trim().toUpperCase(Locale.ROOT);
        File dir = new File(new File(r, "data"), id);
        if (!dir.isDirectory() || !new File(dir, "game.tsv").isFile()) {
            throw new IOException("Saved profile not found for " + id + ".");
        }
        String row = loadOrBuildSavedRow(id, dir);
        List<Profile> parsed = Profile.parse(row);
        if (parsed.isEmpty()) {
            throw new IOException("Saved profile row failed validation for " + id + ".");
        }
        writeUtf8Atomic(new File(r, "active.id"), id);
        writeUtf8Atomic(new File(r, "active.row"), row);
        bumpStamp(r);
        Profile.reload();
        boolean hasBin = new File(dir, id + ".profile.bin").isFile() || new File(dir, "profile.bin").isFile();
        return new SavedProfile(id, parsed.get(0).name, true, hasBin);
    }

    /** Selects the APK's built-in default profile as Setup target while keeping imported profiles active. */
    public static synchronized void deactivate(File filesDir) throws IOException {
        init(filesDir);
        File r = root();
        if (r != null && r.exists()) {
            new File(r, "active.id").delete();
            new File(r, "active.row").delete();
            bumpStamp(r);
        }
        Profile.reload();
    }

    /** Deletes a single saved imported profile from data/<TITLE_ID>/ and reloads the merged profile table. */
    public static synchronized void remove(File filesDir, String titleId) throws IOException {
        if (titleId == null || !TITLE_ID_EXACT.matcher(titleId.trim()).matches()) return;
        init(filesDir);
        File r = root();
        if (r == null) return;
        String id = titleId.trim().toUpperCase(Locale.ROOT);
        deleteTree(new File(new File(r, "data"), id));
        if (id.equalsIgnoreCase(activeTitleId())) {
            new File(r, "active.id").delete();
            new File(r, "active.row").delete();
        }
        bumpStamp(r);
        Profile.reload();
    }

    /** Restores the APK's built-in default profile (preserves saved imported profiles in Settings -> Profiles). */
    public static synchronized void clear(File filesDir) throws IOException {
        deactivate(filesDir);
    }

    private static String loadOrBuildSavedRow(String id, File dir) throws IOException {
        File cached = new File(dir, ".profile.row");
        if (cached.isFile()) {
            String row = readUtf8(cached).replace("\r", "").trim();
            int nl = row.indexOf('\n');
            if (nl >= 0) row = row.substring(0, nl);
            if (!row.isEmpty()) return row;
        }
        Map<String, List<String[]>> rows = parseTsv(new File(dir, "game.tsv"));
        String built = buildProfileRow(id, dir, rows);
        writeUtf8Atomic(cached, built);
        return built;
    }

    public static synchronized ImportResult importStream(File filesDir, InputStream in, String displayName) throws IOException {
        if (filesDir == null || in == null) throw new IOException("No profile file provided.");
        init(filesDir);
        File r = root();
        if (!r.isDirectory() && !r.mkdirs()) {
            throw new IOException("Could not create profile override directory.");
        }
        File tmpFile = new File(r, "import.tmp");
        File stageDir = new File(r, "stage");
        deleteTree(stageDir);
        try {
            copyStreamCapped(in, tmpFile, MAX_IMPORT_BYTES);
            if (tmpFile.length() == 0) {
                throw new IOException("Selected profile file is empty.");
            }
            String folderHintId = "";
            int fileCount;
            if (isZipFile(tmpFile)) {
                folderHintId = extractProfileZip(tmpFile, stageDir);
                fileCount = countFiles(stageDir);
            } else {
                if (!stageDir.mkdirs()) throw new IOException("Could not create staging directory.");
                Files.copy(tmpFile.toPath(), new File(stageDir, "game.tsv").toPath(), StandardCopyOption.REPLACE_EXISTING);
                fileCount = 1;
            }

            File gameTsv = new File(stageDir, "game.tsv");
            if (!gameTsv.isFile() || gameTsv.length() == 0) {
                throw new IOException("Profile archive does not contain a valid game.tsv.");
            }
            verifyGameTsvText(gameTsv);

            Map<String, List<String[]>> rows;
            try {
                rows = parseTsv(gameTsv);
            } catch (java.nio.charset.CharacterCodingException e) {
                throw new IOException("game.tsv is not valid UTF-8 text (file may be corrupted).", e);
            }
            String titleId = resolveTitleId(rows, folderHintId, displayName);
            if (titleId.isEmpty()) {
                throw new IOException("Could not determine 16-hex Title ID from game.tsv, folder name, or filename.");
            }
            if (!rows.containsKey("name") && !rows.containsKey("build")) {
                throw new IOException("game.tsv is missing both 'name' and 'build' entries.");
            }
            verifyBundledProfileBins(stageDir, titleId);
            verifyPatchesTsv(stageDir);

            String row = buildProfileRow(titleId, stageDir, rows);
            List<Profile> parsed = Profile.parse(row);
            if (parsed.isEmpty()) {
                throw new IOException("Generated profile row failed validation for " + titleId + ".");
            }
            String name = parsed.get(0).name;

            File dataRoot = new File(r, "data");
            if (!dataRoot.isDirectory() && !dataRoot.mkdirs()) {
                throw new IOException("Could not create profile data directory.");
            }
            File finalDir = new File(dataRoot, titleId);
            deleteTree(finalDir);
            if (!stageDir.renameTo(finalDir)) {
                copyTree(stageDir, finalDir);
                deleteTree(stageDir);
            }
            writeUtf8Atomic(new File(finalDir, ".profile.row"), row);

            writeUtf8Atomic(new File(r, "active.id"), titleId);
            writeUtf8Atomic(new File(r, "active.row"), row);
            bumpStamp(r);
            Profile.reload();
            return new ImportResult(titleId, name, fileCount);
        } finally {
            tmpFile.delete();
            deleteTree(stageDir);
        }
    }

    private static void verifyGameTsvText(File gameTsv) throws IOException {
        if (gameTsv.length() > MAX_GAME_TSV_BYTES) {
            throw new IOException("game.tsv is too large (> 8 MB); select a valid profile file.");
        }
        byte[] buf = new byte[8192];
        try (InputStream in = new FileInputStream(gameTsv)) {
            for (int n; (n = in.read(buf)) > 0; ) {
                for (int i = 0; i < n; i++) {
                    if (buf[i] == 0) {
                        throw new IOException("Selected file is binary or corrupted, not a valid game.tsv text file.");
                    }
                }
            }
        }
    }

    /**
     * Rejects profiles whose patches.tsv injects observation gates not served by dm/host
     * (for example upstream Switch 2 gates 28-34 or game-specific mod gates 35-37).
     * Baking unserved gates alongside their paired cuts causes runtime crashes.
     */
    private static void verifyPatchesTsv(File stageDir) throws IOException {
        File patchesTsv = new File(stageDir, "patches.tsv");
        if (!patchesTsv.isFile()) return;
        TreeSet<Integer> unsupported = new TreeSet<>();
        try (BufferedReader br = Files.newBufferedReader(patchesTsv.toPath(), StandardCharsets.UTF_8)) {
            for (String line; (line = br.readLine()) != null; ) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
                String[] cols = line.split("\t", -1);
                if (!"obs".equals(cols[0].trim()) || cols.length < 4) continue;
                String raw = cols[3].trim();
                long val;
                try {
                    if (raw.startsWith("0x") || raw.startsWith("0X")) {
                        val = Long.parseUnsignedLong(raw.substring(2), 16);
                    } else {
                        val = Long.parseUnsignedLong(raw, 10);
                    }
                } catch (NumberFormatException e) {
                    throw new IOException("patches.tsv has invalid observation gate number: " + raw, e);
                }
                int gateId = (int) (val & 0xFFL);
                if (!SUPPORTED_OBS_GATES.contains(gateId)) {
                    unsupported.add(gateId);
                }
            }
        } catch (java.nio.charset.CharacterCodingException e) {
            throw new IOException("patches.tsv is not valid UTF-8 text (file may be corrupted).", e);
        }
        if (!unsupported.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (Integer id : unsupported) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(id);
            }
            throw new IOException("Profile patches.tsv uses unsupported observation gate(s): "
                    + sb + " (not served by this engine). Remove patches.tsv or use a compatible profile.");
        }
    }

    private static void verifyBundledProfileBins(File stageDir, String titleId) throws IOException {
        File[] candidates = new File[] {
                new File(stageDir, titleId + ".profile.bin"),
                new File(stageDir, "profile.bin")
        };
        for (File bin : candidates) {
            if (!bin.isFile()) continue;
            if (bin.length() < 40) {
                throw new IOException(bin.getName() + " is truncated or corrupted.");
            }
            byte[] hdr = new byte[40];
            try (InputStream in = new FileInputStream(bin)) {
                int off = 0;
                while (off < hdr.length) {
                    int n = in.read(hdr, off, hdr.length - off);
                    if (n < 0) break;
                    off += n;
                }
                if (off < hdr.length) {
                    throw new IOException(bin.getName() + " is truncated or corrupted.");
                }
            }
            int magic = (hdr[0] & 0xFF)
                    | ((hdr[1] & 0xFF) << 8)
                    | ((hdr[2] & 0xFF) << 16)
                    | ((hdr[3] & 0xFF) << 24);
            if (magic != DM_PROFILE_MAGIC) {
                throw new IOException(bin.getName() + " has an invalid header (corrupted or not a Peanuts profile.bin).");
            }
            int end = 8;
            while (end < 40 && hdr[end] != 0) end++;
            String binId = new String(hdr, 8, end - 8, StandardCharsets.UTF_8).trim();
            if (!binId.isEmpty() && !binId.equalsIgnoreCase(titleId)) {
                throw new IOException(bin.getName() + " is for " + binId + ", not " + titleId + ".");
            }
        }
    }

    private static boolean isZipFile(File f) throws IOException {
        byte[] magic = new byte[4];
        try (InputStream in = new FileInputStream(f)) {
            int n = in.read(magic);
            return n >= 4 && magic[0] == 'P' && magic[1] == 'K'
                    && (magic[2] == 3 || magic[2] == 5 || magic[2] == 7)
                    && (magic[3] == 4 || magic[3] == 6 || magic[3] == 8);
        }
    }

    private static String extractProfileZip(File zipFile, File stageDir) throws IOException {
        Set<String> prefixes = new HashSet<>();
        String bestPrefix = null;
        try (ZipInputStream z = new ZipInputStream(new BufferedInputStream(new FileInputStream(zipFile)))) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                if (e.isDirectory()) continue;
                String norm = normalizeZipPath(e.getName());
                if (norm == null || norm.startsWith("__MACOSX/")) continue;
                if (norm.equals("game.tsv") || norm.endsWith("/game.tsv")) {
                    int slash = norm.lastIndexOf('/');
                    String prefix = slash >= 0 ? norm.substring(0, slash + 1) : "";
                    prefixes.add(prefix);
                    bestPrefix = prefix;
                }
            }
        }
        if (prefixes.isEmpty() || bestPrefix == null) {
            throw new IOException("Zip archive does not contain a game.tsv file.");
        }
        if (prefixes.size() > 1) {
            throw new IOException("Zip archive contains multiple game profiles (" + prefixes.size() + "). Zip a single game folder.");
        }

        if (!stageDir.isDirectory() && !stageDir.mkdirs()) {
            throw new IOException("Could not create profile staging directory.");
        }
        String canonTop = stageDir.getCanonicalPath() + File.separator;
        byte[] buf = new byte[1 << 16];
        long extractedBytes = 0;
        int extractedFiles = 0;
        try (ZipInputStream z = new ZipInputStream(new BufferedInputStream(new FileInputStream(zipFile)))) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                String norm = normalizeZipPath(e.getName());
                if (norm == null || norm.startsWith("__MACOSX/")) continue;
                if (!norm.startsWith(bestPrefix)) continue;
                String rel = norm.substring(bestPrefix.length());
                if (rel.isEmpty()) continue;
                File dst = new File(stageDir, rel);
                String canonDst = dst.getCanonicalPath();
                if (!canonDst.startsWith(canonTop)) {
                    throw new IOException("Blocked unsafe path in profile zip: " + e.getName());
                }
                if (e.isDirectory()) {
                    dst.mkdirs();
                } else {
                    if (++extractedFiles > MAX_EXTRACTED_FILES) {
                        throw new IOException("Profile zip exceeds maximum file count (" + MAX_EXTRACTED_FILES + ").");
                    }
                    File parent = dst.getParentFile();
                    if (parent != null && !parent.isDirectory()) parent.mkdirs();
                    try (FileOutputStream out = new FileOutputStream(dst)) {
                        for (int n; (n = z.read(buf)) > 0; ) {
                            extractedBytes += n;
                            if (extractedBytes > MAX_EXTRACTED_BYTES) {
                                throw new IOException("Profile zip exceeds 256 MB uncompressed size limit.");
                            }
                            out.write(buf, 0, n);
                        }
                    }
                }
            }
        }

        if (!bestPrefix.isEmpty()) {
            String trimmed = bestPrefix.endsWith("/") ? bestPrefix.substring(0, bestPrefix.length() - 1) : bestPrefix;
            String last = trimmed.contains("/") ? trimmed.substring(trimmed.lastIndexOf('/') + 1) : trimmed;
            if (TITLE_ID_EXACT.matcher(last).matches()) {
                return last.toUpperCase(Locale.ROOT);
            }
        }
        return "";
    }

    private static String normalizeZipPath(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        String s = raw.replace('\\', '/');
        while (s.startsWith("/")) s = s.substring(1);
        if (s.contains("..")) return null;
        return s;
    }

    private static String resolveTitleId(Map<String, List<String[]>> rows, String folderHintId, String displayName) {
        List<String[]> tidRows = rows.get("title_id");
        if (tidRows != null) {
            for (String[] c : tidRows) {
                if (c.length > 1) {
                    String cand = c[1].trim();
                    if (TITLE_ID_EXACT.matcher(cand).matches()) return cand.toUpperCase(Locale.ROOT);
                }
            }
        }
        if (folderHintId != null && TITLE_ID_EXACT.matcher(folderHintId).matches()) {
            return folderHintId.toUpperCase(Locale.ROOT);
        }
        if (displayName != null) {
            Matcher m = TITLE_ID_FIND.matcher(displayName);
            if (m.find()) return m.group(1).toUpperCase(Locale.ROOT);
        }
        return "";
    }

    static String buildProfileRow(String titleId, File dir, Map<String, List<String[]>> rows) throws IOException {
        String name = firstVal(rows, "name");
        if (name.isEmpty()) name = titleId;
        name = cleanBasic(name);

        int shaderTotal = countShaderKeys(dir);
        String shaderInputs = shaderInputsOf(rows);
        String builds = buildsOf(rows);

        List<String[]> readyRows = readRawTsv(new File(dir, "readiness.tsv"));
        String reqs = reqsOf(readyRows);
        String status = statusOf(readyRows);
        String delta = "";
        String stamp = "";
        String resolution = resolutionOf(rows);
        String romfsChecks = romfsChecksOf(rows);
        String gpuTs = firstVal(rows, "gpu_timestamps");
        if (gpuTs.isEmpty()) gpuTs = "segment";
        String window = firstVal(rows, "android_window");
        String decoupled = rows.containsKey("fps_decouple") ? "1" : "";
        String drs = rows.containsKey("drs_ctl") ? "1" : "";
        String fpsLimit = firstVal(rows, "fps_limit");
        if ("0".equals(fpsLimit)) fpsLimit = "";
        String dlss = rows.containsKey("dlss_standin") ? "1" : "";
        String presentOnly = rows.containsKey("fps_limit_present") ? "1" : "";
        String steps = stepsOf(rows, dir);
        String vegetation = rows.containsKey("mesh_vegetation_cut") ? "1" : "";
        String options = optionsOf(rows);
        String scenes = scenesOf(rows);
        String presets = presetsOf(rows);
        String skipLayers = firstVal(rows, "skip_layers").replaceAll("[^0-9a-fA-F,]", "");
        String recommend = recommendOf(rows);
        String variants = variantsOf(rows);
        String presetFrom = presetFromOf(rows, presets);
        String linkPlay = hasFlag1(rows, "link_play") ? "1" : "";
        String aspects = joinCol1(rows, "aspect", ",");
        String legacyBlank = "";
        String cheats = rows.containsKey("cheats") ? "1" : "";
        String fpsLimitMax = firstVal(rows, "fps_limit_max");
        if (!("60".equals(fpsLimitMax) || "90".equals(fpsLimitMax) || "120".equals(fpsLimitMax))) fpsLimitMax = "";
        String fpsLocker = fpsLockerOf(rows);
        String fpsLockerPlan = fpsPlanOf(rows, "fpslocker_plan", "fps_plan");
        String fpsLimitMin = firstVal(rows, "fps_limit_min");
        if (!("20".equals(fpsLimitMin) || "30".equals(fpsLimitMin))) fpsLimitMin = "";
        String fpsModes = firstVal(rows, "fps_modes");
        String fpsPlan120 = fpsPlanOf(rows, "fps_plan_120");
        String elapsedFrameStep = rows.containsKey("fps_step_elapsed") ? "1" : "";
        String ownedByDefault = rows.containsKey("fps_owned_default") ? "1" : "";
        String aspectPlan = aspectPlanOf(rows);
        String aspectUntested = "";
        String fpsTarget = firstVal(rows, "fps_target");
        if (!fpsTarget.matches("[1-9][0-9]*")) fpsTarget = "";
        String fpsRates = fpsRatesOf(rows);
        String thermalCap = rows.containsKey("thermal_cap") ? "1" : "";
        String optionGroups = optionGroupsOf(rows);
        String localPlay = joinDrop1Space(rows, "local_play");
        String threadTuning = threadTuningOf(rows);
        String opMode = hasVal(rows, "op_mode", "handheld") ? "handheld" : "";
        String code = new File(dir, "patches.py").isFile() ? "1" : "";
        String ueMalloc = ueMallocOf(rows);
        String screenModeFree = screenModeFreeOf(rows);
        String screenModeHandheld = screenModeHandheldOf(rows);
        String screenModeNote = screenModeNoteOf(rows);
        String firmwareFonts = hasFlag1(rows, "needs_firmware_fonts") ? "1" : "";
        String fpsLocks = fpsLockOf(rows);
        String drsFloors = drsFloorOf(rows);
        String onlinePlay = joinDrop1Space(rows, "online_play");

        String[] cols = new String[] {
                titleId, name, String.valueOf(shaderTotal), shaderInputs, builds,
                reqs, status, delta, stamp, resolution,
                romfsChecks, gpuTs, window, decoupled, drs,
                fpsLimit, dlss, presentOnly, steps, vegetation,
                options, scenes, presets, skipLayers, recommend,
                variants, presetFrom, linkPlay, aspects, legacyBlank,
                cheats, fpsLimitMax, fpsLocker, fpsLockerPlan, fpsLimitMin,
                fpsModes, fpsPlan120, elapsedFrameStep, ownedByDefault, aspectPlan,
                aspectUntested, fpsTarget, fpsRates, thermalCap, optionGroups,
                localPlay, threadTuning, opMode, code, ueMalloc,
                screenModeFree, screenModeHandheld, screenModeNote, firmwareFonts, fpsLocks,
                drsFloors, onlinePlay
        };
        return String.join("\t", cols);
    }

    private static Map<String, List<String[]>> parseTsv(File file) throws IOException {
        Map<String, List<String[]>> map = new LinkedHashMap<>();
        try (BufferedReader r = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            for (String line; (line = r.readLine()) != null; ) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
                String[] c = line.split("\t", -1);
                if (c.length == 0) continue;
                String key = c[0].trim();
                if (key.isEmpty()) continue;
                map.computeIfAbsent(key, k -> new ArrayList<>()).add(c);
            }
        }
        return map;
    }

    private static List<String[]> readRawTsv(File file) throws IOException {
        List<String[]> out = new ArrayList<>();
        if (!file.isFile()) return out;
        try (BufferedReader r = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            for (String line; (line = r.readLine()) != null; ) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
                out.add(line.split("\t", -1));
            }
        }
        return out;
    }

    private static String firstVal(Map<String, List<String[]>> rows, String key) {
        List<String[]> rs = rows.get(key);
        if (rs == null || rs.isEmpty() || rs.get(0).length < 2) return "";
        return rs.get(0)[1].trim();
    }

    private static boolean hasFlag1(Map<String, List<String[]>> rows, String key) {
        return hasVal(rows, key, "1");
    }

    private static boolean hasVal(Map<String, List<String[]>> rows, String key, String expected) {
        List<String[]> rs = rows.get(key);
        if (rs == null) return false;
        for (String[] c : rs) {
            if (c.length > 1 && expected.equals(c[1].trim())) return true;
        }
        return false;
    }

    private static String cleanBasic(String s) {
        return s == null ? "" : s.replaceAll("[\\t\\n\\r\\\\\"]", " ").trim();
    }

    private static String cleanField(String s) {
        return cleanBasic(s).replaceAll("[;|]", ",").trim();
    }

    private static int countShaderKeys(File dir) throws IOException {
        File mapFile = new File(dir, "shader_map.tsv");
        if (!mapFile.isFile()) return 0;
        Set<String> mapKeys = new HashSet<>();
        try (BufferedReader r = Files.newBufferedReader(mapFile.toPath(), StandardCharsets.UTF_8)) {
            for (String line; (line = r.readLine()) != null; ) {
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("package\t")) continue;
                String[] c = line.split("\t");
                if (c.length > 3 && !c[3].isEmpty()) mapKeys.add(c[3]);
            }
        }
        File seenFile = new File(dir, "shader_seen.tsv");
        if (!seenFile.isFile()) return mapKeys.size();
        Set<String> sel = new HashSet<>();
        try (BufferedReader r = Files.newBufferedReader(seenFile.toPath(), StandardCharsets.UTF_8)) {
            for (String line; (line = r.readLine()) != null; ) {
                if (HEX16_PREFIX.matcher(line).matches()) {
                    String k = line.substring(0, 16);
                    if (mapKeys.contains(k)) sel.add(k);
                }
            }
        }
        Set<String> keys = new HashSet<>(sel);
        for (String pairName : new String[] {"shader_pairs.tsv", "pso_pairs.tsv"}) {
            File pf = new File(dir, pairName);
            if (!pf.isFile()) continue;
            try (BufferedReader r = Files.newBufferedReader(pf.toPath(), StandardCharsets.UTF_8)) {
                for (String line; (line = r.readLine()) != null; ) {
                    String t = line.trim();
                    if (t.isEmpty() || t.startsWith("#")) continue;
                    String[] c = t.split("\\s+");
                    if (c.length == 2 && sel.contains(c[0]) && mapKeys.contains(c[1])) keys.add(c[1]);
                }
            }
        }
        return keys.size();
    }

    private static String shaderInputsOf(Map<String, List<String[]>> rows) {
        List<String[]> banks = rows.get("guest_spirv");
        if (banks != null && banks.size() == 1 && banks.get(0).length >= 5) {
            String[] c = banks.get(0);
            return "spirv:" + c[1].trim() + ":" + c[2].trim() + ":" + c[3].trim() + ":" + c[4].trim();
        }
        List<String[]> vk = rows.get("guest_vulkan");
        if (vk != null && vk.size() == 1 && vk.get(0).length >= 2) {
            return "vulkan:" + vk.get(0)[1].trim();
        }
        return "unknown";
    }

    private static Set<String> androidBuildsOf(Map<String, List<String[]>> rows) {
        Set<String> out = new HashSet<>();
        List<String[]> rs = rows.get("android_builds");
        if (rs == null) return out;
        for (String[] c : rs) {
            for (int i = 1; i < c.length; i++) {
                for (String tok : c[i].trim().split("\\s+")) {
                    if (!tok.isEmpty()) out.add(tok);
                }
            }
        }
        return out;
    }

    private static String buildsOf(Map<String, List<String[]>> rows) {
        List<String[]> rs = rows.get("build");
        if (rs == null || rs.isEmpty()) return "";
        Set<String> only = androidBuildsOf(rows);
        List<String> parts = new ArrayList<>();
        for (String[] c : rs) {
            if (c.length < 2) continue;
            String rawVer = c[1].trim();
            if (!only.isEmpty() && !only.contains(rawVer)) continue;
            Matcher m = DIGITS.matcher(rawVer);
            String ver = m.find() ? m.group() : rawVer;
            StringBuilder sb = new StringBuilder(ver);
            if (c.length > 2 && DISPLAY_VER.matcher(c[2].trim()).matches()) {
                sb.append(" @").append(c[2].trim());
            }
            for (int i = 3; i < c.length; i++) {
                String tok = c[i].trim();
                if (!tok.isEmpty()) sb.append(' ').append(tok);
            }
            parts.add(sb.toString());
        }
        return String.join(";", parts);
    }

    private static String reqsOf(List<String[]> readyRows) {
        List<String> out = new ArrayList<>();
        for (String[] c : readyRows) {
            if (c.length < 4) continue;
            String lvl = c[0].trim();
            if (!"required".equals(lvl) && !"degraded".equals(lvl)) continue;
            StringBuilder what = new StringBuilder();
            for (int i = 3; i < c.length; i++) {
                if (i > 3) what.append(' ');
                what.append(c[i]);
            }
            out.add(cleanField(lvl) + "|" + cleanField(c[1]) + "|" + cleanField(c[2]) + "|" + cleanField(what.toString()));
        }
        return String.join(";", out);
    }

    private static String statusOf(List<String[]> readyRows) {
        for (String[] c : readyRows) {
            if (c.length >= 2 && "status".equals(c[0].trim())) return c[1].trim();
        }
        return "";
    }

    private static String resolutionOf(Map<String, List<String[]>> rows) {
        if (rows.containsKey("window_fn")) return "window";
        List<String[]> rs = rows.get("graphics_scale");
        if (rs == null || rs.isEmpty()) return "";
        List<String> parts = new ArrayList<>();
        for (String[] c : rs) {
            if (c.length >= 4) parts.add(c[1].trim() + "=" + c[2].trim() + "/" + c[3].trim());
        }
        return parts.isEmpty() ? "" : "scale:" + String.join(",", parts);
    }

    private static String romfsChecksOf(Map<String, List<String[]>> rows) {
        List<String[]> rs = rows.get("romfs_check");
        if (rs == null) return "";
        List<String> out = new ArrayList<>();
        for (String[] c : rs) {
            if (c.length >= 4) {
                out.add(c[1].trim() + "|" + c[2].trim() + "|" + c[3].trim().replaceAll("[\\\\\"]", " "));
            }
        }
        return String.join(";", out);
    }

    private static String stepsOf(Map<String, List<String[]>> rows, File dir) throws IOException {
        if (rows.containsKey("fps_steps")) return "1";
        String ft = firstVal(rows, "fps_target");
        if (!ft.isEmpty() && !"0".equals(ft)) {
            File pp = new File(dir, "patches.py");
            if (pp.isFile() && readUtf8(pp).matches("(?s).*\\bFRAME_STEP\\s*=.*")) return "1";
            File pt = new File(dir, "patches.tsv");
            if (pt.isFile()) {
                String txt = readUtf8(pt);
                if (txt.contains("step_put\t") || txt.contains("step_reloc_site\t")) return "1";
            }
        }
        return "";
    }

    private static String optionsOf(Map<String, List<String[]>> rows) {
        List<String[]> rs = rows.get("option");
        if (rs == null) return "";
        List<String[]> patchRows = rows.getOrDefault("option_patch", Collections.emptyList());
        List<String> out = new ArrayList<>();
        for (String[] c : rs) {
            String env = c.length > 1 ? c[1].trim() : "";
            String label = c.length > 2 ? c[2].trim() : "";
            String desc = c.length > 3 ? c[3].trim() : "";
            String mode = "restart", implies = "", needs = "", group = "";
            List<String> patches = new ArrayList<>();
            for (String[] p : patchRows) {
                if (p.length == 6 && p[1].trim().equals(env)) {
                    patches.add(p[2].trim() + ",m" + p[3].trim() + "," + p[4].trim() + "," + p[5].trim());
                }
            }
            for (int i = 4; i < c.length; i++) {
                for (String tok : c[i].trim().split("\\s+")) {
                    if ("restart".equals(tok) || "live".equals(tok)) mode = tok;
                    else if (tok.startsWith("implies=")) implies = tok.substring(8).trim();
                    else if (tok.startsWith("needs=")) needs = tok.substring(6).trim();
                    else if (tok.startsWith("group=")) group = tok.substring(6).trim();
                }
            }
            List<String> fields = new ArrayList<>(Arrays.asList(
                    cleanField(env), cleanField(label), cleanField(desc), cleanField(mode),
                    cleanField(implies), cleanField(needs), cleanField(String.join("~", patches))
            ));
            if (!group.isEmpty()) fields.add(cleanField("group=" + group));
            out.add(String.join("|", fields));
        }
        return String.join(";", out);
    }

    private static String optionGroupsOf(Map<String, List<String[]>> rows) {
        List<String[]> rs = rows.get("option_group");
        if (rs == null) return "";
        List<String> out = new ArrayList<>();
        for (String[] c : rs) {
            if (c.length > 3) {
                out.add(cleanField(c[1]) + "|" + cleanField(c[2]) + "|" + cleanField(c[3]));
            }
        }
        return String.join(";", out);
    }

    private static String scenesOf(Map<String, List<String[]>> rows) {
        List<String> out = new ArrayList<>();
        if (rows.containsKey("scene_scale_palette")) {
            for (String[] c : rows.getOrDefault("scene_scale", Collections.emptyList())) {
                if (c.length >= 4) {
                    String lbl = joinRangeSpace(c, 4);
                    if (lbl.isEmpty()) lbl = c[1].trim();
                    out.add(cleanField(c[1]) + "|" + cleanField(lbl) + "|" + cleanField(c[2]) + "|" + cleanField(c[3]));
                }
            }
        }
        for (String[] c : rows.getOrDefault("scene_arg", Collections.emptyList())) {
            if (c.length >= 5) {
                String lbl = joinRangeSpace(c, 4);
                if (lbl.isEmpty()) lbl = c[1].trim();
                String argStr = c[3].trim().replace("{s}", c[2].trim());
                out.add(cleanField(c[1]) + "|" + cleanField(lbl) + "|" + cleanField(c[2]) + "|arg|" + cleanField(argStr));
            }
        }
        return String.join(";", out);
    }

    private static String presetsOf(Map<String, List<String[]>> rows) {
        Map<String, String[]> outs = new HashMap<>();
        for (String[] c : rows.getOrDefault("scene_output", Collections.emptyList())) {
            if (c.length >= 4 && c[2].trim().matches("\\d+x\\d+")) {
                String[] wh = c[2].trim().split("x");
                outs.put(c[1].trim(), new String[] {wh[0], wh[1], c[3].trim()});
            }
        }
        boolean hasPal = rows.containsKey("scene_scale_palette");
        List<String> out = new ArrayList<>();
        for (String[] c : rows.getOrDefault("res_preset", Collections.emptyList())) {
            if (c.length < 4) continue;
            String id = c[1].trim(), win = c[2].trim(), t = c[3].trim();
            String lbl = joinRangeSpace(c, 4);
            if (lbl.isEmpty()) lbl = id;
            String mode, h;
            if ("default".equals(t)) {
                mode = "default"; h = "0";
            } else {
                Matcher m = RES_PRESET_MODE.matcher(t);
                if (!m.matches()) continue;
                mode = m.group(1); h = m.group(2);
            }
            String[] o = outs.get(win);
            if (!"default".equals(mode) && (!hasPal || o == null)) continue;
            out.add(String.join("|",
                    cleanField(id), cleanField(lbl), cleanField(win), cleanField(mode), cleanField(h),
                    o != null ? cleanField(o[0]) : "0", o != null ? cleanField(o[1]) : "0",
                    o != null ? cleanField(o[2]) : "open"));
        }
        return String.join(";", out);
    }

    private static String presetFromOf(Map<String, List<String[]>> rows, String presets) {
        Set<String> ids = new HashSet<>();
        for (String p : presets.split(";")) {
            if (!p.isEmpty()) ids.add(p.split("\\|")[0]);
        }
        List<String> out = new ArrayList<>();
        for (String[] c : rows.getOrDefault("res_preset_from", Collections.emptyList())) {
            if (c.length >= 3) {
                String oldId = c[1].trim(), newId = c[2].trim();
                if (oldId.matches("[A-Za-z0-9_-]+") && ids.contains(newId) && !ids.contains(oldId)) {
                    out.add(oldId + "=" + newId);
                }
            }
        }
        return String.join(";", out);
    }

    private static String recommendOf(Map<String, List<String[]>> rows) {
        List<String[]> rs = rows.get("recommend");
        if (rs == null || rs.isEmpty()) return "";
        List<String> out = new ArrayList<>();
        for (String[] c : rs) {
            List<String> words = new ArrayList<>();
            for (int i = 1; i < c.length; i++) {
                for (String w : c[i].trim().split("\\s+")) {
                    if (!w.isEmpty()) words.add(w);
                }
            }
            if (words.size() >= 2) {
                out.add(words.get(0) + "|" + String.join(" ", words.subList(1, words.size())));
            }
        }
        return String.join(";", out);
    }

    private static String variantsOf(Map<String, List<String[]>> rows) {
        List<String> out = new ArrayList<>();
        for (String[] c : rows.getOrDefault("variant", Collections.emptyList())) {
            if (c.length > 1 && !c[1].trim().isEmpty()) {
                String v = c[1].trim();
                String lbl = c.length > 3 && !c[3].trim().isEmpty() ? c[3].trim() : v;
                out.add(v + "=" + lbl);
            }
        }
        return String.join(",", out);
    }

    private static String joinCol1(Map<String, List<String[]>> rows, String key, String sep) {
        List<String> out = new ArrayList<>();
        for (String[] c : rows.getOrDefault(key, Collections.emptyList())) {
            if (c.length > 1 && !c[1].trim().isEmpty()) out.add(c[1].trim());
        }
        return String.join(sep, out);
    }

    private static String fpsLockerOf(Map<String, List<String[]>> rows) {
        List<String> out = new ArrayList<>();
        for (String k : new String[] {"fpslocker", "fps_memory"}) {
            for (String[] c : rows.getOrDefault(k, Collections.emptyList())) {
                if (c.length == 6 && HEX32.matcher(c[1].trim()).matches()) {
                    out.add(c[1].trim() + "," + c[2].trim() + "," + c[3].trim() + "," + c[4].trim() + "," + c[5].trim());
                }
            }
        }
        return String.join(";", out);
    }

    private static String fpsPlanOf(Map<String, List<String[]>> rows, String... keys) {
        List<String> out = new ArrayList<>();
        for (String k : keys) {
            for (String[] c : rows.getOrDefault(k, Collections.emptyList())) {
                if (c.length == 5 && HEX32.matcher(c[1].trim()).matches()) {
                    out.add(c[1].trim() + "," + c[2].trim() + "," + c[3].trim() + "," + c[4].trim());
                }
            }
        }
        return String.join(";", out);
    }

    private static String aspectPlanOf(Map<String, List<String[]>> rows) {
        List<String> out = new ArrayList<>();
        for (String[] c : rows.getOrDefault("aspect_plan", Collections.emptyList())) {
            if (c.length == 5 && HEX32.matcher(c[1].trim()).matches()) {
                out.add(c[1].trim() + "," + c[2].trim() + "," + c[3].trim() + "," + c[4].trim());
            }
        }
        return String.join(";", out);
    }

    private static String fpsRatesOf(Map<String, List<String[]>> rows) {
        Set<String> only = androidBuildsOf(rows);
        Map<String, List<String>> kinds = new HashMap<>();
        for (String[] c : rows.getOrDefault("fps_lock", Collections.emptyList())) {
            if (c.length > 2) kinds.computeIfAbsent(c[1].trim(), k -> new ArrayList<>()).add(c[2].trim());
        }
        List<String> mains = new ArrayList<>();
        for (String[] c : rows.getOrDefault("build", Collections.emptyList())) {
            if (c.length < 4) continue;
            if (!only.isEmpty() && !only.contains(c[1].trim())) continue;
            for (int i = 3; i < c.length; i++) {
                String tok = c[i].trim();
                if (tok.startsWith("main=")) mains.add(tok.substring(5));
            }
        }
        if (mains.isEmpty()) return "";
        for (String b : mains) {
            List<String> ks = kinds.get(b);
            if (ks == null) return "";
            boolean nonVsync = false;
            for (String k : ks) {
                if (!VSYNC_KINDS.contains(k)) { nonVsync = true; break; }
            }
            if (!nonVsync) return "";
        }
        return "40,45";
    }

    private static String threadTuningOf(Map<String, List<String[]>> rows) {
        List<String> out = new ArrayList<>();
        for (String[] c : rows.getOrDefault("android_thread_tuning", Collections.emptyList())) {
            if (c.length == 3 && HEX32.matcher(c[2].trim()).matches()) {
                out.add(c[1].trim() + "|" + c[2].trim());
            }
        }
        return String.join(";", out);
    }

    private static String ueMallocOf(Map<String, List<String[]>> rows) {
        List<String> out = new ArrayList<>();
        for (String[] c : rows.getOrDefault("ue_malloc", Collections.emptyList())) {
            if (c.length == 7 && HEX32.matcher(c[1].trim()).matches()) {
                out.add(c[1].trim() + "," + c[2].trim() + "," + c[3].trim() + "," + c[4].trim() + "," + c[5].trim() + "," + c[6].trim());
            }
        }
        return String.join(";", out);
    }

    private static String screenModeFreeOf(Map<String, List<String[]>> rows) {
        List<String[]> rs = rows.get("screen_mode");
        if (rs != null && !rs.isEmpty() && rs.get(0).length >= 2) {
            return "free".equals(rs.get(0)[1].trim()) ? "1" : "";
        }
        return hasFlag1(rows, "screen_mode_free") ? "1" : "";
    }

    private static String screenModeHandheldOf(Map<String, List<String[]>> rows) {
        List<String[]> rs = rows.get("screen_mode");
        if (rs != null && !rs.isEmpty() && rs.get(0).length >= 2) {
            String v = rs.get(0)[1].trim();
            return ("always".equals(v) || "low_ram".equals(v)) ? v : "";
        }
        String v = firstVal(rows, "screen_mode_handheld");
        return ("always".equals(v) || "low_ram".equals(v)) ? v : "";
    }

    private static String screenModeNoteOf(Map<String, List<String[]>> rows) {
        List<String[]> rs = rows.get("screen_mode");
        if (rs != null && !rs.isEmpty() && rs.get(0).length >= 3) {
            return cleanBasic(joinRangeSpace(rs.get(0), 2));
        }
        return cleanBasic(joinDrop1Space(rows, "screen_mode_note"));
    }

    private static String fpsLockOf(Map<String, List<String[]>> rows) {
        List<String> out = new ArrayList<>();
        for (String[] c : rows.getOrDefault("fps_lock", Collections.emptyList())) {
            if (c.length == 7 && HEX32.matcher(c[1].trim()).matches()) {
                out.add(c[1].trim() + "," + c[2].trim() + "," + c[3].trim() + "," + c[4].trim() + "," + c[5].trim() + "," + c[6].trim());
            }
        }
        return String.join(";", out);
    }

    private static String drsFloorOf(Map<String, List<String[]>> rows) {
        List<String> out = new ArrayList<>();
        for (String[] c : rows.getOrDefault("drs_floor", Collections.emptyList())) {
            if (c.length == 6 && HEX32.matcher(c[1].trim()).matches()) {
                out.add(c[1].trim() + "," + c[2].trim() + "," + c[3].trim() + "," + c[4].trim() + "," + c[5].trim());
            }
        }
        return String.join(";", out);
    }

    private static String joinDrop1Space(Map<String, List<String[]>> rows, String key) {
        List<String[]> rs = rows.get(key);
        if (rs == null || rs.isEmpty() || rs.get(0).length < 2) return "";
        return cleanBasic(joinRangeSpace(rs.get(0), 1));
    }

    private static String joinRangeSpace(String[] arr, int start) {
        StringBuilder sb = new StringBuilder();
        for (int i = start; i < arr.length; i++) {
            String t = arr[i].trim();
            if (t.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(t);
        }
        return sb.toString();
    }

    private static void copyStreamCapped(InputStream in, File dst, long maxBytes) throws IOException {
        byte[] buf = new byte[1 << 16];
        long total = 0;
        try (FileOutputStream out = new FileOutputStream(dst)) {
            for (int n; (n = in.read(buf)) > 0; ) {
                total += n;
                if (total > maxBytes) throw new IOException("Profile file exceeds 128 MB limit.");
                out.write(buf, 0, n);
            }
        }
    }

    private static int countFiles(File dir) {
        if (dir == null || !dir.isDirectory()) return 0;
        int n = 0;
        File[] list = dir.listFiles();
        if (list == null) return 0;
        for (File f : list) n += f.isDirectory() ? countFiles(f) : 1;
        return n;
    }

    private static void copyTree(File src, File dst) throws IOException {
        if (src.isDirectory()) {
            if (!dst.isDirectory() && !dst.mkdirs()) throw new IOException("Could not create dir: " + dst);
            File[] list = src.listFiles();
            if (list != null) for (File f : list) copyTree(f, new File(dst, f.getName()));
        } else {
            File p = dst.getParentFile();
            if (p != null && !p.isDirectory()) p.mkdirs();
            Files.copy(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void deleteTree(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] list = f.listFiles();
            if (list != null) for (File c : list) deleteTree(c);
        }
        f.delete();
    }

    private static String readUtf8(File f) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        try (InputStream in = new FileInputStream(f)) {
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
        }
        return out.toString(StandardCharsets.UTF_8.name());
    }

    private static void writeUtf8Atomic(File dest, String content) throws IOException {
        File parent = dest.getParentFile();
        if (parent != null && !parent.isDirectory()) parent.mkdirs();
        File tmp = new File(parent, dest.getName() + ".tmp");
        try {
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(content.getBytes(StandardCharsets.UTF_8));
            }
            Files.move(tmp.toPath(), dest.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            tmp.delete();
            throw e;
        }
    }
}
