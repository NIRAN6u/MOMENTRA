package com.example.media

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.OpenableColumns
import android.util.Log
import com.example.data.local.MediaChunkEntity
import com.example.data.local.ProjectEntity
import com.example.data.model.ChunkStatus
import com.example.data.model.DeviceCapabilities
import com.example.data.model.VideoProbeResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.min

private const val TAG = "MediaPipeline"
const val MAX_SOURCE_DURATION_MS = 10 * 60 * 1000L // 10 minutes
const val MIN_REQUIRED_CACHE_BYTES = 200L * 1024L * 1024L // 200 MB safety buffer
const val CHUNK_DURATION_MS = 150_000L // 2.5 min chunks -> 4 chunks for 10 min

object DeviceCapabilityProber {
    fun probe(context: Context): DeviceCapabilities {
        var supports1080p = false
        var supports720p = false
        var bestEncoder = "Default Hardware"
        var maxW = 1280
        var maxH = 720

        try {
            val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            for (info in codecList.codecInfos) {
                if (!info.isEncoder) continue
                val avcType = info.supportedTypes.firstOrNull { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) }
                    ?: continue
                val caps = info.getCapabilitiesForType(avcType).videoCapabilities ?: continue
                if (caps.isSizeSupported(1920, 1080) || caps.isSizeSupported(1080, 1920)) {
                    supports1080p = true
                    bestEncoder = info.name
                    maxW = maxOf(maxW, caps.supportedWidths.upper)
                    maxH = maxOf(maxH, caps.supportedHeights.upper)
                }
                if (caps.isSizeSupported(1280, 720) || caps.isSizeSupported(720, 1280)) {
                    supports720p = true
                    if (!supports1080p) bestEncoder = info.name
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Encoder probe failed", e)
            supports720p = true
        }

        val am = context.getSystemService(ActivityManager::class.java)
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val availMb = memInfo.availMem / (1024L * 1024L)

        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pm = context.getSystemService(PowerManager::class.java)
            when (pm?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE) {
                PowerManager.THERMAL_STATUS_NONE -> "Nominal"
                PowerManager.THERMAL_STATUS_LIGHT -> "Light"
                PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
                PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
                else -> "Throttling"
            }
        } else "Unavailable"

        return DeviceCapabilities(
            supportsAvc1080p30 = supports1080p,
            supportsAvc720p30 = supports720p || supports1080p,
            encoderName = bestEncoder,
            maxReportedWidth = maxW,
            maxReportedHeight = maxH,
            availableRamMb = availMb,
            thermalStatusLabel = thermal
        )
    }

    fun getThermalWarning(context: Context): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val pm = context.getSystemService(PowerManager::class.java) ?: return null
        return when (pm.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_MODERATE -> "Device is warming up — rendering speed may slow down slightly."
            PowerManager.THERMAL_STATUS_SEVERE,
            PowerManager.THERMAL_STATUS_CRITICAL -> "High device temperature detected. Keep screen unlocked on a cool surface."
            else -> null
        }
    }
}

object VideoProber {
    suspend fun probe(context: Context, uri: Uri): Result<VideoProbeResult> = withContext(Dispatchers.IO) {
        runCatching {
            val freeCache = context.cacheDir.usableSpace
            if (freeCache < MIN_REQUIRED_CACHE_BYTES) {
                throw IllegalStateException("Low storage space. Free at least 200 MB before importing.")
            }

            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri) ?: "video/mp4"
            if (!mimeType.startsWith("video/")) {
                throw IllegalArgumentException("Selected file is not a supported video ($mimeType).")
            }

            var displayName = "Moment_${System.currentTimeMillis() % 10000}.mp4"
            var fileSize = 0L
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) cursor.getString(nameIdx)?.let { displayName = it }
                    if (sizeIdx >= 0) fileSize = cursor.getLong(sizeIdx)
                }
            }

            val retriever = MediaMetadataRetriever()
            val durationMs: Long
            val width: Int
            val height: Int
            val rotation: Int
            var colorTransfer = 0
            try {
                retriever.setDataSource(context, uri)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    colorTransfer = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COLOR_TRANSFER)?.toIntOrNull() ?: 0
                }
            } finally {
                runCatching { retriever.release() }
            }

            if (durationMs <= 0L) {
                throw IllegalArgumentException("Could not read video duration. The file may be corrupted.")
            }
            if (durationMs > MAX_SOURCE_DURATION_MS) {
                throw IllegalArgumentException(
                    "MOMENTRA v0.1.0 is optimized for videos up to 10 minutes. Trim the source file and retry."
                )
            }

            val extractor = MediaExtractor()
            var fps = 30f
            var sampleRate = 44100
            var hasAudio = false
            try {
                extractor.setDataSource(context, uri, null)
                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("video/") && format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        fps = runCatching { format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }
                            .getOrElse { format.getFloat(MediaFormat.KEY_FRAME_RATE) }
                            .coerceIn(15f, 120f)
                    } else if (mime.startsWith("audio/")) {
                        hasAudio = true
                        if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                    }
                }
            } finally {
                runCatching { extractor.release() }
            }

            // HDR transfer constants: 6 = ST2084 (PQ), 7 = HLG
            val isHdr = colorTransfer == 6 || colorTransfer == 7

            VideoProbeResult(
                uriString = uri.toString(),
                displayName = displayName,
                mimeType = mimeType,
                durationMs = durationMs,
                width = width.coerceAtLeast(320),
                height = height.coerceAtLeast(320),
                rotationDegrees = rotation,
                frameRate = fps,
                fileSizeBytes = fileSize,
                audioSampleRate = sampleRate,
                hasAudio = hasAudio,
                isHdrWarning = isHdr
            )
        }
    }
}

object FrameSampler {
    suspend fun saveProjectThumbnail(context: Context, uri: Uri, projectId: Long): String? =
        withContext(Dispatchers.IO) {
            val outDir = File(context.cacheDir, "thumbnails").apply { mkdirs() }
            val outFile = File(outDir, "project_${projectId}.jpg")
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(0L)
                    ?: return@withContext null
                val scaled = scaleBitmapMaxWidth(frame, 640)
                FileOutputStream(outFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
                }
                if (scaled !== frame) scaled.recycle()
                frame.recycle()
                outFile.absolutePath
            } catch (e: Exception) {
                Log.w(TAG, "Thumbnail capture failed", e)
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

    suspend fun sampleChunkKeyframes(
        context: Context,
        sourceUriString: String,
        projectId: Long,
        chunkIndex: Int,
        startMs: Long,
        endMs: Long,
        frameCount: Int = 4
    ): List<File> = withContext(Dispatchers.IO) {
        val outDir = File(context.cacheDir, "keyframes/p_$projectId").apply { mkdirs() }
        val result = mutableListOf<File>()
        val uri = Uri.parse(sourceUriString)
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val span = (endMs - startMs).coerceAtLeast(1000L)
            for (i in 0 until frameCount) {
                val timeUs = (startMs + (span * (i + 0.5f) / frameCount).toLong()) * 1000L
                val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: continue
                val scaled = scaleBitmapMaxWidth(frame, 512)
                val file = File(outDir, "c${chunkIndex}_f${i}.jpg")
                FileOutputStream(file).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 70, fos)
                }
                if (scaled !== frame) scaled.recycle()
                frame.recycle()
                result.add(file)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Keyframe sampling failed for chunk $chunkIndex", e)
        } finally {
            runCatching { retriever.release() }
        }
        result
    }

    suspend fun extractFilmstrip(
        context: Context,
        sourceUriString: String,
        startMs: Long,
        endMs: Long,
        count: Int = 8
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val frames = mutableListOf<Bitmap>()
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, Uri.parse(sourceUriString))
            val span = (endMs - startMs).coerceAtLeast(500L)
            for (i in 0 until count) {
                val tUs = (startMs + (span * i) / count.coerceAtLeast(1)) * 1000L
                val raw = retriever.getFrameAtTime(tUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: continue
                val tiny = scaleBitmapMaxWidth(raw, 128)
                if (tiny !== raw) raw.recycle()
                frames.add(tiny)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Filmstrip extraction failed", e)
        } finally {
            runCatching { retriever.release() }
        }
        frames
    }

    private fun scaleBitmapMaxWidth(source: Bitmap, maxWidth: Int): Bitmap {
        if (source.width <= maxWidth) return source
        val ratio = maxWidth.toFloat() / source.width.toFloat()
        val targetH = (source.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, maxWidth, targetH, true)
    }
}

object WaveformExtractor {
    /**
     * Generates a lightweight normalized RMS energy envelope (64–96 bars) straight from
     * the compressed audio track via MediaExtractor without loading full PCM into RAM.
     */
    suspend fun extractNormalizedEnvelope(
        context: Context,
        uri: Uri,
        durationMs: Long,
        buckets: Int = 80
    ): List<Float> = withContext(Dispatchers.IO) {
        if (durationMs <= 0L) return@withContext emptyList()
        val peakSums = FloatArray(buckets)
        val counts = IntArray(buckets)
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrack = -1
            for (i in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    break
                }
            }
            if (audioTrack < 0) {
                return@withContext List(buckets) { 0.15f }
            }
            extractor.selectTrack(audioTrack)
            val buffer = java.nio.ByteBuffer.allocate(32 * 1024)
            var steps = 0
            while (steps < 2200) {
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break
                val timeMs = extractor.sampleTime / 1000L
                val bucket = ((timeMs.toFloat() / durationMs) * (buckets - 1)).toInt().coerceIn(0, buckets - 1)
                var sampleEnergy = 0f
                val stepBytes = maxOf(1, size / 32)
                var pos = 0
                var sampled = 0
                while (pos < size) {
                    sampleEnergy += abs(buffer.get(pos).toInt()) / 128f
                    pos += stepBytes
                    sampled++
                }
                if (sampled > 0) {
                    peakSums[bucket] += sampleEnergy / sampled
                    counts[bucket]++
                }
                buffer.clear()
                extractor.advance()
                steps++
            }
        } catch (e: Exception) {
            Log.w(TAG, "Waveform scan fell back to flat curve", e)
            return@withContext List(buckets) { 0.25f }
        } finally {
            runCatching { extractor.release() }
        }

        val averaged = FloatArray(buckets) { i ->
            if (counts[i] > 0) peakSums[i] / counts[i] else 0.1f
        }
        val maxPeak = averaged.maxOrNull()?.coerceAtLeast(0.01f) ?: 1f
        averaged.map { (it / maxPeak).coerceIn(0.08f, 1f) }
    }
}

object AudioChunker {
    private const val STREAM_COPY_MAX_BYTES = 4L * 1024L * 1024L // 4 MB cap before mono transcode
    private const val TARGET_MONO_BITRATE = 48_000
    private const val TARGET_SAMPLE_RATE = 16_000

    /**
     * Splits a project up to 10 minutes into <= 150s segments. Uses fast AAC stream-copy muxing
     * first; conditionally falls back to mono AAC (48 kbps) MediaCodec transcoding only when a
     * chunk exceeds 4 MB or the source audio is non-AAC (e.g., Opus/AC3/AMR).
     */
    suspend fun buildChunksForProject(
        context: Context,
        project: ProjectEntity
    ): List<MediaChunkEntity> = withContext(Dispatchers.IO) {
        val durationMs = project.durationMs.coerceAtLeast(1000L)
        val outDir = File(context.cacheDir, "audio_chunks/p_${project.id}").apply { mkdirs() }
        val chunkRanges = buildList {
            var cursor = 0L
            while (cursor < durationMs) {
                val end = min(cursor + CHUNK_DURATION_MS, durationMs)
                add(cursor to end)
                cursor = end
            }
        }

        val uri = Uri.parse(project.sourceUri)
        chunkRanges.mapIndexed { idx, (startMs, endMs) ->
            val targetFile = File(outDir, "chunk_${idx}.m4a")
            val extractedPath = if (project.hasAudio) {
                extractAdaptiveAudioChunk(context, uri, startMs * 1000L, endMs * 1000L, targetFile)
            } else null

            MediaChunkEntity(
                projectId = project.id,
                chunkIndex = idx,
                startMs = startMs,
                endMs = endMs,
                audioCachePath = extractedPath,
                status = ChunkStatus.PENDING.name
            )
        }
    }

    private fun extractAdaptiveAudioChunk(
        context: Context,
        uri: Uri,
        startUs: Long,
        endUs: Long,
        outputFile: File
    ): String? {
        val streamCopyOutcome = muxAudioSegmentToM4a(context, uri, startUs, endUs, outputFile)
        if (streamCopyOutcome != null) {
            val sizeBytes = File(streamCopyOutcome).length()
            if (sizeBytes in 1025L..STREAM_COPY_MAX_BYTES) {
                return streamCopyOutcome
            }
            Log.i(TAG, "Stream-copied chunk is ${sizeBytes / 1024}KB (>4MB); transcoding to compact mono AAC")
            runCatching { outputFile.delete() }
        }
        // Fallback: non-AAC track or oversized AAC stream-copy chunk -> transcode to mono 48kbps AAC
        return transcodeToMonoAacM4a(context, uri, startUs, endUs, outputFile)
    }

    private fun muxAudioSegmentToM4a(
        context: Context,
        uri: Uri,
        startUs: Long,
        endUs: Long,
        outputFile: File
    ): String? {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        return try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = format
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) return null
            val mime = audioFormat.getString(MediaFormat.KEY_MIME).orEmpty()
            // MediaMuxer MPEG_4 container supports AAC natively via zero-reencode stream copy.
            if (!mime.equals(MediaFormat.MIMETYPE_AUDIO_AAC, ignoreCase = true)) {
                return null
            }

            extractor.selectTrack(audioTrackIndex)
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            if (outputFile.exists()) outputFile.delete()
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxTrack = muxer.addTrack(audioFormat)
            muxer.start()

            val buffer = java.nio.ByteBuffer.allocate(64 * 1024)
            val info = MediaCodec.BufferInfo()
            var basePts = -1L

            while (true) {
                info.size = extractor.readSampleData(buffer, 0)
                if (info.size < 0) break
                val sampleTime = extractor.sampleTime
                if (sampleTime > endUs) break
                if (sampleTime < startUs) {
                    extractor.advance()
                    continue
                }
                if (basePts < 0L) basePts = sampleTime
                info.offset = 0
                info.presentationTimeUs = (sampleTime - basePts).coerceAtLeast(0L)
                info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else 0
                muxer.writeSampleData(muxTrack, buffer, info)
                extractor.advance()
            }
            muxer.stop()
            if (outputFile.length() > 1024L && outputFile.length() <= 16L * 1024L * 1024L) {
                outputFile.absolutePath
            } else {
                outputFile.delete()
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Audio stream-copy chunking failed; attempting transcode fallback", e)
            runCatching { outputFile.delete() }
            null
        } finally {
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    /**
     * Decodes any Android-supported audio track (Opus/AC3/AMR/high-bitrate AAC) via MediaCodec
     * and re-encodes as compact mono AAC (48 kbps) so inline Gemini payloads remain tiny.
     */
    private fun transcodeToMonoAacM4a(
        context: Context,
        uri: Uri,
        startUs: Long,
        endUs: Long,
        outputFile: File
    ): String? {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        return try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    inputFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || inputFormat == null) return null
            val inputMime = inputFormat.getString(MediaFormat.KEY_MIME).orEmpty()
            if (inputMime.isBlank()) return null

            val srcChannels = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            } else 1
            val srcRate = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
            } else TARGET_SAMPLE_RATE

            extractor.selectTrack(audioTrackIndex)
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            decoder = MediaCodec.createDecoderByType(inputMime)
            decoder.configure(inputFormat, null, null, 0)
            decoder.start()

            val encodeRate = if (srcRate in listOf(8000, 16000, 22050, 24000, 44100, 48000)) srcRate else TARGET_SAMPLE_RATE
            val encFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, encodeRate, 1).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, TARGET_MONO_BITRATE)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16 * 1024)
            }
            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            encoder.configure(encFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()

            if (outputFile.exists()) outputFile.delete()
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var muxTrack = -1
            var muxStarted = false

            val decInfo = MediaCodec.BufferInfo()
            val encInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var decDone = false
            var encDone = false
            var basePts = -1L

            fun drainEncoder(endOfStream: Boolean) {
                while (true) {
                    val outIdx = encoder.dequeueOutputBuffer(encInfo, if (endOfStream) 10_000L else 0L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> break
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxStarted) {
                                muxTrack = muxer.addTrack(encoder.outputFormat)
                                muxer.start()
                                muxStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf = encoder.getOutputBuffer(outIdx)
                            if (outBuf != null && encInfo.size > 0 && muxStarted &&
                                (encInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                            ) {
                                outBuf.position(encInfo.offset)
                                outBuf.limit(encInfo.offset + encInfo.size)
                                muxer.writeSampleData(muxTrack, outBuf, encInfo)
                            }
                            encoder.releaseOutputBuffer(outIdx, false)
                            if ((encInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                encDone = true
                                break
                            }
                        }
                    }
                }
            }

            while (!encDone) {
                if (!inputDone) {
                    val inIdx = decoder.dequeueInputBuffer(5_000L)
                    if (inIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            val sampleTime = extractor.sampleTime
                            if (sampleSize < 0 || sampleTime > endUs) {
                                decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                decoder.queueInputBuffer(inIdx, 0, sampleSize, sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                if (!decDone) {
                    val decOutIdx = decoder.dequeueOutputBuffer(decInfo, 5_000L)
                    if (decOutIdx >= 0) {
                        val pcmBuf = decoder.getOutputBuffer(decOutIdx)
                        val isEos = (decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        if (pcmBuf != null && decInfo.size > 0 && decInfo.presentationTimeUs >= startUs) {
                            if (basePts < 0L) basePts = decInfo.presentationTimeUs
                            val pts = (decInfo.presentationTimeUs - basePts).coerceAtLeast(0L)
                            val monoBytes = downmixPcm16ToMono(pcmBuf, decInfo.offset, decInfo.size, srcChannels)
                            var offset = 0
                            while (offset < monoBytes.size) {
                                val encInIdx = encoder.dequeueInputBuffer(10_000L)
                                if (encInIdx < 0) {
                                    drainEncoder(false)
                                    continue
                                }
                                val encInBuf = encoder.getInputBuffer(encInIdx) ?: break
                                encInBuf.clear()
                                val toCopy = min(encInBuf.remaining(), monoBytes.size - offset)
                                encInBuf.put(monoBytes, offset, toCopy)
                                encoder.queueInputBuffer(encInIdx, 0, toCopy, pts, 0)
                                offset += toCopy
                            }
                        }
                        decoder.releaseOutputBuffer(decOutIdx, false)
                        if (isEos) {
                            val encInIdx = encoder.dequeueInputBuffer(10_000L)
                            if (encInIdx >= 0) {
                                encoder.queueInputBuffer(encInIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            }
                            decDone = true
                        }
                    }
                }
                drainEncoder(decDone)
            }

            if (muxStarted) muxer.stop()
            if (outputFile.length() > 1024L && outputFile.length() <= 16L * 1024L * 1024L) {
                outputFile.absolutePath
            } else {
                outputFile.delete()
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Audio mono AAC transcode failed; falling back to keyframes-only analysis", e)
            runCatching { outputFile.delete() }
            null
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun downmixPcm16ToMono(
        buffer: java.nio.ByteBuffer,
        offset: Int,
        size: Int,
        channels: Int
    ): ByteArray {
        val slice = ByteArray(size)
        val prevPos = buffer.position()
        buffer.position(offset)
        buffer.get(slice, 0, size)
        buffer.position(prevPos)
        if (channels <= 1) return slice

        val frameBytes = channels * 2
        val frames = size / frameBytes
        val out = ByteArray(frames * 2)
        for (f in 0 until frames) {
            var sum = 0
            for (c in 0 until channels) {
                val i = f * frameBytes + c * 2
                val lo = slice[i].toInt() and 0xFF
                val hi = slice[i + 1].toInt()
                val sample = (hi shl 8) or lo
                sum += sample
            }
            val mono = (sum / channels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[f * 2] = (mono and 0xFF).toByte()
            out[f * 2 + 1] = ((mono shr 8) and 0xFF).toByte()
        }
        return out
    }
}

object CacheManager {
    private val managedFolders = listOf("thumbnails", "keyframes", "audio_chunks", "exports_tmp")

    fun computeTempCacheBytes(context: Context): Long {
        return managedFolders.sumOf { name ->
            val dir = File(context.cacheDir, name)
            if (dir.exists()) dir.walkTopDown().filter { it.isFile }.sumOf { it.length() } else 0L
        }
    }

    fun clearTempCache(context: Context): Long {
        val before = computeTempCacheBytes(context)
        managedFolders.forEach { name ->
            val dir = File(context.cacheDir, name)
            if (dir.exists()) dir.deleteRecursively()
        }
        return before
    }
}
