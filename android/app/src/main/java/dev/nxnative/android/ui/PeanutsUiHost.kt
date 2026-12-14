package dev.nxnative.android.ui

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableIntStateOf
import dev.nxnative.android.ui.screens.LauncherActions
import dev.nxnative.android.ui.screens.PeanutsLauncherRoot

class PeanutsUiHandle internal constructor(
    private val bumpRefresh: () -> Unit,
) {
    fun requestRefresh() {
        bumpRefresh()
    }
}

object PeanutsUiHost {
    @JvmStatic
    fun attach(activity: ComponentActivity, actions: LauncherActions): PeanutsUiHandle {
        val refreshCounter = mutableIntStateOf(0)
        activity.setContent {
            PeanutsLauncherRoot(
                activity = activity,
                actions = actions,
                refreshSignal = refreshCounter.intValue,
            )
        }
        return PeanutsUiHandle { refreshCounter.intValue++ }
    }
}
