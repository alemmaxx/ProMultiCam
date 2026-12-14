@file:Suppress("UnsafeOptInUsageError")
package com.promulticam.app

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import java.io.FileDescriptor
import java.nio.ByteBuffer

/* Joins MP4 videos into one file by copying (no re-encoding): fast, same quality.
   Works when the videos were made with the same size and settings (e.g. all from this app). */
object Joiner {
    /* when they cannot be copied (e.g. one was edited): make one new video from all of them, sized like the first (call on the main thread) */
    fun reencode(ctx: Context, parts: List<java.io.File>, out: java.io.File, cb: (Boolean) -> Unit) {
        try {
            var w = 0; var h = 0
            try { val r = android.media.MediaMetadataRetriever(); r.setDataSource(parts[0].absolutePath)
                w = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                h = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                val ro = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0; r.release()
                if (ro == 90 || ro == 270) { val t = w; w = h; h = t } } catch (e: Exception) {}
            if (w <= 0 || h <= 0) { cb(false); return }
            val items = parts.map { f -> androidx.media3.transformer.EditedMediaItem.Builder(androidx.media3.common.MediaItem.fromUri(Uri.fromFile(f)))
                .setEffects(androidx.media3.transformer.Effects(listOf(), listOf(androidx.media3.effect.Presentation.createForWidthAndHeight(w, h, androidx.media3.effect.Presentation.LAYOUT_SCALE_TO_FIT)))).build() }
            val comp = androidx.media3.transformer.Composition.Builder(listOf(androidx.media3.transformer.EditedMediaItemSequence(items))).experimentalSetForceAudioTrack(true).build()
            androidx.media3.transformer.Transformer.Builder(ctx).setVideoMimeType(androidx.media3.common.MimeTypes.VIDEO_H264).setAudioMimeType(androidx.media3.common.MimeTypes.AUDIO_AAC)
                .addListener(object : androidx.media3.transformer.Transformer.Listener {
                    override fun onCompleted(c: androidx.media3.transformer.Composition, r: androidx.media3.transformer.ExportResult) { cb(true) }
                    override fun onError(c: androidx.media3.transformer.Composition, r: androidx.media3.transformer.ExportResult, e: androidx.media3.transformer.ExportException) { cb(false) }
                }).build().start(comp, out.absolutePath)
        } catch (e: Throwable) { cb(false) }
    }
    /* can they be copied together? same picture size and same sound settings */
    fun same(ctx: Context, parts: List<Uri>): Boolean {
        var key: String? = null
        for (u in parts) {
            val k = try { val ex = MediaExtractor(); ex.setDataSource(ctx, u, null); var v = ""; var a = "-"
                for (i in 0 until ex.trackCount) { val f = ex.getTrackFormat(i); val m = f.getString(MediaFormat.KEY_MIME) ?: ""
                    if (m.startsWith("video/") && v.isEmpty()) v = m + f.getInteger(MediaFormat.KEY_WIDTH) + "x" + f.getInteger(MediaFormat.KEY_HEIGHT) + "r" + (if (f.containsKey("rotation-degrees")) f.getInteger("rotation-degrees") else 0)
                    else if (m.startsWith("audio/") && a == "-") a = m + f.getInteger(MediaFormat.KEY_SAMPLE_RATE) + "c" + f.getInteger(MediaFormat.KEY_CHANNEL_COUNT) }
                ex.release(); "$v|$a" } catch (e: Exception) { return false }
            if (key == null) key = k else if (k != key) return false
        }
        return true
    }
    fun join(ctx: Context, parts: List<Uri>, out: FileDescriptor): Boolean {
        if (!same(ctx, parts)) return false
        val mux = MediaMuxer(out, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var vOut = -1; var aOut = -1; var started = false
        var offset = 0L
        val buf = ByteBuffer.allocate(4 * 1024 * 1024); val info = MediaCodec.BufferInfo()
        try {
            for (u in parts) {
                val ex = MediaExtractor(); ex.setDataSource(ctx, u, null)
                var vIn = -1; var aIn = -1
                for (i in 0 until ex.trackCount) {
                    val f = ex.getTrackFormat(i); val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
                    if (mime.startsWith("video/") && vIn < 0) { vIn = i; if (!started) vOut = mux.addTrack(f) }
                    else if (mime.startsWith("audio/") && aIn < 0) { aIn = i; if (!started) aOut = mux.addTrack(f) }
                }
                if (!started) { mux.start(); started = true }
                // one time base per part (keeps sound and picture together), and the sound is cut where the picture ends,
                // so the next part follows straight on (no frozen last picture at the join)
                fun span(tr: Int): Pair<Long, Long> { if (tr < 0) return -1L to -1L; ex.selectTrack(tr); ex.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    var f = -1L; var l = -1L; while (ex.sampleTime >= 0) { val t = ex.sampleTime; if (f < 0) f = t; if (t > l) l = t; ex.advance() }; ex.unselectTrack(tr); return f to l }
                val (vf, vl) = span(vIn); val (af, _) = span(aIn)
                // each part starts with its first picture (sound before it is left out, so no still picture at the join)
                val base = if (vf >= 0) vf else (if (af >= 0) af else 0L)
                val cut = if (vl >= 0) vl + 34_000 else Long.MAX_VALUE
                var end = offset
                for ((inT, outT) in listOf(vIn to vOut, aIn to aOut)) {
                    if (inT < 0 || outT < 0) continue
                    ex.selectTrack(inT); ex.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    while (true) {
                        val n = ex.readSampleData(buf, 0); if (n < 0) break
                        val t = ex.sampleTime; if (t > cut || t < base) { ex.advance(); continue }
                        info.offset = 0; info.size = n; info.presentationTimeUs = offset + (t - base)
                        info.flags = if (ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                        mux.writeSampleData(outT, buf, info)
                        if (inT == vIn || vIn < 0) end = maxOf(end, info.presentationTimeUs + 33_000)
                        ex.advance()
                    }
                    ex.unselectTrack(inT)
                }
                ex.release(); offset = end
            }
            mux.stop(); mux.release(); return true
        } catch (e: Exception) { try { mux.release() } catch (x: Exception) {}; return false }
    }
}
