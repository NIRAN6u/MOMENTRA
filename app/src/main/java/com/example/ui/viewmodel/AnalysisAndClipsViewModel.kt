package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ClipEntity
import com.example.data.local.MediaChunkEntity
import com.example.data.local.ProjectEntity
import com.example.data.model.AnalysisStageState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AnalysisAndClipsViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.repository
    private var analysisJob: Job? = null

    private val _stage = MutableStateFlow(AnalysisStageState())
    val stage: StateFlow<AnalysisStageState> = _stage.asStateFlow()

    fun observeProject(projectId: Long): Flow<ProjectEntity?> = repo.observeProject(projectId)
    fun observeChunks(projectId: Long): Flow<List<MediaChunkEntity>> = repo.observeChunks(projectId)
    fun observeClips(projectId: Long): Flow<List<ClipEntity>> = repo.observeClipsForProject(projectId)

    fun startOrResumeAnalysis(projectId: Long) {
        if (analysisJob?.isActive == true) return
        _stage.value = AnalysisStageState(
            stepIndex = 1,
            stepTitle = "Preparing pipeline",
            detail = "Checking connectivity & cached chunks",
            isRunning = true
        )
        analysisJob = viewModelScope.launch {
            try {
                container.orchestrator.runAnalysis(projectId) { progress ->
                    _stage.value = progress
                }
            } catch (e: CancellationException) {
                _stage.value = AnalysisStageState(
                    stepIndex = 0,
                    stepTitle = "Cancelled",
                    detail = "Completed chunks remain saved.",
                    isRunning = false
                )
                throw e
            }
        }
    }

    fun cancelAnalysis() {
        analysisJob?.cancel()
        analysisJob = null
    }

    fun createManualClip(projectId: Long, onReady: (Long) -> Unit) {
        viewModelScope.launch {
            val project = repo.getProject(projectId) ?: return@launch
            val clipId = repo.createDefaultManualClip(project)
            onReady(clipId)
        }
    }

    fun duplicateClip(clipId: Long) {
        viewModelScope.launch { repo.duplicateClip(clipId) }
    }

    fun deleteClip(clipId: Long) {
        viewModelScope.launch { repo.deleteClip(clipId) }
    }

    override fun onCleared() {
        analysisJob?.cancel()
        super.onCleared()
    }
}
