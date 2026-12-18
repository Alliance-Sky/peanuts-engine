package dev.nxnative.android;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Pure-Java JVM tests for SetupValidator: keys validation, firmware zip validation,
 * pure-JDK JSON probe parsing, and profile-aware Game/Update/DLC folder validation.
 */
public final class SetupValidatorJvmTest {
    private static int n;

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
        n++;
    }

    private static void writeBytes(File f, byte[] data) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(data);
        }
    }

    private static File writeFakeNsp(File dir, String name) throws IOException {
        File f = new File(dir, name);
        byte[] hdr = new byte[0x400];
        hdr[0] = 'P'; hdr[1] = 'F'; hdr[2] = 'S'; hdr[3] = '0';
        writeBytes(f, hdr);
        return f;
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
        File tmp = Files.createTempDirectory("setup_validator_jvmtest_").toFile();
        try {
            // 1. Forbidden key filenames
            check(SetupValidator.isForbiddenKeysName("game.nsp"), "rejects .nsp");
            check(SetupValidator.isForbiddenKeysName("firmware.zip"), "rejects .zip");
            check(SetupValidator.isForbiddenKeysName("app.apk"), "rejects .apk");
            check(!SetupValidator.isForbiddenKeysName("prod.keys"), "allows prod.keys");

            // 2. Keys file validation (UTF-8 BOM + required keys vs binary garbage)
            File validKeys = new File(tmp, "prod.keys");
            String keysText = "\uFEFFmaster_key_00 = 0123456789abcdef0123456789abcdef\n"
                    + "header_key = 0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef\n"
                    + "key_area_key_application_00 = 0123456789abcdef0123456789abcdef\n";
            writeBytes(validKeys, keysText.getBytes(StandardCharsets.UTF_8));
            check(SetupValidator.validateKeysFile(validKeys).valid, "valid prod.keys passes");
            check(SetupValidator.isValidKeysFile(validKeys), "isValidKeysFile true");

            File binKeys = new File(tmp, "bad.keys");
            writeBytes(binKeys, new byte[]{0, 1, 2, 3, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0});
            check(!SetupValidator.validateKeysFile(binKeys).valid, "binary file rejected as keys");

            // 3. Firmware zip validation
            check(SetupValidator.isValidFirmwareZipName("Firmware 19.0.1.zip"), "valid fw zip name");
            check(!SetupValidator.isValidFirmwareZipName("Firmware.rar"), "rejects .rar");

            File goodFw = new File(tmp, "fw_good.zip");
            try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(goodFw))) {
                zos.putNextEntry(new ZipEntry("0123456789abcdef.nca"));
                zos.write(new byte[16]);
                zos.closeEntry();
            }
            check(SetupValidator.validateFirmwareZipFile(goodFw).valid, "valid firmware zip passes");

            File emptyFw = new File(tmp, "fw_no_nca.zip");
            try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(emptyFw))) {
                zos.putNextEntry(new ZipEntry("readme.txt"));
                zos.write("hello".getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();
            }
            check(!SetupValidator.validateFirmwareZipFile(emptyFw).valid, "firmware zip without .nca fails");

            // 4. Pure-JDK parseProbeJson
            String sampleJson = "["
                    + "{\"title_id\":\"0100092021c80000\",\"app_id\":\"0100092021c80000\",\"kind\":0,\"version\":0,\"name\":\"Tomb Raider\",\"publisher\":\"Aspyr\"},"
                    + "{\"title_id\":\"0100092021c80800\",\"app_id\":\"0100092021c80000\",\"kind\":1,\"version\":65536,\"name\":\"Tomb Raider\",\"publisher\":\"Aspyr\"}"
                    + "]";
            List<SetupValidator.ProbeEntry> parsed = SetupValidator.parseProbeJson(sampleJson);
            check(parsed.size() == 2, "parseProbeJson count");
            check("0100092021C80000".equals(parsed.get(0).titleId), "probe base titleId normalized");
            check(parsed.get(1).kind == SetupValidator.KIND_UPDATE && parsed.get(1).version == 65536L, "probe update kind & version");
            check(SetupValidator.parseProbeJson("{not valid json").isEmpty(), "malformed JSON returns empty");

            // 5. Game folder validation (matching profile, wrong profile, multi-content base+update)
            SetupValidator.ProfileSpec trProfile = new SetupValidator.ProfileSpec(
                    "0100092021C80000",
                    "Tomb Raider: Definitive Edition",
                    new HashSet<>(Collections.singletonList(65536L)),
                    "1.0.1 (v65536)",
                    false
            );
            check(trProfile.requiresUpdate, "v65536-only profile requiresUpdate");

            File gameDir = new File(tmp, "tr_game");
            check(gameDir.mkdirs(), "mkdir tr_game");
            writeFakeNsp(gameDir, "base.nsp");

            SetupValidator.ProbeProvider baseOnlyProbe = f ->
                    "[{\"title_id\":\"0100092021C80000\",\"app_id\":\"0100092021C80000\",\"kind\":0,\"version\":0,\"name\":\"Tomb Raider\",\"publisher\":\"Aspyr\"}]";
            SetupValidator.GameFolderResult okBase = SetupValidator.validateGameFolder(gameDir, true, trProfile, baseOnlyProbe, null);
            check(okBase.valid && !okBase.includesSupportedUpdate, "valid base NSP passes without update");

            SetupValidator.ProbeProvider wrongGameProbe = f ->
                    "[{\"title_id\":\"010062B01525C000\",\"app_id\":\"010062B01525C000\",\"kind\":0,\"version\":0,\"name\":\"Persona 4 Golden\",\"publisher\":\"SEGA\"}]";
            SetupValidator.GameFolderResult wrongRes = SetupValidator.validateGameFolder(gameDir, true, trProfile, wrongGameProbe, null);
            check(!wrongRes.valid, "wrong-game NSP rejected");

            SetupValidator.ProbeProvider mergedProbe = f -> sampleJson;
            SetupValidator.GameFolderResult mergedRes = SetupValidator.validateGameFolder(gameDir, true, trProfile, mergedProbe, null);
            check(mergedRes.valid && mergedRes.includesSupportedUpdate, "base+supported update sets includesSupportedUpdate");

            // 6. Update folder validation (supported version vs unsupported version vs wrong app)
            File updDir = new File(tmp, "tr_upd");
            check(updDir.mkdirs(), "mkdir tr_upd");
            writeFakeNsp(updDir, "update.nsp");

            SetupValidator.ProbeProvider okUpdProbe = f ->
                    "[{\"title_id\":\"0100092021C80800\",\"app_id\":\"0100092021C80000\",\"kind\":1,\"version\":65536,\"name\":\"Tomb Raider\",\"publisher\":\"Aspyr\"}]";
            SetupValidator.UpdateFolderResult okUpd = SetupValidator.validateUpdateFolder(updDir, true, "0100092021C80000", trProfile, okUpdProbe);
            check(okUpd.valid && okUpd.version == 65536L, "supported update v65536 passes");

            SetupValidator.ProbeProvider badVerProbe = f ->
                    "[{\"title_id\":\"0100092021C80800\",\"app_id\":\"0100092021C80000\",\"kind\":1,\"version\":131072,\"name\":\"Tomb Raider\",\"publisher\":\"Aspyr\"}]";
            SetupValidator.UpdateFolderResult badVer = SetupValidator.validateUpdateFolder(updDir, true, "0100092021C80000", trProfile, badVerProbe);
            check(!badVer.valid, "unsupported update v131072 rejected");

            // 7. DLC folder validation (matching app vs wrong app)
            File dlcDir = new File(tmp, "tr_dlc");
            check(dlcDir.mkdirs(), "mkdir tr_dlc");
            writeFakeNsp(dlcDir, "dlc1.nsp");

            SetupValidator.ProbeProvider okDlcProbe = f ->
                    "[{\"title_id\":\"0100092021C81001\",\"app_id\":\"0100092021C80000\",\"kind\":2,\"version\":0,\"name\":\"DLC 1\",\"publisher\":\"Aspyr\"}]";
            SetupValidator.DlcFolderResult okDlc = SetupValidator.validateDlcFolder(dlcDir, true, "0100092021C80000", trProfile, okDlcProbe);
            check(okDlc.valid && okDlc.dlcFiles.size() == 1, "matching DLC passes");

            SetupValidator.ProbeProvider wrongDlcProbe = f ->
                    "[{\"title_id\":\"010062B01525D001\",\"app_id\":\"010062B01525C000\",\"kind\":2,\"version\":0,\"name\":\"Other DLC\",\"publisher\":\"SEGA\"}]";
            SetupValidator.DlcFolderResult wrongDlc = SetupValidator.validateDlcFolder(dlcDir, true, "0100092021C80000", trProfile, wrongDlcProbe);
            check(!wrongDlc.valid, "wrong-app DLC rejected");

            System.out.println("ok " + n);
        } finally {
            deleteTree(tmp);
        }
    }
}
