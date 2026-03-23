package com.ronak.mediaswipecleaner.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.consume
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.ronak.mediaswipecleaner.model.MediaFilter
import com.ronak.mediaswipecleaner.model.MediaItem
import com.ronak.mediaswipecleaner.model.PermissionStatus
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    selectedFilter: MediaFilter,
    sessionMessage: String?,
    onFilterSelected: (MediaFilter) -> Unit,
    onStartCleanup: () -> Unit
) {
    Scaffold(topBar = { TopAppBar(title = { Text("Media Swipe Cleaner") }) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text("Clean up your gallery one decision at a time.", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Choose a media filter, request access, then swipe or tap through a small review deck.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MediaFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { onFilterSelected(filter) },
                        label = { Text(filter.name.lowercase().replaceFirstChar(Char::titlecase)) }
                    )
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("What this MVP does now", fontWeight = FontWeight.SemiBold)
                    Text("• Android runtime permission structure\n• Swipe deck with drag gestures\n• Queue review with real selected items\n• Fake repository, ready for MediaStore")
                }
            }
            sessionMessage?.let {
                SupportingMessage(message = it)
            }
            Spacer(Modifier.weight(1f))
            Button(onClick = onStartCleanup, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Text("Start Cleanup")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionScreen(
    selectedFilter: MediaFilter,
    permissionStatus: PermissionStatus,
    onRequestAccess: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Media permission") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Allow gallery access", style = MaterialTheme.typography.headlineSmall)
            Text("The app needs on-device media access to load your ${selectedFilter.name.lowercase()} deck.")
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Permissions requested", fontWeight = FontWeight.SemiBold)
                    permissionStatus.requiredPermissions.forEach { permission ->
                        Text("• ${permission.substringAfterLast('.')}" )
                    }
                    Text(
                        "TODO: connect this result to a MediaStore-backed repository and show permanent-denial rationale when needed.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (permissionStatus.lastDenied) {
                SupportingMessage("Access was denied. Retry once, or open Settings if Android marked it as blocked.")
            }
            Spacer(Modifier.weight(1f))
            Button(onClick = onRequestAccess, modifier = Modifier.fillMaxWidth()) { Text("Request Access") }
            OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Settings, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Open App Settings")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeDeckScreen(
    item: MediaItem?,
    progressText: String,
    queueSummary: String,
    reviewedCount: Int,
    isLoading: Boolean,
    sessionMessage: String?,
    onDelete: () -> Unit,
    onSkip: () -> Unit,
    onKeep: () -> Unit,
    onUndo: () -> Unit,
    onReviewQueue: () -> Unit
) {
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    var dragOffsetX by remember(item?.id) { mutableFloatStateOf(0f) }
    val rotation by animateFloatAsState(targetValue = dragOffsetX / 28f, animationSpec = tween(120), label = "rotation")
    val swipeThresholdPx = with(androidx.compose.ui.platform.LocalDensity.current) { (screenWidth * 0.22f).toPx() }

    fun settleDecision() {
        when {
            dragOffsetX > swipeThresholdPx -> onKeep()
            dragOffsetX < -swipeThresholdPx -> onDelete()
            else -> onSkip()
        }
        dragOffsetX = 0f
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Review media") }) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Progress: $progressText", fontWeight = FontWeight.SemiBold)
            LinearProgressIndicator(
                progress = { progressText.substringBefore('/').trim().toFloatOrNull()?.div(progressText.substringAfter('/').trim().toFloatOrNull() ?: 1f) ?: 0f },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = onReviewQueue, label = { Text("Queue") })
                AssistChip(onClick = {}, label = { Text(queueSummary) })
                AssistChip(onClick = {}, label = { Text("Reviewed: $reviewedCount") })
            }
            sessionMessage?.let { SupportingMessage(it) }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .offset { IntOffset(dragOffsetX.roundToInt(), 0) }
                    .graphicsLayer { rotationZ = rotation }
                    .pointerInput(item?.id) {
                        detectDragGestures(
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetX += dragAmount.x
                            },
                            onDragEnd = { settleDecision() },
                            onDragCancel = { dragOffsetX = 0f }
                        )
                    },
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    SwipeHintOverlay(dragOffsetX = dragOffsetX)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.75f)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isLoading) {
                            Text("Loading…", style = MaterialTheme.typography.headlineMedium)
                        } else {
                            Text(item?.emoji ?: "📁", style = MaterialTheme.typography.displayLarge)
                        }
                    }
                    Text(item?.title ?: "No media", style = MaterialTheme.typography.headlineSmall)
                    Text(item?.subtitle ?: "Nothing left to review", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (item != null) {
                        Text(
                            "${item.album} · ${item.relativeTime} · ${formatBytes(item.sizeBytes)}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        "Drag right to keep, left to delete. A small release near center counts as skip.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Delete, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Delete")
                }
                OutlinedButton(onClick = onSkip, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Skip")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onKeep, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Check, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Keep")
                }
                OutlinedButton(onClick = onUndo, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Undo")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(
    deleteCount: Int,
    estimatedSizeBytes: Long,
    keepCount: Int,
    skipCount: Int,
    items: List<MediaItem>,
    isDeleting: Boolean,
    onDeleteNow: () -> Unit,
    onBackToDeck: () -> Unit,
    onUndo: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Review selected") },
                navigationIcon = {
                    IconButton(onClick = onBackToDeck) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ready to delete", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("$deleteCount items selected")
                    Text("Estimated size: ${formatBytes(estimatedSizeBytes)}")
                    Text("$keepCount kept · $skipCount skipped", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text("Selected items", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (items.isEmpty()) {
                SupportingMessage("No items are queued for deletion yet. Go back to the deck and swipe left on a few cards.")
            } else {
                items.forEach { media ->
                    Card {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(media.emoji)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(media.title, fontWeight = FontWeight.Medium)
                                Text(media.subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "${media.album} · ${media.relativeTime}",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Text(formatBytes(media.sizeBytes), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            Button(
                onClick = onDeleteNow,
                enabled = !isDeleting,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isDeleting) "Preparing delete request…" else "Delete Selected")
            }
            OutlinedButton(onClick = onBackToDeck, modifier = Modifier.fillMaxWidth()) { Text("Back to deck") }
            OutlinedButton(onClick = onUndo, modifier = Modifier.fillMaxWidth()) { Text("Undo last action") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DoneScreen(message: String?, onStartOver: () -> Unit) {
    Scaffold(topBar = { TopAppBar(title = { Text("Done") }) }) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(56.dp))
                Text("Cleanup flow complete", style = MaterialTheme.typography.headlineSmall)
                Text(
                    message ?: "This MVP finishes locally. Real deletion confirmation can be plugged into the review step via MediaStore.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = onStartOver) { Text("Start Over") }
            }
        }
    }
}

@Composable
private fun SupportingMessage(message: String) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(14.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SwipeHintOverlay(dragOffsetX: Float) {
    val (label, color) = when {
        dragOffsetX > 80f -> "KEEP" to Color(0xFF1B8F4B)
        dragOffsetX < -80f -> "DELETE" to Color(0xFFC4382A)
        dragOffsetX.absoluteValue > 18f -> "SKIP" to Color(0xFF8A6A00)
        else -> return
    }
    Text(
        text = label,
        color = color,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .border(2.dp, color, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / 1_000_000.0
    return if (mb >= 1000) {
        "${(mb / 1000.0 * 10).roundToInt() / 10.0} GB"
    } else {
        "${(mb * 10).roundToInt() / 10.0} MB"
    }
}
