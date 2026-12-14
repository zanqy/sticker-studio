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
 * Jembatan ke WhatsApp. Kontraknya disamakan dengan sampel resmi
 * WhatsApp/stickers (StickerContentProvider.java), termasuk dua hal yang
 * gampang terlewat:
 *   - route metadata/<packId> (single pack), bukan cuma metadata
 *   - kolom stiker: sticker_file_name, sticker_emoji,
 *     sticker_accessibility_text, sticker_sound_file_name
 */
class StickerContentProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        android.util.Log.d("StickerStudio", "query uri=$uri caller=${android.os.Binder.getCallingUid()}")
        return when (matcher.match(uri)) {
            METADATA_CODE -> readMetadata(null)
            METADATA_CODE_FOR_SINGLE_PACK -> readMetadata(uri.lastPathSegment)
            STICKERS_CODE -> readStickers(uri.lastPathSegment)
            STICKERS_ASSET_CODE -> readStickerAsset(uri)
            else -> null
        }
    }

    private fun contents(): JSONObject? = runCatching {
        JSONObject(File(requireNotNull(context).filesDir, "contents.json").readText())
    }.getOrNull()

    private fun readMetadata(onlyPackId: String?): Cursor {
        val cursor = MatrixCursor(METADATA_COLUMNS)
        val root = contents()
        android.util.Log.d(
            "StickerStudio",
            "metadata json=${root != null} only=$onlyPackId packs=${root?.optJSONArray("sticker_packs")?.length()}"
        )
        if (root == null) return cursor
        val packs = root.optJSONArray("sticker_packs") ?: return cursor
        for (i in 0 until packs.length()) {
            val p = packs.getJSONObject(i)
            val id = p.optString("identifier")
            if (id.isBlank()) continue
            if (onlyPackId != null && id != onlyPackId) continue
            cursor.newRow().apply {
                add(id)                                                             // sticker_pack_identifier
                add(p.optString("name"))                                            // sticker_pack_name
                add(p.optString("publisher"))                                       // sticker_pack_publisher
                add(p.optString("tray_image_file"))                                 // sticker_pack_icon
                add(p.optString("android_play_store_link"))                         // android_play_store_link
                add(p.optString("ios_app_download_link"))                           // ios_app_download_link
                add(p.optString("publisher_email"))                                 // sticker_pack_publisher_email
                add(p.optString("publisher_website"))                               // sticker_pack_publisher_website
                add(p.optString("privacy_policy_website"))                          // sticker_pack_privacy_policy_website
                add(p.optString("license_agreement_website"))                       // sticker_pack_license_agreement_website
                add(p.optString("image_data_version", "1"))                         // image_data_version
                add(if (p.optBoolean("avoid_cache", false)) "1" else "0")           // whatsapp_will_not_cache_stickers
                add(if (p.optBoolean("animated_sticker_pack", false)) "1" else "0") // animated_sticker_pack
            }
        }
        return cursor
    }

    private fun readStickers(packId: String?): Cursor {
        val cursor = MatrixCursor(STICKER_COLUMNS)
        if (packId.isNullOrBlank()) return cursor
        val root = contents() ?: return cursor
        val packs = root.optJSONArray("sticker_packs") ?: return cursor
        for (i in 0 until packs.length()) {
            val p = packs.getJSONObject(i)
            if (p.optString("identifier") != packId) continue
            val stickers = p.optJSONArray("stickers") ?: continue
            for (j in 0 until stickers.length()) {
                val s = stickers.getJSONObject(j)
                val file = s.optString("image_file")
                if (file.isBlank()) continue
                val emojis = mutableListOf<String>()
                val eArr = s.optJSONArray("emojis")
                if (eArr != null) for (k in 0 until eArr.length()) emojis.add(eArr.optString(k))
                cursor.newRow().apply {
                    add(file)                     // sticker_file_name
                    add(emojis.joinToString(",")) // sticker_emoji
                    add(p.optString("name"))      // sticker_accessibility_text
                    add("")                       // sticker_sound_file_name
                }
            }
        }
        return cursor
    }

    private fun readStickerAsset(uri: Uri): Cursor? {
        val segments = uri.pathSegments
        if (segments.size < 3) return null
        val cursor = MatrixCursor(arrayOf(STICKER_FILE_NAME_IN_QUERY))
        cursor.newRow().add(segments[2])
        return cursor
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        android.util.Log.d("StickerStudio", "openFile uri=$uri caller=${android.os.Binder.getCallingUid()}")
        val segments = uri.pathSegments
        if (segments.size < 3) return null
        val packId = segments[1]
        val fileName = segments[2]
        val file = File(File(File(requireNotNull(context).filesDir, "stickers"), packId), fileName)
        if (!file.exists()) return null
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String = when (matcher.match(uri)) {
        METADATA_CODE -> "vnd.android.cursor.dir/vnd.$AUTHORITY.$METADATA"
        METADATA_CODE_FOR_SINGLE_PACK -> "vnd.android.cursor.item/vnd.$AUTHORITY.$METADATA"
        STICKERS_CODE -> "vnd.android.cursor.dir/vnd.$AUTHORITY.$STICKERS"
        STICKERS_ASSET_CODE -> "image/webp"
        else -> "application/octet-stream"
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        const val AUTHORITY: String = "com.zanqy.stickerstudio" + StickerStore.AUTHORITY_SUFFIX
        const val METADATA = "metadata"
        const val STICKERS = "stickers"
        const val STICKERS_ASSET = "stickers_asset"

        private const val METADATA_CODE = 1
        private const val METADATA_CODE_FOR_SINGLE_PACK = 2
        private const val STICKERS_CODE = 3
        private const val STICKERS_ASSET_CODE = 4

        const val STICKER_FILE_NAME_IN_QUERY = "sticker_file_name"
        private const val STICKER_FILE_EMOJI_IN_QUERY = "sticker_emoji"
        private const val STICKER_FILE_ACCESSIBILITY_TEXT_IN_QUERY = "sticker_accessibility_text"
        private const val STICKER_SOUND_FILE_NAME_IN_QUERY = "sticker_sound_file_name"

        private val matcher = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(AUTHORITY, METADATA, METADATA_CODE)
            addURI(AUTHORITY, "$METADATA/*", METADATA_CODE_FOR_SINGLE_PACK)
            addURI(AUTHORITY, "$STICKERS/*", STICKERS_CODE)
            addURI(AUTHORITY, "$STICKERS_ASSET/*/*", STICKERS_ASSET_CODE)
        }

        private val METADATA_COLUMNS = arrayOf(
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

        private val STICKER_COLUMNS = arrayOf(
            STICKER_FILE_NAME_IN_QUERY,
            STICKER_FILE_EMOJI_IN_QUERY,
            STICKER_FILE_ACCESSIBILITY_TEXT_IN_QUERY,
            STICKER_SOUND_FILE_NAME_IN_QUERY
        )
    }
}
