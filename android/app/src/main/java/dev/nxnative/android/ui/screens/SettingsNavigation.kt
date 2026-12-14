package dev.nxnative.android.ui.screens

enum class SettingsRoute(val title: String) {
    HUB("Settings"),
    GRAPHICS("Graphics"),
    GRAPHICS_DRIVER("GPU Driver"),
    GRAPHICS_OVERLAY("Performance Overlay"),
    CONTROLS("Controls"),
    SYSTEM_AUDIO("System & Audio"),
    MODS("Mods"),
    CHEATS("Cheats"),
    AMIIBO("Amiibo"),
    USERS_SAVES("Users & Saves"),
    SETUP_FILES("Game Setup & Files");

    fun parent(): SettingsRoute? = when (this) {
        HUB -> null
        GRAPHICS_DRIVER, GRAPHICS_OVERLAY -> GRAPHICS
        GRAPHICS, CONTROLS, SYSTEM_AUDIO, MODS, CHEATS, AMIIBO, USERS_SAVES, SETUP_FILES -> HUB
    }
}
