package dev.nxnative.android.ui.ingame

import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import dev.nxnative.android.InGameHostActions

class InGameDrawerHandle internal constructor(
    private val composeView: ComposeView,
    private val onVisibilityChanged: (Boolean) -> Unit,
) {
    internal var visibleState by mutableStateOf(false)
    internal var refreshTickState by mutableIntStateOf(0)

    fun isOpen(): Boolean = visibleState

    fun open() {
        if (visibleState) return
        visibleState = true
        refreshTickState++
        composeView.visibility = View.VISIBLE
        composeView.bringToFront()
        composeView.requestFocus()
        onVisibilityChanged(true)
    }

    fun close() {
        if (!visibleState) return
        visibleState = false
        composeView.visibility = View.GONE
        onVisibilityChanged(false)
    }

    fun toggle() {
        if (visibleState) close() else open()
    }

    fun refresh() {
        refreshTickState++
    }

    fun view(): View = composeView
}

object InGameDrawerHost {
    @JvmStatic
    fun attach(
        activity: ComponentActivity,
        root: FrameLayout,
        actions: InGameHostActions,
        onVisibilityChanged: Runnable?,
    ): InGameDrawerHandle {
        val cv = ComposeView(activity).apply {
            visibility = View.GONE
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        }
        lateinit var handle: InGameDrawerHandle
        handle = InGameDrawerHandle(cv) {
            onVisibilityChanged?.run()
        }
        cv.setContent {
            InGameDrawerOverlay(
                visible = handle.visibleState,
                refreshTick = handle.refreshTickState,
                actions = actions,
            )
        }
        root.addView(
            cv,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        return handle
    }
}
