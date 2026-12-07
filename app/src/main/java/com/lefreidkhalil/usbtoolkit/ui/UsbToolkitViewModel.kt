package com.lefreidkhalil.usbtoolkit.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lefreidkhalil.usbtoolkit.R
import com.lefreidkhalil.usbtoolkit.engine.ChecksumEngine
import com.lefreidkhalil.usbtoolkit.engine.ChecksumResult
import com.lefreidkhalil.usbtoolkit.engine.IsoInspection
import com.lefreidkhalil.usbtoolkit.engine.IsoParser
import com.lefreidkhalil.usbtoolkit.engine.RufusUsbEngine
import com.lefreidkhalil.usbtoolkit.engine.UsbDriveDescriptor
import com.lefreidkhalil.usbtoolkit.engine.VentoyBootConfig
import com.lefreidkhalil.usbtoolkit.engine.VentoyBuilder
import com.lefreidkhalil.usbtoolkit.engine.VentoyIsoEntry
import com.lefreidkhalil.usbtoolkit.engine.WueConfig
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class NavDestination { Home, Bootable, Devices, Settings }
enum class BootEngineKind { RufusSingle, VentoyMultiBoot }

data class ActivityEntry(
    val title: String,
    val detail: String,
    val timeLabel: String
)

data class UsbToolkitUiState(
    val activeTab: NavDestination = NavDestination.Home,
    val engineKind: BootEngineKind = BootEngineKind.RufusSingle,
    val wizardStep: Int = 1,
    val drives: List<UsbDriveDescriptor> = emptyList(),
    val selectedDriveId: String? = null,
    val isoInspection: IsoInspection? = null,
    val partitionScheme: String = "GPT",
    val targetSystem: String = "UEFI",
    val fileSystem: String = "NTFS",
    val clusterSize: String = "Default",
    val wueConfig: WueConfig = WueConfig(),
    val ventoyConfig: VentoyBootConfig = VentoyBootConfig(),
    val ventoyStatus: String? = null,
    val isHashing: Boolean = false,
    val hashProgress: Int = 0,
    val checksumResult: ChecksumResult? = null,
    val isFlashing: Boolean = false,
    val flashProgress: Int = 0,
    val flashStatus: String? = null,
    val activityLog: List<ActivityEntry> = listOf(
        ActivityEntry("UsbToolkit ready", "Native Kotlin + Ventoy + OTG SCSI · Lefreid Khalil", "NOW")
    )
)

class UsbToolkitViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(UsbToolkitUiState())
    val uiState: StateFlow<UsbToolkitUiState> = _uiState.asStateFlow()

    private val usbEngine = RufusUsbEngine(application) {
        refreshDrives()
    }

    private var activeHashJob: Job? = null
    private var activeFlashJob: Job? = null

    val bootBgDrawables = listOf(
        R.drawable.boot_bg_obsidian_grid,
        R.drawable.boot_bg_circuit_dark,
        R.drawable.boot_bg_aurora_slate
    )

    init {
        usbEngine.register()
        refreshDrives()
    }

    fun selectTab(tab: NavDestination) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun setEngineKind(kind: BootEngineKind) {
        _uiState.update { it.copy(engineKind = kind) }
    }

    fun setWizardStep(step: Int) {
        _uiState.update { it.copy(wizardStep = step.coerceIn(1, 3)) }
    }

    fun refreshDrives() {
        val found = usbEngine.scanConnectedDrives()
        _uiState.update { current ->
            val nextSelected = current.selectedDriveId?.takeIf { id -> found.any { it.id == id } }
                ?: found.firstOrNull()?.id
            current.copy(drives = found, selectedDriveId = nextSelected)
        }
    }

    fun selectDrive(id: String) {
        _uiState.update { it.copy(selectedDriveId = id) }
    }

    fun requestUsbPermission(deviceName: String) {
        usbEngine.requestPermissionOnce(deviceName)
    }

    fun inspectIso(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                IsoParser.inspect(getApplication(), uri)
            }.onSuccess { result ->
                _uiState.update {
                    it.copy(
                        isoInspection = result,
                        checksumResult = null,
                        activityLog = listOf(
                            ActivityEntry("Image inspected", "${result.fileName} · ${result.detectedOsHint}", "ISO")
                        ) + it.activityLog.take(20)
                    )
                }
            }
        }
    }

    fun addIsoToVentoyQueue(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                IsoParser.inspect(getApplication(), uri)
            }.onSuccess { result ->
                val sizeMb = result.fileSize / (1024.0 * 1024.0)
                val sizeLabel = if (sizeMb >= 1024) "%.2f GB".format(sizeMb / 1024.0) else "%.1f MB".format(sizeMb)
                val item = VentoyIsoEntry(
                    id = "v-${System.currentTimeMillis()}",
                    fileName = result.fileName,
                    sizeLabel = sizeLabel,
                    osHint = result.detectedOsHint,
                    alias = result.volumeId
                )
                _uiState.update {
                    it.copy(
                        ventoyConfig = it.ventoyConfig.copy(isoQueue = it.ventoyConfig.isoQueue + item),
                        activityLog = listOf(
                            ActivityEntry("Added to Ventoy", "${result.fileName} ($sizeLabel)", "VENTOY")
                        ) + it.activityLog.take(20)
                    )
                }
            }
        }
    }

    fun updateVentoy(transform: (VentoyBootConfig) -> VentoyBootConfig) {
        _uiState.update { it.copy(ventoyConfig = transform(it.ventoyConfig)) }
    }

    fun exportVentoyPack(outputUri: Uri) {
        val state = _uiState.value
        val presetId = bootBgDrawables.getOrElse(state.ventoyConfig.selectedPresetIndex) {
            R.drawable.boot_bg_obsidian_grid
        }
        viewModelScope.launch {
            _uiState.update { it.copy(ventoyStatus = "Packaging Ventoy ZIP…") }
            val result = VentoyBuilder.exportThemePackToUri(
                context = getApplication(),
                outputUri = outputUri,
                config = state.ventoyConfig,
                wueConfig = state.wueConfig,
                presetDrawableResId = presetId
            )
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        ventoyStatus = "Exported Ventoy theme & boot pack",
                        activityLog = listOf(
                            ActivityEntry("Ventoy pack exported", "${state.ventoyConfig.gfxMode} · background.png", "VENTOY")
                        ) + it.activityLog.take(20)
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(ventoyStatus = err.message ?: "Export failed") }
            }
        }
    }

    fun setPartitionScheme(scheme: String) {
        _uiState.update {
            it.copy(
                partitionScheme = scheme,
                targetSystem = if (scheme == "GPT") "UEFI" else "BIOS or UEFI"
            )
        }
    }

    fun setTargetSystem(target: String) {
        _uiState.update { it.copy(targetSystem = target) }
    }

    fun setFileSystem(fs: String) {
        _uiState.update { it.copy(fileSystem = fs) }
    }

    fun updateWue(transform: (WueConfig) -> WueConfig) {
        _uiState.update { it.copy(wueConfig = transform(it.wueConfig)) }
    }

    fun startChecksums() {
        val iso = _uiState.value.isoInspection ?: return
        if (activeHashJob?.isActive == true) return
        activeHashJob = viewModelScope.launch {
            _uiState.update { it.copy(isHashing = true, hashProgress = 0, checksumResult = null) }
            runCatching {
                ChecksumEngine.compute(getApplication(), iso.uri, iso.fileSize) { pct ->
                    _uiState.update { it.copy(hashProgress = pct) }
                }
            }.onSuccess { result ->
                _uiState.update {
                    it.copy(
                        isHashing = false,
                        checksumResult = result,
                        activityLog = listOf(
                            ActivityEntry("Checksums computed", "${iso.fileName} (${result.elapsedMs} ms)", "HASH")
                        ) + it.activityLog.take(20)
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(isHashing = false) }
            }
        }
    }

    fun cancelChecksums() {
        activeHashJob?.cancel()
        _uiState.update { it.copy(isHashing = false, hashProgress = 0) }
    }

    fun startUsbFlash() {
        val state = _uiState.value
        val iso = state.isoInspection ?: return
        val drive = state.drives.firstOrNull { it.id == state.selectedDriveId } ?: return
        if (activeFlashJob?.isActive == true) return

        activeFlashJob = viewModelScope.launch {
            _uiState.update {
                it.copy(isFlashing = true, flashProgress = 0, flashStatus = "Writing sectors via SCSI WRITE(10)…")
            }
            val result = usbEngine.writeRawImageToUsb(
                deviceName = drive.deviceName,
                imageUri = iso.uri,
                imageSizeBytes = iso.fileSize
            ) { written, total ->
                val pct = if (total > 0) ((written * 100L) / total).toInt().coerceIn(0, 100) else 0
                _uiState.update { it.copy(flashProgress = pct) }
            }
            result.onSuccess { bytes ->
                _uiState.update {
                    it.copy(
                        isFlashing = false,
                        flashProgress = 100,
                        flashStatus = "Completed writing ${bytes / (1024 * 1024)} MB",
                        activityLog = listOf(
                            ActivityEntry("USB write complete", "${iso.fileName} -> ${drive.label}", "DONE")
                        ) + it.activityLog.take(20)
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isFlashing = false,
                        flashStatus = err.message ?: "Write cancelled or failed"
                    )
                }
            }
        }
    }

    fun cancelUsbFlash() {
        activeFlashJob?.cancel()
        _uiState.update { it.copy(isFlashing = false, flashStatus = "Write aborted by user") }
    }

    override fun onCleared() {
        usbEngine.unregister()
        super.onCleared()
    }
}
