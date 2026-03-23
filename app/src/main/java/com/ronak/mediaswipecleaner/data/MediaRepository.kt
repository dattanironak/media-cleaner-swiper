package com.ronak.mediaswipecleaner.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import android.text.format.DateUtils
import com.ronak.mediaswipecleaner.model.MediaFilter
import com.ronak.mediaswipecleaner.model.MediaItem
import com.ronak.mediaswipecleaner.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface MediaRepository {
    suspend fun loadMedia(filter: MediaFilter): List<MediaItem>
    suspend fun deleteMedia(ids: List<Long>)
}

class MediaStoreRepository(
    private val context: Context,
    private val fallback: MediaRepository = FakeMediaRepository()
) : MediaRepository {

    override suspend fun loadMedia(filter: MediaFilter): List<MediaItem> = withContext(Dispatchers.IO) {
        runCatching {
            queryMediaStore(context.contentResolver, filter)
        }.getOrElse {
            fallback.loadMedia(filter)
        }
    }

    override suspend fun deleteMedia(ids: List<Long>) {
        // TODO: Wire this to a proper MediaStore deletion flow.
        // For Android 11+ this should use MediaStore.createDeleteRequest(...)
        // plus an IntentSender launcher in the Activity/UI layer.
        fallback.deleteMedia(ids)
    }

    private fun queryMediaStore(contentResolver: ContentResolver, filter: MediaFilter): List<MediaItem> {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Files.getContentUri("external")
        }
        val projection = buildList {
            add(MediaStore.Files.FileColumns._ID)
            add(MediaStore.Files.FileColumns.MEDIA_TYPE)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.SIZE)
            add(MediaStore.MediaColumns.DATE_ADDED)
            add(MediaStore.MediaColumns.MIME_TYPE)
            add("bucket_display_name")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.MediaColumns.RELATIVE_PATH)
            }
        }.toTypedArray()

        val selectionArgs = when (filter) {
            MediaFilter.ALL -> arrayOf(
                MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
                MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
            )
            MediaFilter.PHOTOS -> arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString())
            MediaFilter.VIDEOS -> arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString())
        }

        val selection = when (filter) {
            MediaFilter.ALL -> "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (?, ?)"
            MediaFilter.PHOTOS, MediaFilter.VIDEOS -> "${MediaStore.Files.FileColumns.MEDIA_TYPE} = ?"
        }

        val sortOrder = "${MediaStore.MediaColumns.DATE_ADDED} DESC"

        val items = mutableListOf<MediaItem>()
        contentResolver.query(collection, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
            val mediaTypeColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
            val displayNameColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            val dateAddedColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
            val bucketColumn = cursor.getColumnIndex("bucket_display_name")
            val relativePathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
            } else {
                -1
            }

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val mediaTypeValue = cursor.getInt(mediaTypeColumn)
                val mediaType = when (mediaTypeValue) {
                    MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE -> MediaType.PHOTO
                    MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> MediaType.VIDEO
                    else -> continue
                }
                val title = cursor.getString(displayNameColumn).orEmpty().ifBlank {
                    if (mediaType == MediaType.PHOTO) "Photo $id" else "Video $id"
                }
                val sizeBytes = cursor.getLong(sizeColumn)
                val dateAddedSeconds = cursor.getLong(dateAddedColumn)
                val bucket = bucketColumn.takeIf { it >= 0 }?.let(cursor::getString).orEmpty()
                val album = bucket.ifBlank { "Unknown album" }
                val relativePath = relativePathColumn.takeIf { it >= 0 }?.let(cursor::getString).orEmpty()
                val uriBase = when (mediaType) {
                    MediaType.PHOTO -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    MediaType.VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }
                val contentUri = ContentUris.withAppendedId(uriBase, id)
                val relativeTime = DateUtils.getRelativeTimeSpanString(
                    dateAddedSeconds * 1000,
                    System.currentTimeMillis(),
                    DateUtils.MINUTE_IN_MILLIS,
                    DateUtils.FORMAT_ABBREV_RELATIVE
                ).toString()

                val locationHint = relativePath.takeIf { it.isNotBlank() } ?: album
                items += MediaItem(
                    id = id,
                    title = title,
                    type = mediaType,
                    sizeBytes = sizeBytes,
                    subtitle = "$locationHint · ${formatBytes(sizeBytes)}",
                    contentUri = contentUri,
                    album = album,
                    relativeTime = relativeTime
                )
            }
        }
        items
    }
}

class FakeMediaRepository : MediaRepository {
    private val all = listOf(
        MediaItem(
            id = 1,
            title = "IMG_20260310_182201",
            type = MediaType.PHOTO,
            sizeBytes = 3_200_000,
            subtitle = "Camera · 3.2 MB",
            album = "Camera",
            relativeTime = "12 days ago"
        ),
        MediaItem(
            id = 2,
            title = "Beach Sunset",
            type = MediaType.PHOTO,
            sizeBytes = 4_850_000,
            subtitle = "WhatsApp Images · 4.8 MB",
            album = "WhatsApp Images",
            relativeTime = "10 days ago"
        ),
        MediaItem(
            id = 3,
            title = "VID_20260314_091120",
            type = MediaType.VIDEO,
            sizeBytes = 48_000_000,
            subtitle = "Camera · 48.0 MB",
            album = "Camera",
            relativeTime = "8 days ago"
        ),
        MediaItem(
            id = 4,
            title = "Screen Recording 241",
            type = MediaType.VIDEO,
            sizeBytes = 92_000_000,
            subtitle = "Screenshots · 92.0 MB",
            album = "Screenshots",
            relativeTime = "5 days ago"
        ),
        MediaItem(
            id = 5,
            title = "Receipt",
            type = MediaType.PHOTO,
            sizeBytes = 1_200_000,
            subtitle = "Downloads · 1.2 MB",
            album = "Downloads",
            relativeTime = "2 days ago"
        ),
        MediaItem(
            id = 6,
            title = "Duplicate Meme Clip",
            type = MediaType.VIDEO,
            sizeBytes = 16_000_000,
            subtitle = "Telegram · 16.0 MB",
            album = "Telegram",
            relativeTime = "Yesterday"
        )
    )

    override suspend fun loadMedia(filter: MediaFilter): List<MediaItem> {
        return when (filter) {
            MediaFilter.ALL -> all
            MediaFilter.PHOTOS -> all.filter { it.type == MediaType.PHOTO }
            MediaFilter.VIDEOS -> all.filter { it.type == MediaType.VIDEO }
        }
    }

    override suspend fun deleteMedia(ids: List<Long>) {
        // TODO: Replace with MediaStore deletion flow.
        // For Android 11+ this should likely use MediaStore.createDeleteRequest(...)
        // and user-confirmed deletion via IntentSender.
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / 1_000_000.0
    return if (mb >= 1000) {
        String.format("%.1f GB", mb / 1000.0)
    } else {
        String.format("%.1f MB", mb)
    }
}
