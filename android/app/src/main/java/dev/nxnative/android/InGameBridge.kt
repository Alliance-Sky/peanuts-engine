package dev.nxnative.android

import android.content.Context
import android.content.Intent
import android.view.InputDevice
import dev.peanuts.PeanutsPrefs
import dev.peanuts.amiibo.AmiiboDb
import dev.peanuts.amiibo.AmiiboStore
import dev.peanuts.controllers.PadPrefs
import dev.peanuts.controllers.PadSetup
import dev.peanuts.touch.ControllerSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

interface InGameHostActions {
    fun getTitleId(): String
    fun getGameName(): String
    fun isPausedNow(): Boolean
    fun isAudioMutedNow(): Boolean
    fun isLiveCtlSupported(): Boolean
    fun togglePauseLive()
    fun setAudioMutedLive(muted: Boolean)
    fun takeScreenshotLive()
    fun exitGameLive()
    fun setPictureLive(stretch: Boolean, sizePct: Int)
    fun applyOrientationLive()
    fun applyLiveLogVisibility(on: Boolean)
    fun setRumbleLive(on: Boolean)
    fun setTouchModeLive(mode: Int)
    fun reloadTouchControlsLive()
    fun startEditTouchLayoutLive()
    fun getConnectedGamepadsLive(): List<LivePadInfo>
    fun getPlayerOneKeyLive(): String
    fun choosePlayerOneLive(key: String)
    fun getLiveCheatsList(): List<LiveCheatItem>
    fun getLiveRunSaveDir(): File?
    fun getLiveGameDir(): String
    fun closeDrawer()
}

data class LivePadInfo(
    val deviceId: Int,
    val key: String,
    val name: String,
)

data class LiveCheatItem(
    val key: String,
    val name: String,
    val section: String,
    val isMaster: Boolean,
    val isLabel: Boolean,
    val enabled: Boolean,
)

data class LiveConnectedPadConfig(
    val deviceId: Int,
    val name: String,
    val layout: Int,
    val aByLabel: Boolean,
    val dzLeftPct: Int,
    val dzRightPct: Int,
)

data class LiveOwnedAmiibo(
    val key: String,
    val id: String,
    val name: String,
    val hasGameData: Boolean,
)

data class InGameSnapshot(
    val titleId: String,
    val gameName: String,
    val paused: Boolean,
    val audioMuted: Boolean,
    val liveCtlSupported: Boolean,
    // Performance & Display (all live)
    val fpsCaps: List<Int>,
    val fpsCapCurrent: Int,
    val supportsHold60: Boolean,
    val hold60: Boolean,
    val supportsDecouple: Boolean,
    val decouple: Boolean,
    val supportsLiveConsoleMode: Boolean,
    val dockedMode: Boolean,
    val lsfgReady: Boolean,
    val lsfgEnabled: Boolean,
    val lsfgMultiplier: Int,
    val lsfgTarget: Int,
    val lsfgFlow: Int,
    val frameGenStatus: String,
    val supportsDrs: Boolean,
    val drsIndex: Int,
    val drsNames: List<String>,
    val stretch: Boolean,
    val pictureSizePct: Int,
    val rotationAuto: Boolean,
    val overlayMaster: Boolean,
    val overlayMetrics: Map<String, Boolean>,
    val pinThreads: Boolean,
    val pauseOnReturn: Boolean,
    val liveLog: Boolean,
    // Controls (all live)
    val touchModeIndex: Int,
    val touchModeNames: List<String>,
    val touchOpacityPct: Int,
    val touchScalePct: Int,
    val touchHaptics: Boolean,
    val leftStickMode: String,
    val rightStickMode: String,
    val touchPair: Int,
    val touchDiagonal: Int,
    val touchDpadSlide: Boolean,
    val touchMethod: Int,
    val touchContact: Int,
    val rumbleEnabled: Boolean,
    val motionSensIndex: Int,
    val motionSensNames: List<String>,
    val gamepads: List<LivePadInfo>,
    val playerOneKey: String,
    val padConfigs: List<LiveConnectedPadConfig>,
    // Cheats & Amiibo (all live)
    val cheats: List<LiveCheatItem>,
    val amiiboWhenIndex: Int,
    val amiiboOwned: List<LiveOwnedAmiibo>,
)

object InGameBridge {

    val OVERLAY_METRIC_KEYS = listOf(
        "fps" to "FPS",
        "graph" to "1% Low",
        "throttle" to "Throttle",
        "gpu" to "GPU",
        "cpu" to "CPU",
        "memory" to "RAM",
        "battery" to "Battery",
        "soc" to "SoC Temp",
        "power" to "Power (W)",
        "driver" to "Driver",
        "tag" to "Build Tag",
    )

    val LSFG_TARGETS = listOf(0, 60, 90, 120)
    val LSFG_MULTS = listOf(2, 3, 4)
    val LSFG_FLOWS = listOf(25, 50, 75, 100)
    val STICK_MODE_VALUES = listOf("fixed", "floating", "hidden", "swipe")
    val STICK_MODE_LABELS = listOf("Fixed", "Floating", "Hidden", "Swipe")
    val AMIIBO_WHEN_LABELS = listOf("Suggest", "Highlight", "Auto-open")

    @Volatile
    private var liveDockedTitleId: String? = null

    @Volatile
    private var liveDockedState: Boolean? = null

    @Volatile
    private var cachedDb: AmiiboDb? = null

    private fun loadDb(context: Context): AmiiboDb? {
        cachedDb?.let { return it }
        val resId = context.resources.getIdentifier("amiibo_db", "raw", context.packageName)
        val parsed = runCatching {
            if (resId != 0) {
                context.resources.openRawResource(resId).use {
                    AmiiboDb.parse(InputStreamReader(it, StandardCharsets.UTF_8))
                }
            } else {
                context.assets.open("amiibo_db.tsv").use {
                    AmiiboDb.parse(InputStreamReader(it, StandardCharsets.UTF_8))
                }
            }
        }.getOrNull()
        if (parsed != null) cachedDb = parsed
        return parsed
    }

    fun snapshot(context: Context, actions: InGameHostActions): InGameSnapshot {
        val tid = actions.getTitleId()
        val prof = Profile.of(tid)
        val caps = Prefs.offeredCaps(context, tid, GameActivity.liveRates()).toList()
        val curCap = if (Prefs.limited(tid)) Prefs.paceCap(context, tid) else Prefs.fpsCap(context, tid)

        val fgStatus = runCatching { Native.frameGenStatus() }.getOrDefault("")
        val lsfgReady = BuildConfig.NX_LSFG && Lsfg.find(context) != null
        val fgEnabled = runCatching { Native.frameGenEnabled() != 0 }.getOrDefault(Lsfg.on(context))

        val metrics = LinkedHashMap<String, Boolean>()
        for ((k, _) in OVERLAY_METRIC_KEYS) {
            metrics[k] = Prefs.overlayItem(context, k)
        }

        val tc = Prefs.open(context, "touch_controls")
        val keys = tc.all.keys
        val opacity = tc.getFloat(ControllerSettings.own(keys, "opacity", tid), ControllerSettings.OPACITY)
        val scale = tc.getFloat(ControllerSettings.own(keys, "scale", tid), ControllerSettings.SIZE)
        val haptics = tc.getBoolean(ControllerSettings.own(keys, "haptics", tid), ControllerSettings.HAPTICS)
        val stickL = tc.getString(ControllerSettings.own(keys, "stick_l", tid), "fixed") ?: "fixed"
        val stickR = tc.getString(ControllerSettings.own(keys, "stick_r", tid), "fixed") ?: "fixed"

        val padConfigs = mutableListOf<LiveConnectedPadConfig>()
        for (id in InputDevice.getDeviceIds()) {
            val d = InputDevice.getDevice(id) ?: continue
            if (!PadPrefs.gamepad(d)) continue
            val setup = PadPrefs.get(context, d)
            padConfigs.add(
                LiveConnectedPadConfig(
                    deviceId = id,
                    name = d.name ?: "Controller #$id",
                    layout = setup.layout,
                    aByLabel = setup.aByLabel,
                    dzLeftPct = if (setup.dzLeft < 0f) 10 else (setup.dzLeft * 100f).toInt(),
                    dzRightPct = if (setup.dzRight < 0f) 10 else (setup.dzRight * 100f).toInt(),
                ),
            )
        }

        val db = loadDb(context)
        val owned = AmiiboStore.list(context.filesDir).map { o ->
            val info = db?.get(o.id)
            val title = info?.title()?.takeIf { it.isNotBlank() } ?: (o.file ?: "").ifBlank { o.id }
            LiveOwnedAmiibo(
                key = o.key,
                id = o.id,
                name = title,
                hasGameData = AmiiboStore.hasData(o, tid),
            )
        }

        val canToggleConsoleMode = ScreenMode.fixed(tid) == null || (prof != null && prof.resolutionLive())
        val dockedDefault = if (liveDockedTitleId == tid && liveDockedState != null) {
            liveDockedState!!
        } else if (ScreenMode.fixed(tid) == null) {
            ScreenMode.mode(context, tid) == 0
        } else {
            !Profile.kitHandheld(tid)
        }

        return InGameSnapshot(
            titleId = tid,
            gameName = actions.getGameName().ifBlank { prof?.name ?: tid },
            paused = actions.isPausedNow(),
            audioMuted = actions.isAudioMutedNow(),
            liveCtlSupported = actions.isLiveCtlSupported(),
            fpsCaps = caps,
            fpsCapCurrent = curCap,
            supportsHold60 = Prefs.steps(tid),
            hold60 = Prefs.hold60(context, tid),
            supportsDecouple = Prefs.paced(tid),
            decouple = Prefs.decouple(context, tid),
            supportsLiveConsoleMode = canToggleConsoleMode,
            dockedMode = dockedDefault,
            lsfgReady = lsfgReady,
            lsfgEnabled = fgEnabled,
            lsfgMultiplier = Lsfg.multiplier(context),
            lsfgTarget = Lsfg.target(context),
            lsfgFlow = Lsfg.flow(context),
            frameGenStatus = fgStatus,
            supportsDrs = Prefs.drsGame(tid),
            drsIndex = Prefs.drs(context, tid),
            drsNames = Prefs.DRS_NAMES.toList(),
            stretch = Prefs.stretch(context, tid),
            pictureSizePct = Prefs.pictureSize(context, tid),
            rotationAuto = Prefs.rotationAuto(context),
            overlayMaster = Prefs.overlay(context),
            overlayMetrics = metrics,
            pinThreads = Prefs.pinThreads(context, tid),
            pauseOnReturn = Prefs.pauseOnReturn(context, tid),
            liveLog = TouchControls.showLog(context),
            touchModeIndex = TouchControls.mode(context, tid),
            touchModeNames = TouchControls.MODE_NAMES.toList(),
            touchOpacityPct = (opacity * 100f).toInt().coerceIn(10, 100),
            touchScalePct = (scale * 100f).toInt().coerceIn(60, 150),
            touchHaptics = haptics,
            leftStickMode = stickL,
            rightStickMode = stickR,
            touchPair = tc.getInt("pair", 50),
            touchDiagonal = tc.getInt("diagonal", 80),
            touchDpadSlide = tc.getBoolean("dpad_slide", true),
            touchMethod = tc.getInt("method", 0),
            touchContact = tc.getInt("contact", 100),
            rumbleEnabled = Prefs.rumble(context, tid),
            motionSensIndex = Prefs.motionSens(context, tid),
            motionSensNames = Prefs.MOTION_NAMES.toList(),
            gamepads = actions.getConnectedGamepadsLive(),
            playerOneKey = actions.getPlayerOneKeyLive(),
            padConfigs = padConfigs,
            cheats = actions.getLiveCheatsList(),
            amiiboWhenIndex = PeanutsPrefs.amiiboWhen(context),
            amiiboOwned = owned,
        )
    }

    fun formatFpsCap(v: Int): String = Prefs.paceLabel(v)

    fun shortFpsCapLabel(titleId: String, cap: Int): String =
        if (Prefs.limited(titleId)) {
            if (cap == FrameRateCaps.GAME_OWNED) "Auto" else if (cap <= 0) "60" else "$cap"
        } else {
            if (cap <= 0) "Auto" else "$cap"
        }

    fun setFpsCapLive(context: Context, titleId: String, cap: Int) {
        Prefs.fpsCap(context, titleId, cap)
        runCatching {
            if (Prefs.limited(titleId)) {
                val rate = if (cap == FrameRateCaps.GAME_OWNED) 0 else FrameRateCaps.limitRate(cap, Prefs.displayMaxHz(context))
                Native.fpsLimitSet(rate)
            } else {
                Native.fpsCapSet(cap)
            }
        }
    }

    fun setHold60Live(context: Context, titleId: String, on: Boolean) {
        Prefs.hold60(context, titleId, on)
        runCatching { Native.hold60Set(on) }
    }

    fun setDecoupleLive(context: Context, titleId: String, on: Boolean) {
        Prefs.decouple(context, titleId, on)
        runCatching { Native.decoupleSet(on) }
    }

    fun setConsoleModeLive(context: Context, titleId: String, docked: Boolean): Boolean {
        val saved = ScreenMode.fixed(titleId) == null
        if (saved) {
            ScreenMode.set(context, titleId, if (docked) 0 else 1)
        }
        val ok = runCatching { Native.graphicsModeSet(-1, if (docked) 1 else 0) }.getOrDefault(false)
        if (ok || saved) {
            liveDockedTitleId = titleId
            liveDockedState = docked
        }
        if (!ok && saved) {
            runCatching { Native.note("Console mode: applies at the next start") }
        }
        return ok
    }

    fun setFrameGenLive(context: Context, on: Boolean, mult: Int, target: Int, flow: Int) {
        Prefs.of(context).edit()
            .putBoolean("lsfg", on)
            .putInt("lsfg_mult", mult)
            .putInt("lsfg_target", target)
            .putInt("lsfg_flow", flow)
            .commit()
        runCatching { Lsfg.push(context) }
    }

    fun setDrsLive(context: Context, titleId: String, index: Int) {
        val safe = index.coerceIn(0, Prefs.DRS.lastIndex)
        Prefs.drs(context, titleId, safe)
        val range = Prefs.DRS[safe]
        runCatching { Native.drsSet(range[0], range[1]) }
    }

    fun setRotationAutoLive(context: Context, on: Boolean, actions: InGameHostActions) {
        Prefs.rotationAuto(context, on)
        actions.applyOrientationLive()
    }

    fun setOverlayMasterLive(context: Context, on: Boolean) {
        Prefs.overlay(context, on)
    }

    fun setOverlayMetricLive(context: Context, key: String, on: Boolean) {
        Prefs.overlayItem(context, key, on)
    }

    fun setPinThreadsLive(context: Context, titleId: String, on: Boolean) {
        Prefs.pinThreads(context, titleId, on)
        runCatching {
            if (on) Native.pinThreads(false) else Native.unpinThreads()
        }
    }

    fun setPauseOnReturnLive(context: Context, titleId: String, on: Boolean) {
        Prefs.pauseOnReturn(context, titleId, on)
    }

    fun setLiveLogLive(context: Context, on: Boolean, actions: InGameHostActions) {
        Prefs.open(context, "touch_controls").edit().putBoolean("log", on).commit()
        actions.applyLiveLogVisibility(on)
    }

    fun setTouchModeLive(context: Context, titleId: String, mode: Int, actions: InGameHostActions) {
        Prefs.open(context, "touch_controls").edit().putInt(ControllerSettings.gameKey("mode", titleId), mode).commit()
        actions.setTouchModeLive(mode)
    }

    fun setTouchOpacityLive(context: Context, titleId: String, pct: Int, actions: InGameHostActions) {
        val f = pct.coerceIn(10, 100) / 100f
        Prefs.open(context, "touch_controls").edit().putFloat(ControllerSettings.gameKey("opacity", titleId), f).commit()
        actions.reloadTouchControlsLive()
    }

    fun setTouchScaleLive(context: Context, titleId: String, pct: Int, actions: InGameHostActions) {
        val f = pct.coerceIn(60, 150) / 100f
        Prefs.open(context, "touch_controls").edit().putFloat(ControllerSettings.gameKey("scale", titleId), f).commit()
        actions.reloadTouchControlsLive()
    }

    fun setTouchHapticsLive(context: Context, titleId: String, on: Boolean, actions: InGameHostActions) {
        Prefs.open(context, "touch_controls").edit().putBoolean(ControllerSettings.gameKey("haptics", titleId), on).commit()
        actions.reloadTouchControlsLive()
    }

    fun setStickModeLive(context: Context, titleId: String, right: Boolean, mode: String, actions: InGameHostActions) {
        val k = if (right) "stick_r" else "stick_l"
        val safeMode = if (!right && mode == "swipe") "fixed" else mode
        Prefs.open(context, "touch_controls").edit().putString(ControllerSettings.gameKey(k, titleId), safeMode).commit()
        actions.reloadTouchControlsLive()
    }

    fun setTouchTuneLive(context: Context, pair: Int, diagonal: Int, dpadSlide: Boolean, method: Int, contact: Int) {
        val p = pair.coerceIn(0, 100)
        val d = diagonal.coerceIn(0, 100)
        val m = method.coerceIn(0, 2)
        val c = contact.coerceIn(50, 150)
        Prefs.open(context, "touch_controls").edit()
            .putInt("pair", p)
            .putInt("diagonal", d)
            .putBoolean("dpad_slide", dpadSlide)
            .putInt("method", m)
            .putInt("contact", c)
            .commit()
        runCatching { Native.touchTune(p, d, dpadSlide, m, c) }
    }

    fun setMotionSensLive(context: Context, titleId: String, index: Int) {
        Prefs.motionSens(context, titleId, index)
        runCatching { Native.motionSens(Prefs.motionFactor(context, titleId)) }
    }

    fun updatePadLive(
        context: Context,
        deviceId: Int,
        layout: Int? = null,
        aByLabel: Boolean? = null,
        dzLeftPct: Int? = null,
        dzRightPct: Int? = null,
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
        PadPrefs.put(context, d, setup)
        val dzL = if (setup.dzLeft < 0f) 0.10f else setup.dzLeft
        val dzR = if (setup.dzRight < 0f) 0.10f else setup.dzRight
        runCatching {
            Native.deviceSetup(deviceId, setup.map ?: "", dzL, dzR, setup.rangeLeft, setup.rangeRight)
        }
    }

    fun setCheatLive(context: Context, titleId: String, key: String, on: Boolean) {
        Prefs.cheatOn(context, titleId, key, on)
        runCatching { Native.cheatSet(key, on) }
    }

    fun reloadCheatsLive(): Int = runCatching { Native.cheatsReload() }.getOrDefault(-1)

    fun setAmiiboWhenLive(context: Context, idx: Int) {
        PeanutsPrefs.amiiboWhen(context, idx)
    }

    suspend fun backupSaveLive(context: Context, actions: InGameHostActions): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val tid = actions.getTitleId()
                val saveDir = actions.getLiveRunSaveDir() ?: AppStorage.save(context, tid)
                val gameDir = actions.getLiveGameDir()
                val shared = if (gameDir.isNotBlank()) {
                    Prefs.backupsDir(File(gameDir), tid)
                } else {
                    SaveZip.appBackups(AppStorage.root(context), tid)
                }
                val backups = if (SaveZip.writable(shared)) shared else SaveZip.appBackups(AppStorage.root(context), tid)
                val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
                val b = SaveStore.backupRunning(saveDir, backups, stamp)
                Result.success("Save backed up (${b.files} files, ${SaveStore.size(b.bytes)})")
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun shareRunLogLive(context: Context, titleId: String): String? {
        val f = LogProvider.newest(context, titleId) ?: LogProvider.newest(context)
            ?: return "No run log available yet."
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
}
