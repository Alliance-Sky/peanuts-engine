package dev.nxnative.android;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Pure-Java JVM tests for ProfileOverride: all-active multi-profile imports,
 * table merging, repo overlaying, Setup target switching, deletion, and zip/header validation.
 */
public final class ProfileOverrideJvmTest {
    private static int n;

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
        n++;
    }

    private static String sampleGameTsv(String titleId, String name, String versionRow) {
        return "# test profile\n"
                + "title_id\t" + titleId + "\n"
                + "program_id\t" + titleId + "\n"
                + "name\t" + name + "\n"
                + "build\t" + versionRow + "\tmain=0123456789abcdef0123456789abcdef\n"
                + "package\tv65536\n"
                + "modules\tmain\n";
    }

    private static byte[] makeProfileBin(int magic, String titleId) {
        byte[] hdr = new byte[64];
        hdr[0] = (byte) (magic & 0xFF);
        hdr[1] = (byte) ((magic >>> 8) & 0xFF);
        hdr[2] = (byte) ((magic >>> 16) & 0xFF);
        hdr[3] = (byte) ((magic >>> 24) & 0xFF);
        byte[] idBytes = titleId.getBytes(StandardCharsets.UTF_8);
        System.arraycopy(idBytes, 0, hdr, 8, Math.min(idBytes.length, 31));
        return hdr;
    }

    private static byte[] makeZip(Object... nameAndBytes) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(bos)) {
            for (int i = 0; i < nameAndBytes.length; i += 2) {
                String name = (String) nameAndBytes[i];
                byte[] data = (byte[]) nameAndBytes[i + 1];
                zos.putNextEntry(new ZipEntry(name));
                zos.write(data);
                zos.closeEntry();
            }
        }
        return bos.toByteArray();
    }

    private static void deleteTree(File f) {
        if (f == null || !f.exists()) return;
        File[] kids = f.listFiles();
        if (kids != null) {
            for (File k : kids) deleteTree(k);
        }
        f.delete();
    }

    public static void main(String[] args) throws Exception {
        File tmp = Files.createTempDirectory("profile_override_jvmtest_").toFile();
        try {
            File filesDir = new File(tmp, "files");
            check(filesDir.mkdirs(), "mkdir filesDir");
            ProfileOverride.init(filesDir);

            // 1. Clean initial state
            check(!ProfileOverride.hasOverride(), "clean hasOverride false");
            check(ProfileOverride.enabledTitleIds().isEmpty(), "clean enabledTitleIds empty");
            check(ProfileOverride.activeTitleId().isEmpty(), "clean activeTitleId empty");

            // 2. Import standalone game.tsv (Profile A)
            String idA = "010062B01525C000";
            byte[] tsvA = sampleGameTsv(idA, "Persona 4 Golden", "v65536\t1.0.1").getBytes(StandardCharsets.UTF_8);
            long stamp0 = ProfileOverride.versionStamp();
            ProfileOverride.ImportResult resA = ProfileOverride.importStream(
                    filesDir, new ByteArrayInputStream(tsvA), "game.tsv");
            check(idA.equals(resA.titleId), "import A titleId");
            check("Persona 4 Golden".equals(resA.name), "import A name");
            check(ProfileOverride.hasOverride(), "hasOverride after A");
            check(ProfileOverride.isActive(idA), "isActive A");
            check(ProfileOverride.isSetupTarget(idA), "isSetupTarget A");
            check(ProfileOverride.versionStamp() > stamp0, "versionStamp incremented");

            // 3. Import .zip bundle with compiled .profile.bin (Profile B)
            String idB = "01008C0016544000";
            byte[] tsvB = sampleGameTsv(idB, "Sea of Stars", "v65536\t1.0.1").getBytes(StandardCharsets.UTF_8);
            byte[] binB = makeProfileBin(0x504E5052, idB);
            byte[] zipB = makeZip(
                    idB + "/game.tsv", tsvB,
                    idB + "/" + idB + ".profile.bin", binB,
                    idB + "/shader_pairs.tsv", "0\t0\n".getBytes(StandardCharsets.UTF_8)
            );
            ProfileOverride.ImportResult resB = ProfileOverride.importStream(
                    filesDir, new ByteArrayInputStream(zipB), "SeaOfStars.zip");
            check(idB.equals(resB.titleId), "import B titleId");
            check("Sea of Stars".equals(resB.name), "import B name");
            check(resB.fileCount >= 3, "import B fileCount");

            // Both A and B remain active simultaneously; B is the new Setup target
            List<String> enabled = ProfileOverride.enabledTitleIds();
            check(enabled.equals(Arrays.asList(idA, idB)), "both A and B enabled sorted");
            check(ProfileOverride.isActive(idA), "A still active after importing B");
            check(ProfileOverride.isActive(idB), "B active");
            check(ProfileOverride.isSetupTarget(idB), "B is Setup target");
            check(!ProfileOverride.isSetupTarget(idA), "A is no longer Setup target");
            File foundBinB = ProfileOverride.findProfileBin(idB);
            check(foundBinB != null && foundBinB.isFile(), "findProfileBin B");
            check(ProfileOverride.findProfileBin(idA) == null, "findProfileBin A absent");

            // 4. listSaved reflects both profiles, with B marked as the current Setup target (active)
            List<ProfileOverride.SavedProfile> saved = ProfileOverride.listSaved(filesDir);
            check(saved.size() == 2, "listSaved has 2 profiles");
            for (ProfileOverride.SavedProfile sp : saved) {
                if (idB.equals(sp.titleId)) {
                    check(sp.active, "B is marked active Setup target in listSaved");
                    check(sp.hasCompiledBin, "B hasCompiledBin");
                } else if (idA.equals(sp.titleId)) {
                    check(!sp.active, "A is not Setup target in listSaved");
                    check(!sp.hasCompiledBin, "A has no compiled bin");
                } else {
                    throw new AssertionError("unexpected saved profile: " + sp.titleId);
                }
            }

            // 5. mergeTable merges both A and B (Setup target B first) while keeping unrelated APK rows
            String apkTable = "0100092021C80000\tTomb Raider\t\t\t\t\t\t\t\t\t\t\t\t\t\t\n";
            String merged = ProfileOverride.mergeTable(apkTable);
            check(merged.startsWith(idB), "merged places Setup target B first");
            check(merged.contains("0100092021C80000"), "merged keeps APK row");
            check(merged.contains(idA) && merged.contains("Persona 4 Golden"), "merged contains A");
            check(merged.contains(idB) && merged.contains("Sea of Stars"), "merged contains B");

            // 6. overlayIntoRepo copies ALL imported profiles simultaneously
            File repoDir = new File(tmp, "repo");
            check(repoDir.mkdirs(), "mkdir repoDir");
            ProfileOverride.overlayIntoRepo(repoDir);
            check(new File(repoDir, "dm/games/" + idA + "/game.tsv").isFile(), "overlay A game.tsv");
            check(new File(repoDir, "dm/games/" + idB + "/game.tsv").isFile(), "overlay B game.tsv");
            check(new File(repoDir, "dm/games/" + idB + "/" + idB + ".profile.bin").isFile(), "overlay B profile.bin");

            // 7. activate / deactivate only change Setup target, never deactivate other profiles
            ProfileOverride.activate(filesDir, idA);
            check(ProfileOverride.isSetupTarget(idA), "activate sets Setup target to A");
            check(ProfileOverride.isActive(idB), "B stays active after activating A");
            ProfileOverride.deactivate(filesDir);
            check(ProfileOverride.activeTitleId().isEmpty(), "deactivate clears activeTitleId");
            check(ProfileOverride.enabledTitleIds().equals(Arrays.asList(idA, idB)), "deactivate keeps all enabled");

            // 8. Negative security & integrity checks
            boolean rejectedZipSlip = false;
            try {
                byte[] badZip = makeZip("../../evil.txt", "pwn".getBytes(StandardCharsets.UTF_8));
                ProfileOverride.importStream(filesDir, new ByteArrayInputStream(badZip), "evil.zip");
            } catch (IOException expected) {
                rejectedZipSlip = true;
            }
            check(rejectedZipSlip, "zip-slip path traversal rejected");

            boolean rejectedBadMagic = false;
            try {
                String idC = "0100ABF008968000";
                byte[] tsvC = sampleGameTsv(idC, "Bad Bin Game", "v0\t1.0.0").getBytes(StandardCharsets.UTF_8);
                byte[] badBin = makeProfileBin(0x12345678, idC);
                byte[] badBinZip = makeZip(idC + "/game.tsv", tsvC, idC + "/" + idC + ".profile.bin", badBin);
                ProfileOverride.importStream(filesDir, new ByteArrayInputStream(badBinZip), "badbin.zip");
            } catch (IOException expected) {
                rejectedBadMagic = true;
            }
            check(rejectedBadMagic, "corrupt profile.bin magic rejected");

            boolean rejectedWrongBinId = false;
            try {
                String idC = "0100ABF008968000";
                byte[] tsvC = sampleGameTsv(idC, "Wrong Id Bin", "v0\t1.0.0").getBytes(StandardCharsets.UTF_8);
                byte[] wrongBin = makeProfileBin(0x504E5052, idA);
                byte[] wrongBinZip = makeZip(idC + "/game.tsv", tsvC, idC + "/" + idC + ".profile.bin", wrongBin);
                ProfileOverride.importStream(filesDir, new ByteArrayInputStream(wrongBinZip), "wrongbin.zip");
            } catch (IOException expected) {
                rejectedWrongBinId = true;
            }
            check(rejectedWrongBinId, "mismatched profile.bin title_id rejected");

            String unsupportedGateMsg = "";
            try {
                String idD = "0100152000022000";
                byte[] tsvD = sampleGameTsv(idD, "Unsupported Gate Game", "v1507328\t4.0.1").getBytes(StandardCharsets.UTF_8);
                byte[] badPatches = ("format\t1\n"
                        + "obs\t0123456789abcdef0123456789abcdef\t0x100\t0x423\td503201f\tgate 35\n"
                        + "obs\t0123456789abcdef0123456789abcdef\t0x104\t0x2bbc524\td503201f\tgate 36\n")
                        .getBytes(StandardCharsets.UTF_8);
                byte[] badPatchZip = makeZip(idD + "/game.tsv", tsvD, idD + "/patches.tsv", badPatches);
                ProfileOverride.importStream(filesDir, new ByteArrayInputStream(badPatchZip), "mk8d-bad.zip");
            } catch (IOException expected) {
                unsupportedGateMsg = expected.getMessage() != null ? expected.getMessage() : "";
            }
            check(unsupportedGateMsg.contains("35") && unsupportedGateMsg.contains("36"),
                    "unsupported observation gates 35, 36 rejected: " + unsupportedGateMsg);
            check(!ProfileOverride.isActive("0100152000022000"), "rejected profile not activated");

            String idE = "01008DD013200000";
            byte[] tsvE = sampleGameTsv(idE, "Supported Gate Game", "v65536\t1.0.0").getBytes(StandardCharsets.UTF_8);
            byte[] okPatches = ("format\t1\n"
                    + "obs\t0123456789abcdef0123456789abcdef\t0x200\t0x126\td503201f\tgate 38 guest lock\n")
                    .getBytes(StandardCharsets.UTF_8);
            byte[] okPatchZip = makeZip(idE + "/game.tsv", tsvE, idE + "/patches.tsv", okPatches);
            ProfileOverride.ImportResult resE = ProfileOverride.importStream(
                    filesDir, new ByteArrayInputStream(okPatchZip), "supported-gate.zip");
            check(idE.equals(resE.titleId), "supported observation gate 38 accepted");
            ProfileOverride.remove(filesDir, idE);

            // 9. remove & clear (clear resets Setup target while preserving saved profiles; remove deletes a profile)
            ProfileOverride.remove(filesDir, idA);
            check(!ProfileOverride.isActive(idA), "removed A is inactive");
            check(ProfileOverride.isActive(idB), "B survives removing A");
            ProfileOverride.clear(filesDir);
            check(ProfileOverride.activeTitleId().isEmpty(), "clear resets Setup target");
            check(ProfileOverride.isActive(idB), "clear preserves saved profile B");
            ProfileOverride.remove(filesDir, idB);
            check(!ProfileOverride.hasOverride(), "removing last profile leaves no overrides");

            System.out.println("ok " + n);
        } finally {
            deleteTree(tmp);
        }
    }
}
