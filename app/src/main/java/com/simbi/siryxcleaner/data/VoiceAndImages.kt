package com.simbi.siryxcleaner.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * SiryxCleaner — © Prince Simbi · v3.2
 * Vocal : enregistrement micro (.m4a) destiné au modèle de transcription (Whisper).
 * Images : lecture + redimensionnement + encodage Base64 (data URI) pour le modèle vision.
 */
object VoiceAndImages {

    // ------------------------------------------------------------------ Vocal

    class Recorder(private val ctx: Context) {
        private var recorder: MediaRecorder? = null
        var file: File? = null
            private set
        var recording = false
            private set

        fun start(): File {
            val dir = File(ctx.cacheDir, "vocals").apply { mkdirs() }
            val f = File(dir, "vocal_${System.currentTimeMillis()}.m4a")
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(ctx)
            } else {
                @Suppress("DEPRECATION") MediaRecorder()
            }
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setAudioEncodingBitRate(64_000)
            rec.setAudioSamplingRate(16_000)
            rec.setOutputFile(f.absolutePath)
            rec.prepare()
            rec.start()
            recorder = rec
            file = f
            recording = true
            return f
        }

        /** Arrête et renvoie le fichier (null si l'enregistrement a échoué / trop court). */
        fun stop(): File? {
            val rec = recorder ?: return null
            val f = file
            try {
                rec.stop()
            } catch (_: Exception) {
                // Enregistrement trop court : fichier illisible, on le jette
                f?.delete()
                recorder = null
                recording = false
                file = null
                return null
            } finally {
                try { rec.release() } catch (_: Exception) {}
                recorder = null
                recording = false
            }
            file = null
            return if (f != null && f.exists() && f.length() > 0L) f else null
        }

        fun cancel() {
            try { recorder?.stop() } catch (_: Exception) {}
            try { recorder?.release() } catch (_: Exception) {}
            recorder = null
            recording = false
            file?.delete()
            file = null
        }
    }

    // ------------------------------------------------------------------ Images

    /**
     * Lit une image (URI galerie/appareil photo), la redimensionne (max [maxEdge] px)
     * et la renvoie en data URI JPEG Base64 prête pour le modèle vision.
     * Retourne null si l'image est illisible.
     */
    fun loadAsDataUri(ctx: Context, uri: Uri, maxEdge: Int = 1280): String? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            var w = bounds.outWidth
            var h = bounds.outHeight
            if (w <= 0 || h <= 0) return null
            while (w / sample > maxEdge || h / sample > maxEdge) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return null
            val scaled = if (bmp.width > maxEdge || bmp.height > maxEdge) {
                val ratio = minOf(maxEdge.toFloat() / bmp.width, maxEdge.toFloat() / bmp.height)
                val nw = (bmp.width * ratio).toInt().coerceAtLeast(1)
                val nh = (bmp.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(bmp, nw, nh, true)
            } else bmp
            val bytes = ByteArrayOutputStream().also { scaled.compress(Bitmap.CompressFormat.JPEG, 82, it) }.toByteArray()
            if (scaled !== bmp) scaled.recycle()
            bmp.recycle()
            "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    /** Nom lisible d'une image jointe (pour l'affichage dans la bulle). */
    fun imageLabel(ctx: Context, uri: Uri): String {
        return try {
            val c = ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            c?.use {
                if (it.moveToFirst()) it.getString(0) ?: "image" else "image"
            } ?: "image"
        } catch (_: Exception) {
            "image"
        }
    }
}
