package com.ambientflow.app.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import androidx.annotation.RawRes
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap

/**
 * Decodes bundled CC0 Ogg Vorbis raw audio resources into 16-bit interleaved stereo PCM
 * (`ShortArray`) at 48 kHz using Android's platform MediaExtractor + MediaCodec.
 * Decoded samples are cached in memory so subsequent loops run with zero disk I/O or GC.
 */
class AudioSampleRepository(private val context: Context) {

    private val cache = ConcurrentHashMap<Int, ShortArray>()

    fun loadStereoPcm48k(@RawRes rawResId: Int): ShortArray {
        cache[rawResId]?.let { return it }
        val decoded = decodeRawResource(rawResId)
        cache[rawResId] = decoded
        return decoded
    }

    private fun decodeRawResource(@RawRes rawResId: Int): ShortArray {
        val extractor = MediaExtractor()
        val afd = context.resources.openRawResourceFd(rawResId)
        try {
            extractor.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
        } finally {
            try {
                afd.close()
            } catch (_: Throwable) {
            }
        }

        var trackIndex = -1
        var trackFormat: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val fmt = extractor.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) {
                trackIndex = i
                trackFormat = fmt
                break
            }
        }
        if (trackIndex < 0 || trackFormat == null) {
            extractor.release()
            return ShortArray(0)
        }

        extractor.selectTrack(trackIndex)
        val mime = trackFormat.getString(MediaFormat.KEY_MIME) ?: run {
            extractor.release()
            return ShortArray(0)
        }
        var channels = if (trackFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
            trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
        } else {
            2
        }
        var sampleRate = if (trackFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
            trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8_000)
        } else {
            48_000
        }

        val codec = MediaCodec.createDecoderByType(mime)
        val pcmBytes = ByteArrayOutputStream(2 * 1024 * 1024)
        val bufferInfo = MediaCodec.BufferInfo()

        try {
            codec.configure(trackFormat, null, null, 0)
            codec.start()

            var inputDone = false
            var outputDone = false
            var emptyPolls = 0
            val scratch = ByteArray(16384)

            while (!outputDone && emptyPolls < 400) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val read = extractor.readSampleData(inBuf, 0)
                            if (read < 0) {
                                codec.queueInputBuffer(
                                    inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, read, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                when {
                    outIdx >= 0 -> {
                        emptyPolls = 0
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            var remaining = bufferInfo.size
                            while (remaining > 0) {
                                val chunk = minOf(remaining, scratch.size)
                                outBuf.get(scratch, 0, chunk)
                                pcmBytes.write(scratch, 0, chunk)
                                remaining -= chunk
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        emptyPolls = 0
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8_000)
                        }
                    }
                    else -> {
                        if (inputDone) emptyPolls++
                    }
                }
            }
        } finally {
            try {
                codec.stop()
            } catch (_: Throwable) {
            }
            try {
                codec.release()
            } catch (_: Throwable) {
            }
            try {
                extractor.release()
            } catch (_: Throwable) {
            }
        }

        val raw = pcmBytes.toByteArray()
        val shortCount = raw.size / 2
        val rawShorts = ShortArray(shortCount)
        ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(rawShorts)

        // Ensure interleaved stereo (2 channels)
        val stereo = if (channels == 1) {
            ShortArray(shortCount * 2).also { dst ->
                for (i in 0 until shortCount) {
                    val s = rawShorts[i]
                    dst[i * 2] = s
                    dst[i * 2 + 1] = s
                }
            }
        } else if (channels == 2) {
            rawShorts
        } else {
            val frames = shortCount / channels
            ShortArray(frames * 2).also { dst ->
                for (f in 0 until frames) {
                    dst[f * 2] = rawShorts[f * channels]
                    dst[f * 2 + 1] = rawShorts[f * channels + 1]
                }
            }
        }

        // Resample linearly if a device ever decodes at a rate other than 48 kHz
        if (sampleRate == 48_000 || stereo.size < 4) return stereo
        val inFrames = stereo.size / 2
        val outFrames = ((inFrames.toLong() * 48_000L) / sampleRate.toLong()).toInt()
        val resampled = ShortArray(outFrames * 2)
        val ratio = sampleRate.toDouble() / 48_000.0
        for (f in 0 until outFrames) {
            val pos = f * ratio
            val i0 = pos.toInt().coerceIn(0, inFrames - 1)
            val i1 = (i0 + 1).coerceIn(0, inFrames - 1)
            val frac = (pos - i0).toFloat()
            val l = stereo[i0 * 2] * (1f - frac) + stereo[i1 * 2] * frac
            val r = stereo[i0 * 2 + 1] * (1f - frac) + stereo[i1 * 2 + 1] * frac
            resampled[f * 2] = l.toInt().coerceIn(-32767, 32767).toShort()
            resampled[f * 2 + 1] = r.toInt().coerceIn(-32767, 32767).toShort()
        }
        return resampled
    }
}
