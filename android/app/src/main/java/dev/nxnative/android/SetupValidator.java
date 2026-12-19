package dev.nxnative.android;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Strict, pure-Java validation for Single-Game Setup inputs (aligned with Peanuts Native's Profile & Importer):
 * - prod.keys (forbidden extensions, size cap, non-binary, UTF-8 BOM safe, required hex keys)
 * - Firmware (.zip extension, PK\x03\x04 magic, contains .nca entries)
 * - Game Folder (PFS0/HEAD/NUP magic + native probe kind == 0 + active Profile title_id match, or unpacked main.npdm dump)
 * - Update Folder (PFS0/HEAD magic + native probe kind == 1 + app_id match + Profile supported build version match)
 * - DLC Folder (PFS0/HEAD magic + native probe kind == 2 + app_id match)
 *
 * Zero Android framework imports so this class is directly unit-testable on the JVM.
 */
public final class SetupValidator {
    public static final int KIND_BASE = 0;
    public static final int KIND_UPDATE = 1;
    public static final int KIND_DLC = 2;
    public static final long MAX_KEYS_BYTES = 2L * 1024L * 1024L;
    public static final long MIN_KEYS_BYTES = 32L;

    private static final Set<String> FORBIDDEN_KEY_EXTENSIONS = new HashSet<>(Arrays.asList(
            ".nsp", ".nsz", ".xci", ".xcz", ".nup", ".nca", ".tik", ".cert",
            ".zip", ".rar", ".7z", ".tar", ".gz", ".bz2", ".xz", ".apk", ".aab",
            ".png", ".jpg", ".jpeg", ".webp", ".gif", ".bmp", ".svg", ".ico",
            ".mp4", ".mkv", ".avi", ".mov", ".webm", ".mp3", ".wav", ".flac", ".ogg",
            ".pdf", ".doc", ".docx", ".xls", ".xlsx", ".ppt", ".pptx",
            ".bin", ".so", ".dll", ".exe", ".dex", ".jar", ".class", ".elf"
    ));

    private SetupValidator() {}

    public interface ProbeProvider {
        String probe(File file);
    }

    public interface DumpIdProvider {
        String playableIdOf(File fileOrDir) throws IOException;
    }

    /** Profile constraints extracted from the compiled game profile (Profile.java / game.tsv). */
    public static final class ProfileSpec {
        public final String titleId;
        public final String name;
        public final Set<Long> supportedVersions;
        public final String supportedVersionsLabel;
        public final boolean requiresUpdate;
        public final boolean requiresFirmwareFonts;

        public ProfileSpec(
                String titleId,
                String name,
                Set<Long> supportedVersions,
                String supportedVersionsLabel,
                boolean requiresFirmwareFonts
        ) {
            this.titleId = normalizeId(titleId);
            this.name = (name != null && !name.trim().isEmpty()) ? name.trim() : this.titleId;
            Set<Long> copy = supportedVersions != null
                    ? new LinkedHashSet<>(supportedVersions)
                    : Collections.emptySet();
            this.supportedVersions = Collections.unmodifiableSet(copy);
            this.supportedVersionsLabel = supportedVersionsLabel != null ? supportedVersionsLabel.trim() : "";
            this.requiresUpdate = !this.supportedVersions.isEmpty() && !this.supportedVersions.contains(0L);
            this.requiresFirmwareFonts = requiresFirmwareFonts;
        }

        public String versionsDescription() {
            if (!supportedVersionsLabel.isEmpty()) return supportedVersionsLabel;
            if (supportedVersions.isEmpty()) return "";
            List<String> parts = new ArrayList<>();
            for (Long v : supportedVersions) {
                parts.add(v == 0L ? "base (v0)" : "v" + v);
            }
            return String.join(" or ", parts);
        }

        public boolean isVersionSupported(long version) {
            return supportedVersions.isEmpty() || supportedVersions.contains(version);
        }
    }

    public static final class ProbeEntry {
        public final String titleId;
        public final String appId;
        public final int kind;
        public final long version;
        public final String name;
        public final String publisher;

        public ProbeEntry(String titleId, String appId, int kind, long version, String name, String publisher) {
            this.titleId = normalizeId(titleId);
            String normApp = normalizeId(appId);
            this.appId = normApp.isEmpty() ? this.titleId : normApp;
            this.kind = kind;
            this.version = version;
            this.name = name != null ? name.trim() : "";
            this.publisher = publisher != null ? publisher.trim() : "";
        }
    }

    public static final class ValidationResult {
        public final boolean valid;
        public final String error;
        public final int count;

        private ValidationResult(boolean valid, String error, int count) {
            this.valid = valid;
            this.error = error != null ? error : "";
            this.count = count;
        }

        public static ValidationResult ok(int count) {
            return new ValidationResult(true, "", count);
        }

        public static ValidationResult fail(String error) {
            return new ValidationResult(false, error, 0);
        }
    }

    public static final class GameFolderResult {
        public final boolean valid;
        public final String error;
        public final File baseInput;
        public final String titleId;
        public final String appId;
        public final String name;
        public final boolean isNupOrDump;
        public final boolean includesSupportedUpdate;
        public final String summary;

        private GameFolderResult(
                boolean valid,
                String error,
                File baseInput,
                String titleId,
                String appId,
                String name,
                boolean isNupOrDump,
                boolean includesSupportedUpdate,
                String summary
        ) {
            this.valid = valid;
            this.error = error != null ? error : "";
            this.baseInput = baseInput;
            this.titleId = normalizeId(titleId);
            this.appId = normalizeId(appId);
            this.name = name != null ? name : "";
            this.isNupOrDump = isNupOrDump;
            this.includesSupportedUpdate = includesSupportedUpdate;
            this.summary = summary != null ? summary : "";
        }

        public static GameFolderResult ok(
                File baseInput,
                String titleId,
                String appId,
                String name,
                boolean isNupOrDump,
                boolean includesSupportedUpdate,
                String summary
        ) {
            return new GameFolderResult(true, "", baseInput, titleId, appId, name, isNupOrDump, includesSupportedUpdate, summary);
        }

        public static GameFolderResult fail(String error) {
            return new GameFolderResult(false, error, null, "", "", "", false, false, "");
        }
    }

    public static final class UpdateFolderResult {
        public final boolean valid;
        public final String error;
        public final File updateFile;
        public final String appId;
        public final long version;
        public final String summary;

        private UpdateFolderResult(boolean valid, String error, File updateFile,
                                   String appId, long version, String summary) {
            this.valid = valid;
            this.error = error != null ? error : "";
            this.updateFile = updateFile;
            this.appId = normalizeId(appId);
            this.version = version;
            this.summary = summary != null ? summary : "";
        }

        public static UpdateFolderResult ok(File updateFile, String appId, long version, String summary) {
            return new UpdateFolderResult(true, "", updateFile, appId, version, summary);
        }

        public static UpdateFolderResult fail(String error) {
            return new UpdateFolderResult(false, error, null, "", 0L, "");
        }
    }

    public static final class DlcFolderResult {
        public final boolean valid;
        public final String error;
        public final List<File> dlcFiles;
        public final String summary;

        private DlcFolderResult(boolean valid, String error, List<File> dlcFiles, String summary) {
            this.valid = valid;
            this.error = error != null ? error : "";
            this.dlcFiles = dlcFiles != null ? Collections.unmodifiableList(new ArrayList<>(dlcFiles)) : Collections.emptyList();
            this.summary = summary != null ? summary : "";
        }

        public static DlcFolderResult ok(List<File> dlcFiles, String summary) {
            return new DlcFolderResult(true, "", dlcFiles, summary);
        }

        public static DlcFolderResult fail(String error) {
            return new DlcFolderResult(false, error, Collections.emptyList(), "");
        }
    }

    // ---- 1. Prod Keys Validation ----

    public static boolean isForbiddenKeysName(String displayName) {
        if (displayName == null || displayName.trim().isEmpty()) return false;
        String lower = displayName.trim().toLowerCase(Locale.ROOT);
        int dot = lower.lastIndexOf('.');
        if (dot < 0) return false;
        return FORBIDDEN_KEY_EXTENSIONS.contains(lower.substring(dot));
    }

    public static ValidationResult validateKeysFile(File file) {
        if (file == null || !file.isFile()) {
            return ValidationResult.fail("prod.keys file does not exist.");
        }
        long len = file.length();
        if (len < MIN_KEYS_BYTES) {
            return ValidationResult.fail("File is too small to be a valid prod.keys file.");
        }
        if (len > MAX_KEYS_BYTES) {
            return ValidationResult.fail("File is too large (> 2 MB). Select your text prod.keys file.");
        }
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] probe = new byte[(int) Math.min(len, 8192L)];
            int n = in.read(probe);
            for (int i = 0; i < n; i++) {
                if (probe[i] == 0) {
                    return ValidationResult.fail("Not a valid prod.keys text file (binary content detected).");
                }
            }
        } catch (IOException e) {
            return ValidationResult.fail("Cannot read selected keys file: " + e.getMessage());
        }

        boolean hasHeaderKey = false;
        boolean hasKaekApp00 = false;
        boolean hasMasterKey00 = false;
        boolean hasKaekAppSource = false;
        int validPairs = 0;

        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            boolean firstLine = true;
            while ((line = br.readLine()) != null) {
                if (firstLine) {
                    firstLine = false;
                    if (!line.isEmpty() && line.charAt(0) == '\uFEFF') {
                        line = line.substring(1);
                    }
                }
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith(";")) continue;
                int eq = trimmed.indexOf('=');
                if (eq <= 0) continue;
                String key = trimmed.substring(0, eq).trim().toLowerCase(Locale.ROOT);
                String val = trimmed.substring(eq + 1).trim();
                if ("header_key".equals(key) && isHex(val, 64)) {
                    hasHeaderKey = true;
                    validPairs++;
                } else if ("key_area_key_application_00".equals(key) && isHex(val, 32)) {
                    hasKaekApp00 = true;
                    validPairs++;
                } else if ("master_key_00".equals(key) && isHex(val, 32)) {
                    hasMasterKey00 = true;
                    validPairs++;
                } else if ("key_area_key_application_source".equals(key) && isHex(val, 32)) {
                    hasKaekAppSource = true;
                    validPairs++;
                } else if (isHex(val, 32) || isHex(val, 64)) {
                    validPairs++;
                }
            }
        } catch (IOException e) {
            return ValidationResult.fail("Failed to parse keys file: " + e.getMessage());
        }

        if (!hasHeaderKey) {
            return ValidationResult.fail("Not a valid prod.keys file (missing 64-hex header_key).");
        }
        if (!hasKaekApp00 && !(hasMasterKey00 && hasKaekAppSource)) {
            return ValidationResult.fail("Not a valid prod.keys file (missing key_area_key_application_00 or master_key_00).");
        }
        return ValidationResult.ok(validPairs);
    }

    public static boolean isValidKeysFile(File file) {
        return validateKeysFile(file).valid;
    }

    // ---- 2. Firmware ZIP Validation ----

    public static boolean isValidFirmwareZipName(String displayName) {
        if (displayName == null) return true;
        return displayName.trim().toLowerCase(Locale.ROOT).endsWith(".zip");
    }

    public static ValidationResult validateFirmwareZipFile(File zipFile) {
        if (zipFile == null || !zipFile.isFile()) {
            return ValidationResult.fail("Firmware file does not exist.");
        }
        if (zipFile.length() < 22L) {
            return ValidationResult.fail("File is too small to be a Switch firmware .zip archive.");
        }
        byte[] magic = readBytesAt(zipFile, 0L, 4);
        if (magic == null || magic[0] != 0x50 || magic[1] != 0x4B || magic[2] != 0x03 || magic[3] != 0x04) {
            return ValidationResult.fail("Not a valid .zip archive (invalid ZIP header).");
        }
        int ncaCount = 0;
        try (ZipFile zf = new ZipFile(zipFile)) {
            Enumeration<? extends ZipEntry> entries = zf.entries();
            while (entries.hasMoreElements()) {
                ZipEntry e = entries.nextElement();
                if (e.isDirectory()) continue;
                String name = e.getName();
                if (name == null || name.contains("..")) continue;
                if (name.toLowerCase(Locale.ROOT).endsWith(".nca")) {
                    ncaCount++;
                }
            }
        } catch (IOException e) {
            return ValidationResult.fail("Corrupt or unreadable .zip archive: " + e.getMessage());
        }
        if (ncaCount == 0) {
            return ValidationResult.fail("Not a Switch firmware archive (no .nca files found inside .zip).");
        }
        return ValidationResult.ok(ncaCount);
    }

    // ---- 3. Switch Container Magic Checks ----

    public static boolean isNspOrXciName(String name) {
        if (name == null) return false;
        String n = name.toLowerCase(Locale.ROOT);
        return n.endsWith(".nsp") || n.endsWith(".nsz") || n.endsWith(".xci") || n.endsWith(".xcz");
    }

    public static boolean hasNspMagic(File f) {
        if (f == null || !f.isFile() || f.length() < 0x400L) return false;
        byte[] b = readBytesAt(f, 0L, 4);
        return b != null && b[0] == 'P' && b[1] == 'F' && b[2] == 'S' && b[3] == '0';
    }

    public static boolean hasXciMagic(File f) {
        if (f == null || !f.isFile() || f.length() < 0x400L) return false;
        byte[] b = readBytesAt(f, 0x100L, 4);
        return b != null && b[0] == 'H' && b[1] == 'E' && b[2] == 'A' && b[3] == 'D';
    }

    public static boolean hasNupMagic(File f) {
        if (f == null || !f.isFile() || f.length() < 0x80L) return false;
        byte[] b = readBytesAt(f, 0L, 4);
        return b != null && b[0] == 'N' && b[1] == 'U' && b[2] == 'P' && b[3] == 0x01;
    }

    public static boolean hasValidContainerMagic(File f) {
        if (f == null || !f.isFile()) return false;
        String n = f.getName().toLowerCase(Locale.ROOT);
        if (n.endsWith(".nsp") || n.endsWith(".nsz")) return hasNspMagic(f);
        if (n.endsWith(".xci") || n.endsWith(".xcz")) return hasXciMagic(f);
        if (n.endsWith(".nup")) return hasNupMagic(f);
        return false;
    }

    // ---- 4. Probe JSON Parsing ----

    public static List<ProbeEntry> parseProbeJson(String json) {
        List<ProbeEntry> out = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) return out;
        try {
            Object parsed = Json.parse(json);
            if (!(parsed instanceof List<?>)) return Collections.emptyList();
            List<?> arr = (List<?>) parsed;
            for (Object item : arr) {
                if (!(item instanceof Map<?, ?>)) continue;
                Map<?, ?> o = (Map<?, ?>) item;
                String tid = jsonStr(o, "title_id");
                String aid = jsonStr(o, "app_id");
                int kind = (int) jsonLong(o, "kind", -1L);
                long ver = jsonLong(o, "version", 0L);
                String name = jsonStr(o, "name");
                String pub = jsonStr(o, "publisher");
                if (kind < 0 || normalizeId(tid).isEmpty()) continue;
                out.add(new ProbeEntry(tid, aid, kind, ver, name, pub));
            }
        } catch (Exception ignored) {
            return Collections.emptyList();
        }
        return out;
    }

    private static String jsonStr(Map<?, ?> m, String key) {
        Object v = m.get(key);
        return v instanceof String ? (String) v : "";
    }

    private static long jsonLong(Map<?, ?> m, String key, long def) {
        Object v = m.get(key);
        if (v instanceof Number) return ((Number) v).longValue();
        if (v instanceof String) {
            try {
                return Long.parseLong(((String) v).trim());
            } catch (NumberFormatException ignored) {
                return def;
            }
        }
        return def;
    }

    // ---- 5. Game Folder Validation (Profile-Aware) ----

    private static String checkDumpVersions(File dumpOrNup, ProfileSpec profile) {
        if (profile == null || profile.supportedVersions.isEmpty()) return null;
        List<Long> versions = DumpLayout.versions(dumpOrNup);
        if (versions == null || versions.isEmpty()) return null;
        for (long v : versions) {
            if (profile.isVersionSupported(v)) return null;
        }
        StringBuilder found = new StringBuilder();
        for (int i = 0; i < versions.size(); i++) {
            if (i > 0) found.append(", ");
            found.append('v').append(versions.get(i));
        }
        return "Unsupported version in " + dumpOrNup.getName() + " (found " + found + "). "
                + profile.name + " requires version " + profile.versionsDescription() + ".";
    }

    public static GameFolderResult validateGameFolder(
            File dir,
            boolean keysReady,
            ProfileSpec profile,
            ProbeProvider probeProvider,
            DumpIdProvider dumpIdProvider
    ) {
        if (dir == null || !dir.isDirectory()) {
            return GameFolderResult.fail("Selected path is not a readable folder.");
        }
        String wantId = profile != null ? profile.titleId : "";
        String wantLabel = profile != null ? profile.name + " (" + profile.titleId + ")" : "";

        // 1) Unpacked dump folder (exefs/main.npdm, base/exefs/main.npdm, etc.)
        if (dumpIdProvider != null) {
            try {
                String dumpId = normalizeId(dumpIdProvider.playableIdOf(dir));
                if (!dumpId.isEmpty()) {
                    if (!wantId.isEmpty() && !wantId.equalsIgnoreCase(dumpId)) {
                        return GameFolderResult.fail("Wrong game dump (" + dumpId + "). This app requires " + wantLabel + ".");
                    }
                    String verErr = checkDumpVersions(dir, profile);
                    if (verErr != null) {
                        return GameFolderResult.fail(verErr);
                    }
                    String name = (profile != null && !profile.name.isEmpty()) ? profile.name : dumpId;
                    return GameFolderResult.ok(dir, dumpId, dumpId, name, true, true,
                            "Dump folder: " + name + " (" + dumpId + ")");
                }
            } catch (IOException ignored) {
                // Not an unpacked dump folder; scan files inside dir.
            }
        }

        // Check <dir>/<TITLE_ID>/ subfolder (e.g. Peanuts Native build root folder)
        if (!wantId.isEmpty()) {
            File[] top = dir.listFiles();
            boolean hasDirectContainer = false;
            if (top != null) {
                for (File f : top) {
                    if (!f.isFile()) continue;
                    String n = f.getName().toLowerCase(Locale.ROOT);
                    if (n.endsWith(".nup") || n.endsWith(".nsp") || n.endsWith(".xci") || n.endsWith(".nsz") || n.endsWith(".xcz")) {
                        hasDirectContainer = true;
                        break;
                    }
                }
            }
            if (!hasDirectContainer) {
                File sub = new File(dir, wantId);
                if (!sub.isDirectory() && top != null) {
                    for (File f : top) {
                        if (f.isDirectory() && f.getName().equalsIgnoreCase(wantId)) {
                            sub = f;
                            break;
                        }
                    }
                }
                if (sub.isDirectory()) {
                    GameFolderResult subRes = validateGameFolder(sub, keysReady, profile, probeProvider, dumpIdProvider);
                    if (subRes.valid) return subRes;
                }
            }
        }

        File[] files = dir.listFiles();
        if (files == null || files.length == 0) {
            return GameFolderResult.fail("Folder is empty. Select a folder containing your Switch Base Game.");
        }
        Arrays.sort(files);

        // 2) Pre-built .nup file (no prod.keys needed)
        int badMagicCount = 0;
        String nupWrongGameMsg = null;
        String nupVersionErr = null;
        List<File> containerCandidates = new ArrayList<>();
        for (File f : files) {
            if (!f.isFile()) continue;
            String lower = f.getName().toLowerCase(Locale.ROOT);
            if (lower.endsWith(".nup")) {
                if (!hasNupMagic(f)) {
                    badMagicCount++;
                    continue;
                }
                if (dumpIdProvider != null) {
                    try {
                        String nupId = normalizeId(dumpIdProvider.playableIdOf(f));
                        if (!nupId.isEmpty()) {
                            if (!wantId.isEmpty() && !wantId.equalsIgnoreCase(nupId)) {
                                if (nupWrongGameMsg == null) {
                                    nupWrongGameMsg = "Wrong .nup game (" + nupId + "). This app requires " + wantLabel + ".";
                                }
                                continue;
                            }
                            String verErr = checkDumpVersions(f, profile);
                            if (verErr != null) {
                                if (nupVersionErr == null) nupVersionErr = verErr;
                                continue;
                            }
                            String name = (profile != null && !profile.name.isEmpty()) ? profile.name : nupId;
                            return GameFolderResult.ok(f, nupId, nupId, name, true, true,
                                    name + " (" + f.getName() + ")");
                        }
                    } catch (IOException ignored) {
                        badMagicCount++;
                    }
                }
            } else if (isNspOrXciName(lower)) {
                if (!hasValidContainerMagic(f)) {
                    badMagicCount++;
                } else {
                    containerCandidates.add(f);
                }
            }
        }

        if (containerCandidates.isEmpty()) {
            if (nupVersionErr != null) return GameFolderResult.fail(nupVersionErr);
            if (nupWrongGameMsg != null) return GameFolderResult.fail(nupWrongGameMsg);
            if (badMagicCount > 0) {
                return GameFolderResult.fail("Found .nsp/.xci/.nup file(s) with invalid or corrupted headers.");
            }
            return GameFolderResult.fail("No valid Switch game found in " + dir.getName() + ".");
        }

        if (!keysReady) {
            return GameFolderResult.fail("Select valid prod.keys first so NSP/XCI game files can be verified.");
        }

        boolean sawUpdate = false;
        boolean sawDlc = false;
        String wrongGameMsg = null;

        for (File f : containerCandidates) {
            String raw = probeProvider != null ? probeProvider.probe(f) : null;
            List<ProbeEntry> entries = parseProbeJson(raw);
            ProbeEntry matchedBase = null;
            boolean hasMatchingUpdateInside = false;

            for (ProbeEntry e : entries) {
                if (e.kind == KIND_BASE) {
                    if (!wantId.isEmpty()
                            && !wantId.equalsIgnoreCase(e.titleId)
                            && !wantId.equalsIgnoreCase(e.appId)) {
                        String foundLabel = e.name.isEmpty() ? e.titleId : e.name + " (" + e.titleId + ")";
                        wrongGameMsg = "Wrong game: found " + foundLabel + ". This app is for " + wantLabel + ".";
                        continue;
                    }
                    matchedBase = e;
                } else if (e.kind == KIND_UPDATE) {
                    sawUpdate = true;
                } else if (e.kind == KIND_DLC) {
                    sawDlc = true;
                }
            }

            if (matchedBase != null) {
                // Check if this Super-NSP / Super-XCI also bundles a profile-supported update version.
                for (ProbeEntry e : entries) {
                    if (e.kind == KIND_UPDATE && matchedBase.appId.equalsIgnoreCase(e.appId)) {
                        if (profile == null || profile.isVersionSupported(e.version)) {
                            hasMatchingUpdateInside = true;
                            break;
                        }
                    }
                }
                String displayName = (profile != null && !profile.name.isEmpty())
                        ? profile.name
                        : (!matchedBase.name.isEmpty() ? matchedBase.name : matchedBase.titleId);
                String summary = displayName + " (" + f.getName() + ")"
                        + (hasMatchingUpdateInside ? " + bundled update" : "");
                return GameFolderResult.ok(f, matchedBase.titleId, matchedBase.appId, displayName,
                        false, hasMatchingUpdateInside, summary);
            }
        }

        if (nupVersionErr != null) return GameFolderResult.fail(nupVersionErr);
        if (wrongGameMsg != null) return GameFolderResult.fail(wrongGameMsg);
        if (nupWrongGameMsg != null) return GameFolderResult.fail(nupWrongGameMsg);
        if (sawUpdate && !sawDlc) {
            return GameFolderResult.fail("This folder contains an Update, not a Base Game. Pick it under Update Folder.");
        }
        if (sawDlc && !sawUpdate) {
            return GameFolderResult.fail("This folder contains DLC, not a Base Game. Pick it under DLC Folder.");
        }
        if (sawUpdate && sawDlc) {
            return GameFolderResult.fail("This folder contains Update/DLC files, not a Base Game.");
        }
        return GameFolderResult.fail("Could not decrypt or verify a Switch Base Game in " + dir.getName() + ". Check prod.keys.");
    }

    // ---- 6. Update Folder Validation (Profile Game + Version Aware) ----

    public static UpdateFolderResult validateUpdateFolder(
            File dir,
            boolean keysReady,
            String expectedAppId,
            ProfileSpec profile,
            ProbeProvider probeProvider
    ) {
        if (dir == null || !dir.isDirectory()) {
            return UpdateFolderResult.fail("Selected path is not a readable folder.");
        }
        if (!keysReady) {
            return UpdateFolderResult.fail("Select valid prod.keys first to verify Update files.");
        }
        File[] files = dir.listFiles();
        if (files == null || files.length == 0) {
            return UpdateFolderResult.fail("Folder is empty. Select a folder containing a Switch Update NSP/XCI.");
        }
        Arrays.sort(files);

        int badMagicCount = 0;
        List<File> candidates = new ArrayList<>();
        for (File f : files) {
            if (!f.isFile() || !isNspOrXciName(f.getName())) continue;
            if (!hasValidContainerMagic(f)) {
                badMagicCount++;
            } else {
                candidates.add(f);
            }
        }
        if (candidates.isEmpty()) {
            if (badMagicCount > 0) {
                return UpdateFolderResult.fail("Found .nsp/.xci file(s) with invalid or corrupted headers.");
            }
            return UpdateFolderResult.fail("No Switch Update (.nsp/.xci/.nsz/.xcz) found in " + dir.getName() + ".");
        }

        String wantApp = normalizeId(expectedAppId);
        if (wantApp.isEmpty() && profile != null) wantApp = profile.titleId;

        File bestFile = null;
        ProbeEntry bestEntry = null;
        boolean sawBase = false;
        boolean sawDlc = false;
        String mismatchAppId = null;
        long unsupportedVersion = -1L;

        for (File f : candidates) {
            String raw = probeProvider != null ? probeProvider.probe(f) : null;
            List<ProbeEntry> entries = parseProbeJson(raw);
            for (ProbeEntry e : entries) {
                if (e.kind == KIND_UPDATE) {
                    if (!wantApp.isEmpty() && !wantApp.equalsIgnoreCase(e.appId)) {
                        mismatchAppId = e.appId;
                        continue;
                    }
                    if (profile != null && !profile.isVersionSupported(e.version)) {
                        unsupportedVersion = e.version;
                        continue;
                    }
                    if (bestEntry == null || e.version > bestEntry.version) {
                        bestEntry = e;
                        bestFile = f;
                    }
                } else if (e.kind == KIND_BASE) {
                    sawBase = true;
                } else if (e.kind == KIND_DLC) {
                    sawDlc = true;
                }
            }
        }

        if (bestFile != null && bestEntry != null) {
            String verTag;
            if (profile != null && !profile.supportedVersionsLabel.isEmpty() && profile.supportedVersions.size() == 1) {
                String lbl = profile.supportedVersionsLabel.trim();
                String formatted = (!lbl.isEmpty() && Character.isDigit(lbl.charAt(0))) ? ("v" + lbl) : lbl;
                verTag = formatted + " (" + bestEntry.version + ") — ";
            } else {
                verTag = bestEntry.version > 0 ? "v" + bestEntry.version + " — " : "";
            }
            return UpdateFolderResult.ok(bestFile, bestEntry.appId, bestEntry.version, verTag + bestFile.getName());
        }
        if (unsupportedVersion >= 0L && profile != null) {
            return UpdateFolderResult.fail("Unsupported update version (v" + unsupportedVersion + "). "
                    + profile.name + " requires version " + profile.versionsDescription() + ".");
        }
        if (mismatchAppId != null) {
            String expectedLabel = profile != null ? profile.name + " (" + wantApp + ")" : wantApp;
            return UpdateFolderResult.fail("Update belongs to a different game (" + mismatchAppId + "), expected " + expectedLabel + ".");
        }
        if (sawBase && !sawDlc) {
            return UpdateFolderResult.fail("This folder contains a Base Game, not an Update.");
        }
        if (sawDlc && !sawBase) {
            return UpdateFolderResult.fail("This folder contains DLC, not an Update. Pick it under DLC Folder.");
        }
        return UpdateFolderResult.fail("No valid Switch Update found in " + dir.getName() + ". Check prod.keys.");
    }

    // ---- 7. DLC Folder Validation (Profile Game Aware) ----

    public static DlcFolderResult validateDlcFolder(
            File dir,
            boolean keysReady,
            String expectedAppId,
            ProfileSpec profile,
            ProbeProvider probeProvider
    ) {
        if (dir == null || !dir.isDirectory()) {
            return DlcFolderResult.fail("Selected path is not a readable folder.");
        }
        if (!keysReady) {
            return DlcFolderResult.fail("Select valid prod.keys first to verify DLC files.");
        }
        File[] topFiles = dir.listFiles();
        if (topFiles == null || topFiles.length == 0) {
            return DlcFolderResult.fail("Folder is empty. Select a folder containing Switch DLC files.");
        }

        int badMagicCount = 0;
        List<File> candidates = new ArrayList<>();
        for (File f : collectContainerFiles(dir)) {
            if (!f.isFile() || !isNspOrXciName(f.getName())) continue;
            if (!hasValidContainerMagic(f)) {
                badMagicCount++;
            } else {
                candidates.add(f);
            }
        }
        if (candidates.isEmpty()) {
            if (badMagicCount > 0) {
                return DlcFolderResult.fail("Found .nsp/.xci file(s) with invalid or corrupted headers.");
            }
            return DlcFolderResult.fail("No Switch DLC (.nsp/.xci/.nsz/.xcz) found in " + dir.getName() + ".");
        }

        String wantApp = normalizeId(expectedAppId);
        if (wantApp.isEmpty() && profile != null) wantApp = profile.titleId;

        List<File> verified = new ArrayList<>();
        boolean sawBase = false;
        boolean sawUpdate = false;
        String mismatchAppId = null;

        for (File f : candidates) {
            String raw = probeProvider != null ? probeProvider.probe(f) : null;
            List<ProbeEntry> entries = parseProbeJson(raw);
            boolean fileHasMatchingDlc = false;
            for (ProbeEntry e : entries) {
                if (e.kind == KIND_DLC) {
                    if (!wantApp.isEmpty() && !wantApp.equalsIgnoreCase(e.appId)) {
                        mismatchAppId = e.appId;
                        continue;
                    }
                    fileHasMatchingDlc = true;
                } else if (e.kind == KIND_BASE) {
                    sawBase = true;
                } else if (e.kind == KIND_UPDATE) {
                    sawUpdate = true;
                }
            }
            if (fileHasMatchingDlc) {
                verified.add(f);
            }
        }

        if (!verified.isEmpty()) {
            String summary = verified.size() + " verified DLC file" + (verified.size() == 1 ? "" : "s")
                    + " in " + dir.getName();
            return DlcFolderResult.ok(verified, summary);
        }
        if (mismatchAppId != null) {
            String expectedLabel = profile != null ? profile.name + " (" + wantApp + ")" : wantApp;
            return DlcFolderResult.fail("DLC belongs to a different game (" + mismatchAppId + "), expected " + expectedLabel + ".");
        }
        if (sawBase && !sawUpdate) {
            return DlcFolderResult.fail("This folder contains a Base Game, not DLC.");
        }
        if (sawUpdate && !sawBase) {
            return DlcFolderResult.fail("This folder contains an Update, not DLC. Pick it under Update Folder.");
        }
        return DlcFolderResult.fail("No valid Switch DLC found in " + dir.getName() + ". Check prod.keys.");
    }

    // ---- Internal Helpers ----

    /** Collects Switch container files (.nsp/.nsz/.xci/.xcz/.nup) at top level first, then 1-level subfolders. */
    private static List<File> collectContainerFiles(File dir) {
        List<File> out = new ArrayList<>();
        File[] top = dir.listFiles();
        if (top == null || top.length == 0) return out;
        Arrays.sort(top);
        List<File> subdirs = new ArrayList<>();
        for (File f : top) {
            if (f.isFile()) {
                String n = f.getName().toLowerCase(Locale.ROOT);
                if (n.endsWith(".nup") || isNspOrXciName(n)) out.add(f);
            } else if (f.isDirectory()) {
                String name = f.getName();
                if (!name.startsWith(".") && !name.endsWith("-work")
                        && !name.equals("android-pack") && !name.equals("android-shaders")) {
                    subdirs.add(f);
                }
            }
        }
        for (File sub : subdirs) {
            File[] children = sub.listFiles();
            if (children == null || children.length == 0) continue;
            Arrays.sort(children);
            for (File f : children) {
                if (!f.isFile()) continue;
                String n = f.getName().toLowerCase(Locale.ROOT);
                if (n.endsWith(".nup") || isNspOrXciName(n)) out.add(f);
            }
        }
        return out;
    }

    static String normalizeId(String id) {
        if (id == null) return "";
        String t = id.trim().toUpperCase(Locale.ROOT);
        if (t.startsWith("0X")) t = t.substring(2);
        return isHex(t, 16) ? t : "";
    }

    static boolean isHex(String s, int exactLen) {
        if (s == null || s.length() != exactLen) return false;
        for (int i = 0; i < exactLen; i++) {
            char c = s.charAt(i);
            boolean ok = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
            if (!ok) return false;
        }
        return true;
    }

    private static byte[] readBytesAt(File file, long offset, int count) {
        try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
            if (raf.length() < offset + count) return null;
            raf.seek(offset);
            byte[] buf = new byte[count];
            raf.readFully(buf);
            return buf;
        } catch (IOException e) {
            return null;
        }
    }
}
