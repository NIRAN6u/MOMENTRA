package com.example.media

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.Crop
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbFilter
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.data.local.CaptionCueEntity
import com.example.data.local.ClipEntity
import com.example.data.local.ExportEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.TimelineSegmentEntity
import com.example.data.model.AspectRatioOption
import com.example.data.model.CaptionStyle
import com.example.data.model.EditEffectsSpec
import com.example.data.model.ExportProgressState
import com.example.data.model.ExportStatus
import com.example.data.model.VideoFilterPreset
import com.example.data.repository.MomentraRepository
import com.example.domain.TimelineEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import kotlin.coroutines.resume

private const val TAG = "Media3Export"

@OptIn(UnstableApi::class)
class Media3ExportEngine(
    private val context: Context,
    private val repository: MomentraRepository
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeTransformer: Transformer? = null
    private var activeTempFile: File? = null

    private val _exportState = MutableStateFlow(ExportProgressState())
    val exportState: StateFlow<ExportProgressState> = _exportState.asStateFlow()

    fun resetState() {
        _exportState.value = ExportProgressState()
    }

    fun cancelExport() {
        mainHandler.post {
            runCatching { activeTransformer?.cancel() }
            activeTransformer = null
        }
        activeTempFile?.let { runCatching { it.delete() } }
        activeTempFile = null
        _exportState.value = ExportProgressState(
            isExporting = false,
            cancelled = true,
            statusLabel = "Export cancelled"
        )
    }

    suspend fun exportClip(
        project: ProjectEntity,
        clip: ClipEntity,
        segments: List<TimelineSegmentEntity>,
        cues: List<CaptionCueEntity>,
        style: CaptionStyle,
        editEffects: EditEffectsSpec = EditEffectsSpec(),
        target1080p: Boolean,
        burnInCaptions: Boolean
    ): Result<Uri> {
        val ratio = AspectRatioOption.fromLabel(clip.targetAspectRatio)
        val outWidth = if (target1080p) ratio.width1080 else ratio.width720
        val outHeight = if (target1080p) ratio.height1080 else ratio.height720
        val resLabel = if (target1080p) "1080p (${outWidth}×${outHeight})" else "720p (${outWidth}×${outHeight})"
        val totalDurationMs = TimelineEngine.totalDurationMs(segments)

        val tempDir = File(context.cacheDir, "exports_tmp").apply { mkdirs() }
        val safeName = clip.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "moment" }
        val tempFile = File(tempDir, "MOMENTRA_${safeName}_${System.currentTimeMillis()}.mp4")
        activeTempFile = tempFile

        ExportForegroundService.onCancelRequested = { cancelExport() }
        ExportForegroundService.startOrUpdate(context, "Preparing $resLabel export…", 1)

        _exportState.value = ExportProgressState(
            isExporting = true,
            progressPercent = 1,
            statusLabel = "Preparing $resLabel pipeline…",
            thermalWarning = DeviceCapabilityProber.getThermalWarning(context)
        )

        val sortedSegments = segments.sortedBy { it.orderIndex }
        val segmentBoundariesMs = buildList {
            var acc = 0L
            for (i in 0 until sortedSegments.lastIndex) {
                acc += (sortedSegments[i].sourceEndMs - sortedSegments[i].sourceStartMs).coerceAtLeast(0L)
                add(acc)
            }
        }

        val videoEffects = buildList<Effect> {
            add(
                Crop(
                    clip.cropLeft.coerceIn(-1f, 0.8f),
                    clip.cropRight.coerceIn(-0.8f, 1f),
                    clip.cropBottom.coerceIn(-1f, 0.8f),
                    clip.cropTop.coerceIn(-1f, 1f)
                )
            )
            add(Presentation.createForWidthAndHeight(outWidth, outHeight, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP))

            when (editEffects.filterPreset) {
                VideoFilterPreset.ORIGINAL -> Unit
                VideoFilterPreset.CINEMA_WARM -> {
                    add(HslAdjustment.Builder().adjustHue(-6f).adjustSaturation(14f).build())
                    add(Contrast(0.10f))
                }
                VideoFilterPreset.CRISP_CONTRAST -> {
                    add(Contrast(0.24f))
                    add(HslAdjustment.Builder().adjustSaturation(8f).build())
                }
                VideoFilterPreset.MUTED_MATTE -> {
                    add(HslAdjustment.Builder().adjustSaturation(-32f).build())
                    add(Contrast(-0.08f))
                }
                VideoFilterPreset.NOIR_BW -> {
                    add(RgbFilter.createGrayscaleFilter())
                    add(Contrast(0.16f))
                }
            }

            if (kotlin.math.abs(editEffects.contrast) > 0.02f) {
                add(Contrast(editEffects.contrast.coerceIn(-0.5f, 0.5f)))
            }
            if (kotlin.math.abs(editEffects.saturation) > 0.02f) {
                add(HslAdjustment.Builder().adjustSaturation((editEffects.saturation * 100f).coerceIn(-100f, 50f)).build())
            }

            val overlays = buildList<androidx.media3.effect.TextureOverlay> {
                if (burnInCaptions && cues.isNotEmpty()) {
                    add(CaptionBitmapOverlay(context, cues, style, outWidth, outHeight))
                }
                if (editEffects.fadeInMs > 0 || editEffects.fadeOutMs > 0 || editEffects.dipToBlack) {
                    add(FadeBitmapOverlay(totalDurationMs, segmentBoundariesMs, editEffects, outWidth, outHeight))
                }
            }
            if (overlays.isNotEmpty()) {
                add(OverlayEffect(overlays))
            }
        }

        val sourceUri = Uri.parse(project.sourceUri)
        val editedItems = segments.sortedBy { it.orderIndex }.map { seg ->
            val clippedMediaItem = MediaItem.Builder()
                .setUri(sourceUri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(seg.sourceStartMs.coerceAtLeast(0L))
                        .setEndPositionMs(seg.sourceEndMs.coerceAtLeast(seg.sourceStartMs + 500L))
                        .build()
                )
                .build()
            EditedMediaItem.Builder(clippedMediaItem)
                .setEffects(Effects(emptyList(), videoEffects))
                .build()
        }

        val sequence = EditedMediaItemSequence.Builder(editedItems).build()
        val composition = Composition.Builder(listOf(sequence)).build()

        val exportResult: Result<Unit> = try {
            runTransformer(composition, tempFile.absolutePath)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            ExportForegroundService.stop(context)
            ExportForegroundService.onCancelRequested = null
        }

        if (_exportState.value.cancelled) {
            runCatching { tempFile.delete() }
            repository.insertExport(
                ExportEntity(
                    clipId = clip.id,
                    projectTitle = project.title,
                    clipTitle = clip.title,
                    mediaStoreUri = null,
                    resolutionLabel = if (target1080p) "1080p" else "720p",
                    fps = 30,
                    durationMs = totalDurationMs,
                    fileSizeBytes = 0L,
                    captionsBurnedIn = burnInCaptions,
                    status = ExportStatus.CANCELLED.name,
                    errorMessage = "Cancelled by user"
                )
            )
            return Result.failure(IllegalStateException("Export cancelled"))
        }

        return exportResult.fold(
            onSuccess = {
                _exportState.value = _exportState.value.copy(
                    progressPercent = 96,
                    statusLabel = "Saving to Movies/MOMENTRA…"
                )
                val saved = writeToMediaStore(tempFile, "MOMENTRA_${safeName}_${System.currentTimeMillis()}.mp4")
                val fileSize = tempFile.length()
                runCatching { tempFile.delete() }
                activeTempFile = null

                saved.onSuccess { mediaUri ->
                    repository.insertExport(
                        ExportEntity(
                            clipId = clip.id,
                            projectTitle = project.title,
                            clipTitle = clip.title,
                            mediaStoreUri = mediaUri.toString(),
                            resolutionLabel = if (target1080p) "1080p" else "720p",
                            fps = 30,
                            durationMs = totalDurationMs,
                            fileSizeBytes = fileSize,
                            captionsBurnedIn = burnInCaptions,
                            status = ExportStatus.COMPLETED.name
                        )
                    )
                    _exportState.value = ExportProgressState(
                        isExporting = false,
                        progressPercent = 100,
                        statusLabel = "Saved to Movies/MOMENTRA",
                        completedMediaStoreUri = mediaUri.toString(),
                        completedFileSize = fileSize
                    )
                }.onFailure { err ->
                    recordFailure(project, clip, totalDurationMs, target1080p, burnInCaptions, err.localizedMessage)
                }
                saved
            },
            onFailure = { err ->
                runCatching { tempFile.delete() }
                activeTempFile = null
                recordFailure(project, clip, totalDurationMs, target1080p, burnInCaptions, err.localizedMessage)
                Result.failure(err)
            }
        )
    }

    private suspend fun recordFailure(
        project: ProjectEntity,
        clip: ClipEntity,
        durationMs: Long,
        target1080p: Boolean,
        burnInCaptions: Boolean,
        message: String?
    ) {
        val safeMsg = message ?: "Video encoder failed on this device. Try 720p export."
        repository.insertExport(
            ExportEntity(
                clipId = clip.id,
                projectTitle = project.title,
                clipTitle = clip.title,
                mediaStoreUri = null,
                resolutionLabel = if (target1080p) "1080p" else "720p",
                fps = 30,
                durationMs = durationMs,
                fileSizeBytes = 0L,
                captionsBurnedIn = burnInCaptions,
                status = ExportStatus.FAILED.name,
                errorMessage = safeMsg
            )
        )
        _exportState.value = ExportProgressState(
            isExporting = false,
            errorMessage = safeMsg,
            statusLabel = "Export failed"
        )
    }

    private suspend fun runTransformer(composition: Composition, outputPath: String): Result<Unit> =
        suspendCancellableCoroutine { cont ->
            val progressHolder = ProgressHolder()
            val listener = object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    activeTransformer = null
                    if (cont.isActive) cont.resume(Result.success(Unit))
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    Log.e(TAG, "Transformer error", exportException)
                    activeTransformer = null
                    if (cont.isActive) cont.resume(Result.failure(exportException))
                }
            }

            mainHandler.post {
                val transformer = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(listener)
                    .build()
                activeTransformer = transformer
                transformer.start(composition, outputPath)

                val pollRunnable = object : Runnable {
                    override fun run() {
                        val current = activeTransformer ?: return
                        val state = current.getProgress(progressHolder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            val pct = progressHolder.progress.coerceIn(1, 95)
                            _exportState.value = _exportState.value.copy(
                                progressPercent = pct,
                                statusLabel = "Encoding video • $pct%",
                                thermalWarning = DeviceCapabilityProber.getThermalWarning(context)
                            )
                            ExportForegroundService.startOrUpdate(context, "Encoding video • $pct%", pct)
                        }
                        if (cont.isActive && activeTransformer != null) {
                            mainHandler.postDelayed(this, 350L)
                        }
                    }
                }
                mainHandler.postDelayed(pollRunnable, 350L)
            }

            cont.invokeOnCancellation {
                mainHandler.post {
                    runCatching { activeTransformer?.cancel() }
                    activeTransformer = null
                }
            }
        }

    private suspend fun writeToMediaStore(sourceFile: File, displayName: String): Result<Uri> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/MOMENTRA")
                        put(MediaStore.Video.Media.IS_PENDING, 1)
                    }
                }
                val itemUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Could not create MediaStore gallery entry.")

                resolver.openOutputStream(itemUri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                } ?: throw IllegalStateException("Could not open MediaStore output stream.")

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val done = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                    resolver.update(itemUri, done, null, null)
                }
                // Brief settle delay for gallery indexing
                delay(150L)
                itemUri
            }
        }
}
