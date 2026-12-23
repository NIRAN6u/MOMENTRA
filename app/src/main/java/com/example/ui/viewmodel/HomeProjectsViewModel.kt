package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.isNetworkAvailable
import com.example.data.local.ClipEntity
import com.example.data.local.ExportEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.StudioPreferences
import com.example.data.model.AnalysisStatus
import com.example.data.model.AspectRatioOption
import com.example.data.model.DeviceCapabilities
import com.example.data.model.StoryPreference
import com.example.data.model.VideoProbeResult
import com.example.media.CacheManager
import com.example.media.DeviceCapabilityProber
import com.example.media.FrameSampler
import com.example.media.VideoProber
import com.example.media.WaveformExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ImportSetupState(
    val isProbing: Boolean = false,
    val probe: VideoProbeResult? = null,
    val error: String? = null,
    val isCreatingProject: Boolean = false
)

class HomeProjectsViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.repository
    private val prefsRepo = container.preferences

    val projects: StateFlow<List<ProjectEntity>> = repo.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allClips: StateFlow<List<ClipEntity>> = repo.allClips
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exports: StateFlow<List<ExportEntity>> = repo.exports
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalClips: StateFlow<Int> = repo.totalClipCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val preferences: StateFlow<StudioPreferences> = prefsRepo.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioPreferences())

    private val _isOnline = MutableStateFlow(isNetworkAvailable(container.appContext))
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _cacheBytes = MutableStateFlow(0L)
    val cacheBytes: StateFlow<Long> = _cacheBytes.asStateFlow()

    private val _capabilities = MutableStateFlow(DeviceCapabilityProber.probe(container.appContext))
    val capabilities: StateFlow<DeviceCapabilities> = _capabilities.asStateFlow()

    private val _importState = MutableStateFlow(ImportSetupState())
    val importState: StateFlow<ImportSetupState> = _importState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repo.ensureSeededPresets()
            refreshDiagnostics()
        }
    }

    fun refreshDiagnostics() {
        _isOnline.value = isNetworkAvailable(container.appContext)
        _capabilities.value = DeviceCapabilityProber.probe(container.appContext)
        viewModelScope.launch(Dispatchers.IO) {
            _cacheBytes.value = CacheManager.computeTempCacheBytes(container.appContext)
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun dismissImportSheet() {
        _importState.value = ImportSetupState()
    }

    fun onVideoSelected(context: Context, uri: Uri) {
        // Persist read access when returned via SAF OpenDocument
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        _importState.value = ImportSetupState(isProbing = true)
        viewModelScope.launch {
            val result = VideoProber.probe(container.appContext, uri)
            result.onSuccess { probe ->
                _importState.value = ImportSetupState(probe = probe)
            }.onFailure { err ->
                _importState.value = ImportSetupState(
                    error = err.localizedMessage ?: "Unable to read selected video."
                )
            }
        }
    }

    fun createProjectFromImport(
        title: String,
        storyPreference: StoryPreference,
        aspectRatio: AspectRatioOption,
        runAiNow: Boolean,
        onCreated: (projectId: Long, clipId: Long?, openAnalysis: Boolean) -> Unit
    ) {
        val probe = _importState.value.probe ?: return
        _importState.value = _importState.value.copy(isCreatingProject = true)
        viewModelScope.launch {
            val uri = Uri.parse(probe.uriString)
            val cleanTitle = title.trim().ifBlank { probe.displayName.substringBeforeLast('.') }
            val tempProjectId = repo.insertProject(
                ProjectEntity(
                    title = cleanTitle,
                    sourceUri = probe.uriString,
                    displayName = probe.displayName,
                    durationMs = probe.durationMs,
                    width = probe.effectiveWidth,
                    height = probe.effectiveHeight,
                    rotation = probe.rotationDegrees,
                    fps = probe.frameRate,
                    fileSizeBytes = probe.fileSizeBytes,
                    audioSampleRate = probe.audioSampleRate,
                    hasAudio = probe.hasAudio,
                    isHdrWarning = probe.isHdrWarning,
                    storyPreference = storyPreference.name,
                    targetAspectRatio = aspectRatio.label,
                    analysisStatus = if (runAiNow) AnalysisStatus.RUNNING.name else AnalysisStatus.NONE.name
                )
            )

            val thumbPath = FrameSampler.saveProjectThumbnail(container.appContext, uri, tempProjectId)
            val peaks = WaveformExtractor.extractNormalizedEnvelope(container.appContext, uri, probe.durationMs)
            val inserted = repo.getProject(tempProjectId)
            if (inserted != null) {
                repo.updateProject(
                    inserted.copy(
                        thumbnailCachePath = thumbPath,
                        waveformCsv = peaks.joinToString(",") { "%.2f".format(it) }
                    )
                )
            }

            refreshDiagnostics()
            _importState.value = ImportSetupState()

            if (runAiNow) {
                onCreated(tempProjectId, null, true)
            } else {
                val proj = repo.getProject(tempProjectId)!!
                val clipId = repo.createDefaultManualClip(proj)
                onCreated(tempProjectId, clipId, false)
            }
        }
    }

    fun renameProject(projectId: Long, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch {
            repo.renameProject(projectId, newTitle.trim())
        }
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch {
            repo.deleteProject(projectId)
            _statusMessage.value = "Project deleted."
            refreshDiagnostics()
        }
    }

    fun deleteExport(exportId: Long) {
        viewModelScope.launch {
            repo.deleteExport(exportId)
        }
    }

    fun clearTempCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val freed = CacheManager.clearTempCache(container.appContext)
            _cacheBytes.value = 0L
            _statusMessage.value = if (freed > 0L) "Cleared temporary studio cache." else "Cache is already clean."
        }
    }

    fun updateDefaultAspectRatio(ratio: AspectRatioOption) {
        viewModelScope.launch { prefsRepo.setDefaultAspectRatio(ratio) }
    }

    fun updateDefaultStoryPreference(pref: StoryPreference) {
        viewModelScope.launch { prefsRepo.setDefaultStoryPreference(pref) }
    }

    fun updatePrefer1080p(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setPrefer1080p(enabled) }
    }

    fun updateBurnCaptions(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setBurnCaptionsByDefault(enabled) }
    }

    fun updateSafeZoneGuides(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setShowSafeZoneGuides(enabled) }
    }
}
