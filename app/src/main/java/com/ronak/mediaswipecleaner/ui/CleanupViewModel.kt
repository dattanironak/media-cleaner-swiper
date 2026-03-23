package com.ronak.mediaswipecleaner.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ronak.mediaswipecleaner.data.MediaRepository
import com.ronak.mediaswipecleaner.data.MediaStoreRepository
import com.ronak.mediaswipecleaner.model.MediaFilter
import com.ronak.mediaswipecleaner.model.MediaItem
import com.ronak.mediaswipecleaner.model.PermissionStatus
import com.ronak.mediaswipecleaner.model.SwipeDecision
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AppScreen {
    data object Home : AppScreen
    data object Permission : AppScreen
    data object Swipe : AppScreen
    data object Review : AppScreen
    data object Done : AppScreen
}

data class CleanupUiState(
    val screen: AppScreen = AppScreen.Home,
    val selectedFilter: MediaFilter = MediaFilter.ALL,
    val permissionStatus: PermissionStatus = PermissionStatus(emptyList()),
    val mediaItems: List<MediaItem> = emptyList(),
    val currentIndex: Int = 0,
    val deleteIds: List<Long> = emptyList(),
    val keepIds: List<Long> = emptyList(),
    val skipIds: List<Long> = emptyList(),
    val history: List<Pair<Long, SwipeDecision>> = emptyList(),
    val isLoadingMedia: Boolean = false,
    val isDeleting: Boolean = false,
    val sessionMessage: String? = null
) {
    val currentItem: MediaItem? get() = mediaItems.getOrNull(currentIndex)
    val reviewedCount: Int get() = history.size
    val progressText: String get() = if (mediaItems.isEmpty()) "0 / 0" else "${currentIndex + 1} / ${mediaItems.size}"
    val deleteItems: List<MediaItem> get() = mediaItems.filter { deleteIds.contains(it.id) }
    val estimatedDeleteBytes: Long get() = deleteItems.sumOf { it.sizeBytes }
    val queueSummary: String
        get() = buildString {
            append("${deleteIds.size} delete")
            append(" · ${keepIds.size} keep")
            append(" · ${skipIds.size} skip")
        }
}

class CleanupViewModel(
    application: Application,
    private val repository: MediaRepository = MediaStoreRepository(application.applicationContext)
) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(CleanupUiState())
    val uiState: StateFlow<CleanupUiState> = _uiState.asStateFlow()

    fun selectFilter(filter: MediaFilter) {
        _uiState.update { current ->
            current.copy(
                selectedFilter = filter,
                permissionStatus = current.permissionStatus.copy(requiredPermissions = emptyList()),
                sessionMessage = null
            )
        }
    }

    fun startCleanup(permissionStatus: PermissionStatus) {
        _uiState.update {
            it.copy(
                permissionStatus = permissionStatus,
                screen = if (permissionStatus.hasRequiredAccess) AppScreen.Swipe else AppScreen.Permission,
                sessionMessage = null
            )
        }
        if (permissionStatus.hasRequiredAccess) prepareMedia()
    }

    fun updatePermissionStatus(status: PermissionStatus) {
        val shouldPrepare = _uiState.value.screen == AppScreen.Permission && status.hasRequiredAccess
        _uiState.update {
            it.copy(
                permissionStatus = status,
                sessionMessage = if (status.lastDenied) "Media access was denied. You can retry or use Android Settings." else null
            )
        }
        if (shouldPrepare) prepareMedia()
    }

    fun prepareMedia() {
        _uiState.update {
            it.copy(
                isLoadingMedia = true,
                mediaItems = emptyList(),
                currentIndex = 0,
                deleteIds = emptyList(),
                keepIds = emptyList(),
                skipIds = emptyList(),
                history = emptyList(),
                sessionMessage = null
            )
        }
        viewModelScope.launch {
            val items = repository.loadMedia(_uiState.value.selectedFilter)
            _uiState.update {
                it.copy(
                    screen = if (items.isEmpty()) AppScreen.Done else AppScreen.Swipe,
                    mediaItems = items,
                    isLoadingMedia = false,
                    sessionMessage = if (items.isEmpty()) {
                        "No photos or videos matched this filter on the device."
                    } else {
                        "Loaded ${items.size} item(s) from MediaStore."
                    }
                )
            }
        }
    }

    fun mark(decision: SwipeDecision) {
        val state = _uiState.value
        val item = state.currentItem ?: return

        _uiState.update {
            it.copy(
                deleteIds = when (decision) {
                    SwipeDecision.DELETE -> it.deleteIds + item.id
                    else -> it.deleteIds
                },
                keepIds = when (decision) {
                    SwipeDecision.KEEP -> it.keepIds + item.id
                    else -> it.keepIds
                },
                skipIds = when (decision) {
                    SwipeDecision.SKIP -> it.skipIds + item.id
                    else -> it.skipIds
                },
                history = it.history + (item.id to decision),
                currentIndex = it.currentIndex + 1,
                screen = if (it.currentIndex + 1 >= it.mediaItems.size) AppScreen.Review else AppScreen.Swipe,
                sessionMessage = null
            )
        }
    }

    fun undo() {
        val state = _uiState.value
        val last = state.history.lastOrNull() ?: run {
            _uiState.update { it.copy(sessionMessage = "Nothing to undo yet.") }
            return
        }
        _uiState.update {
            it.copy(
                history = it.history.dropLast(1),
                currentIndex = (it.currentIndex - 1).coerceAtLeast(0),
                deleteIds = it.deleteIds - last.first,
                keepIds = it.keepIds - last.first,
                skipIds = it.skipIds - last.first,
                screen = AppScreen.Swipe,
                sessionMessage = "Last action removed from the queue."
            )
        }
    }

    fun goToReview() {
        _uiState.update { it.copy(screen = AppScreen.Review, sessionMessage = null) }
    }

    fun backToDeck() {
        _uiState.update { it.copy(screen = AppScreen.Swipe, sessionMessage = null) }
    }

    fun confirmDelete() {
        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true, sessionMessage = null) }
            repository.deleteMedia(_uiState.value.deleteIds)
            _uiState.update {
                it.copy(
                    isDeleting = false,
                    screen = AppScreen.Done,
                    sessionMessage = if (it.deleteIds.isEmpty()) {
                        "No items were queued for deletion."
                    } else {
                        "Delete request plumbing is still TODO. ${it.deleteIds.size} item(s) stayed queued only in-app."
                    }
                )
            }
        }
    }

    fun reset() {
        _uiState.value = CleanupUiState()
    }
}
