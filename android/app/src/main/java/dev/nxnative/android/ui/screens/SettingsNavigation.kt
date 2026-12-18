package dev.nxnative.android.ui.screens

enum class SettingsRoute(val title: String) {
    HUB("Settings"),
    PROFILES("Profiles"),
    GRAPHICS("Graphics"),
    GRAPHICS_DRIVER("GPU Driver"),
    GRAPHICS_OVERLAY("Performance Overlay (HUD)"),
    CONTROLS("Controls"),
    CONTROLS_TOUCH("On-Screen Touch Controls"),
    CONTROLS_PAD("Physical Controllers"),
    SYSTEM_AUDIO("System & Audio"),
    MODS("Mods"),
    CHEATS("Cheats"),
    AMIIBO("Amiibo"),
    USERS_SAVES("Users & Saves"),
    SETUP_FILES("Game Setup & Files");

    fun parent(): SettingsRoute? = when (this) {
        HUB -> null
        GRAPHICS_DRIVER, GRAPHICS_OVERLAY -> GRAPHICS
        CONTROLS_TOUCH, CONTROLS_PAD -> CONTROLS
        else -> HUB
    }
}
