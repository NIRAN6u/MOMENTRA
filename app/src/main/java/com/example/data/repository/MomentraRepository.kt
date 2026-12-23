package com.example.data.repository

import com.example.data.local.CaptionCueEntity
import com.example.data.local.CaptionPresetEntity
import com.example.data.local.ClipEntity
import com.example.data.local.ExportEntity
import com.example.data.local.MediaChunkEntity
import com.example.data.local.MomentraDao
import com.example.data.local.ProjectEntity
import com.example.data.local.TimelineSegmentEntity
import com.example.data.model.CaptionAnimation
import com.example.data.model.CaptionFontOption
import com.example.data.model.CaptionStyle
import com.example.data.model.StoryType
import kotlinx.coroutines.flow.Flow

object BuiltInPresets {
    val all: List<CaptionStyle> = listOf(
        CaptionStyle(
            presetName = "Kinetic Pop",
            fontKey = CaptionFontOption.SANS.key,
            fontSizeSp = 24f,
            textColorHex = "#F5F5F7",
            highlightColorHex = "#FF6B61",
            strokeColorHex = "#090A0D",
            strokeWidthDp = 3f,
            boxColorHex = "#090A0D",
            boxAlpha = 0.60f,
            animation = CaptionAnimation.POP,
            verticalPositionFraction = 0.78f,
            uppercase = false
        ),
        CaptionStyle(
            presetName = "Editorial Serif",
            fontKey = CaptionFontOption.SERIF.key,
            fontSizeSp = 27f,
            textColorHex = "#F5F5F7",
            highlightColorHex = "#FF887F",
            strokeColorHex = "#090A0D",
            strokeWidthDp = 1.5f,
            boxColorHex = "#090A0D",
            boxAlpha = 0.38f,
            animation = CaptionAnimation.FADE,
            verticalPositionFraction = 0.80f,
            uppercase = false
        ),
        CaptionStyle(
            presetName = "Signal Coral",
            fontKey = CaptionFontOption.SANS.key,
            fontSizeSp = 25f,
            textColorHex = "#E4E6EB",
            highlightColorHex = "#FF6B61",
            strokeColorHex = "#090A0D",
            strokeWidthDp = 3.5f,
            boxColorHex = "#171A21",
            boxAlpha = 0.72f,
            animation = CaptionAnimation.KARAOKE_GLOW,
            verticalPositionFraction = 0.76f,
            uppercase = false
        ),
        CaptionStyle(
            presetName = "Minimal Film",
            fontKey = CaptionFontOption.MONO.key,
            fontSizeSp = 19f,
            textColorHex = "#F5F5F7",
            highlightColorHex = "#34D399",
            strokeColorHex = "#090A0D",
            strokeWidthDp = 1f,
            boxColorHex = "#090A0D",
            boxAlpha = 0.45f,
            animation = CaptionAnimation.SLIDE_UP,
            verticalPositionFraction = 0.84f,
            uppercase = false
        ),
        CaptionStyle(
            presetName = "Bold Impact",
            fontKey = CaptionFontOption.DISPLAY.key,
            fontSizeSp = 29f,
            textColorHex = "#FFFFFF",
            highlightColorHex = "#FF6B61",
            strokeColorHex = "#090A0D",
            strokeWidthDp = 4.5f,
            boxColorHex = "#090A0D",
            boxAlpha = 0.0f,
            animation = CaptionAnimation.POP,
            verticalPositionFraction = 0.72f,
            uppercase = true
        )
    )
}

class MomentraRepository(private val dao: MomentraDao) {
    val projects: Flow<List<ProjectEntity>> = dao.observeAllProjects()
    val allClips: Flow<List<ClipEntity>> = dao.observeAllClips()
    val exports: Flow<List<ExportEntity>> = dao.observeAllExports()
    val presets: Flow<List<CaptionPresetEntity>> = dao.observePresets()
    val totalClipCount: Flow<Int> = dao.observeTotalClipCount()

    suspend fun ensureSeededPresets() {
        if (dao.getPresetCount() == 0) {
            dao.insertPresets(
                BuiltInPresets.all.map { style ->
                    CaptionPresetEntity(
                        name = style.presetName,
                        styleJson = style.toJson(),
                        isBuiltIn = true
                    )
                }
            )
        }
    }

    fun observeProject(id: Long): Flow<ProjectEntity?> = dao.observeProject(id)
    suspend fun getProject(id: Long): ProjectEntity? = dao.getProjectById(id)
    suspend fun insertProject(project: ProjectEntity): Long = dao.insertProject(project)
    suspend fun updateProject(project: ProjectEntity) = dao.updateProject(project)
    suspend fun renameProject(id: Long, title: String) = dao.renameProject(id, title)
    suspend fun updateAnalysisStatus(id: Long, status: String, error: String? = null) =
        dao.updateProjectAnalysisStatus(id, status, error)
    suspend fun deleteProject(id: Long) = dao.deleteProjectById(id)

    fun observeChunks(projectId: Long): Flow<List<MediaChunkEntity>> =
        dao.observeChunksForProject(projectId)
    suspend fun getChunks(projectId: Long): List<MediaChunkEntity> =
        dao.getChunksForProject(projectId)
    suspend fun replaceChunks(projectId: Long, chunks: List<MediaChunkEntity>) {
        dao.deleteChunksForProject(projectId)
        dao.insertChunks(chunks)
    }
    suspend fun updateChunk(chunk: MediaChunkEntity) = dao.updateChunk(chunk)

    fun observeClipsForProject(projectId: Long): Flow<List<ClipEntity>> =
        dao.observeClipsForProject(projectId)
    fun observeClip(clipId: Long): Flow<ClipEntity?> = dao.observeClip(clipId)
    suspend fun getClip(clipId: Long): ClipEntity? = dao.getClipById(clipId)
    suspend fun getClipsForProject(projectId: Long): List<ClipEntity> =
        dao.getClipsForProject(projectId)
    suspend fun insertClip(clip: ClipEntity): Long = dao.insertClip(clip)
    suspend fun updateClip(clip: ClipEntity) = dao.updateClip(clip.copy(updatedAt = System.currentTimeMillis()))
    suspend fun deleteClip(clipId: Long) = dao.deleteClipById(clipId)

    suspend fun createDefaultManualClip(project: ProjectEntity): Long {
        val defaultStyle = BuiltInPresets.all.first()
        val clipId = dao.insertClip(
            ClipEntity(
                projectId = project.id,
                title = "${project.title} — Full Cut",
                storyType = StoryType.MANUAL.name,
                hookLine = "Manual studio edit ready for trimming & captions",
                hookScore = 0,
                reasoning = "Created locally without AI analysis.",
                targetAspectRatio = project.targetAspectRatio,
                captionStyleJson = defaultStyle.toJson(),
                isAiGenerated = false
            )
        )
        dao.replaceSegmentsForClip(
            clipId,
            listOf(
                TimelineSegmentEntity(
                    clipId = clipId,
                    orderIndex = 0,
                    sourceStartMs = 0L,
                    sourceEndMs = project.durationMs.coerceAtLeast(1000L)
                )
            )
        )
        return clipId
    }

    suspend fun duplicateClip(clipId: Long): Long? {
        val original = dao.getClipById(clipId) ?: return null
        val segments = dao.getSegmentsForClip(clipId)
        val cues = dao.getCuesForClip(clipId)
        val newId = dao.insertClip(
            original.copy(
                id = 0L,
                title = "${original.title} (Copy)",
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )
        dao.replaceSegmentsForClip(newId, segments)
        dao.replaceCuesForClip(newId, cues)
        return newId
    }

    fun observeSegments(clipId: Long): Flow<List<TimelineSegmentEntity>> =
        dao.observeSegmentsForClip(clipId)
    suspend fun getSegments(clipId: Long): List<TimelineSegmentEntity> =
        dao.getSegmentsForClip(clipId)
    suspend fun replaceSegments(clipId: Long, segments: List<TimelineSegmentEntity>) =
        dao.replaceSegmentsForClip(clipId, segments)

    fun observeCues(clipId: Long): Flow<List<CaptionCueEntity>> = dao.observeCuesForClip(clipId)
    suspend fun getCues(clipId: Long): List<CaptionCueEntity> = dao.getCuesForClip(clipId)
    suspend fun insertCue(cue: CaptionCueEntity): Long = dao.insertCue(cue)
    suspend fun updateCue(cue: CaptionCueEntity) = dao.updateCue(cue)
    suspend fun deleteCue(id: Long) = dao.deleteCueById(id)
    suspend fun replaceCues(clipId: Long, cues: List<CaptionCueEntity>) =
        dao.replaceCuesForClip(clipId, cues)

    suspend fun insertExport(export: ExportEntity): Long = dao.insertExport(export)
    suspend fun deleteExport(id: Long) = dao.deleteExportById(id)
}
