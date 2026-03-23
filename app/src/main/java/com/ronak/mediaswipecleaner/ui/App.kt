package com.ronak.mediaswipecleaner.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ronak.mediaswipecleaner.model.SwipeDecision
import com.ronak.mediaswipecleaner.ui.screens.DoneScreen
import com.ronak.mediaswipecleaner.ui.screens.HomeScreen
import com.ronak.mediaswipecleaner.ui.screens.PermissionScreen
import com.ronak.mediaswipecleaner.ui.screens.ReviewScreen
import com.ronak.mediaswipecleaner.ui.screens.SwipeDeckScreen

@Composable
fun MediaSwipeCleanerApp(viewModel: CleanupViewModel = viewModel()) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result.filterValues { it }.keys
        val required = MediaPermissions.requiredPermissions(state.selectedFilter)
        viewModel.updatePermissionStatus(
            com.ronak.mediaswipecleaner.model.PermissionStatus(
                requiredPermissions = required,
                grantedPermissions = granted,
                hasRequiredAccess = granted.containsAll(required),
                lastDenied = !granted.containsAll(required)
            )
        )
    }

    LaunchedEffect(state.selectedFilter) {
        viewModel.updatePermissionStatus(MediaPermissions.readStatus(context, state.selectedFilter))
    }

    when (state.screen) {
        AppScreen.Home -> HomeScreen(
            selectedFilter = state.selectedFilter,
            sessionMessage = state.sessionMessage,
            onFilterSelected = viewModel::selectFilter,
            onStartCleanup = {
                viewModel.startCleanup(MediaPermissions.readStatus(context, state.selectedFilter))
            }
        )
        AppScreen.Permission -> PermissionScreen(
            selectedFilter = state.selectedFilter,
            permissionStatus = state.permissionStatus,
            onRequestAccess = { permissionLauncher.launch(state.permissionStatus.requiredPermissions.toTypedArray()) },
            onOpenSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                )
            },
            onBack = viewModel::reset
        )
        AppScreen.Swipe -> SwipeDeckScreen(
            item = state.currentItem,
            progressText = state.progressText,
            queueSummary = state.queueSummary,
            reviewedCount = state.reviewedCount,
            isLoading = state.isLoadingMedia,
            sessionMessage = state.sessionMessage,
            onDelete = { viewModel.mark(SwipeDecision.DELETE) },
            onSkip = { viewModel.mark(SwipeDecision.SKIP) },
            onKeep = { viewModel.mark(SwipeDecision.KEEP) },
            onUndo = viewModel::undo,
            onReviewQueue = viewModel::goToReview
        )
        AppScreen.Review -> ReviewScreen(
            deleteCount = state.deleteIds.size,
            estimatedSizeBytes = state.estimatedDeleteBytes,
            keepCount = state.keepIds.size,
            skipCount = state.skipIds.size,
            items = state.deleteItems,
            isDeleting = state.isDeleting,
            onDeleteNow = viewModel::confirmDelete,
            onBackToDeck = viewModel::backToDeck,
            onUndo = viewModel::undo
        )
        AppScreen.Done -> DoneScreen(
            message = state.sessionMessage,
            onStartOver = viewModel::reset
        )
    }
}
