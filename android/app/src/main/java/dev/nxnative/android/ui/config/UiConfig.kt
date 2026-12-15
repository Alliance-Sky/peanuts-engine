package dev.nxnative.android.ui.config

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import org.json.JSONObject

enum class UiMode {
    MULTI_GAME,
    SINGLE_GAME,
}

enum class SurfaceStyle {
    CHARCOAL,
    SLATE,
    OLED,
}

enum class CornerStyle {
    SHARP,
    BALANCED,
    ROUNDED,
}

data class BrandConfig(
    val appName: String = "Peanuts Engine",
    val subtitle: String = "Native Switch Runtime",
    val showBuildTag: Boolean = true,
)

data class ThemeConfig(
    val surfaceStyle: SurfaceStyle = SurfaceStyle.CHARCOAL,
    val accentHex: String = "#D99B43",
    val cornerStyle: CornerStyle = CornerStyle.BALANCED,
    val useDynamicColor: Boolean = false,
)

data class LayoutConfig(
    val defaultSort: String = "recent",
    val compactGridColumns: Int = 2,
    val mediumGridColumns: Int = 3,
    val expandedGridColumns: Int = 4,
    val enableDualScreenDeck: Boolean = true,
)

data class FeatureFlags(
    val mods: Boolean = true,
    val cheats: Boolean = true,
    val amiibo: Boolean = true,
    val drivers: Boolean = true,
    val onDevicePacker: Boolean = true,
    val saves: Boolean = true,
    val advancedSettings: Boolean = true,
)

data class GamePreset(
    val recommendedWindow: String? = null,
    val recommendedFpsCap: Int? = null,
    val driverHint: String? = null,
)

data class UiConfig(
    val schemaVersion: Int = 1,
    val mode: UiMode = UiMode.MULTI_GAME,
    val targetTitleId: String = "",
    val brand: BrandConfig = BrandConfig(),
    val theme: ThemeConfig = ThemeConfig(),
    val layout: LayoutConfig = LayoutConfig(),
    val features: FeatureFlags = FeatureFlags(),
    val gamePresets: Map<String, GamePreset> = emptyMap(),
)

val LocalUiConfig = staticCompositionLocalOf { UiConfig() }

object UiConfigLoader {
    private const val ASSET_PATH = "ui_config.json"

    fun load(context: Context): UiConfig {
        val raw = runCatching {
            context.assets.open(ASSET_PATH).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull() ?: return UiConfig()

        return parse(raw)
    }

    fun parse(jsonText: String): UiConfig = runCatching {
        val root = JSONObject(jsonText)
        val brandObj = root.optJSONObject("brand")
        val themeObj = root.optJSONObject("theme")
        val layoutObj = root.optJSONObject("layout")
        val featuresObj = root.optJSONObject("features")
        val presetsObj = root.optJSONObject("gamePresets")

        val presets = buildMap {
            if (presetsObj != null) {
                val keys = presetsObj.keys()
                while (keys.hasNext()) {
                    val tid = keys.next().uppercase()
                    val item = presetsObj.optJSONObject(tid) ?: continue
                    put(
                        tid,
                        GamePreset(
                            recommendedWindow = item.optString("recommendedWindow", "").ifBlank { null },
                            recommendedFpsCap = if (item.has("recommendedFpsCap")) item.optInt("recommendedFpsCap") else null,
                            driverHint = item.optString("driverHint", "").ifBlank { null },
                        ),
                    )
                }
            }
        }

        UiConfig(
            schemaVersion = root.optInt("schemaVersion", 1),
            mode = parseEnum(root.optString("mode", "MULTI_GAME"), UiMode.MULTI_GAME),
            targetTitleId = root.optString("targetTitleId", "").trim().uppercase(),
            brand = BrandConfig(
                appName = brandObj?.optString("appName", "Peanuts Engine")?.ifBlank { "Peanuts Engine" } ?: "Peanuts Engine",
                subtitle = brandObj?.optString("subtitle", "Native Switch Runtime") ?: "Native Switch Runtime",
                showBuildTag = brandObj?.optBoolean("showBuildTag", true) ?: true,
            ),
            theme = ThemeConfig(
                surfaceStyle = parseEnum(themeObj?.optString("surfaceStyle", "charcoal"), SurfaceStyle.CHARCOAL),
                accentHex = themeObj?.optString("accentHex", "#D99B43")?.ifBlank { "#D99B43" } ?: "#D99B43",
                cornerStyle = parseEnum(themeObj?.optString("cornerStyle", "balanced"), CornerStyle.BALANCED),
                useDynamicColor = themeObj?.optBoolean("useDynamicColor", false) ?: false,
            ),
            layout = LayoutConfig(
                defaultSort = layoutObj?.optString("defaultSort", "recent") ?: "recent",
                compactGridColumns = (layoutObj?.optInt("compactGridColumns", 2) ?: 2).coerceIn(1, 3),
                mediumGridColumns = (layoutObj?.optInt("mediumGridColumns", 3) ?: 3).coerceIn(2, 4),
                expandedGridColumns = (layoutObj?.optInt("expandedGridColumns", 4) ?: 4).coerceIn(2, 6),
                enableDualScreenDeck = layoutObj?.optBoolean("enableDualScreenDeck", true) ?: true,
            ),
            features = FeatureFlags(
                mods = featuresObj?.optBoolean("mods", true) ?: true,
                cheats = featuresObj?.optBoolean("cheats", true) ?: true,
                amiibo = featuresObj?.optBoolean("amiibo", true) ?: true,
                drivers = featuresObj?.optBoolean("drivers", true) ?: true,
                onDevicePacker = featuresObj?.optBoolean("onDevicePacker", true) ?: true,
                saves = featuresObj?.optBoolean("saves", true) ?: true,
                advancedSettings = featuresObj?.optBoolean("advancedSettings", true) ?: true,
            ),
            gamePresets = presets,
        )
    }.getOrDefault(UiConfig())

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return enumValues<T>().firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: fallback
    }
}
