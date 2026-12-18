package dev.nxnative.android.ui

import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.nxnative.android.ui.screens.LauncherActions
import dev.nxnative.android.ui.screens.LauncherRoot
import dev.nxnative.android.ui.state.LauncherViewModel
import kotlinx.coroutines.flow.MutableSharedFlow

sealed interface HostUiEvent {
    data object Refresh : HostUiEvent
    data object ClearSelections : HostUiEvent
    data object OpenSetup : HostUiEvent
    data class OpenReady(val titleId: String) : HostUiEvent
    data class AllFilesAccess(val granted: Boolean) : HostUiEvent
    data class Verifying(val verifying: Boolean, val label: String) : HostUiEvent
    data class RowError(val row: String, val error: String) : HostUiEvent
    data class ProdKeys(val hasKeys: Boolean, val label: String) : HostUiEvent
    data class Firmware(val hasFirmware: Boolean, val label: String) : HostUiEvent
    data class GameFolder(
        val path: String,
        val label: String,
        val isNupOrDump: Boolean,
        val includesSupportedUpdate: Boolean,
    ) : HostUiEvent
    data class UpdateFolder(val path: String, val label: String) : HostUiEvent
    data class DlcFolder(val path: String, val label: String, val count: Int) : HostUiEvent
    data class PackImport(val path: String, val label: String) : HostUiEvent
    data class BuildProgress(
        val isBuilding: Boolean,
        val isPaused: Boolean,
        val indeterminate: Boolean,
        val percent: Int,
        val activeStep: Int,
        val activeStepPercent: Int,
        val etaText: String,
        val statusText: String,
        val isError: Boolean,
    ) : HostUiEvent
}

class PeanutsUiHandle internal constructor(
    private val events: MutableSharedFlow<HostUiEvent>,
) {
    fun requestRefresh() {
        events.tryEmit(HostUiEvent.Refresh)
    }

    fun clearGameSelections() {
        events.tryEmit(HostUiEvent.ClearSelections)
    }

    fun openSetup() {
        events.tryEmit(HostUiEvent.OpenSetup)
    }

    fun openReadyGame(titleId: String) {
        events.tryEmit(HostUiEvent.OpenReady(titleId))
    }

    fun setAllFilesAccessGranted(granted: Boolean) {
        events.tryEmit(HostUiEvent.AllFilesAccess(granted))
    }

    fun setVerifying(verifying: Boolean, label: String) {
        events.tryEmit(HostUiEvent.Verifying(verifying, label))
    }

    fun setRowError(row: String, error: String) {
        events.tryEmit(HostUiEvent.RowError(row, error))
    }

    fun setProdKeysSelected(hasKeys: Boolean, label: String) {
        events.tryEmit(HostUiEvent.ProdKeys(hasKeys, label))
    }

    fun setFirmwareSelected(hasFirmware: Boolean, label: String) {
        events.tryEmit(HostUiEvent.Firmware(hasFirmware, label))
    }

    fun setGameFolderSelected(
        path: String,
        label: String,
        isNupOrDump: Boolean,
        includesSupportedUpdate: Boolean,
    ) {
        events.tryEmit(HostUiEvent.GameFolder(path, label, isNupOrDump, includesSupportedUpdate))
    }

    fun setUpdateFolderSelected(path: String, label: String) {
        events.tryEmit(HostUiEvent.UpdateFolder(path, label))
    }

    fun setDlcFolderSelected(path: String, label: String, count: Int) {
        events.tryEmit(HostUiEvent.DlcFolder(path, label, count))
    }

    fun setPackImported(path: String, label: String) {
        events.tryEmit(HostUiEvent.PackImport(path, label))
    }

    fun setGameFolder(
        path: String,
        label: String,
        isNupOrDump: Boolean,
        includesSupportedUpdate: Boolean,
    ) = setGameFolderSelected(path, label, isNupOrDump, includesSupportedUpdate)

    fun setUpdateFolder(path: String, label: String) =
        setUpdateFolderSelected(path, label)

    fun setDlcFolder(path: String, label: String, count: Int) =
        setDlcFolderSelected(path, label, count)

    fun setBuildProgress(
        isBuilding: Boolean,
        indeterminate: Boolean,
        percent: Int,
        statusText: String,
        isError: Boolean,
    ) {
        setBuildProgress(
            isBuilding = isBuilding,
            isPaused = false,
            indeterminate = indeterminate,
            percent = percent,
            activeStep = 0,
            activeStepPercent = -1,
            etaText = "",
            statusText = statusText,
            isError = isError,
        )
    }

    fun setBuildProgress(
        isBuilding: Boolean,
        isPaused: Boolean,
        indeterminate: Boolean,
        percent: Int,
        activeStep: Int,
        activeStepPercent: Int,
        etaText: String,
        statusText: String,
        isError: Boolean,
    ) {
        events.tryEmit(
            HostUiEvent.BuildProgress(
                isBuilding = isBuilding,
                isPaused = isPaused,
                indeterminate = indeterminate,
                percent = percent,
                activeStep = activeStep,
                activeStepPercent = activeStepPercent,
                etaText = etaText,
                statusText = statusText,
                isError = isError,
            ),
        )
    }
}

object PeanutsUiHost {
    @JvmStatic
    fun attach(
        activity: ComponentActivity,
        actions: LauncherActions,
    ): PeanutsUiHandle {
        val events = MutableSharedFlow<HostUiEvent>(extraBufferCapacity = 64)
        activity.setContent {
            val vm: LauncherViewModel = viewModel()
            var externalRefreshTick by remember { mutableIntStateOf(0) }
            LaunchedEffect(events) {
                events.collect { ev ->
                    when (ev) {
                        is HostUiEvent.Refresh -> {
                            externalRefreshTick++
                            vm.refresh()
                        }
                        is HostUiEvent.ClearSelections -> vm.clearGameSelections()
                        is HostUiEvent.OpenSetup -> vm.openSetupFromSettings()
                        is HostUiEvent.OpenReady -> vm.selectReadyGame(ev.titleId)
                        is HostUiEvent.AllFilesAccess -> vm.setAllFilesAccessGranted(ev.granted)
                        is HostUiEvent.Verifying -> vm.setVerifying(ev.verifying, ev.label)
                        is HostUiEvent.RowError -> vm.setRowError(ev.row, ev.error)
                        is HostUiEvent.ProdKeys -> vm.setProdKeysSelected(ev.hasKeys, ev.label)
                        is HostUiEvent.Firmware -> vm.setFirmwareSelected(ev.hasFirmware, ev.label)
                        is HostUiEvent.GameFolder -> vm.setGameFolderSelected(
                            ev.path,
                            ev.label,
                            ev.isNupOrDump,
                            ev.includesSupportedUpdate,
                        )
                        is HostUiEvent.UpdateFolder -> vm.setUpdateFolderSelected(ev.path, ev.label)
                        is HostUiEvent.DlcFolder -> vm.setDlcFolderSelected(ev.path, ev.label, ev.count)
                        is HostUiEvent.PackImport -> vm.setPackImported(ev.path, ev.label)
                        is HostUiEvent.BuildProgress -> vm.setBuildProgress(
                            ev.isBuilding,
                            ev.isPaused,
                            ev.indeterminate,
                            ev.percent,
                            ev.activeStep,
                            ev.activeStepPercent,
                            ev.etaText,
                            ev.statusText,
                            ev.isError,
                        )
                    }
                }
            }
            LauncherRoot(
                viewModel = vm,
                actions = actions,
                externalRefreshTick = externalRefreshTick,
            )
        }
        return PeanutsUiHandle(events)
    }
}
