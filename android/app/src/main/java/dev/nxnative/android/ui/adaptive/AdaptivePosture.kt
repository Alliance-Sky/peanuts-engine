package dev.nxnative.android.ui.adaptive

import android.app.Activity
import android.content.Context
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.view.Display
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowSizeClass
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import dev.peanuts.Screens

enum class WidthTier {
    COMPACT,
    MEDIUM,
    EXPANDED,
    LARGE,
}

enum class DevicePosture {
    STANDARD,
    BOOK_VERTICAL_HINGE,
    TABLETOP_HORIZONTAL_HINGE,
}

enum class NavChrome {
    BOTTOM_BAR,
    NAV_RAIL,
    PERMANENT_RAIL,
}

data class AdaptivePostureState(
    val widthTier: WidthTier,
    val posture: DevicePosture,
    val navChrome: NavChrome,
    val hingeBoundsPx: Rect?,
    val isHingeSeparating: Boolean,
    val hasSecondaryDeviceDisplay: Boolean,
    val secondaryDisplayId: Int,
    val isTvConnected: Boolean,
    val isDualPaneRecommended: Boolean,
)

@Composable
fun rememberAdaptivePostureState(activity: Activity): AdaptivePostureState {
    val adaptiveInfo = currentWindowAdaptiveInfo()
    val sizeClass = adaptiveInfo.windowSizeClass

    val windowLayoutInfo by remember(activity) {
        WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity)
    }.collectAsStateWithLifecycle(initialValue = null)

    var displayTick by remember { mutableStateOf(0) }
    DisposableEffect(activity) {
        val dm = activity.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) { displayTick++ }
            override fun onDisplayRemoved(displayId: Int) { displayTick++ }
            override fun onDisplayChanged(displayId: Int) { displayTick++ }
        }
        dm?.registerDisplayListener(listener, null)
        onDispose { dm?.unregisterDisplayListener(listener) }
    }

    val secondDisplay = remember(activity, displayTick) {
        val dm = activity.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val currentId = activity.display?.displayId ?: Display.DEFAULT_DISPLAY
        if (dm != null) Screens.deviceScreen(activity, dm, currentId) else null
    }
    val tvConnected = remember(activity, displayTick) {
        runCatching { Screens.tvConnected(activity) }.getOrDefault(false)
    }

    val foldingFeature = windowLayoutInfo?.displayFeatures
        ?.filterIsInstance<FoldingFeature>()
        ?.firstOrNull()

    val posture = when {
        foldingFeature == null -> DevicePosture.STANDARD
        foldingFeature.orientation == FoldingFeature.Orientation.VERTICAL &&
            (foldingFeature.isSeparating || foldingFeature.state == FoldingFeature.State.HALF_OPENED) ->
            DevicePosture.BOOK_VERTICAL_HINGE
        foldingFeature.orientation == FoldingFeature.Orientation.HORIZONTAL &&
            (foldingFeature.isSeparating || foldingFeature.state == FoldingFeature.State.HALF_OPENED) ->
            DevicePosture.TABLETOP_HORIZONTAL_HINGE
        else -> DevicePosture.STANDARD
    }

    val widthTier = when {
        sizeClass.isWidthAtLeastBreakpoint(1200) -> WidthTier.LARGE
        sizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND) -> WidthTier.EXPANDED
        sizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) -> WidthTier.MEDIUM
        else -> WidthTier.COMPACT
    }

    val navChrome = when {
        widthTier == WidthTier.LARGE || widthTier == WidthTier.EXPANDED -> NavChrome.PERMANENT_RAIL
        widthTier == WidthTier.MEDIUM || posture == DevicePosture.BOOK_VERTICAL_HINGE -> NavChrome.NAV_RAIL
        else -> NavChrome.BOTTOM_BAR
    }

    val dualPane = widthTier == WidthTier.EXPANDED ||
        widthTier == WidthTier.LARGE ||
        posture == DevicePosture.BOOK_VERTICAL_HINGE

    return AdaptivePostureState(
        widthTier = widthTier,
        posture = posture,
        navChrome = navChrome,
        hingeBoundsPx = foldingFeature?.bounds,
        isHingeSeparating = foldingFeature?.isSeparating == true,
        hasSecondaryDeviceDisplay = secondDisplay != null,
        secondaryDisplayId = secondDisplay?.displayId ?: Display.INVALID_DISPLAY,
        isTvConnected = tvConnected,
        isDualPaneRecommended = dualPane,
    )
}
