package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MomentraDao {
    // Projects
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id")
    fun observeProject(id: Long): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun getProjectById(id: Long): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity): Long

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Query("UPDATE projects SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun renameProject(id: Long, title: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE projects SET analysisStatus = :status, analysisError = :error, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateProjectAnalysisStatus(
        id: Long,
        status: String,
        error: String? = null,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProjectById(id: Long)

    // Media Chunks (resumable pipeline)
    @Query("SELECT * FROM media_chunks WHERE projectId = :projectId ORDER BY chunkIndex ASC")
    fun observeChunksForProject(projectId: Long): Flow<List<MediaChunkEntity>>

    @Query("SELECT * FROM media_chunks WHERE projectId = :projectId ORDER BY chunkIndex ASC")
    suspend fun getChunksForProject(projectId: Long): List<MediaChunkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChunks(chunks: List<MediaChunkEntity>)

    @Update
    suspend fun updateChunk(chunk: MediaChunkEntity)

    @Query("DELETE FROM media_chunks WHERE projectId = :projectId")
    suspend fun deleteChunksForProject(projectId: Long)

    // Clips
    @Query("SELECT * FROM clips WHERE projectId = :projectId ORDER BY hookScore DESC, createdAt DESC")
    fun observeClipsForProject(projectId: Long): Flow<List<ClipEntity>>

    @Query("SELECT * FROM clips WHERE projectId = :projectId ORDER BY hookScore DESC, createdAt DESC")
    suspend fun getClipsForProject(projectId: Long): List<ClipEntity>

    @Query("SELECT * FROM clips ORDER BY updatedAt DESC")
    fun observeAllClips(): Flow<List<ClipEntity>>

    @Query("SELECT * FROM clips WHERE id = :clipId")
    fun observeClip(clipId: Long): Flow<ClipEntity?>

    @Query("SELECT * FROM clips WHERE id = :clipId")
    suspend fun getClipById(clipId: Long): ClipEntity?

    @Query("SELECT COUNT(*) FROM clips")
    fun observeTotalClipCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM clips WHERE projectId = :projectId")
    fun observeClipCountForProject(projectId: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClip(clip: ClipEntity): Long

    @Update
    suspend fun updateClip(clip: ClipEntity)

    @Query("DELETE FROM clips WHERE id = :clipId")
    suspend fun deleteClipById(clipId: Long)

    // Timeline Segments
    @Query("SELECT * FROM timeline_segments WHERE clipId = :clipId ORDER BY orderIndex ASC")
    fun observeSegmentsForClip(clipId: Long): Flow<List<TimelineSegmentEntity>>

    @Query("SELECT * FROM timeline_segments WHERE clipId = :clipId ORDER BY orderIndex ASC")
    suspend fun getSegmentsForClip(clipId: Long): List<TimelineSegmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSegments(segments: List<TimelineSegmentEntity>)

    @Query("DELETE FROM timeline_segments WHERE clipId = :clipId")
    suspend fun deleteSegmentsForClip(clipId: Long)

    @Transaction
    suspend fun replaceSegmentsForClip(clipId: Long, segments: List<TimelineSegmentEntity>) {
        deleteSegmentsForClip(clipId)
        insertSegments(segments.mapIndexed { idx, seg -> seg.copy(id = 0L, clipId = clipId, orderIndex = idx) })
    }

    // Caption Cues
    @Query("SELECT * FROM caption_cues WHERE clipId = :clipId ORDER BY startMs ASC, orderIndex ASC")
    fun observeCuesForClip(clipId: Long): Flow<List<CaptionCueEntity>>

    @Query("SELECT * FROM caption_cues WHERE clipId = :clipId ORDER BY startMs ASC, orderIndex ASC")
    suspend fun getCuesForClip(clipId: Long): List<CaptionCueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCue(cue: CaptionCueEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCues(cues: List<CaptionCueEntity>)

    @Update
    suspend fun updateCue(cue: CaptionCueEntity)

    @Query("DELETE FROM caption_cues WHERE id = :id")
    suspend fun deleteCueById(id: Long)

    @Query("DELETE FROM caption_cues WHERE clipId = :clipId")
    suspend fun deleteCuesForClip(clipId: Long)

    @Transaction
    suspend fun replaceCuesForClip(clipId: Long, cues: List<CaptionCueEntity>) {
        deleteCuesForClip(clipId)
        insertCues(cues.mapIndexed { idx, cue -> cue.copy(id = 0L, clipId = clipId, orderIndex = idx) })
    }

    // Caption Presets
    @Query("SELECT * FROM caption_presets ORDER BY isBuiltIn DESC, id ASC")
    fun observePresets(): Flow<List<CaptionPresetEntity>>

    @Query("SELECT COUNT(*) FROM caption_presets")
    suspend fun getPresetCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPresets(presets: List<CaptionPresetEntity>)

    // Exports
    @Query("SELECT * FROM exports ORDER BY exportedAt DESC")
    fun observeAllExports(): Flow<List<ExportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExport(export: ExportEntity): Long

    @Query("DELETE FROM exports WHERE id = :id")
    suspend fun deleteExportById(id: Long)
}
