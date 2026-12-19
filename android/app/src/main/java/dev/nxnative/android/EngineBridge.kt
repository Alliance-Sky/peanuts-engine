package dev.nxnative.android

import android.content.Context
import dev.peanuts.PeanutsPrefs
import dev.peanuts.build.ImporterPort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class GameReadinessStatus {
    READY,
    NEEDS_PACK,
    MISSING_FILES,
}

data class GameEntry(
    val titleId: String,
    val name: String,
    val gameDir: String,
    val packDir: String,
    val lastUsedMs: Long,
    val status: GameReadinessStatus,
    val iconPath: String = "",
)

data class DriverEntry(
    val folderName: String,
    val name: String,
    val version: String,
    val vendor: String,
    val label: String,
)

data class UserProfileEntry(
    val uid: String,
    val name: String,
    val isDefault: Boolean,
)

data class ActiveProfileInfo(
    val titleId: String,
    val name: String,
    val supportedVersionsLabel: String,
    val requiresUpdate: Boolean,
    val requiresFirmwareFonts: Boolean,
    val isOverride: Boolean = false,
    val isSetupTargetOverride: Boolean = false,
)

data class ProfileLibraryItem(
    val titleId: String,
    val name: String,
    val isBuiltIn: Boolean,
    val isActive: Boolean,
    val isReadyToPlay: Boolean,
    val hasCompiledBin: Boolean,
)

data class GlobalSettingsSnapshot(
    val windowResolution: String,
    val availableWindows: List<String>,
    val overlayEnabled: Boolean,
    val rumbleDefault: Boolean,
    val pinThreadsDefault: Boolean,
    val rotationAuto: Boolean,
    val lsfgSupported: Boolean,
    val selectedDriverFolder: String?,
    val installedDrivers: List<DriverEntry>,
    val users: List<UserProfileEntry>,
    val buildTag: String,
)

/**
 * Package-private bridge inside dev.nxnative.android.
 * Exposes all existing Java backend singletons to the Compose UI strictly via Dispatchers.IO
 * so no disk I/O or MODE_MULTI_PROCESS SharedPreferences.commit() ever runs on the main thread.
 */
object EngineBridge {

    @JvmStatic
    fun profileSpecFor(titleId: String?): SetupValidator.ProfileSpec? {
        val tid = titleId?.trim()?.uppercase().orEmpty()
        if (tid.isEmpty()) return null
        val prof = Profile.of(tid) ?: return null
        return SetupValidator.ProfileSpec(
            prof.titleId,
            prof.name,
            prof.buildMap().keys,
            prof.supportedShort(),
            prof.firmwareFonts,
        )
    }

    @JvmStatic
    fun isGameReady(context: Context, titleId: String?): Boolean {
        val tid = titleId?.trim()?.uppercase().orEmpty()
        if (tid.isEmpty()) return false
        val appCtx = context.applicationContext
        for (g in Game.load(appCtx)) {
            if (!g.titleId.equals(tid, ignoreCase = true)) continue
            val gameFile = if (g.gameDir.isNotBlank()) File(g.gameDir) else null
            val gameExists = gameFile != null && gameFile.exists() && (!DumpLayout.Direct.`is`(gameFile) || DumpLayout.Direct.filesExist(gameFile))
            val packExists = g.packDir.isNotBlank() && File(g.packDir).isDirectory && Game.ready(g)
            if (gameExists && packExists) return true
        }
        return false
    }

    @JvmStatic
    fun resolveActiveProfileSpec(targetTitleId: String?): SetupValidator.ProfileSpec? {
        val overrideId = ProfileOverride.activeTitleId()
        val target = if (overrideId.isNotEmpty()) overrideId else targetTitleId?.trim().orEmpty()
        val prof = if (target.isNotEmpty()) {
            Profile.of(target.uppercase()) ?: Profile.all().firstOrNull()
        } else {
            Profile.all().firstOrNull()
        } ?: return null
        val versions = prof.buildMap().keys
        return SetupValidator.ProfileSpec(
            prof.titleId,
            prof.name,
            versions,
            prof.supportedShort(),
            prof.firmwareFonts,
        )
    }

    suspend fun loadActiveProfile(targetTitleId: String?): ActiveProfileInfo? = withContext(Dispatchers.IO) {
        val spec = resolveActiveProfileSpec(targetTitleId) ?: return@withContext null
        ActiveProfileInfo(
            titleId = spec.titleId,
            name = spec.name,
            supportedVersionsLabel = spec.versionsDescription(),
            requiresUpdate = spec.requiresUpdate,
            requiresFirmwareFonts = spec.requiresFirmwareFonts,
            isOverride = ProfileOverride.isActive(spec.titleId),
            isSetupTargetOverride = ProfileOverride.isSetupTarget(spec.titleId),
        )
    }

    suspend fun loadProfileLibrary(context: Context): List<ProfileLibraryItem> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        ProfileOverride.init(appCtx.filesDir)
        val readyIds = loadLibrary(appCtx)
            .filter { it.status == GameReadinessStatus.READY }
            .map { it.titleId.uppercase() }
            .toSet()

        val setupTargetId = ProfileOverride.activeTitleId()
        val savedList = ProfileOverride.listSaved(appCtx.filesDir)
        val savedIds = savedList.map { it.titleId.uppercase() }.toSet()
        val result = ArrayList<ProfileLibraryItem>()

        val builtIn = Profile.parse(BuildConfig.NX_PROFILES).firstOrNull()
        if (builtIn != null && !savedIds.contains(builtIn.titleId.uppercase())) {
            result.add(
                ProfileLibraryItem(
                    titleId = builtIn.titleId,
                    name = builtIn.name,
                    isBuiltIn = true,
                    isActive = setupTargetId.isEmpty(),
                    isReadyToPlay = readyIds.contains(builtIn.titleId.uppercase()),
                    hasCompiledBin = true,
                ),
            )
        }

        for (saved in savedList) {
            val isBuiltInOverride = builtIn != null && builtIn.titleId.equals(saved.titleId, ignoreCase = true)
            result.add(
                ProfileLibraryItem(
                    titleId = saved.titleId,
                    name = saved.name,
                    isBuiltIn = false,
                    isActive = saved.active || (isBuiltInOverride && setupTargetId.isEmpty()),
                    isReadyToPlay = readyIds.contains(saved.titleId.uppercase()),
                    hasCompiledBin = saved.hasCompiledBin,
                ),
            )
        }
        result
    }


    @JvmStatic
    fun cachedIconPath(context: Context, titleId: String?): String {
        val tid = titleId?.trim()?.uppercase().orEmpty()
        if (tid.isEmpty()) return ""
        val f = File(PeanutsPrefs.iconsDir(context.applicationContext), "$tid.png")
        return if (f.isFile && f.length() > 0L) f.absolutePath else ""
    }

    @JvmStatic
    fun ensureGameIcon(context: Context, titleId: String?, sourcePath: String?): String {
        val appCtx = context.applicationContext
        val tid = titleId?.trim()?.uppercase().orEmpty()
        if (tid.isEmpty()) return ""
        val iconsDir = PeanutsPrefs.iconsDir(appCtx)
        val outFile = File(iconsDir, "$tid.png")
        if (outFile.isFile && outFile.length() > 0L) return outFile.absolutePath
        if (sourcePath.isNullOrBlank()) return ""

        if (!iconsDir.isDirectory && !iconsDir.mkdirs()) return ""

        val candidates = mutableListOf<File>()
        val nupRef = runCatching { Nup.parse(sourcePath) }.getOrNull()
        if (nupRef != null && !nupRef.path.isNullOrBlank()) {
            val rf = File(nupRef.path)
            if (rf.isFile) candidates.add(rf)
        }
        val raw = File(sourcePath)
        if (raw.isFile) {
            if (candidates.none { it.absolutePath == raw.absolutePath }) candidates.add(raw)
        } else if (raw.isDirectory) {
            if (DumpLayout.Direct.`is`(raw)) {
                runCatching { DumpLayout.Direct.read(raw) }.getOrNull()?.let { m ->
                    if (m.update != null && m.update.isFile) candidates.add(m.update)
                    if (m.base != null && m.base.isFile) candidates.add(m.base)
                }
            }
            val listed = raw.listFiles()?.filter { it.isFile }?.sortedBy { it.name.lowercase() }.orEmpty()
            for (f in listed) {
                val n = f.name.lowercase()
                if (n.endsWith(".nup") || n.endsWith(".nsp") || n.endsWith(".xci") || n.endsWith(".nsz") || n.endsWith(".xcz")) {
                    candidates.add(f)
                }
            }
        }

        // Prefer .nup embedded icon first (fast, no keys needed)
        for (f in candidates) {
            if (!f.name.lowercase().endsWith(".nup")) continue
            val extracted = runCatching {
                val meta = Nup.open(f).gameMeta()
                val bytes = meta?.icon
                if (bytes != null && bytes.isNotEmpty()) {
                    val tmp = File(iconsDir, "$tid.png.tmp")
                    tmp.writeBytes(bytes)
                    if (tmp.renameTo(outFile) || (outFile.delete() && tmp.renameTo(outFile))) {
                        outFile.absolutePath
                    } else {
                        tmp.delete()
                        ""
                    }
                } else {
                    ""
                }
            }.getOrDefault("")
            if (extracted.isNotEmpty()) return extracted
        }

        // Fall back to ImporterPort.icon for NSP/XCI/NSZ/XCZ when prod.keys are available
        if (ImporterPort.ensureKeys(appCtx)) {
            for (f in candidates) {
                val n = f.name.lowercase()
                if (!(n.endsWith(".nsp") || n.endsWith(".xci") || n.endsWith(".nsz") || n.endsWith(".xcz"))) continue
                val tmp = File(iconsDir, "$tid.png.tmp")
                tmp.delete()
                val rc = runCatching { ImporterPort.get().icon(f.absolutePath, tid, tmp.absolutePath) }.getOrDefault(-1)
                if (rc == 0 && tmp.isFile && tmp.length() > 0L) {
                    if (tmp.renameTo(outFile) || (outFile.delete() && tmp.renameTo(outFile))) {
                        return outFile.absolutePath
                    }
                }
                tmp.delete()
            }
        }

        return if (outFile.isFile && outFile.length() > 0L) outFile.absolutePath else ""
    }

    suspend fun loadLibrary(context: Context): List<GameEntry> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        Game.load(appCtx).map { g ->
            val gameFile = if (g.gameDir.isNotBlank()) File(g.gameDir) else null
            val gameExists = gameFile != null && gameFile.exists() && (!DumpLayout.Direct.`is`(gameFile) || DumpLayout.Direct.filesExist(gameFile))
            val packExists = g.packDir.isNotBlank() && File(g.packDir).isDirectory && Game.ready(g)
            val status = when {
                !gameExists -> GameReadinessStatus.MISSING_FILES
                !packExists -> GameReadinessStatus.NEEDS_PACK
                else -> GameReadinessStatus.READY
            }
            val resolvedIconPath = cachedIconPath(appCtx, g.titleId)
            GameEntry(
                titleId = g.titleId,
                name = g.name,
                gameDir = g.gameDir,
                packDir = g.packDir,
                lastUsedMs = g.used,
                status = status,
                iconPath = resolvedIconPath,
            )
        }
    }

    suspend fun loadGlobalSettings(context: Context): GlobalSettingsSnapshot = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val selectedDriver = GpuDriver.selected(appCtx)?.dir?.name
        val drivers = GpuDriver.installed(appCtx).map { info ->
            DriverEntry(
                folderName = info.dir.name,
                name = info.name,
                version = info.version,
                vendor = info.vendor,
                label = info.label(),
            )
        }
        val defaultUid = Users.defaultUid(appCtx)
        val users = Users.list(appCtx).map { u ->
            UserProfileEntry(
                uid = u.uid,
                name = u.name,
                isDefault = u.uid == defaultUid,
            )
        }
        val tag = BuildConfig.NX_PEANUTS_ID.ifBlank {
            "${BuildConfig.NX_BRANCH}@${BuildConfig.NX_COMMIT}${BuildConfig.NX_DIRTY}"
        }
        GlobalSettingsSnapshot(
            windowResolution = Prefs.window(appCtx),
            availableWindows = Prefs.WINDOWS.toList(),
            overlayEnabled = Prefs.overlay(appCtx),
            rumbleDefault = Prefs.rumble(appCtx),
            pinThreadsDefault = Prefs.pinThreads(appCtx),
            rotationAuto = Prefs.rotationAuto(appCtx),
            lsfgSupported = BuildConfig.NX_LSFG,
            selectedDriverFolder = selectedDriver,
            installedDrivers = drivers,
            users = users,
            buildTag = tag,
        )
    }

    suspend fun setWindowResolution(context: Context, value: String) = withContext(Dispatchers.IO) {
        Prefs.window(context.applicationContext, value)
    }

    suspend fun setOverlayEnabled(context: Context, enabled: Boolean) = withContext(Dispatchers.IO) {
        Prefs.overlay(context.applicationContext, enabled)
    }

    suspend fun setRumbleDefault(context: Context, enabled: Boolean) = withContext(Dispatchers.IO) {
        Prefs.rumbleDefault(context.applicationContext, enabled)
    }

    suspend fun setPinThreadsDefault(context: Context, enabled: Boolean) = withContext(Dispatchers.IO) {
        Prefs.pinThreadsDefault(context.applicationContext, enabled)
    }

    suspend fun setRotationAuto(context: Context, auto: Boolean) = withContext(Dispatchers.IO) {
        Prefs.rotationAuto(context.applicationContext, auto)
    }

    suspend fun selectDriver(context: Context, folderName: String?) = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val match = if (folderName.isNullOrBlank()) {
            null
        } else {
            GpuDriver.installed(appCtx).firstOrNull { it.dir.name == folderName }
        }
        GpuDriver.select(appCtx, match)
    }

    suspend fun commitTouchOverlayPrefs(context: Context, opacityPct: Int, scalePct: Int) = withContext(Dispatchers.IO) {
        Prefs.open(context.applicationContext, "touch_controls").edit()
            .putInt("opacity", opacityPct.coerceIn(10, 100))
            .putInt("scale", scalePct.coerceIn(60, 150))
            .commit()
    }
}
