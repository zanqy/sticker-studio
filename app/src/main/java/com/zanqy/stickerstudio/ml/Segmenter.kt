package com.zanqy.stickerstudio.ml

import android.graphics.Bitmap
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Segmentasi orang di dalam HP. Model ikut di APK (16 MB), tanpa internet,
 * tanpa unggah gambar ke mana pun.
 */
class Segmenter {

    private val client = Segmentation.getClient(
        SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .build()
    )

    suspend fun mask(source: Bitmap): Bitmap? = suspendCancellableCoroutine { cont ->
        val image = InputImage.fromBitmap(source, 0)
        client.process(image)
            .addOnSuccessListener { result ->
                if (!cont.isActive) return@addOnSuccessListener
                val buffer = result.buffer
                val w = result.width
                val h = result.height
                val data = FloatArray(w * h)
                buffer.rewind()
                buffer.asFloatBuffer().get(data)

                val alpha = IntArray(w * h) { i ->
                    // confidence -> alpha, dengan ambang supaya tepi tidak berasap
                    val v = data[i]
                    val a = ((v - 0.35f) / 0.35f).coerceIn(0f, 1f)
                    (a * 255).toInt()
                }
                val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val pixels = IntArray(w * h) { i ->
                    (alpha[i] shl 24) or 0x00FFFFFF
                }
                bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
                cont.resume(bitmap)
            }
            .addOnFailureListener { cont.resume(null) }
            .addOnCanceledListener { cont.resume(null) }
    }

    fun close() {
        runCatching { client.close() }
    }
}
