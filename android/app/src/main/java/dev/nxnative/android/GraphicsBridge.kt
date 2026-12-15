package dev.nxnative.android

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class GpuDriverItem(
    val folderName: String,
    val label: String,
    val vendor: String,
    val problemNote: String? = null,
)

data class OnlineDriverAsset(
    val repoName: String,
    val releaseTag: String,
    val assetName: String,
    val downloadUrl: String,
    val sizeBytes: Long,
)

data class ResPresetItem(
    val id: String,
    val label: String,
    val detail: String,
)

data class ProfileVisualOption(
    val env: String,
    val label: String,
    val description: String,
    val enabled: Boolean,
)

data class GraphicsSettingsSnapshot(
    val titleId: String,
    // 1. Resolution & Scaling
    val showConsoleMode: Boolean,
    val consoleModeFixedText: String?,
    val consoleModeIndex: Int, // 0 = Docked, 1 = Handheld
    val consoleModeNote: String?,
    val resScaleQuarters: Int, // 2, 3, 4, 5, 6, 8
    val resPresets: List<ResPresetItem>,
    val selectedResPresetId: String,
    val showDrs: Boolean,
    val drsIndex: Int,
    val drsNames: List<String>,
    // 2. Upscaling, Sharpening & Filters
    val isDlssStandin: Boolean,
    val upscalerModes: List<String>,
    val upscalerIndex: Int,
    val showSharpness: Boolean,
    val sharpnessTitle: String,
    val sharpnessNames: List<String>,
    val sharpnessIndex: Int,
    val showMotionClarity: Boolean,
    val motionClarityNames: List<String>,
    val motionClarityIndex: Int,
    val crtModes: List<String>,
    val crtIndex: Int,
    // 3. Frame Rate & Frame Generation
    val isLimitedFpsList: Boolean,
    val fpsChoices: List<Int>,
    val selectedFps: Int,
    val fpsLabels: Map<Int, String>,
    val showDecouple: Boolean,
    val decoupleEnabled: Boolean,
    val showHold60: Boolean,
    val hold60Enabled: Boolean,
    val lsfgSupported: Boolean,
    val lsfgEnabled: Boolean,
    val lsfgMultiplier: Int,
    val lsfgTarget: Int,
    val lsfgFlow: Int,
    val lsfgDllPresent: Boolean,
    val lsfgDllNote: String,
    // 4. Display & Screen
    val stretchToScreen: Boolean,
    val pictureSizePct: Int,
    val aspectChoices: List<String>,
    val selectedAspect: String?,
    val rotationAuto: Boolean,
    // 5. GPU Driver
    val installedDrivers: List<GpuDriverItem>,
    val selectedDriverFolder: String?, // null = System Default
    val activeDriverLabel: String,
    // 6. Performance Overlay (HUD)
    val overlayEnabled: Boolean,
    val overlayItems: Map<String, Boolean>,
    // 7. Advanced Graphics
    val psoAsync: Boolean,
    val gpuTsMode: String, // "auto", "segment", "submission", "off"
    val instancedDraws: Boolean,
    val classicPasses: Boolean,
    val ramSaver: Boolean,
    val showFullVegetation: Boolean,
    val fullVegetation: Boolean,
    val showSkipLayers: Boolean,
    val skipLayers: Boolean,
    val profileOptions: List<ProfileVisualOption>,
)

object GraphicsBridge {

    val RES_SCALE_QUARTERS = listOf(2, 3, 4, 5, 6, 8)
    val RES_SCALE_LABELS = listOf("0.5x", "0.75x", "1x (Default)", "1.25x", "1.5x", "2x")

    val LSFG_MULTS = listOf(2, 3, 4)
    val LSFG_TARGETS = listOf(0, 60, 90, 120)
    val LSFG_FLOWS = listOf(25, 50, 75, 100)

    val OVERLAY_METRIC_DEFS = listOf(
        Triple("fps", "Frame rate & frame time", "Live game FPS and frame time (ms)"),
        Triple("graph", "1% Low FPS", "Tracks frame-time spikes over recent frames"),
        Triple("throttle", "Throttle dot", "Green / yellow / red thermal and clock cap indicator"),
        Triple("gpu", "GPU telemetry", "GPU load or frame time from Vulkan host"),
        Triple("driver", "Active GPU driver", "Shows System or active Turnip driver name"),
        Triple("cpu", "CPU clock caps", "Current vs. maximum frequency per CPU cluster"),
        Triple("memory", "Memory usage", "Game process RAM and total device memory"),
        Triple("battery", "Battery % & temperature", "Charge level, charging status, and battery °C"),
        Triple("power", "Power draw (W)", "Estimated live wattage from battery telemetry"),
        Triple("soc", "SoC temperature", "Hottest CPU/GPU thermal zone (hidden if blocked by Android)"),
        Triple("tag", "Build tag", "Displays build identifier in the top-left corner"),
    )

    val ONLINE_DRIVER_REPOS = listOf(
        "Alliance-Sky/turnip-peanuts-native",
        "MrPurple666/purple-turnip",
        "K11MCH1/AdrenoToolsDrivers",
        "whitebelyash/freedreno_turnip-CI",
        "Weab-chan/freedreno_turnip-CI",
        "crueter/GameHub-8Elite-Drivers",
        "StevenMXZ/Adreno-Tools-Drivers",
    )

    fun repoDisplayName(repo: String): String = when (repo) {
        "Alliance-Sky/turnip-peanuts-native" -> "Peanuts Turnip"
        "MrPurple666/purple-turnip" -> "MrPurple"
        "crueter/GameHub-8Elite-Drivers" -> "8 Elite (crueter)"
        else -> repo.substringBefore("/")
    }

    fun load(context: Context, titleId: String): GraphicsSettingsSnapshot {
        val prof = Profile.of(titleId)

        // 1. Resolution & Scaling
        val fixedConsole = ScreenMode.fixed(titleId)
        val showConsoleMode = fixedConsole == null || fixedConsole.isNotEmpty()
        val consoleModeIndex = ScreenMode.mode(context, titleId)
        val consoleModeNote = prof?.screenModeNote?.takeIf { it.isNotBlank() }

        val resScaleQuarters = ResScale.quarters(context, titleId)
        val parsedPresets = ResPresets.presets(prof)
        val resPresetItems = parsedPresets.map { p ->
            ResPresetItem(id = p.id, label = p.label, detail = p.detail())
        }
        val selectedResPresetId = if (parsedPresets.isNotEmpty()) {
            Prefs.resolutionChoice(context, titleId)
        } else {
            ""
        }
        val showDrs = Prefs.drsGame(titleId)
        val drsIndex = Prefs.drs(context, titleId)
        val drsNames = Prefs.DRS_NAMES.toList()

        // 2. Upscaling, Sharpening & Filters
        val isDlss = Prefs.dlssGame(titleId)
        val upscalerModes = if (isDlss) DlssTune.MODE_NAMES.toList() else GameUpscaler.MODES.toList()
        val upscalerIndex = if (isDlss) GameUpscaler.dlssMode(context, titleId) else GameUpscaler.mode(context, titleId)
        val showSharpness = if (isDlss) DlssTune.showsSharp(upscalerIndex) else (upscalerIndex == GameUpscaler.MODE_FSR)
        val sharpnessTitle = if (isDlss) DlssTune.sharpTitle(upscalerIndex) else "FSR sharpness"
        val sharpnessNames = if (isDlss) DlssTune.sharpNames().toList() else GameUpscaler.SHARP_NAMES.toList()
        val sharpnessIndex = if (isDlss) {
            GameUpscaler.dlssSharp(context, titleId)
        } else {
            GameUpscaler.sharpIndex(GameUpscaler.sharp(context, titleId))
        }
        val showMotionClarity = isDlss && DlssTune.showsClarity(upscalerIndex)
        val motionClarityNames = DlssTune.clarityNames().toList()
        val motionClarityIndex = GameUpscaler.clarity(context, titleId)

        val crtModes = CrtFilter.MODES.toList()
        val crtIndex = CrtFilter.mode(context, titleId)

        // 3. Frame Rate & Frame Generation
        val isLimited = Prefs.limited(titleId)
        val maxHz = Prefs.displayMaxHz(context)
        val fpsChoices: List<Int>
        val selectedFps: Int
        val fpsLabels = LinkedHashMap<Int, String>()
        if (isLimited) {
            fpsChoices = FrameRateCaps.paceOffered(prof, maxHz).toList()
            selectedFps = Prefs.paceCap(context, titleId)
            for (v in fpsChoices) {
                fpsLabels[v] = Prefs.paceLabel(v)
            }
        } else {
            val hostRates = Prefs.rates(context, titleId, -1)
            fpsChoices = FrameRateCaps.targetCaps(prof, hostRates).toList()
            selectedFps = Prefs.fpsCap(context, titleId).let { if (it < 0) 0 else it }
            for (v in fpsChoices) {
                fpsLabels[v] = if (v == 0) "Game owned" else "$v fps"
            }
        }

        val showDecouple = Prefs.paced(titleId)
        val decoupleEnabled = Prefs.decouple(context, titleId)
        val showHold60 = Prefs.steps(titleId)
        val hold60Enabled = Prefs.hold60(context, titleId)

        val lsfgSupported = BuildConfig.NX_LSFG
        val lsfgDll = if (lsfgSupported) Lsfg.find(context) else null
        val lsfgDllPresent = lsfgDll != null
        val lsfgDllNote = if (lsfgSupported) Lsfg.note else ""

        // 4. Display & Screen
        val stretchToScreen = Prefs.stretch(context, titleId)
        val pictureSizePct = Prefs.pictureSize(context, titleId)
        val aspectChoices = buildAspectChoices(prof)
        val selectedAspect = Prefs.aspect(context, titleId)
        val rotationAuto = Prefs.rotationAuto(context)

        // 5. GPU Driver
        val installed = GpuDriver.installed(context).map { info ->
            GpuDriverItem(
                folderName = info.dir.name,
                label = info.label(),
                vendor = info.vendor,
                problemNote = GpuDriver.problemText(context, info),
            )
        }
        val selectedInfo = GpuDriver.selected(context, titleId)
        val selectedDriverFolder = selectedInfo?.dir?.name
        val activeDriverLabel = selectedInfo?.label() ?: "System Default"

        // 6. Performance Overlay (HUD)
        val overlayEnabled = Prefs.overlay(context)
        val overlayMap = LinkedHashMap<String, Boolean>()
        for ((key, _, _) in OVERLAY_METRIC_DEFS) {
            overlayMap[key] = Prefs.overlayItem(context, key)
        }

        // 7. Advanced Graphics
        val psoAsync = Prefs.psoAsync(context, titleId)
        val rawGpuTs = Prefs.gpuTs(context, titleId)
        val gpuTsMode = when (rawGpuTs) {
            null, "" -> "auto"
            "0" -> "off"
            "1", "segment" -> "segment"
            "2", "submission" -> "submission"
            else -> rawGpuTs
        }
        val instancedDraws = Prefs.instancedDraws(context, titleId)
        val classicPasses = Prefs.classicPasses(context, titleId)
        val ramSaver = Prefs.ramSaver(context, titleId)
        val showFullVegetation = prof?.vegetationDetail == true
        val fullVegetation = Prefs.fullVegetation(context, titleId)
        val showSkipLayers = Prefs.skipLayersGame(titleId)
        val skipLayers = Prefs.skipLayers(context, titleId)
        val profileOptions = (prof?.options ?: emptyList()).map { opt ->
            ProfileVisualOption(
                env = opt.env,
                label = opt.label,
                description = opt.description,
                enabled = Prefs.gameOption(context, titleId, opt.env),
            )
        }

        return GraphicsSettingsSnapshot(
            titleId = titleId,
            showConsoleMode = showConsoleMode,
            consoleModeFixedText = fixedConsole?.takeIf { it.isNotBlank() },
            consoleModeIndex = consoleModeIndex,
            consoleModeNote = consoleModeNote,
            resScaleQuarters = resScaleQuarters,
            resPresets = resPresetItems,
            selectedResPresetId = selectedResPresetId,
            showDrs = showDrs,
            drsIndex = drsIndex,
            drsNames = drsNames,
            isDlssStandin = isDlss,
            upscalerModes = upscalerModes,
            upscalerIndex = upscalerIndex,
            showSharpness = showSharpness,
            sharpnessTitle = sharpnessTitle,
            sharpnessNames = sharpnessNames,
            sharpnessIndex = sharpnessIndex,
            showMotionClarity = showMotionClarity,
            motionClarityNames = motionClarityNames,
            motionClarityIndex = motionClarityIndex,
            crtModes = crtModes,
            crtIndex = crtIndex,
            isLimitedFpsList = isLimited,
            fpsChoices = fpsChoices,
            selectedFps = selectedFps,
            fpsLabels = fpsLabels,
            showDecouple = showDecouple,
            decoupleEnabled = decoupleEnabled,
            showHold60 = showHold60,
            hold60Enabled = hold60Enabled,
            lsfgSupported = lsfgSupported,
            lsfgEnabled = Lsfg.on(context),
            lsfgMultiplier = Lsfg.multiplier(context),
            lsfgTarget = Lsfg.target(context),
            lsfgFlow = Lsfg.flow(context),
            lsfgDllPresent = lsfgDllPresent,
            lsfgDllNote = lsfgDllNote,
            stretchToScreen = stretchToScreen,
            pictureSizePct = pictureSizePct,
            aspectChoices = aspectChoices,
            selectedAspect = selectedAspect,
            rotationAuto = rotationAuto,
            installedDrivers = installed,
            selectedDriverFolder = selectedDriverFolder,
            activeDriverLabel = activeDriverLabel,
            overlayEnabled = overlayEnabled,
            overlayItems = overlayMap,
            psoAsync = psoAsync,
            gpuTsMode = gpuTsMode,
            instancedDraws = instancedDraws,
            classicPasses = classicPasses,
            ramSaver = ramSaver,
            showFullVegetation = showFullVegetation,
            fullVegetation = fullVegetation,
            showSkipLayers = showSkipLayers,
            skipLayers = skipLayers,
            profileOptions = profileOptions,
        )
    }

    private fun buildAspectChoices(prof: Profile?): List<String> {
        if (prof == null) return emptyList()
        val set = LinkedHashSet<String>()
        if (prof.variants.isNotBlank()) {
            for (item in prof.variants.split(",")) {
                val eq = item.indexOf('=')
                if (eq > 0) {
                    val lbl = item.substring(eq + 1).trim()
                    if (lbl.isNotEmpty()) set.add(lbl)
                }
            }
        }
        if (prof.cameraAspects.isNotBlank()) {
            for (a in prof.cameraAspects.split(",")) {
                val t = a.trim()
                if (t.isNotEmpty()) set.add(t)
            }
        }
        return set.toList()
    }

    // ---- Setters (100% wired to engine Prefs / helper classes) ----

    fun setConsoleMode(context: Context, titleId: String, mode: Int) {
        ScreenMode.set(context, titleId, mode)
    }

    fun setResScale(context: Context, titleId: String, quarters: Int) {
        ResScale.set(context, titleId, quarters)
    }

    fun setResPreset(context: Context, titleId: String, presetId: String) {
        Prefs.resPreset(context, titleId, presetId)
    }

    fun setDrs(context: Context, titleId: String, index: Int) {
        Prefs.drs(context, titleId, index)
    }

    fun setUpscaler(context: Context, titleId: String, index: Int) {
        if (Prefs.dlssGame(titleId)) {
            GameUpscaler.dlssMode(context, titleId, index)
        } else {
            GameUpscaler.mode(context, titleId, index)
        }
    }

    fun setSharpness(context: Context, titleId: String, index: Int) {
        if (Prefs.dlssGame(titleId)) {
            GameUpscaler.dlssSharp(context, titleId, index)
        } else {
            val safe = index.coerceIn(0, GameUpscaler.SHARPS.lastIndex)
            GameUpscaler.sharp(context, titleId, GameUpscaler.SHARPS[safe])
        }
    }

    fun setMotionClarity(context: Context, titleId: String, index: Int) {
        GameUpscaler.clarity(context, titleId, index)
    }

    fun setCrtMode(context: Context, titleId: String, mode: Int) {
        CrtFilter.mode(context, titleId, mode)
    }

    fun setFpsCap(context: Context, titleId: String, value: Int) {
        Prefs.fpsCap(context, titleId, value)
    }

    fun setDecouple(context: Context, titleId: String, enabled: Boolean) {
        Prefs.decouple(context, titleId, enabled)
    }

    fun setHold60(context: Context, titleId: String, enabled: Boolean) {
        Prefs.hold60(context, titleId, enabled)
    }

    fun setLsfgEnabled(context: Context, enabled: Boolean) {
        Prefs.of(context).edit().putBoolean("lsfg", enabled).commit()
    }

    fun setLsfgMultiplier(context: Context, mult: Int) {
        Prefs.of(context).edit().putInt("lsfg_mult", mult).commit()
    }

    fun setLsfgTarget(context: Context, target: Int) {
        Prefs.of(context).edit().putInt("lsfg_target", target).commit()
    }

    fun setLsfgFlow(context: Context, flow: Int) {
        Prefs.of(context).edit().putInt("lsfg_flow", flow).commit()
    }

    fun installLsfgDll(context: Context, uri: Uri): String? {
        return Lsfg.install(context, uri)
    }

    fun setStretch(context: Context, titleId: String, stretch: Boolean) {
        Prefs.stretch(context, titleId, stretch)
    }

    fun setPictureSize(context: Context, titleId: String, pct: Int) {
        Prefs.pictureSize(context, titleId, pct)
    }

    fun setAspect(context: Context, titleId: String, aspect: String?) {
        Prefs.aspect(context, titleId, aspect)
    }

    fun setRotationAuto(context: Context, auto: Boolean) {
        Prefs.rotationAuto(context, auto)
    }

    fun selectDriver(context: Context, titleId: String, folderName: String?) {
        if (folderName == null) {
            GpuDriver.choice(context, titleId, GpuDriver.SYSTEM)
            GpuDriver.select(context, null)
        } else {
            val found = GpuDriver.installed(context).firstOrNull { it.dir.name == folderName }
            GpuDriver.choice(context, titleId, folderName)
            GpuDriver.select(context, found)
        }
    }

    fun removeDriver(context: Context, titleId: String, folderName: String): Boolean {
        val found = GpuDriver.installed(context).firstOrNull { it.dir.name == folderName } ?: return false
        DriverZip.deleteTree(found.dir)
        val current = GpuDriver.selected(context, titleId)
        if (current == null || current.dir.name == folderName) {
            GpuDriver.choice(context, titleId, null)
            GpuDriver.select(context, null)
        }
        return true
    }

    fun setOverlayEnabled(context: Context, enabled: Boolean) {
        Prefs.overlay(context, enabled)
    }

    fun setOverlayMetric(context: Context, key: String, enabled: Boolean) {
        Prefs.overlayItem(context, key, enabled)
    }

    fun hudStyle(context: Context): String {
        val sp = context.getSharedPreferences("launcher", Context.MODE_MULTI_PROCESS)
        return sp.getString("pn_overlay_style", "table") ?: "table"
    }

    fun setHudStyle(context: Context, style: String) {
        val clean = if (style == "pill" || style == "classic") style else "table"
        context.getSharedPreferences("launcher", Context.MODE_MULTI_PROCESS)
            .edit()
            .putString("pn_overlay_style", clean)
            .commit()
    }

    fun hudCorner(context: Context): String {
        val sp = context.getSharedPreferences("launcher", Context.MODE_MULTI_PROCESS)
        val def = if (hudStyle(context) == "pill") "tc" else "tr"
        return sp.getString("pn_overlay_corner", def) ?: def
    }

    fun setHudCorner(context: Context, corner: String) {
        val valid = setOf("tl", "tc", "tr", "bl", "bc", "br")
        val clean = if (corner in valid) corner else "tr"
        context.getSharedPreferences("launcher", Context.MODE_MULTI_PROCESS)
            .edit()
            .putString("pn_overlay_corner", clean)
            .commit()
    }

    fun setPsoAsync(context: Context, titleId: String, enabled: Boolean) {
        Prefs.psoAsync(context, titleId, enabled)
    }

    fun setGpuTs(context: Context, titleId: String, mode: String) {
        val stored = when (mode) {
            "auto" -> null
            "off" -> "0"
            "segment" -> "1"
            "submission" -> "2"
            else -> mode
        }
        Prefs.gpuTs(context, titleId, stored)
    }

    fun setInstancedDraws(context: Context, titleId: String, enabled: Boolean) {
        Prefs.instancedDraws(context, titleId, enabled)
    }

    fun setClassicPasses(context: Context, titleId: String, enabled: Boolean) {
        Prefs.classicPasses(context, titleId, enabled)
    }

    fun setRamSaver(context: Context, titleId: String, enabled: Boolean) {
        Prefs.ramSaver(context, titleId, enabled)
    }

    fun setFullVegetation(context: Context, titleId: String, enabled: Boolean) {
        Prefs.fullVegetation(context, titleId, enabled)
    }

    fun setSkipLayers(context: Context, titleId: String, enabled: Boolean) {
        Prefs.skipLayers(context, titleId, enabled)
    }

    fun setProfileOption(context: Context, titleId: String, env: String, enabled: Boolean) {
        Prefs.gameOption(context, titleId, env, enabled)
    }

    // ---- Online GPU Driver Downloader (GitHub Releases API) ----

    suspend fun fetchOnlineDrivers(repoFilter: String? = null): Result<List<OnlineDriverAsset>> =
        withContext(Dispatchers.IO) {
            val repos = if (repoFilter.isNullOrBlank()) ONLINE_DRIVER_REPOS else listOf(repoFilter)
            val assets = mutableListOf<OnlineDriverAsset>()
            var lastErr: Exception? = null
            for (repo in repos) {
                try {
                    val perPage = if (repoFilter.isNullOrBlank()) 5 else 10
                    val url = URL("https://api.github.com/repos/$repo/releases?per_page=$perPage")
                    val conn = (url.openConnection() as HttpURLConnection).apply {
                        connectTimeout = 10_000
                        readTimeout = 12_000
                        setRequestProperty("Accept", "application/vnd.github+json")
                        setRequestProperty("User-Agent", "Peanuts-GenericUI-DriverFetch")
                    }
                    try {
                        val code = conn.responseCode
                        if (code !in 200..299) {
                            lastErr = Exception("$repo returned HTTP $code")
                            continue
                        }
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        val arr = JSONArray(body)
                        for (i in 0 until arr.length()) {
                            val rel = arr.getJSONObject(i)
                            val tag = rel.optString("tag_name", rel.optString("name", ""))
                            val relAssets = rel.optJSONArray("assets") ?: continue
                            for (j in 0 until relAssets.length()) {
                                val a = relAssets.getJSONObject(j)
                                val name = a.optString("name", "")
                                if (!name.lowercase(Locale.ROOT).endsWith(".zip")) continue
                                val dl = a.optString("browser_download_url", "")
                                if (dl.isBlank()) continue
                                assets.add(
                                    OnlineDriverAsset(
                                        repoName = repoDisplayName(repo),
                                        releaseTag = tag,
                                        assetName = name,
                                        downloadUrl = dl,
                                        sizeBytes = a.optLong("size", 0L),
                                    ),
                                )
                            }
                        }
                    } finally {
                        conn.disconnect()
                    }
                } catch (e: Exception) {
                    lastErr = e
                }
            }
            if (assets.isEmpty() && lastErr != null) {
                Result.failure(lastErr)
            } else {
                Result.success(assets)
            }
        }

    suspend fun downloadAndInstallDriver(
        context: Context,
        titleId: String,
        asset: OnlineDriverAsset,
    ): Result<String> = withContext(Dispatchers.IO) {
        val tmp = File(context.cacheDir, "driver-dl-${System.currentTimeMillis()}.zip")
        try {
            val conn = (URL(asset.downloadUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "Peanuts-GenericUI-DriverFetch")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    return@withContext Result.failure(Exception("Download failed (HTTP $code)"))
                }
                conn.inputStream.use { input ->
                    FileOutputStream(tmp).use { output ->
                        val buf = ByteArray(65536)
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            output.write(buf, 0, n)
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }
            val info = GpuDriver.install(context, tmp)
            GpuDriver.choice(context, titleId, info.dir.name)
            GpuDriver.select(context, info)
            Result.success(info.label())
        } catch (e: Throwable) {
            Result.failure(Exception(GpuDriver.why(e)))
        } finally {
            tmp.delete()
        }
    }
}
