package com.example.stickers

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log

/**
 * The interface WhatsApp uses to read sticker packs.
 * Every request is logged under the tag "StickerProvider" so problems show up in logcat.
 */
class StickerProvider : ContentProvider() {

    companion object {
        const val AUTHORITY = "com.example.stickers.stickercontentprovider"
        private const val TAG = "StickerProvider"
        private const val METADATA = 1
        private const val METADATA_ONE = 2
        private const val STICKERS = 3
        private const val STICKER_FILE = 4

        // Links and contact details WhatsApp reads for each pack.
        // These are placeholders: replace them with your real addresses before publishing.
        private const val PLAY_LINK = "https://play.google.com/store/apps/details?id=com.example.stickers"
        private const val IOS_LINK = "https://www.apple.com/app-store/"
        private const val EMAIL = "support@example.com"
        private const val WEBSITE = "https://example.com"
        private const val PRIVACY = "https://example.com/privacy"
        private const val LICENSE = "https://example.com/terms"

        private val matcher = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(AUTHORITY, "metadata", METADATA)
            addURI(AUTHORITY, "metadata/*", METADATA_ONE)
            addURI(AUTHORITY, "stickers/*", STICKERS)
            addURI(AUTHORITY, "stickers_asset/*/*", STICKER_FILE)
        }

        private val META_COLS = arrayOf(
            "sticker_pack_identifier", "sticker_pack_name", "sticker_pack_publisher",
            "sticker_pack_icon", "android_play_store_link", "ios_app_download_link",
            "sticker_pack_publisher_email", "sticker_pack_publisher_website",
            "sticker_pack_privacy_policy_website", "sticker_pack_license_agreement_website",
            "image_data_version", "avoid_cache", "animated_sticker_pack"
        )
        private val STICKER_COLS = arrayOf("sticker_file_name", "sticker_emoji")
    }

    override fun onCreate() = true

    private fun store() = PackStore(context!!)

    private fun metaRow(p: Pack): Array<Any> = arrayOf(
        p.id, p.name, p.author, "tray.png",
        PLAY_LINK, IOS_LINK, EMAIL, WEBSITE, PRIVACY, LICENSE,
        "1", "0", "0"
    )

    override fun query(
        uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?
    ): Cursor? {
        val store = store()
        val code = matcher.match(uri)
        Log.d(TAG, "query code=$code uri=$uri")
        return when (code) {
            METADATA -> MatrixCursor(META_COLS).also { c ->
                store.packs().forEach { c.addRow(metaRow(it)) }
            }
            METADATA_ONE -> MatrixCursor(META_COLS).also { c ->
                store.packs().find { it.id == uri.lastPathSegment }?.let { c.addRow(metaRow(it)) }
            }
            STICKERS -> MatrixCursor(STICKER_COLS).also { c ->
                store.packs().find { it.id == uri.lastPathSegment }?.stickers?.forEach {
                    c.addRow(arrayOf<Any>(it, "😀"))
                }
            }
            else -> null
        }
    }

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        if (matcher.match(uri) != STICKER_FILE) return null
        return try {
            val (_, packId, name) = uri.pathSegments
            val file = store().fileFor(packId, name)
            Log.d(TAG, "asset $packId/$name exists=${file.exists()} bytes=${file.length()}")
            AssetFileDescriptor(
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY), 0, file.length()
            )
        } catch (e: Exception) {
            Log.e(TAG, "asset failed: $uri", e)
            null
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0

    override fun getType(uri: Uri): String? = when (matcher.match(uri)) {
        METADATA -> "vnd.android.cursor.dir/vnd.com.whatsapp.stickers.metadata"
        METADATA_ONE -> "vnd.android.cursor.item/vnd.com.whatsapp.stickers.metadata"
        STICKERS -> "vnd.android.cursor.dir/vnd.com.whatsapp.stickers"
        STICKER_FILE -> if (uri.lastPathSegment?.endsWith(".png") == true) "image/png" else "image/webp"
        else -> null
    }
}
