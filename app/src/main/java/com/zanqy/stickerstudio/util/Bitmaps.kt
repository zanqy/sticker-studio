package com.zanqy.stickerstudio.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.zanqy.stickerstudio.model.EditorState
import kotlin.math.max
import kotlin.math.min

object Bitmaps {

    private const val MAX_SOURCE = 2048

    fun load(context: Context, uri: Uri): Bitmap? {
        val raw = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeStream(input, null, opts)
                var sample = 1
                while (max(opts.outWidth, opts.outHeight) / sample > MAX_SOURCE) sample *= 2
                context.contentResolver.openInputStream(uri)?.use { again ->
                    BitmapFactory.decodeStream(again, null, BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    })
                }
            }
        }.getOrNull() ?: return null

        val rotation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                when (ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)

        if (rotation == 0f) return raw
        val m = Matrix().apply { postRotate(rotation) }
        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
    }

    /** Hasil akhir: persegi `size`x`size`, transparan kecuali diisi warna latar. */
    fun render(state: EditorState, size: Int): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.TRANSPARENT)

        state.bgColor?.let { canvas.drawColor(it) }

        val layer = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val lc = Canvas(layer)

        if (state.lasso.size >= 3 && lassoArea(state.lasso) > 0.01f) {
            val path = Path()
            state.lasso.forEachIndexed { i, p ->
                if (i == 0) path.moveTo(p.x * size, p.y * size)
                else path.lineTo(p.x * size, p.y * size)
            }
            path.close()
            if (state.lassoInverted) {
                val full = Path().apply { addRect(0f, 0f, size.toFloat(), size.toFloat(), Path.Direction.CW) }
                full.op(path, Path.Op.DIFFERENCE)
                lc.clipPath(full)
            } else {
                lc.clipPath(path)
            }
        }

        val source = if (state.useMask && state.masked != null) state.masked else state.bitmap
        val bw = source.width.toFloat()
        val bh = source.height.toFloat()
        val base = size / min(bw, bh)
        val s = base * state.scale

        val m = Matrix()
        m.postScale(s, s)
        m.postTranslate(
            size / 2f + state.dx * size - bw * s / 2f,
            size / 2f + state.dy * size - bh * s / 2f
        )
        lc.drawBitmap(source, m, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))

        canvas.drawBitmap(layer, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        layer.recycle()

        state.texts.forEach { t ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = t.color
                textSize = t.sizeFrac * size
                textAlign = Paint.Align.CENTER
                typeface = if (t.bold) Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                else Typeface.DEFAULT
                setShadowLayer(size * 0.012f, 0f, size * 0.006f, 0x66000000)
            }
            val lines = t.text.split("\n")
            val lineHeight = paint.textSize * 1.15f
            val startY = t.ny * size - (lines.size - 1) * lineHeight / 2f
            lines.forEachIndexed { i, line ->
                canvas.drawText(line, t.nx * size, startY + i * lineHeight + paint.textSize * 0.35f, paint)
            }
        }

        return out
    }

    /** Luas polygon ternormalisasi (0..1). Dipakai supaya coretan garis lurus
     *  tidak bikin seluruh gambar terpotong habis. */
    private fun lassoArea(points: List<androidx.compose.ui.geometry.Offset>): Float {
        if (points.size < 3) return 0f
        var sum = 0f
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            sum += a.x * b.y - b.x * a.y
        }
        return kotlin.math.abs(sum) / 2f
    }

    fun withMask(source: Bitmap, mask: Bitmap): Bitmap {
        val out = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            isFilterBitmap = true
        }
        canvas.drawBitmap(mask, Rect(0, 0, mask.width, mask.height), Rect(0, 0, out.width, out.height), paint)
        return out
    }

    fun squarePreview(source: Bitmap, size: Int): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val scale = max(size.toFloat() / source.width, size.toFloat() / source.height)
        val w = source.width * scale
        val h = source.height * scale
        canvas.drawBitmap(
            source, null,
            RectF((size - w) / 2f, (size - h) / 2f, (size + w) / 2f, (size + h) / 2f),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        )
        return out
    }
}
