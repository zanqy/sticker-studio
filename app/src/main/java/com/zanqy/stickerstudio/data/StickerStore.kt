package com.zanqy.stickerstudio.data

import android.content.Context
import android.graphics.Bitmap
import com.zanqy.stickerstudio.model.StickerItem
import com.zanqy.stickerstudio.model.StickerPack
import android.graphics.BitmapFactory
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Sumber kebenaran tunggal: filesDir/contents.json (format yang juga dibaca WhatsApp)
 * plus folder filesDir/stickers/<packId>/ untuk gambar.
 */
class StickerStore(private val context: Context) {

    private val root: File = File(context.filesDir, "stickers").apply { mkdirs() }
    private val indexFile: File = File(context.filesDir, "contents.json")
    private val backupFile: File = File(context.filesDir, "contents.json.bak")
    private val tempFile: File = File(context.filesDir, "contents.json.tmp")

    fun packDir(packId: String): File = File(root, packId).apply { mkdirs() }

    fun stickerFile(packId: String, name: String): File = File(packDir(packId), name)

    fun load(): MutableList<StickerPack> =
        parse(indexFile) ?: parse(backupFile) ?: mutableListOf()

    private fun parse(file: File): MutableList<StickerPack>? {
        if (!file.exists()) return null
        val packs = mutableListOf<StickerPack>()
        runCatching {
            val rootJson = JSONObject(file.readText())
            val arr = rootJson.optJSONArray("sticker_packs") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val p = arr.getJSONObject(i)
                val id = p.optString("identifier")
                if (id.isBlank()) continue
                val stickers = mutableListOf<StickerItem>()
                val sArr = p.optJSONArray("stickers") ?: JSONArray()
                for (j in 0 until sArr.length()) {
                    val s = sArr.getJSONObject(j)
                    val file = s.optString("image_file")
                    if (file.isBlank()) continue
                    val emojis = mutableListOf<String>()
                    val eArr = s.optJSONArray("emojis") ?: JSONArray()
                    for (k in 0 until eArr.length()) emojis.add(eArr.optString(k))
                    stickers.add(StickerItem(file, emojis.ifEmpty { listOf("\uD83D\uDE00") }))
                }
                val tray = p.optString("tray_image_file").takeIf { it.isNotBlank() }
                packs.add(StickerPack(id, p.optString("name", id), stickers, tray))
            }
        }.onFailure { return null }
        return packs
    }

    fun save(packs: List<StickerPack>) {
        val rootJson = JSONObject().apply {
            put("android_play_store_link", "")
            put("ios_app_download_link", "")
            put("image_data_version", "1")
            put("sticker_packs", JSONArray().apply {
                packs.forEach { pack ->
                    put(JSONObject().apply {
                        put("identifier", pack.id)
                        put("name", pack.name)
                        put("publisher", PUBLISHER)
                        put("publisher_email", PUBLISHER_EMAIL)
                        put("publisher_website", "")
                        put("privacy_policy_website", "")
                        put("license_agreement_website", "")
                        put("animated_sticker_pack", false)
                        put("tray_image_file", pack.tray ?: "")
                        put("image_data_version", "1")
                        put("avoid_cache", false)
                        put("stickers", JSONArray().apply {
                            pack.stickers.forEach { s ->
                                put(JSONObject().apply {
                                    put("image_file", s.file)
                                    put("emojis", JSONArray().apply { s.emojis.forEach { put(it) } })
                                })
                            }
                        })
                    })
                }
            })
        }
        val text = rootJson.toString()
        runCatching {
            tempFile.writeText(text)
            if (indexFile.exists()) indexFile.copyTo(backupFile, overwrite = true)
            if (!tempFile.renameTo(indexFile)) {
                indexFile.writeText(text)
                tempFile.delete()
            }
        }.onFailure {
            indexFile.writeText(text)
            tempFile.delete()
        }
    }

    fun createPack(name: String): StickerPack {
        val id = "pack_" + System.currentTimeMillis().toString(36) +
            "_" + (1000..9999).random()
        packDir(id)
        val pack = StickerPack(id, name.ifBlank { "Paket baru" })
        val packs = load().apply { add(pack) }
        save(packs)
        return pack
    }

    /** Simpan bitmap jadi stiker WhatsApp: 512x512, WebP <= 100 KB. */
    fun addSticker(packId: String, bitmap: Bitmap, emojis: List<String> = listOf("\uD83D\uDE00")): StickerItem? {
        val existing = load().firstOrNull { it.id == packId } ?: return null
        if (existing.stickers.size >= MAX_STICKERS_PER_PACK) return null
        val file = "sticker_" + System.currentTimeMillis().toString(36) + ".webp"
        val target = stickerFile(packId, file)
        if (!writeWebp(bitmap, target, MAX_STICKER_BYTES)) return null

        val packs = load()
        val pack = packs.firstOrNull { it.id == packId } ?: return null
        val item = StickerItem(file, emojis)
        pack.stickers.add(item)
        if (pack.tray.isNullOrBlank()) {
            if (writeWebp(makeTray(bitmap), stickerFile(packId, TRAY_NAME), MAX_TRAY_BYTES)) {
                pack.tray = TRAY_NAME
            }
        }
        save(packs)
        return item
    }

    /** Hapus stiker; paketnya tetap ada walau jadi kosong. Tray selalu dibuat ulang 96x96. */
    fun deleteSticker(packId: String, file: String) {
        val packs = load()
        val pack = packs.firstOrNull { it.id == packId } ?: return
        pack.stickers.removeAll { it.file == file }
        stickerFile(packId, file).delete()

        val trayFile = File(packDir(packId), TRAY_NAME)
        val next = pack.stickers.firstOrNull()
        pack.tray = next?.let { writeTrayFor(packId, it.file) }
        if (pack.tray == null) trayFile.delete()
        save(packs)
    }

    private fun writeTrayFor(packId: String, stickerName: String): String? {
        val src = runCatching {
            BitmapFactory.decodeFile(stickerFile(packId, stickerName).path)
        }.getOrNull() ?: return null
        val target = File(packDir(packId), TRAY_NAME)
        return if (writeWebp(makeTray(src), target, MAX_TRAY_BYTES)) TRAY_NAME else null
    }

    fun deletePack(packId: String) {
        val packs = load().filterNot { it.id == packId }.toMutableList()
        save(packs)
        packDir(packId).deleteRecursively()
    }

    fun renamePack(packId: String, name: String) {
        val packs = load()
        packs.firstOrNull { it.id == packId }?.name = name
        save(packs)
    }

    fun setTray(packId: String, file: String) {
        val packs = load()
        packs.firstOrNull { it.id == packId }?.tray = file
        save(packs)
    }

    private fun makeTray(source: Bitmap): Bitmap {
        val size = 96
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(out)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
        val scale = maxOf(size.toFloat() / source.width, size.toFloat() / source.height)
        val w = source.width * scale
        val h = source.height * scale
        c.drawBitmap(source, null, android.graphics.RectF((size - w) / 2, (size - h) / 2, (size + w) / 2, (size + h) / 2), p)
        return out
    }

    private fun writeWebp(bitmap: Bitmap, target: File, maxBytes: Int): Boolean {
        target.parentFile?.mkdirs()
        var quality = 95
        while (quality >= 20) {
            val bytes = ByteArrayOutputStream().use { out ->
                @Suppress("DEPRECATION")
                bitmap.compress(Bitmap.CompressFormat.WEBP, quality, out)
                out.toByteArray()
            }
            if (bytes.size <= maxBytes) {
                target.writeBytes(bytes)
                return true
            }
            quality -= 5
        }
        return false
    }

    companion object {
        const val PUBLISHER = "Sticker Studio"
        const val PUBLISHER_EMAIL = "sticker.studio@zanqy.dev"
        const val MAX_STICKER_BYTES = 100_000
        const val MAX_TRAY_BYTES = 50_000
        // Dokumentasi lama WhatsApp menyebut 3, tapi WA 2.26 (Android 11) menerima paket 1 stiker
        // (diuji 14 Des 2026: ADD -> RESULT_OK). Jadi batasnya cuma 1.
        const val MIN_STICKERS_FOR_WHATSAPP = 1
        const val MAX_STICKERS_PER_PACK = 30
        const val AUTHORITY_SUFFIX = ".stickercontentprovider"
        const val TRAY_NAME = "tray.webp"
    }
}
