package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val sourceUri: String,
    val displayName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val rotation: Int = 0,
    val fps: Float = 30f,
    val fileSizeBytes: Long = 0L,
    val audioSampleRate: Int = 44100,
    val hasAudio: Boolean = true,
    val isHdrWarning: Boolean = false,
    val thumbnailCachePath: String? = null,
    val waveformCsv: String = "",
    val storyPreference: String = "BOTH",
    val targetAspectRatio: String = "9:16",
    val analysisStatus: String = "NONE",
    val analysisError: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "media_chunks",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class MediaChunkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long,
    val chunkIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val audioCachePath: String?,
    val status: String = "PENDING",
    val rawAiSummary: String? = null,
    val attemptCount: Int = 0
)

@Entity(
    tableName = "clips",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class ClipEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long,
    val title: String,
    val storyType: String = "MANUAL",
    val hookLine: String = "",
    val hookScore: Int = 0,
    val reasoning: String = "",
    val targetAspectRatio: String = "9:16",
    val cropLeft: Float = -1f,
    val cropRight: Float = 1f,
    val cropBottom: Float = -1f,
    val cropTop: Float = 1f,
    val captionStyleJson: String = "",
    val isAiGenerated: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "timeline_segments",
    foreignKeys = [
        ForeignKey(
            entity = ClipEntity::class,
            parentColumns = ["id"],
            childColumns = ["clipId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("clipId")]
)
data class TimelineSegmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val clipId: Long,
    val orderIndex: Int,
    val sourceStartMs: Long,
    val sourceEndMs: Long,
    val speedMultiplier: Float = 1f,
    val volume: Float = 1f
)

@Entity(
    tableName = "caption_cues",
    foreignKeys = [
        ForeignKey(
            entity = ClipEntity::class,
            parentColumns = ["id"],
            childColumns = ["clipId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("clipId")]
)
data class CaptionCueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val clipId: Long,
    val orderIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val fullText: String,
    val wordsJson: String? = null,
    val source: String = "MANUAL",
    val styleOverrideJson: String? = null
)

@Entity(tableName = "caption_presets")
data class CaptionPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val styleJson: String,
    val isBuiltIn: Boolean = true
)

@Entity(
    tableName = "exports",
    foreignKeys = [
        ForeignKey(
            entity = ClipEntity::class,
            parentColumns = ["id"],
            childColumns = ["clipId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("clipId")]
)
data class ExportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val clipId: Long?,
    val projectTitle: String,
    val clipTitle: String,
    val mediaStoreUri: String?,
    val resolutionLabel: String,
    val fps: Int,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val captionsBurnedIn: Boolean,
    val status: String,
    val errorMessage: String? = null,
    val exportedAt: Long = System.currentTimeMillis()
)
