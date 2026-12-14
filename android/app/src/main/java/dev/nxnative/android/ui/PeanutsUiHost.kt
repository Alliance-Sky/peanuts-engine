package dev.nxnative.android.ui

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import dev.nxnative.android.ui.screens.HostUiEvent
import dev.nxnative.android.ui.screens.LauncherActions
import dev.nxnative.android.ui.screens.PeanutsLauncherRoot

class PeanutsUiHandle internal constructor(
    private val bumpRefresh: () -> Unit,
    private val emitEvent: (HostUiEvent) -> Unit,
) {
    private var seq = 0

    fun requestRefresh() {
        bumpRefresh()
    }

    fun setGameFolder(path: String, summary: String) {
        emitEvent(HostUiEvent(id = ++seq, type = "game_folder", str1 = path, str2 = summary))
    }

    fun setUpdateFolder(path: String, summary: String) {
        emitEvent(HostUiEvent(id = ++seq, type = "update_folder", str1 = path, str2 = summary))
    }

    fun setDlcFolder(path: String, summary: String, count: Int) {
        emitEvent(HostUiEvent(id = ++seq, type = "dlc_folder", str1 = path, str2 = summary, int1 = count))
    }

    fun setBuildProgress(
        isBuilding: Boolean,
        indeterminate: Boolean,
        percent: Int,
        statusText: String,
        isError: Boolean,
    ) {
        emitEvent(
            HostUiEvent(
                id = ++seq,
                type = "build_progress",
                str1 = statusText,
                str2 = if (isError) "error" else "",
                int1 = percent,
                flag1 = isBuilding,
                flag2 = indeterminate,
            ),
        )
    }
}

object PeanutsUiHost {
    @JvmStatic
    fun attach(activity: ComponentActivity, actions: LauncherActions): PeanutsUiHandle {
        val refreshCounter = mutableIntStateOf(0)
        val eventState = mutableStateOf(HostUiEvent())
        activity.setContent {
            PeanutsLauncherRoot(
                activity = activity,
                actions = actions,
                refreshSignal = refreshCounter.intValue,
                hostEvent = eventState.value,
            )
        }
        return PeanutsUiHandle(
            bumpRefresh = { refreshCounter.intValue++ },
            emitEvent = { eventState.value = it },
        )
    }
}
