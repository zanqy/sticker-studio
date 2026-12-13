package com.zanqy.stickerstudio.wa

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.zanqy.stickerstudio.data.StickerStore
import org.json.JSONObject
import java.io.File

/**
 * Jembatan ke WhatsApp. Kontraknya sama seperti yang dipakai app stiker mana pun:
 * WhatsApp membaca /metadata dan /stickers/<packId>, lalu membuka gambar lewat
 * /stickers_asset/<packId>/<file>.
 */
class StickerContentProvider : ContentProvider() {

    private val store by lazy { StickerStore(requireNotNull(context)) }

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        return when (matcher.match(uri)) {
            METADATA -> readMetadata()
            STICKERS -> readStickers(selectionArgs?.firstOrNull())
            STICKERS_ASSET -> readStickerAsset(uri)
            else -> null
        }
    }

    private fun readMetadata(): Cursor {
        val cursor = MatrixCursor(metadataColumns)
        val root = runCatching { JSONObject(File(context!!.filesDir, "contents.json").readText()) }.getOrNull()
            ?: return cursor
        val packs = root.optJSONArray("sticker_packs") ?: return cursor
        for (i in 0 until packs.length()) {
            val p = packs.getJSONObject(i)
            cursor.newRow().apply {
                add(p.optString("identifier"))
                add(p.optString("name"))
                add(p.optString("publisher"))
                add(p.optString("tray_image_file"))
                add(p.optString("android_play_store_link"))
                add(p.optString("ios_app_download_link"))
                add(p.optString("publisher_email"))
                add(p.optString("publisher_website"))
                add(p.optString("privacy_policy_website"))
                add(p.optString("license_agreement_website"))
                add(p.optString("image_data_version", "1"))
                add(p.optBoolean("avoid_cache", false).toString())
                add(if (p.optBoolean("animated_sticker_pack", false)) "1" else "0")
            }
        }
        return cursor
    }

    private fun readStickers(packId: String?): Cursor {
        val cursor = MatrixCursor(stickerColumns)
        if (packId.isNullOrBlank()) return cursor
        val root = runCatching { JSONObject(File(context!!.filesDir, "contents.json").readText()) }.getOrNull()
            ?: return cursor
        val packs = root.optJSONArray("sticker_packs") ?: return cursor
        for (i in 0 until packs.length()) {
            val p = packs.getJSONObject(i)
            if (p.optString("identifier") != packId) continue
            val stickers = p.optJSONArray("stickers") ?: continue
            for (j in 0 until stickers.length()) {
                val s = stickers.getJSONObject(j)
                val emojis = mutableListOf<String>()
                val eArr = s.optJSONArray("emojis")
                if (eArr != null) for (k in 0 until eArr.length()) emojis.add(eArr.optString(k))
                cursor.newRow().apply {
                    add(s.optString("image_file"))
                    add(emojis.joinToString(","))
                    add(s.optString("image_data_version", "1"))
                    add(p.optBoolean("avoid_cache", false).toString())
                }
            }
        }
        return cursor
    }

    private fun readStickerAsset(uri: Uri): Cursor? {
        val segments = uri.pathSegments
        if (segments.size < 3) return null
        val cursor = MatrixCursor(arrayOf(STICKER_FILE_NAME))
        cursor.newRow().add(segments.last())
        return cursor
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val segments = uri.pathSegments
        if (segments.size < 3) return null
        val packId = segments[1]
        val fileName = segments[2]
        val file = File(File(File(context!!.filesDir, "stickers"), packId), fileName)
        if (!file.exists()) return null
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String = when (matcher.match(uri)) {
        METADATA, STICKERS -> "vnd.android.cursor.dir/vnd.$AUTHORITY.${uri.pathSegments[0]}"
        STICKERS_ASSET -> "image/webp"
        else -> "vnd.android.cursor.item/vnd.$AUTHORITY.${uri.lastPathSegment}"
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        val AUTHORITY: String = "com.zanqy.stickerstudio" + StickerStore.AUTHORITY_SUFFIX
        private const val METADATA = 1
        private const val STICKERS = 2
        private const val STICKERS_ASSET = 3

        private const val STICKER_FILE_NAME = "sticker_file_name"

        private val matcher = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(AUTHORITY, "metadata", METADATA)
            addURI(AUTHORITY, "stickers/*", STICKERS)
            addURI(AUTHORITY, "stickers_asset/*/*", STICKERS_ASSET)
        }

        private val metadataColumns = arrayOf(
            "sticker_pack_identifier",
            "sticker_pack_name",
            "sticker_pack_publisher",
            "sticker_pack_icon",
            "android_play_store_link",
            "ios_app_download_link",
            "sticker_pack_publisher_email",
            "sticker_pack_publisher_website",
            "sticker_pack_privacy_policy_website",
            "sticker_pack_license_agreement_website",
            "image_data_version",
            "whatsapp_will_not_cache_stickers",
            "animated_sticker_pack"
        )

        private val stickerColumns = arrayOf(
            STICKER_FILE_NAME,
            "sticker_emoji",
            "image_data_version",
            "whatsapp_will_not_cache_stickers"
        )
    }
}
