package com.ronak.mediaswipecleaner.model

import android.net.Uri

enum class MediaFilter { ALL, PHOTOS, VIDEOS }
enum class MediaType { PHOTO, VIDEO }
enum class SwipeDecision { KEEP, SKIP, DELETE }

data class MediaItem(
    val id: Long,
    val title: String,
    val type: MediaType,
    val sizeBytes: Long,
    val subtitle: String,
    val emoji: String = if (type == MediaType.PHOTO) "🖼️" else "🎬",
    val contentUri: Uri? = null,
    val album: String = "",
    val relativeTime: String = ""
)

data class ReviewSummary(
    val deleteCount: Int,
    val estimatedSizeBytes: Long
)

data class PermissionStatus(
    val requiredPermissions: List<String>,
    val grantedPermissions: Set<String> = emptySet(),
    val hasRequiredAccess: Boolean = false,
    val lastDenied: Boolean = false
)
