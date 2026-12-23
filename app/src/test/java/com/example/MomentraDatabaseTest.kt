package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CaptionCueEntity
import com.example.data.local.ClipEntity
import com.example.data.local.ExportEntity
import com.example.data.local.MomentraDatabase
import com.example.data.local.ProjectEntity
import com.example.data.local.TimelineSegmentEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Pinned for Robolectric 4.16.1
class MomentraDatabaseTest {
    private lateinit var db: MomentraDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MomentraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `deleting project cascades clips segments and cues while export history survives`() = runBlocking {
        val dao = db.momentraDao()
        val projectId = dao.insertProject(
            ProjectEntity(
                title = "Studio Test",
                sourceUri = "content://test/video.mp4",
                displayName = "video.mp4",
                durationMs = 30_000L,
                width = 1080,
                height = 1920
            )
        )
        val clipId = dao.insertClip(ClipEntity(projectId = projectId, title = "Hook Cut"))
        dao.insertSegments(listOf(TimelineSegmentEntity(clipId = clipId, orderIndex = 0, sourceStartMs = 0L, sourceEndMs = 15_000L)))
        dao.insertCue(CaptionCueEntity(clipId = clipId, orderIndex = 0, startMs = 0L, endMs = 2000L, fullText = "Hook line"))
        dao.insertExport(
            ExportEntity(
                clipId = clipId,
                projectTitle = "Studio Test",
                clipTitle = "Hook Cut",
                mediaStoreUri = "content://media/video/1",
                resolutionLabel = "1080p",
                fps = 30,
                durationMs = 15_000L,
                fileSizeBytes = 4_000_000L,
                captionsBurnedIn = true,
                status = "COMPLETED"
            )
        )

        dao.deleteProjectById(projectId)

        assertTrue(dao.getClipsForProject(projectId).isEmpty())
        assertTrue(dao.getSegmentsForClip(clipId).isEmpty())
        assertTrue(dao.getCuesForClip(clipId).isEmpty())

        val exports = dao.observeAllExports().first()
        assertEquals(1, exports.size)
        assertNull(exports.first().clipId)
    }
}
