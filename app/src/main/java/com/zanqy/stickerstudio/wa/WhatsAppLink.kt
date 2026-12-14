package com.zanqy.stickerstudio.wa

import android.content.Context
import android.net.Uri
import com.zanqy.stickerstudio.data.StickerStore

/**
 * Tanya WhatsApp apakah paket ini sudah terpasang. Sumbernya provider
 * `com.whatsapp.provider.sticker_whitelist_check` (dipakai juga oleh sampel
 * resmi WhatsApp/stickers, WhitelistCheck.java).
 */
object WhatsAppLink {

    private const val CONSUMER = "com.whatsapp"
    private const val BUSINESS = "com.whatsapp.w4b"
    private const val QUERY_PATH = "is_whitelisted"
    private const val QUERY_RESULT = "result"

    fun installedPackages(context: Context): List<String> =
        listOf(CONSUMER, BUSINESS).filter { isInstalled(context, it) }

    fun isInstalled(context: Context, pkg: String): Boolean = runCatching {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    }.getOrDefault(false)

    fun isWhitelisted(context: Context, packId: String): Boolean =
        installedPackages(context).any { pkg -> isWhitelistedIn(context, pkg, packId) }

    private fun isWhitelistedIn(context: Context, whatsappPackage: String, packId: String): Boolean {
        val uri = Uri.Builder()
            .scheme("content")
            .authority("$whatsappPackage.provider.sticker_whitelist_check")
            .appendPath(QUERY_PATH)
            .appendQueryParameter("authority", StickerContentProvider.AUTHORITY)
            .appendQueryParameter("identifier", packId)
            .build()
        return runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                cursor.moveToFirst() && cursor.getInt(cursor.getColumnIndexOrThrow(QUERY_RESULT)) == 1
            } ?: false
        }.getOrDefault(false)
    }
}
