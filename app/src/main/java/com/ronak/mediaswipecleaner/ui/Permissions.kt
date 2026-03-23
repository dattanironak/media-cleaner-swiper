package com.ronak.mediaswipecleaner.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.ronak.mediaswipecleaner.model.MediaFilter
import com.ronak.mediaswipecleaner.model.PermissionStatus

object MediaPermissions {
    fun requiredPermissions(filter: MediaFilter): List<String> {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> when (filter) {
                MediaFilter.ALL -> listOf(
                    Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VIDEO
                )
                MediaFilter.PHOTOS -> listOf(Manifest.permission.READ_MEDIA_IMAGES)
                MediaFilter.VIDEOS -> listOf(Manifest.permission.READ_MEDIA_VIDEO)
            }
            else -> listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    fun readStatus(context: Context, filter: MediaFilter): PermissionStatus {
        val required = requiredPermissions(filter)
        val granted = required.filter { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }.toSet()

        return PermissionStatus(
            requiredPermissions = required,
            grantedPermissions = granted,
            hasRequiredAccess = granted.containsAll(required)
        )
    }
}
