package com.zanqy.stickerstudio.model

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset

data class StickerItem(
    val file: String,
    val emojis: List<String> = listOf("\uD83D\uDE00")
)

data class StickerPack(
    val id: String,
    var name: String,
    val stickers: MutableList<StickerItem> = mutableListOf(),
    var tray: String? = null
)

data class TextLayer(
    val id: Long,
    val text: String,
    val nx: Float = 0.5f,
    val ny: Float = 0.5f,
    val sizeFrac: Float = 0.14f,
    val color: Int = 0xFFFFFFFF.toInt(),
    val bold: Boolean = true
)

/** Semua yang menentukan hasil akhir satu stiker. */
data class EditorState(
    val bitmap: Bitmap,
    val masked: Bitmap? = null,
    val useMask: Boolean = false,
    val scale: Float = 1f,
    val dx: Float = 0f,
    val dy: Float = 0f,
    val lasso: List<Offset> = emptyList(),
    val lassoInverted: Boolean = false,
    val bgColor: Int? = null,
    val texts: List<TextLayer> = emptyList(),
    val selectedText: Long? = null
) {
    val renderKey: Int
        get() = listOf(
            useMask, scale, dx, dy, lasso.size, lassoInverted, bgColor,
            texts, selectedText, bitmap.hashCode()
        ).hashCode()
}
