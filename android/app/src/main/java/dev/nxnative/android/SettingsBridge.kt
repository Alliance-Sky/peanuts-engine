package dev.nxnative.android

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.InputDevice
import dev.peanuts.PeanutsPrefs
import dev.peanuts.amiibo.AmiiboDb
import dev.peanuts.amiibo.AmiiboFiles
import dev.peanuts.amiibo.AmiiboStore
import dev.peanuts.build.BuildLogProvider
import dev.peanuts.build.BuildLogShare
import dev.peanuts.build.BuildPipeline
import dev.peanuts.controllers.PadPrefs
import dev.peanuts.controllers.PadSetup
import dev.peanuts.mods.ModImporter
import dev.peanuts.mods.ModRuntime
import dev.peanuts.mods.ModStore
import dev.peanuts.smooth.SmoothItems
import dev.peanuts.touch.ControllerSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---- 1. Controls ----

data class ConnectedPadInfo(
    val deviceId: Int,
    val name: String,
    val layout: Int,
    val aByLabel: Boolean,
    val dzLeftPct: Int,
    val dzRightPct: Int,
    val rumbleLevel: Int,
)

data class ControlsSnapshot(
    val titleId: String,
    // Shared
    val rumbleEnabled: Boolean,
    val motionSensIndex: Int,
    val motionSensNames: List<String>,
    // Touch Controls
    val touchModeIndex: Int, // 0=Auto, 1=On, 2=Off
    val touchModeNames: List<String>,
    val touchOpacityPct: Int,
    val touchScalePct: Int,
    val touchHaptics: Boolean,
    val touchFitScreen: Boolean,
    val touchBesideButtons: Boolean,
    val touchShowHideButton: Boolean,
    val touchHideAfterSec: Int,
    val leftStickMode: String,
    val rightStickMode: String,
    val swipeSensPct: Int,
    val gridSnap: Boolean,
    val gridSizeDp: Int,
    val hasPerGameTouchOverrides: Boolean,
    // Touch Feel & Precision
    val touchPair: Int,
    val touchDiagonal: Int,
    val touchDpadSlide: Boolean,
    val touchMethod: Int,
    val touchContact: Int,
    // Physical Controllers
    val connectedPads: List<ConnectedPadInfo>,
    val panelPadIndex: Int,
    val panelPadNames: List<String>,
    val padMapSummary: String,
)

// ---- 2. System & Audio ----

data class SmoothItemState(
    val key: String,
    val title: String,
    val description: String,
    val enabled: Boolean,
)

data class SystemSnapshot(
    val titleId: String,
    val pinThreads: Boolean,
    val pauseOnReturn: Boolean,
    val mixAudio: Boolean,
    val gameLangCode: String?, // null = phone default
    val gameLangLabel: String,
    val timeOverride: String,
    val smoothEnabled: Boolean,
    val smoothItems: List<SmoothItemState>,
    val liveLog: Boolean,
    val panelSizeIndex: Int,
    val panelTextIndex: Int,
    val panelLookNames: List<String>,
    val uiHapticsOn: Boolean,
    val reduceMotion: Boolean,
    val tvPlay: Boolean,
    val swapScreens: Boolean,
)

// ---- 3. Mods ----

data class ModEntryItem(
    val folderName: String,
    val name: String,
    val version: String,
    val kind: String,
    val enabled: Boolean,
    val hasRomfs: Boolean,
    val hasCode: Boolean,
    val hasCheats: Boolean,
)

data class ModsSnapshot(
    val titleId: String,
    val mods: List<ModEntryItem>,
    val needsModdedBuild: Boolean,
    val modsDirPath: String,
)

// ---- 4. Cheats ----

data class CheatEntryItem(
    val key: String,
    val name: String,
    val section: String,
    val isMaster: Boolean,
    val isLabel: Boolean,
    val enabled: Boolean,
)

data class CheatsSnapshot(
    val titleId: String,
    val masterEnabled: Boolean,
    val buildId: String?,
    val entries: List<CheatEntryItem>,
    val importedFileCount: Int,
)

// ---- 5. Amiibo ----

data class OwnedAmiiboItem(
    val key: String,
    val id: String,
    val displayName: String,
    val fromFile: Boolean,
    val hasGameData: Boolean,
)

data class CatalogAmiiboItem(
    val id: String,
    val name: String,
    val series: String,
    val alreadyOwned: Boolean,
)

data class AmiiboSnapshot(
    val titleId: String,
    val amiiboWhenIndex: Int, // 0=Suggest, 1=Light, 2=Auto
    val owned: List<OwnedAmiiboItem>,
    val catalog: List<CatalogAmiiboItem>,
)

// ---- 6. Users & Saves ----

data class ConsoleUserItem(
    val uid: String,
    val name: String,
    val isDefault: Boolean,
    val isFirst: Boolean,
)

data class SaveBackupItem(
    val name: String,
    val whenText: String,
    val sizeText: String,
    val fileCount: Int,
    val hasDevice: Boolean,
    val path: String,
)

data class UsersSavesSnapshot(
    val titleId: String,
    val gameName: String = "",
    val users: List<ConsoleUserItem>,
    val canAddUser: Boolean,
    val saveDirPath: String,
    val backups: List<SaveBackupItem>,
)

// ---- 7. Game Setup & Files ----

data class StorageCleanupBucket(
    val id: String,
    val title: String,
    val subtitle: String,
    val confirmNote: String,
    val bytes: Long,
    val sizeText: String,
    val itemCount: Int,
    val destructive: Boolean = false,
)

data class SetupFilesSnapshot(
    val titleId: String,
    val gameName: String,
    val gameDirPath: String,
    val packDirPath: String,
    val saveDirPath: String,
    val buildTag: String,
    val keepScreenOnBuild: Boolean,
    val directNsp: Boolean,
    val buildOnlyCharging: Boolean,
    val buildOvernight: Boolean,
    val extraEnv: String,
    val hasRunLog: Boolean,
    val hasBuildLog: Boolean,
)

object SettingsBridge {

    val HIDE_AFTER_OPTIONS = listOf(0, 5, 10, 30, 60)
    val STICK_MODE_VALUES = listOf("fixed", "floating", "hidden", "swipe")
    val STICK_MODE_LABELS = listOf("Fixed", "Floating", "Hidden", "Swipe")
    val AMIIBO_WHEN_LABELS = listOf("Suggest", "Highlight", "Auto-open")
    val GAME_LANGUAGE_CODES: List<String> get() = GameLanguage.CODES.toList()
    val GAME_LANGUAGE_NAMES: List<String> get() = GameLanguage.NAMES.toList()

    private fun activeGame(context: Context, titleId: String): Game? {
        val tid = titleId.uppercase(Locale.ROOT)
        return Game.load(context).firstOrNull { it.titleId.equals(tid, ignoreCase = true) }
    }

    private fun gameHomeDir(context: Context, titleId: String): File {
        val g = activeGame(context, titleId)
        val built = g?.gameDir?.let { File(it) }
        val fallback = File(context.filesDir, "mods-home/$titleId")
        return ModRuntime.home(context, titleId, built, fallback) ?: fallback
    }

    private fun primaryBuildId(context: Context, titleId: String): String? {
        val g = activeGame(context, titleId) ?: return null
        val packDir = g.packDir?.let { File(it) } ?: return null
        return try {
            val p = Pack.read(packDir)
            val builds = BuildCheck.builds(p)
            val main = builds["main"] ?: builds.values.firstOrNull()
            main?.take(16)?.uppercase(Locale.ROOT)
        } catch (_: Exception) {
            null
        }
    }

    private fun allBuildIds(context: Context, titleId: String): Set<String> {
        val out = LinkedHashSet<String>()
        val p = primaryBuildId(context, titleId)
        if (!p.isNullOrBlank()) out.add(p)
        val prof = Profile.of(titleId)
        if (prof != null && !prof.builds.isNullOrBlank()) {
            out.addAll(Cheats.builds16(prof.builds))
        }
        return out
    }

    private fun saveAndBackupsDirs(context: Context, titleId: String): Pair<File, File> {
        val g = activeGame(context, titleId)
        val baseSaveDir = (if (g != null) Folders.save(context, g) else null) ?: AppStorage.save(context, titleId)
        val saveDir = Users.saveDir(baseSaveDir, Users.defaultUid(context))
        val shared = if (g != null && g.gameDir != null) {
            Prefs.backupsDir(File(g.gameDir), titleId)
        } else {
            SaveZip.appBackups(AppStorage.root(context), titleId)
        }
        val backups = if (SaveZip.writable(shared)) shared else SaveZip.appBackups(AppStorage.root(context), titleId)
        return saveDir to backups
    }

    // ==================== 1. CONTROLS ====================

    fun loadControls(context: Context, titleId: String): ControlsSnapshot {
        val tc = Prefs.open(context, "touch_controls")
        val keys = tc.all.keys
        val mode = TouchControls.mode(context, titleId)
        val opacity = tc.getFloat(ControllerSettings.own(keys, "opacity", titleId), ControllerSettings.OPACITY)
        val scale = tc.getFloat(ControllerSettings.own(keys, "scale", titleId), ControllerSettings.SIZE)
        val haptics = tc.getBoolean(ControllerSettings.own(keys, "haptics", titleId), ControllerSettings.HAPTICS)
        val fit = tc.getBoolean(ControllerSettings.own(keys, "fit", titleId), ControllerSettings.FIT)
        val beside = tc.getBoolean(ControllerSettings.own(keys, "beside", titleId), ControllerSettings.BESIDE)
        val showBtn = tc.getBoolean(ControllerSettings.own(keys, "button", titleId), ControllerSettings.BUTTON)
        val hideAfter = tc.getInt(ControllerSettings.own(keys, "hide_after", titleId), ControllerSettings.HIDE_AFTER)
        val stickL = tc.getString(ControllerSettings.own(keys, "stick_l", titleId), "fixed") ?: "fixed"
        val stickR = tc.getString(ControllerSettings.own(keys, "stick_r", titleId), "fixed") ?: "fixed"
        val swipe = tc.getFloat(ControllerSettings.own(keys, "swipe", titleId), ControllerSettings.SWIPE)
        val grid = tc.getBoolean("grid", ControllerSettings.GRID)
        val gridDp = tc.getInt("grid_size", ControllerSettings.GRID_DP)
        val hasOverrides = ControllerSettings.owned(keys, titleId).isNotEmpty()

        val pads = mutableListOf<ConnectedPadInfo>()
        for (id in InputDevice.getDeviceIds()) {
            val d = InputDevice.getDevice(id) ?: continue
            if (!PadPrefs.gamepad(d)) continue
            val setup = PadPrefs.get(context, d)
            pads.add(
                ConnectedPadInfo(
                    deviceId = id,
                    name = d.name ?: "Controller #$id",
                    layout = setup.layout,
                    aByLabel = setup.aByLabel,
                    dzLeftPct = if (setup.dzLeft < 0f) 10 else (setup.dzLeft * 100f).toInt(),
                    dzRightPct = if (setup.dzRight < 0f) 10 else (setup.dzRight * 100f).toInt(),
                    rumbleLevel = setup.rumble.coerceIn(0, PadSetup.RUMBLE_NAMES.lastIndex),
                ),
            )
        }

        val mapSpec = Prefs.padMap(context, titleId)
        val mapSummary = PadMap.summary(mapSpec).ifBlank { "Default layout" }

        return ControlsSnapshot(
            titleId = titleId,
            rumbleEnabled = Prefs.rumble(context, titleId),
            motionSensIndex = Prefs.motionSens(context, titleId),
            motionSensNames = Prefs.MOTION_NAMES.toList(),
            touchModeIndex = mode,
            touchModeNames = TouchControls.MODE_NAMES.toList(),
            touchOpacityPct = (opacity * 100f).toInt().coerceIn(10, 100),
            touchScalePct = (scale * 100f).toInt().coerceIn(60, 150),
            touchHaptics = haptics,
            touchFitScreen = fit,
            touchBesideButtons = beside,
            touchShowHideButton = showBtn,
            touchHideAfterSec = hideAfter,
            leftStickMode = stickL,
            rightStickMode = stickR,
            swipeSensPct = (swipe * 100f).toInt().coerceIn(25, 300),
            gridSnap = grid,
            gridSizeDp = gridDp,
            hasPerGameTouchOverrides = hasOverrides,
            touchPair = tc.getInt("pair", 50),
            touchDiagonal = tc.getInt("diagonal", 80),
            touchDpadSlide = tc.getBoolean("dpad_slide", true),
            touchMethod = tc.getInt("method", 0),
            touchContact = tc.getInt("contact", 100),
            connectedPads = pads,
            panelPadIndex = Prefs.panelPad(context),
            panelPadNames = PadPanel.OPEN_NAMES.toList(),
            padMapSummary = mapSummary,
        )
    }

    fun setRumble(context: Context, titleId: String, on: Boolean) = Prefs.rumble(context, titleId, on)
    fun setMotionSens(context: Context, titleId: String, index: Int) = Prefs.motionSens(context, titleId, index)

    fun setTouchMode(context: Context, titleId: String, mode: Int) {
        Prefs.open(context, "touch_controls").edit().putInt(ControllerSettings.gameKey("mode", titleId), mode).commit()
    }

    fun setTouchOpacityPct(context: Context, titleId: String, pct: Int) {
        val f = (pct.coerceIn(10, 100)) / 100f
        Prefs.open(context, "touch_controls").edit().putFloat(ControllerSettings.gameKey("opacity", titleId), f).commit()
    }

    fun setTouchScalePct(context: Context, titleId: String, pct: Int) {
        val f = (pct.coerceIn(60, 150)) / 100f
        Prefs.open(context, "touch_controls").edit().putFloat(ControllerSettings.gameKey("scale", titleId), f).commit()
    }

    fun setTouchBool(context: Context, titleId: String, key: String, on: Boolean) {
        Prefs.open(context, "touch_controls").edit().putBoolean(ControllerSettings.gameKey(key, titleId), on).commit()
    }

    fun setTouchHideAfter(context: Context, titleId: String, sec: Int) {
        Prefs.open(context, "touch_controls").edit().putInt(ControllerSettings.gameKey("hide_after", titleId), sec).commit()
    }

    fun setStickMode(context: Context, titleId: String, right: Boolean, mode: String) {
        val k = if (right) "stick_r" else "stick_l"
        val safeMode = if (!right && mode == "swipe") "fixed" else mode
        Prefs.open(context, "touch_controls").edit().putString(ControllerSettings.gameKey(k, titleId), safeMode).commit()
    }

    fun setSwipeSensPct(context: Context, titleId: String, pct: Int) {
        val f = (pct.coerceIn(25, 300)) / 100f
        Prefs.open(context, "touch_controls").edit().putFloat(ControllerSettings.gameKey("swipe", titleId), f).commit()
    }

    fun setGridSnap(context: Context, on: Boolean) {
        Prefs.open(context, "touch_controls").edit().putBoolean("grid", on).commit()
    }

    fun setGridSizeDp(context: Context, dp: Int) {
        Prefs.open(context, "touch_controls").edit().putInt("grid_size", dp).commit()
    }

    fun resetGameTouchOverrides(context: Context, titleId: String) {
        val tc = Prefs.open(context, "touch_controls")
        val ed = tc.edit()
        for (k in ControllerSettings.owned(tc.all.keys, titleId)) ed.remove(k)
        ed.commit()
    }

    fun setTouchTune(context: Context, pair: Int, diagonal: Int, dpadSlide: Boolean, method: Int, contact: Int) {
        Prefs.open(context, "touch_controls").edit()
            .putInt("pair", pair.coerceIn(0, 100))
            .putInt("diagonal", diagonal.coerceIn(0, 100))
            .putBoolean("dpad_slide", dpadSlide)
            .putInt("method", method.coerceIn(0, 2))
            .putInt("contact", contact.coerceIn(50, 150))
            .commit()
    }

    fun setPanelPad(context: Context, index: Int) = Prefs.panelPad(context, index)

    fun setPadPresetMap(context: Context, titleId: String, nintendoByLabel: Boolean) {
        if (nintendoByLabel) {
            Prefs.padMap(context, titleId, Prefs.PEANUTS_PAD_MAP)
        } else {
            Prefs.padMap(context, titleId, null)
        }
    }

    fun updateConnectedPad(
        context: Context,
        deviceId: Int,
        layout: Int? = null,
        aByLabel: Boolean? = null,
        dzLeftPct: Int? = null,
        dzRightPct: Int? = null,
        rumbleLevel: Int? = null,
        titleId: String = "",
    ) {
        val d = InputDevice.getDevice(deviceId) ?: return
        val setup = PadPrefs.get(context, d)
        if (layout != null) setup.layout = layout
        if (aByLabel != null && setup.aByLabel != aByLabel) {
            setup.aByLabel = aByLabel
            val base = if (titleId.isNotEmpty()) Prefs.padMap(context, titleId) else Prefs.padMap(context)
            setup.map = PadSetup.swapFaces(base, setup.map ?: "")
        }
        if (dzLeftPct != null) setup.dzLeft = dzLeftPct.coerceIn(0, 50) / 100f
        if (dzRightPct != null) setup.dzRight = dzRightPct.coerceIn(0, 50) / 100f
        if (rumbleLevel != null) setup.rumble = rumbleLevel.coerceIn(0, PadSetup.RUMBLE_NAMES.lastIndex)
        PadPrefs.put(context, d, setup)
    }

    fun resetConnectedPad(context: Context, deviceId: Int) {
        val d = InputDevice.getDevice(deviceId) ?: return
        PadPrefs.reset(context, d)
    }

    // ==================== 2. SYSTEM & AUDIO ====================

    fun loadSystem(context: Context, titleId: String): SystemSnapshot {
        val langCode = Prefs.gameLang(context, titleId)
        val phoneTag = Locale.getDefault().toLanguageTag()
        val langLabel = GameLanguage.label(langCode, phoneTag)
        val smoothItems = SmoothItems.ALL.map { item ->
            SmoothItemState(
                key = item.key,
                title = item.title,
                description = item.line,
                enabled = PeanutsPrefs.smoothItem(context, item.key),
            )
        }
        return SystemSnapshot(
            titleId = titleId,
            pinThreads = Prefs.pinThreads(context, titleId),
            pauseOnReturn = Prefs.pauseOnReturn(context, titleId),
            mixAudio = PeanutsPrefs.mixAudio(context),
            gameLangCode = langCode,
            gameLangLabel = langLabel,
            timeOverride = Prefs.timeOverride(context) ?: "",
            smoothEnabled = PeanutsPrefs.smooth(context),
            smoothItems = smoothItems,
            liveLog = TouchControls.showLog(context),
            panelSizeIndex = Prefs.panelSize(context),
            panelTextIndex = Prefs.panelText(context),
            panelLookNames = PanelLook.NAMES.toList(),
            uiHapticsOn = !PeanutsPrefs.hapticsOff(context),
            reduceMotion = PeanutsPrefs.motionReduced(context),
            tvPlay = PeanutsPrefs.tvPlay(context),
            swapScreens = PeanutsPrefs.swapScreens(context),
        )
    }

    fun setPinThreads(context: Context, titleId: String, on: Boolean) = Prefs.pinThreads(context, titleId, on)
    fun setPauseOnReturn(context: Context, titleId: String, on: Boolean) = Prefs.pauseOnReturn(context, titleId, on)
    fun setMixAudio(context: Context, on: Boolean) = PeanutsPrefs.mixAudio(context, on)
    fun setGameLang(context: Context, titleId: String, code: String?) = Prefs.gameLang(context, titleId, code)
    fun setTimeOverride(context: Context, value: String) = Prefs.timeOverride(context, value.trim())
    fun setSmooth(context: Context, on: Boolean) = PeanutsPrefs.smooth(context, on)
    fun setSmoothItem(context: Context, key: String, on: Boolean) = PeanutsPrefs.smoothItem(context, key, on)
    fun setLiveLog(context: Context, on: Boolean) {
        Prefs.open(context, "touch_controls").edit().putBoolean("log", on).commit()
    }
    fun setPanelSize(context: Context, idx: Int) = Prefs.panelSize(context, idx)
    fun setPanelText(context: Context, idx: Int) = Prefs.panelText(context, idx)
    fun setUiHapticsOn(context: Context, on: Boolean) = PeanutsPrefs.hapticsOff(context, !on)
    fun setReduceMotion(context: Context, on: Boolean) = PeanutsPrefs.motionReduced(context, on)
    fun setTvPlay(context: Context, on: Boolean) = PeanutsPrefs.tvPlay(context, on)
    fun setSwapScreens(context: Context, on: Boolean) = PeanutsPrefs.swapScreens(context, on)

    // ==================== 3. MODS ====================

    fun loadMods(context: Context, titleId: String): ModsSnapshot {
        val home = gameHomeDir(context, titleId)
        val root = ModRuntime.modsRoot(home)
        val list = ModStore.list(root, titleId)
        val items = list.map { m ->
            ModEntryItem(
                folderName = m.dir.name,
                name = (m.name ?: "").ifBlank { m.dir.name },
                version = m.version ?: "",
                kind = m.kind ?: ModStore.KIND_FILES,
                enabled = m.enabled,
                hasRomfs = m.hasRomfs(),
                hasCode = m.hasCode(),
                hasCheats = m.hasCheats(),
            )
        }
        return ModsSnapshot(
            titleId = titleId,
            mods = items,
            needsModdedBuild = ModStore.needsBuild(list),
            modsDirPath = root.absolutePath,
        )
    }

    fun setModEnabled(context: Context, titleId: String, folderName: String, enabled: Boolean) {
        val root = ModRuntime.modsRoot(gameHomeDir(context, titleId))
        runCatching { ModStore.setEnabled(root, titleId, folderName, enabled) }
    }

    fun moveMod(context: Context, titleId: String, folderName: String, delta: Int) {
        val root = ModRuntime.modsRoot(gameHomeDir(context, titleId))
        val list = ModStore.list(root, titleId).map { it.dir.name }.toMutableList()
        val idx = list.indexOf(folderName)
        val target = idx + delta
        if (idx < 0 || target !in list.indices) return
        val item = list.removeAt(idx)
        list.add(target, item)
        runCatching { ModStore.setOrder(root, titleId, list) }
    }

    fun removeMod(context: Context, titleId: String, folderName: String) {
        val root = ModRuntime.modsRoot(gameHomeDir(context, titleId))
        runCatching { ModStore.remove(root, titleId, folderName) }
    }

    @JvmStatic
    fun importModZipBlocking(context: Context, titleId: String, uri: Uri, displayName: String?): String? {
        val name = ModImporter.nameFromPickedDisplayName(displayName ?: "mod.zip")
        val staging = File(context.cacheDir, "mod-stage-${System.currentTimeMillis()}")
        return try {
            if (!staging.mkdirs()) return "Could not create temporary mod staging folder."
            context.contentResolver.openInputStream(uri)?.use { input ->
                ModImporter.extractZip(input, staging, -1L, null)
            } ?: return "Could not open selected mod .zip file."
            val root = ModRuntime.modsRoot(gameHomeDir(context, titleId))
            val res = ModImporter.importFrom(staging, root, titleId, name, null)
            if (res.ok) null else (res.error ?: "Mod import failed.")
        } catch (e: Exception) {
            e.message ?: "Mod import failed."
        } finally {
            SaveStore.deleteTree(staging)
        }
    }

    // ==================== 4. CHEATS ====================

    fun loadCheats(context: Context, titleId: String): CheatsSnapshot {
        val master = Prefs.cheats(context, titleId)
        val folder = File(context.filesDir, "cheats/$titleId")
        val importedCount = Cheats.importedFiles(folder).size
        val build = primaryBuildId(context, titleId)
        val onSet = Prefs.cheatsOn(context, titleId)
        val g = activeGame(context, titleId)
        val entries = mutableListOf<CheatEntryItem>()
        if (build != null && g != null && g.packDir != null) {
            val packDir = File(g.packDir)
            val shipped = Cheats.packFile(packDir, build)
            val modCheats = ModRuntime.cheatsDirs(gameHomeDir(context, titleId), titleId, packDir)
            val parsed = runCatching {
                ModCheats.install(shipped, folder, build, onSet, modCheats, mutableListOf())
            }.getOrNull().orEmpty()
            for (e in parsed) {
                entries.add(
                    CheatEntryItem(
                        key = e.key,
                        name = e.name,
                        section = e.section ?: "",
                        isMaster = e.master,
                        isLabel = e.label,
                        enabled = e.master || onSet.contains(e.key),
                    ),
                )
            }
        }
        return CheatsSnapshot(
            titleId = titleId,
            masterEnabled = master,
            buildId = build,
            entries = entries,
            importedFileCount = importedCount,
        )
    }

    fun setCheatsMaster(context: Context, titleId: String, on: Boolean) = Prefs.cheats(context, titleId, on)

    fun setCheatEnabled(context: Context, titleId: String, key: String, on: Boolean) {
        Prefs.cheatOn(context, titleId, key, on)
    }

    fun clearImportedCheats(context: Context, titleId: String): Int {
        val folder = File(context.filesDir, "cheats/$titleId")
        var n = 0
        for (f in Cheats.importedFiles(folder)) {
            if (Cheats.remove(folder, f.name)) n++
        }
        return n
    }

    @JvmStatic
    fun importCheatsUriBlocking(context: Context, titleId: String, uri: Uri, displayName: String?): String? {
        val name = displayName ?: "cheats.txt"
        val folder = File(context.filesDir, "cheats/$titleId")
        val builds = allBuildIds(context, titleId)
        return try {
            if (name.lowercase(Locale.ROOT).endsWith(".zip")) {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val zc = Cheats.readZip(input, titleId, builds)
                    Cheats.takeZip(folder, zc, builds)
                } ?: return "Could not open cheats .zip."
            } else {
                val bos = ByteArrayOutputStream()
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val buf = ByteArray(16384)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        bos.write(buf, 0, n)
                        if (bos.size() > Cheats.MAX_FILE) return "Cheat file exceeds 256 KB limit."
                    }
                } ?: return "Could not open cheat file."
                Cheats.importFile(folder, bos.toByteArray(), name, builds)
            }
            Prefs.cheats(context, titleId, true)
            null
        } catch (e: Exception) {
            e.message ?: "Cheat import failed."
        }
    }

    // ==================== 5. AMIIBO ====================

    @Volatile
    private var cachedAmiiboDb: AmiiboDb? = null

    private fun loadAmiiboDb(context: Context): AmiiboDb? {
        cachedAmiiboDb?.let { return it }
        val resId = context.resources.getIdentifier("amiibo_db", "raw", context.packageName)
        val parsed = runCatching {
            if (resId != 0) {
                context.resources.openRawResource(resId).use { input ->
                    AmiiboDb.parse(InputStreamReader(input, StandardCharsets.UTF_8))
                }
            } else {
                context.assets.open("amiibo_db.tsv").use { input ->
                    AmiiboDb.parse(InputStreamReader(input, StandardCharsets.UTF_8))
                }
            }
        }.getOrNull()
        if (parsed != null) cachedAmiiboDb = parsed
        return parsed
    }

    fun loadAmiibo(context: Context, titleId: String): AmiiboSnapshot {
        val db = loadAmiiboDb(context)
        val ownList = AmiiboStore.list(context.filesDir)
        val ownedIds = ownList.map { it.id.lowercase(Locale.ROOT) }.toSet()
        val ownedItems = ownList.map { o ->
            val info = db?.get(o.id)
            val title = info?.title()?.takeIf { it.isNotBlank() } ?: (o.file ?: "").ifBlank { o.id }
            OwnedAmiiboItem(
                key = o.key,
                id = o.id,
                displayName = title,
                fromFile = o.imported(),
                hasGameData = AmiiboStore.hasData(o, titleId),
            )
        }
        val catalogItems = if (db != null) {
            val base = db.fitting(titleId).ifEmpty { db.all() }
            base.sortedWith(AmiiboDb.BY_NAME).take(250).map { a ->
                CatalogAmiiboItem(
                    id = a.id,
                    name = a.title(),
                    series = db.series(a) ?: db.gameSeries(a) ?: "",
                    alreadyOwned = ownedIds.contains(a.id.lowercase(Locale.ROOT)),
                )
            }
        } else {
            emptyList()
        }
        return AmiiboSnapshot(
            titleId = titleId,
            amiiboWhenIndex = PeanutsPrefs.amiiboWhen(context),
            owned = ownedItems,
            catalog = catalogItems,
        )
    }

    fun setAmiiboWhen(context: Context, idx: Int) = PeanutsPrefs.amiiboWhen(context, idx)

    fun addAmiiboFromCatalog(context: Context, amiiboId: String): String? {
        return try {
            AmiiboStore.fromList(context.filesDir, amiiboId)
            null
        } catch (e: Exception) {
            e.message ?: "Could not add Amiibo."
        }
    }

    fun resetAmiiboData(context: Context, titleId: String, key: String): String? {
        val own = AmiiboStore.find(context.filesDir, key) ?: return "Amiibo not found."
        return try {
            AmiiboStore.reset(own, titleId)
            null
        } catch (e: Exception) {
            e.message ?: "Reset failed."
        }
    }

    fun removeAmiibo(context: Context, key: String): String? {
        val own = AmiiboStore.find(context.filesDir, key) ?: return "Amiibo not found."
        return try {
            AmiiboStore.remove(own)
            null
        } catch (e: Exception) {
            e.message ?: "Remove failed."
        }
    }

    @JvmStatic
    fun importAmiiboUriBlocking(context: Context, uri: Uri): String {
        val res = AmiiboFiles.files(context, listOf(uri))
        return res.words()
    }

    // ==================== 6. USERS & SAVES ====================

    fun loadUsersSaves(context: Context, titleId: String): UsersSavesSnapshot {
        val defUid = Users.defaultUid(context)
        val users = Users.list(context).map { u ->
            ConsoleUserItem(
                uid = u.uid,
                name = u.name,
                isDefault = u.uid == defUid,
                isFirst = u.uid == Users.FIRST,
            )
        }
        val (saveDir, backupsDir) = saveAndBackupsDirs(context, titleId)
        val backups = SaveStore.list(backupsDir).map { b ->
            SaveBackupItem(
                name = b.name,
                whenText = SaveStore.`when`(b.name),
                sizeText = SaveStore.size(b.bytes),
                fileCount = b.files,
                hasDevice = b.device,
                path = b.dir.absolutePath,
            )
        }
        val g = activeGame(context, titleId)
        val prof = Profile.of(titleId)
        val gameName = g?.name?.takeIf { it.isNotBlank() } ?: prof?.name ?: titleId
        return UsersSavesSnapshot(
            titleId = titleId,
            gameName = gameName,
            users = users,
            canAddUser = users.size < Users.MAX,
            saveDirPath = saveDir.absolutePath,
            backups = backups,
        )
    }

    fun setDefaultUser(context: Context, uid: String) = Users.setDefault(context, uid)
    fun addUser(context: Context, name: String): Boolean = Users.add(context, name) != null
    fun renameUser(context: Context, uid: String, name: String) = Users.rename(context, uid, name)
    fun removeUser(context: Context, uid: String) = Users.remove(context, uid)

    suspend fun createSaveBackup(context: Context, titleId: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val (saveDir, backupsDir) = saveAndBackupsDirs(context, titleId)
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            val b = SaveStore.backup(saveDir, backupsDir, stamp)
            Result.success("Backup created (${b.files} files, ${SaveStore.size(b.bytes)})")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreSaveBackup(context: Context, titleId: String, backupPath: String): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val (saveDir, backupsDir) = saveAndBackupsDirs(context, titleId)
                val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                SaveStore.restore(File(backupPath), saveDir, backupsDir, stamp)
                Result.success("Save restored (previous save backed up automatically).")
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun deleteSaveBackup(backupPath: String) = withContext(Dispatchers.IO) {
        val dir = File(backupPath)
        SaveStore.deleteTree(dir)
        File(dir.path + SaveStore.MANIFEST).delete()
    }

    fun suggestedSaveZipName(titleId: String, backupName: String): String = SaveZip.zipName(titleId, backupName)

    @JvmStatic
    fun exportSaveZipBlocking(context: Context, backupPath: String, uri: Uri): String? {
        return try {
            val dir = File(backupPath)
            context.contentResolver.openOutputStream(uri)?.use { SaveZip.write(dir, it) }
                ?: return "Could not open destination .zip file."
            context.contentResolver.openInputStream(uri)?.use { SaveZip.check(it, dir) }
                ?: "Could not verify exported .zip file."
        } catch (e: Exception) {
            e.message ?: "Save export failed."
        }
    }

    @JvmStatic
    fun importSaveZipBlocking(context: Context, titleId: String, uri: Uri): String? {
        val stage = File(context.cacheDir, "save-import-${System.currentTimeMillis()}")
        return try {
            if (!stage.mkdirs()) return "Could not create save staging folder."
            context.contentResolver.openInputStream(uri)?.use { input ->
                SaveZip.unpack(input, stage)
            } ?: return "Could not open save .zip file."
            val root = SaveZip.importRoot(stage)
            val (saveDir, backupsDir) = saveAndBackupsDirs(context, titleId)
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            SaveStore.restore(root, saveDir, backupsDir, stamp)
            null
        } catch (e: Exception) {
            e.message ?: "Save import failed."
        } finally {
            SaveStore.deleteTree(stage)
        }
    }

    // ==================== 7. GAME SETUP & FILES ====================

    fun loadSetupFiles(context: Context, titleId: String): SetupFilesSnapshot {
        val g = activeGame(context, titleId)
        val prof = Profile.of(titleId)
        val (saveDir, _) = saveAndBackupsDirs(context, titleId)
        return SetupFilesSnapshot(
            titleId = titleId,
            gameName = g?.name?.takeIf { it.isNotBlank() } ?: prof?.name ?: titleId,
            gameDirPath = g?.gameDir ?: "Not set",
            packDirPath = g?.packDir ?: "Not built",
            saveDirPath = saveDir.absolutePath,
            buildTag = Prefs.buildTag(context),
            keepScreenOnBuild = Prefs.keepScreenPreparing(context),
            directNsp = PeanutsPrefs.directNsp(context),
            buildOnlyCharging = PeanutsPrefs.buildOnlyCharging(context),
            buildOvernight = PeanutsPrefs.buildOvernight(context),
            extraEnv = Prefs.gameEnv(context, titleId) ?: "",
            hasRunLog = LogProvider.newest(context, titleId) != null || LogProvider.newest(context) != null,
            hasBuildLog = BuildLogShare.has(context, titleId),
        )
    }

    fun setKeepScreenOnBuild(context: Context, on: Boolean) = Prefs.keepScreenPreparing(context, on)
    fun directNsp(context: Context): Boolean = PeanutsPrefs.directNsp(context)
    fun setDirectNsp(context: Context, on: Boolean) = PeanutsPrefs.directNsp(context, on)
    fun setBuildOnlyCharging(context: Context, on: Boolean) = PeanutsPrefs.buildOnlyCharging(context, on)
    fun setBuildOvernight(context: Context, on: Boolean) = PeanutsPrefs.buildOvernight(context, on)
    fun setExtraEnv(context: Context, titleId: String, text: String) = Prefs.gameEnv(context, titleId, text)
    fun resetAllGameSettings(context: Context, titleId: String) = Prefs.resetGame(context, titleId)

    fun shareRunLog(context: Context, titleId: String): String? {
        val f = LogProvider.newest(context, titleId) ?: LogProvider.newest(context)
            ?: return "No game run log found yet."
        val uri = LogProvider.uri(f)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Peanuts Run Log ($titleId)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share Run Log"))
        return null
    }

    suspend fun shareBuildLog(context: Context, titleId: String, gameName: String): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val outDir = BuildLogShare.outDir(context)
                val made = BuildLogShare.make(context, titleId, gameName, outDir)
                if (!made.anything || made.zip == null) {
                    return@withContext Result.failure(Exception("No build logs found for this game yet."))
                }
                val uri = BuildLogProvider.uri(context, made.zip)
                withContext(Dispatchers.Main) {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "application/zip"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "Peanuts Build Log ($titleId)")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(send, "Share Build Log"))
                }
                Result.success("Build log ready to share.")
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    // ---- Storage & Cache Cleanup (backed by StorageScan with save-folder guards) ----

    private fun storageRoots(context: Context, games: List<Game>): StorageScan.Roots {
        val r = StorageScan.Roots(
            AppStorage.root(context),
            context.filesDir,
            context.cacheDir,
            context.noBackupFilesDir,
        )
        val ids = LinkedHashSet<String>()
        for (p in Profile.all()) ids.add(p.titleId)
        for (g in games) {
            ids.add(g.titleId)
            r.save(Folders.save(context, g))
            r.save(Prefs.oldSaveDefault(File(g.gameDir), g.titleId))
        }
        for (id in ids) {
            val picked = Prefs.folder(context, "save_$id")
            if (picked != null) r.save(File(picked))
            r.save(AppStorage.save(context, id))
        }
        return r
    }

    private fun collectStorageItems(
        context: Context,
        titleId: String,
        bucketId: String,
    ): Pair<StorageScan.Roots, List<StorageScan.Item>> {
        val games = Game.load(context)
        val roots = storageRoots(context, games)
        val tid = titleId.uppercase(Locale.ROOT)
        val ext = roots.ext
        val items = ArrayList<StorageScan.Item>()

        fun addSafe(kind: StorageScan.Kind, f: File?, label: String) {
            if (f == null || !f.exists()) return
            if (StorageScan.refuse(roots, f) != null) return
            items.add(StorageScan.Item(kind, f, label, StorageScan.size(f)))
        }

        when (bucketId) {
            "logs" -> {
                val logsDir = ext?.let { File(it, "logs") }
                logsDir?.listFiles()?.forEach { f ->
                    val n = f.name
                    if (n.endsWith(".log") || n.endsWith(StorageScan.DIGEST)) {
                        addSafe(StorageScan.Kind.OLD_LOGS, f, "logs/$n")
                    }
                }
            }
            "pipelines" -> {
                addSafe(StorageScan.Kind.GAME_TEMP, ext?.let { File(it, "temp/$tid") }, "temp/$tid")
            }
            "reuse" -> {
                addSafe(
                    StorageScan.Kind.BUILD_CACHES,
                    roots.noBackup?.let { File(it, "reuse/$tid") },
                    "reuse/$tid",
                )
            }
            "old_shaders" -> {
                val listed = games.map { StorageScan.Listed(it.titleId, it.gameDir, it.packDir) }
                val scanned = StorageScan.scan(roots, listed, BuildConfig.NX_DMSH_VK_CHAIN, null)
                val keepKinds = setOf(
                    StorageScan.Kind.OLD_SHADERS,
                    StorageScan.Kind.UNFINISHED,
                    StorageScan.Kind.DOWNLOADS,
                    StorageScan.Kind.FILEBACK,
                )
                for (it in scanned) {
                    if (it.kind in keepKinds) items.add(it)
                }
            }
            "shaders" -> {
                val g = games.firstOrNull { it.titleId.equals(tid, ignoreCase = true) }
                val packDir = g?.packDir?.let { File(it) } ?: ext?.let { File(it, "packs/$tid") }
                addSafe(StorageScan.Kind.GAME_DATA, packDir?.let { File(it, "shaders") }, "packs/$tid/shaders")
            }
        }
        return roots to StorageScan.distinct(items)
    }

    suspend fun loadStorageCleanup(context: Context, titleId: String): List<StorageCleanupBucket> =
        withContext(Dispatchers.IO) {
            data class Spec(
                val id: String,
                val title: String,
                val subtitle: String,
                val confirmNote: String,
                val destructive: Boolean = false,
            )
            val g = activeGame(context, titleId)
            val prof = Profile.of(titleId)
            val gameLabel = g?.name?.takeIf { it.isNotBlank() }
                ?: prof?.name
                ?: titleId.ifBlank { "This Game" }
            val specs = listOf(
                Spec(
                    id = "logs",
                    title = "Run Logs (Shared)",
                    subtitle = "All saved game run logs and digests across games.",
                    confirmNote = "Deletes all saved run logs and log digests. Saves and game files are untouched.",
                ),
                Spec(
                    id = "pipelines",
                    title = "Pipeline Cache & Temp",
                    subtitle = "Vulkan pipeline cache and temporary files for $gameLabel.",
                    confirmNote = "Clears $gameLabel's Vulkan pipeline cache and temp folder. Pipelines will rebuild automatically as you play (initial stutter may return briefly).",
                ),
                Spec(
                    id = "reuse",
                    title = "Build Reuse Cache",
                    subtitle = "Incremental build cache for $gameLabel kept for faster rebuilds after updates or DLC.",
                    confirmNote = "Clears $gameLabel's incremental build reuse cache. Your next Prepare / Build for $gameLabel will run from scratch. Refused automatically if a build is active.",
                ),
                Spec(
                    id = "old_shaders",
                    title = "Old Shaders & Leftovers (Shared)",
                    subtitle = "Superseded shader libraries, unfinished downloads, and stale RAM-saver files across games.",
                    confirmNote = "Deletes superseded shader versions and temporary download/copy leftovers. Active shaders and saves are untouched.",
                ),
                Spec(
                    id = "shaders",
                    title = "Compiled Shaders ($gameLabel)",
                    subtitle = "Current translated shader library in $gameLabel's pack.",
                    confirmNote = "Removes compiled shader libraries for $gameLabel. You will need to run Prepare / Build before playing $gameLabel again. Saves are not touched.",
                    destructive = true,
                ),
            )
            specs.map { s ->
                val (_, items) = collectStorageItems(context, titleId, s.id)
                val total = StorageScan.total(items)
                StorageCleanupBucket(
                    id = s.id,
                    title = s.title,
                    subtitle = s.subtitle,
                    confirmNote = s.confirmNote,
                    bytes = total,
                    sizeText = StorageScan.bytes(total),
                    itemCount = items.size,
                    destructive = s.destructive,
                )
            }
        }

    suspend fun clearStorageBucket(context: Context, titleId: String, bucketId: String): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                if (BuildPipeline.running() != 0) {
                    return@withContext Result.failure(
                        Exception("Cannot clear storage while a build is running. Pause or stop the build first."),
                    )
                }
                val games = Game.load(context)
                val sharedBucket = bucketId == "logs" || bucketId == "old_shaders"
                val checkGames = if (sharedBucket) {
                    games
                } else {
                    games.filter { it.titleId.equals(titleId, ignoreCase = true) }
                }
                val anyInUse = checkGames.any { g ->
                    val saveDir = Folders.save(context, g) ?: AppStorage.save(context, g.titleId)
                    saveDir != null && SaveStore.inUse(saveDir)
                } || (!sharedBucket && titleId.isNotBlank() && AppStorage.save(context, titleId)?.let { SaveStore.inUse(it) } == true)
                if (anyInUse) {
                    return@withContext Result.failure(
                        Exception("Cannot clear storage while a game is running. Stop the game first."),
                    )
                }
                val (roots, items) = collectStorageItems(context, titleId, bucketId)
                if (items.isEmpty()) return@withContext Result.success("Already empty.")
                val res = StorageScan.delete(roots, items)
                if (res.problems.isNotEmpty()) {
                    val msg = buildString {
                        if (res.freed > 0) append("Freed ${StorageScan.bytes(res.freed)}, but: ")
                        append(res.problems.joinToString("; "))
                    }
                    Result.failure(Exception(msg))
                } else {
                    Result.success("Freed ${StorageScan.bytes(res.freed)}.")
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
