package dev.nxnative.android.ui

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import dev.nxnative.android.ui.screens.HostUiEvent
import dev.nxnative.android.ui.screens.LauncherActions
import dev.nxnative.android.ui.screens.PeanutsLauncherRoot
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class PeanutsUiHandle internal constructor(
    private val events: MutableSharedFlow<HostUiEvent>,
) {
    fun requestRefresh() {
        events.tryEmit(HostUiEvent(type = "refresh"))
    }

    fun setVerifying(verifying: Boolean, message: String) {
        events.tryEmit(HostUiEvent(type = "verifying", str1 = message, flag1 = verifying))
    }

    fun setRowError(row: String, error: String) {
        events.tryEmit(HostUiEvent(type = "row_error", str1 = row, str2 = error))
    }

    fun setGameFolder(path: String, summary: String, isNupOrDump: Boolean, includesUpdate: Boolean) {
        events.tryEmit(
            HostUiEvent(
                type = "game_folder",
                str1 = path,
                str2 = summary,
                flag1 = isNupOrDump,
                flag2 = includesUpdate,
            ),
        )
    }

    fun setUpdateFolder(path: String, summary: String) {
        events.tryEmit(HostUiEvent(type = "update_folder", str1 = path, str2 = summary))
    }

    fun setDlcFolder(path: String, summary: String, count: Int) {
        events.tryEmit(HostUiEvent(type = "dlc_folder", str1 = path, str2 = summary, int1 = count))
    }

    fun setBuildProgress(
        isBuilding: Boolean,
        indeterminate: Boolean,
        percent: Int,
        statusText: String,
        isError: Boolean,
    ) {
        events.tryEmit(
            HostUiEvent(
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
        val events = MutableSharedFlow<HostUiEvent>(extraBufferCapacity = 64)
        val shared = events.asSharedFlow()
        activity.setContent {
            PeanutsLauncherRoot(
                activity = activity,
                actions = actions,
                hostEvents = shared,
            )
        }
        return PeanutsUiHandle(events)
    }
}
