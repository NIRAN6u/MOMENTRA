package com.example.ui.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CaptionCueEntity
import com.example.data.local.CaptionPresetEntity
import com.example.data.local.ClipEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.TimelineSegmentEntity
import com.example.data.model.AspectRatioOption
import com.example.data.model.CaptionSource
import com.example.data.model.CaptionStyle
import com.example.data.model.ClipStyleEnvelope
import com.example.data.model.DeviceCapabilities
import com.example.data.model.EditEffectsSpec
import com.example.data.model.ExportProgressState
import com.example.data.model.WordTiming
import com.example.domain.CaptionUtils
import com.example.domain.TimelineEngine
import com.example.domain.TimelineSnapshot
import com.example.domain.UndoRedoStack
import com.example.media.DeviceCapabilityProber
import com.example.media.FrameSampler
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class EditorViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.repository
    private val undoStack = UndoRedoStack<TimelineSnapshot>()

    private val _project = MutableStateFlow<ProjectEntity?>(null)
    val project: StateFlow<ProjectEntity?> = _project.asStateFlow()

    private val _clip = MutableStateFlow<ClipEntity?>(null)
    val clip: StateFlow<ClipEntity?> = _clip.asStateFlow()

    private val _projectClips = MutableStateFlow<List<ClipEntity>>(emptyList())
    val projectClips: StateFlow<List<ClipEntity>> = _projectClips.asStateFlow()

    private val _segments = MutableStateFlow<List<TimelineSegmentEntity>>(emptyList())
    val segments: StateFlow<List<TimelineSegmentEntity>> = _segments.asStateFlow()

    private val _cues = MutableStateFlow<List<CaptionCueEntity>>(emptyList())
    val cues: StateFlow<List<CaptionCueEntity>> = _cues.asStateFlow()

    private val _style = MutableStateFlow(CaptionStyle())
    val style: StateFlow<CaptionStyle> = _style.asStateFlow()

    private val _editEffects = MutableStateFlow(EditEffectsSpec())
    val editEffects: StateFlow<EditEffectsSpec> = _editEffects.asStateFlow()

    private val _filmstrip = MutableStateFlow<List<Bitmap>>(emptyList())
    val filmstrip: StateFlow<List<Bitmap>> = _filmstrip.asStateFlow()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _capabilities = MutableStateFlow(DeviceCapabilityProber.probe(container.appContext))
    val capabilities: StateFlow<DeviceCapabilities> = _capabilities.asStateFlow()

    val presets: StateFlow<List<CaptionPresetEntity>> = repo.presets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exportState: StateFlow<ExportProgressState> = container.exportEngine.exportState

    private var clipObservers: Job? = null
    private var exportJob: Job? = null

    fun loadClip(clipId: Long) {
        clipObservers?.cancel()
        undoStack.clear()
        updateUndoFlags()
        _capabilities.value = DeviceCapabilityProber.probe(container.appContext)

        clipObservers = viewModelScope.launch {
            val loadedClip = repo.getClip(clipId) ?: return@launch
            _clip.value = loadedClip
            val (decodedStyle, decodedEffects) = ClipStyleEnvelope.decode(loadedClip.captionStyleJson)
            _style.value = decodedStyle
            _editEffects.value = decodedEffects

            val loadedProject = repo.getProject(loadedClip.projectId) ?: return@launch
            _project.value = loadedProject

            launch {
                val strip = FrameSampler.extractFilmstrip(
                    context = container.appContext,
                    sourceUriString = loadedProject.sourceUri,
                    startMs = 0L,
                    endMs = loadedProject.durationMs,
                    count = 10
                )
                _filmstrip.value = strip
            }
            launch {
                repo.observeClipsForProject(loadedProject.id).collect { _projectClips.value = it }
            }
            launch {
                repo.observeSegments(clipId).collect { _segments.value = it }
            }
            launch {
                repo.observeCues(clipId).collect { _cues.value = it }
            }
            launch {
                repo.observeClip(clipId).collect { updated ->
                    if (updated != null) _clip.value = updated
                }
            }
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    private fun currentSnapshot(): TimelineSnapshot? {
        val c = _clip.value ?: return null
        return TimelineSnapshot(
            segments = _segments.value,
            aspectRatio = c.targetAspectRatio,
            cropLeft = c.cropLeft,
            cropRight = c.cropRight,
            cropBottom = c.cropBottom,
            cropTop = c.cropTop,
            editEffects = _editEffects.value
        )
    }

    private fun updateUndoFlags() {
        _canUndo.value = undoStack.canUndo
        _canRedo.value = undoStack.canRedo
    }

    private fun commitSnapshot(snap: TimelineSnapshot) {
        val c = _clip.value ?: return
        _editEffects.value = snap.editEffects
        val envelopeJson = ClipStyleEnvelope.encode(_style.value, snap.editEffects)
        viewModelScope.launch {
            repo.replaceSegments(c.id, snap.segments)
            repo.updateClip(
                c.copy(
                    targetAspectRatio = snap.aspectRatio,
                    cropLeft = snap.cropLeft,
                    cropRight = snap.cropRight,
                    cropBottom = snap.cropBottom,
                    cropTop = snap.cropTop,
                    captionStyleJson = envelopeJson
                )
            )
        }
    }

    fun undo() {
        val current = currentSnapshot() ?: return
        val prev = undoStack.undo(current) ?: return
        updateUndoFlags()
        commitSnapshot(prev)
    }

    fun redo() {
        val current = currentSnapshot() ?: return
        val next = undoStack.redo(current) ?: return
        updateUndoFlags()
        commitSnapshot(next)
    }

    fun renameClip(newTitle: String) {
        val c = _clip.value ?: return
        if (newTitle.isBlank()) return
        viewModelScope.launch {
            repo.updateClip(c.copy(title = newTitle.trim()))
        }
    }

    // Timeline editing actions
    fun trimSegment(index: Int, newStartMs: Long, newEndMs: Long) {
        val proj = _project.value ?: return
        val c = _clip.value ?: return
        val oldSeg = _segments.value.getOrNull(index) ?: return
        val prev = currentSnapshot() ?: return
        val updated = TimelineEngine.trimSegment(_segments.value, index, newStartMs, newEndMs, proj.durationMs)
        if (updated == _segments.value) return
        val virtualOffset = _segments.value.take(index).sumOf { (it.sourceEndMs - it.sourceStartMs).coerceAtLeast(0L) }
        val newSeg = updated[index]
        val remappedCues = CaptionUtils.remapCuesAfterTrim(
            cues = _cues.value,
            virtualOffsetMs = virtualOffset,
            oldStartMs = oldSeg.sourceStartMs,
            oldEndMs = oldSeg.sourceEndMs,
            newStartMs = newSeg.sourceStartMs,
            newEndMs = newSeg.sourceEndMs
        )
        undoStack.pushState(prev)
        updateUndoFlags()
        _segments.value = updated
        _cues.value = remappedCues
        viewModelScope.launch {
            repo.replaceSegments(c.id, updated)
            repo.replaceCues(c.id, remappedCues)
        }
    }

    fun splitAtVirtualPosition(virtualMs: Long) {
        val c = _clip.value ?: return
        val prev = currentSnapshot() ?: return
        val updated = TimelineEngine.splitAtVirtualPosition(_segments.value, virtualMs)
        if (updated == null) {
            _toastMessage.value = "Move playhead at least 0.5s inside a segment to split."
            return
        }
        undoStack.pushState(prev)
        updateUndoFlags()
        _segments.value = updated
        viewModelScope.launch { repo.replaceSegments(c.id, updated) }
        _toastMessage.value = "Segment split."
    }

    fun deleteSegment(index: Int) {
        val c = _clip.value ?: return
        if (_segments.value.size <= 1) {
            _toastMessage.value = "At least one segment must remain."
            return
        }
        val removed = _segments.value.getOrNull(index) ?: return
        val removedOffset = _segments.value.take(index).sumOf { (it.sourceEndMs - it.sourceStartMs).coerceAtLeast(0L) }
        val removedDuration = (removed.sourceEndMs - removed.sourceStartMs).coerceAtLeast(0L)
        val prev = currentSnapshot() ?: return
        val updated = TimelineEngine.deleteSegment(_segments.value, index)
        val remappedCues = CaptionUtils.remapCuesAfterDeleteSegment(_cues.value, removedOffset, removedDuration)
        undoStack.pushState(prev)
        updateUndoFlags()
        _segments.value = updated
        _cues.value = remappedCues
        viewModelScope.launch {
            repo.replaceSegments(c.id, updated)
            repo.replaceCues(c.id, remappedCues)
        }
    }

    fun moveSegment(fromIndex: Int, toIndex: Int) {
        val c = _clip.value ?: return
        val prev = currentSnapshot() ?: return
        val updated = TimelineEngine.moveSegment(_segments.value, fromIndex, toIndex)
        if (updated == _segments.value) return
        undoStack.pushState(prev)
        updateUndoFlags()
        _segments.value = updated
        viewModelScope.launch { repo.replaceSegments(c.id, updated) }
    }

    fun appendSegmentFromSource(startMs: Long, endMs: Long) {
        val proj = _project.value ?: return
        val c = _clip.value ?: return
        val prev = currentSnapshot() ?: return
        val safeStart = startMs.coerceIn(0L, (proj.durationMs - 1000L).coerceAtLeast(0L))
        val safeEnd = endMs.coerceIn(safeStart + 1000L, proj.durationMs.coerceAtLeast(safeStart + 1000L))
        val updated = _segments.value + TimelineSegmentEntity(
            clipId = c.id,
            orderIndex = _segments.value.size,
            sourceStartMs = safeStart,
            sourceEndMs = safeEnd
        )
        undoStack.pushState(prev)
        updateUndoFlags()
        _segments.value = updated
        viewModelScope.launch { repo.replaceSegments(c.id, updated) }
        _toastMessage.value = "Added segment to timeline."
    }

    // Crop & Aspect ratio
    fun updateAspectAndCrop(ratio: AspectRatioOption, panX: Float = 0f, panY: Float = 0f, zoom: Float = 1f) {
        val proj = _project.value ?: return
        val c = _clip.value ?: return
        val prev = currentSnapshot() ?: return
        val bounds = TimelineEngine.computeAspectCrop(proj.width, proj.height, ratio, panX, panY, zoom)
        undoStack.pushState(prev)
        updateUndoFlags()
        val updatedClip = c.copy(
            targetAspectRatio = ratio.label,
            cropLeft = bounds.left,
            cropRight = bounds.right,
            cropBottom = bounds.bottom,
            cropTop = bounds.top
        )
        _clip.value = updatedClip
        viewModelScope.launch { repo.updateClip(updatedClip) }
    }

    // Hybrid Captions CRUD
    fun addManualCue(text: String, atVirtualMs: Long) {
        val c = _clip.value ?: return
        val clean = text.trim()
        if (clean.isBlank()) return
        val clipDur = TimelineEngine.totalDurationMs(_segments.value).coerceAtLeast(3000L)
        val start = atVirtualMs.coerceIn(0L, (clipDur - 1500L).coerceAtLeast(0L))
        val end = (start + 2500L).coerceAtMost(clipDur).coerceAtLeast(start + 400L)
        val words = CaptionUtils.generateWordTimings(clean, start, end)
        viewModelScope.launch {
            repo.insertCue(
                CaptionCueEntity(
                    clipId = c.id,
                    orderIndex = _cues.value.size,
                    startMs = start,
                    endMs = end,
                    fullText = clean,
                    wordsJson = WordTiming.listToJson(words),
                    source = CaptionSource.MANUAL.name
                )
            )
        }
    }

    fun updateCueTextAndTiming(cue: CaptionCueEntity, newText: String, newStartMs: Long, newEndMs: Long) {
        val clean = newText.trim()
        if (clean.isBlank()) return
        val clipDur = TimelineEngine.totalDurationMs(_segments.value).coerceAtLeast(newStartMs + 500L)
        val safeStart = newStartMs.coerceIn(0L, clipDur - 250L)
        val safeEnd = newEndMs.coerceIn(safeStart + 250L, clipDur)
        val words = CaptionUtils.generateWordTimings(clean, safeStart, safeEnd)
        viewModelScope.launch {
            repo.updateCue(
                cue.copy(
                    fullText = clean,
                    startMs = safeStart,
                    endMs = safeEnd,
                    wordsJson = WordTiming.listToJson(words),
                    source = CaptionSource.MANUAL.name
                )
            )
        }
    }

    fun nudgeCue(cue: CaptionCueEntity, deltaMs: Long) {
        val clipDur = TimelineEngine.totalDurationMs(_segments.value).coerceAtLeast(cue.endMs)
        val nudged = CaptionUtils.nudgeCue(cue, deltaMs, clipDur)
        viewModelScope.launch { repo.updateCue(nudged) }
    }

    fun splitCue(cue: CaptionCueEntity) {
        val c = _clip.value ?: return
        val pair = CaptionUtils.splitCue(cue) ?: run {
            _toastMessage.value = "Need at least 2 words and 0.5s duration to split."
            return
        }
        val replaced = buildList {
            _cues.value.forEach { existing ->
                if (existing.id == cue.id) {
                    add(pair.first)
                    add(pair.second)
                } else add(existing)
            }
        }
        viewModelScope.launch { repo.replaceCues(c.id, replaced) }
    }

    fun mergeCueWithNext(cue: CaptionCueEntity) {
        val c = _clip.value ?: return
        val sorted = _cues.value.sortedBy { it.startMs }
        val idx = sorted.indexOfFirst { it.id == cue.id }
        if (idx < 0 || idx >= sorted.lastIndex) return
        val merged = CaptionUtils.mergeCues(sorted[idx], sorted[idx + 1])
        val replaced = buildList {
            sorted.forEachIndexed { i, item ->
                when (i) {
                    idx -> add(merged)
                    idx + 1 -> Unit
                    else -> add(item)
                }
            }
        }
        viewModelScope.launch { repo.replaceCues(c.id, replaced) }
    }

    fun deleteCue(cueId: Long) {
        viewModelScope.launch { repo.deleteCue(cueId) }
    }

    fun buildSrtText(): String = CaptionUtils.formatSrt(_cues.value)

    // Caption styling
    fun updateStyle(newStyle: CaptionStyle) {
        _style.value = newStyle
        val c = _clip.value ?: return
        val envelope = ClipStyleEnvelope.encode(newStyle, _editEffects.value)
        viewModelScope.launch {
            repo.updateClip(c.copy(captionStyleJson = envelope))
        }
    }

    // Video transitions & color filter effects
    fun updateEditEffects(newEffects: EditEffectsSpec) {
        val c = _clip.value ?: return
        val prev = currentSnapshot()
        if (prev != null && prev.editEffects != newEffects) {
            undoStack.pushState(prev)
            updateUndoFlags()
        }
        _editEffects.value = newEffects
        val envelope = ClipStyleEnvelope.encode(_style.value, newEffects)
        viewModelScope.launch {
            repo.updateClip(c.copy(captionStyleJson = envelope))
        }
    }

    // Export actions
    fun resetExportState() = container.exportEngine.resetState()

    fun startExport(target1080p: Boolean, burnInCaptions: Boolean) {
        val proj = _project.value ?: return
        val c = _clip.value ?: return
        val segs = _segments.value
        if (segs.isEmpty()) return
        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            container.exportEngine.exportClip(
                project = proj,
                clip = c,
                segments = segs,
                cues = _cues.value,
                style = _style.value,
                editEffects = _editEffects.value,
                target1080p = target1080p,
                burnInCaptions = burnInCaptions
            )
        }
    }

    fun cancelExport() {
        container.exportEngine.cancelExport()
        exportJob?.cancel()
    }

    override fun onCleared() {
        _filmstrip.value.forEach { if (!it.isRecycled) it.recycle() }
        super.onCleared()
    }
}
