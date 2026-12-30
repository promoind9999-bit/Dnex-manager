package com.dnex.manager.ui.screens.viewer

import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.dnex.manager.data.local.FileUtils
import com.dnex.manager.data.media.ImageMetadata
import com.dnex.manager.data.media.MediaExifHelper
import com.dnex.manager.data.media.WallpaperHelper
import com.dnex.manager.di.AppContainer
import com.dnex.manager.domain.model.FileCategory
import com.dnex.manager.ui.components.HairlineDivider
import com.dnex.manager.ui.components.SecureMediaEffect
import com.dnex.manager.ui.components.StatusPill
import com.dnex.manager.ui.components.TextInputDialog
import com.dnex.manager.ui.components.WallpaperTargetDialog
import com.dnex.manager.ui.components.tvFocusable
import com.dnex.manager.ui.theme.DnexTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun ImageViewerScreen(
    filePath: String,
    isVaultMedia: Boolean,
    isTv: Boolean,
    container: AppContainer,
    onBack: () -> Unit,
    onShare: (String) -> Unit,
    onOpenWith: (String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }

    // Enforce FLAG_SECURE & wipe decrypted temp file on close for Vault media
    SecureMediaEffect(
        isVaultMedia = isVaultMedia,
        tempFilePathToDelete = if (isVaultMedia) filePath else null
    )

    val imagePaths = remember(filePath, isVaultMedia) {
        val initial = File(filePath)
        val siblings = if (isVaultMedia) {
            listOf(filePath)
        } else {
            initial.parentFile?.listFiles()
                ?.filter { it.isFile && FileUtils.classify(it.name, false) == FileCategory.IMAGE }
                ?.sortedBy { it.name.lowercase() }
                ?.map { it.absolutePath }
                .orEmpty()
                .ifEmpty { listOf(filePath) }
        }
        mutableStateListOf<String>().apply { addAll(siblings) }
    }

    val startIndex = remember(filePath) { imagePaths.indexOf(filePath).coerceAtLeast(0) }
    val pagerState = rememberPagerState(initialPage = startIndex) { imagePaths.size.coerceAtLeast(1) }

    var showControls by remember { mutableStateOf(true) }
    var rotationDeg by remember { mutableFloatStateOf(0f) }
    var isCurrentZoomed by remember { mutableStateOf(false) }
    var slideshowSeconds by remember { mutableIntStateOf(0) } // 0 = off, 3 = 3s, 5 = 5s
    var showMoreMenu by remember { mutableStateOf(false) }
    var showWallpaperDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var metadata by remember { mutableStateOf<ImageMetadata?>(null) }

    val currentPath = imagePaths.getOrNull(pagerState.currentPage) ?: filePath
    val currentFile = File(currentPath)

    // Reset rotation & load EXIF when switching pages
    LaunchedEffect(currentPath) {
        rotationDeg = 0f
        isCurrentZoomed = false
    }

    LaunchedEffect(showInfoSheet, currentPath) {
        if (showInfoSheet) {
            metadata = MediaExifHelper.extractImageMetadata(currentPath)
        }
    }

    // Auto-advance slideshow timer (3s / 5s)
    LaunchedEffect(slideshowSeconds, imagePaths.size) {
        if (slideshowSeconds > 0 && imagePaths.size > 1) {
            showControls = false
            while (true) {
                delay(slideshowSeconds * 1000L)
                val next = (pagerState.currentPage + 1) % imagePaths.size
                pagerState.animateScrollToPage(next)
            }
        }
    }

    // Auto-hide controls after 4s on phone
    LaunchedEffect(showControls, slideshowSeconds) {
        if (showControls && !isTv && !showMoreMenu && !showInfoSheet && !showWallpaperDialog && !showRenameDialog) {
            delay(4500L)
            showControls = false
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (imagePaths.size > 1) {
                            scope.launch {
                                val next = (pagerState.currentPage + 1).coerceAtMost(imagePaths.lastIndex)
                                pagerState.animateScrollToPage(next)
                            }
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (imagePaths.size > 1) {
                            scope.launch {
                                val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                pagerState.animateScrollToPage(prev)
                            }
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        showControls = !showControls
                        true
                    }
                    else -> false
                }
            }
    ) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !isCurrentZoomed,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val path = imagePaths.getOrNull(page) ?: return@HorizontalPager
            val isActive = page == pagerState.currentPage
            ZoomableImagePage(
                path = path,
                rotationDeg = if (isActive) rotationDeg else 0f,
                onTap = { showControls = !showControls },
                onZoomChanged = { zoomed -> if (isActive) isCurrentZoomed = zoomed }
            )
        }

        // Top executive overlay bar
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent)
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.tvFocusable(shape = CircleShape)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = currentFile.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isVaultMedia) {
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusPill("SECURE", Color(0xFFFBBF24), Color(0xFF2B1C06))
                        }
                    }
                    Text(
                        text = buildString {
                            if (imagePaths.size > 1) append("${pagerState.currentPage + 1} / ${imagePaths.size} · ")
                            append(FileUtils.formatBytes(currentFile.length()))
                            if (slideshowSeconds > 0) append(" · Slideshow ${slideshowSeconds}s")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFCBD5E1)
                    )
                }

                // Slideshow toggle
                if (imagePaths.size > 1) {
                    IconButton(
                        onClick = {
                            slideshowSeconds = when (slideshowSeconds) {
                                0 -> 3
                                3 -> 5
                                else -> 0
                            }
                            onMessage(
                                if (slideshowSeconds > 0) "Slideshow: ${slideshowSeconds}s"
                                else "Slideshow stopped"
                            )
                        },
                        modifier = Modifier.tvFocusable(shape = CircleShape)
                    ) {
                        Icon(
                            imageVector = if (slideshowSeconds > 0) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Slideshow",
                            tint = if (slideshowSeconds > 0) Color(0xFFD4AF37) else Color.White
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { showMoreMenu = true },
                        modifier = Modifier.tvFocusable(shape = CircleShape)
                    ) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "More", tint = Color.White)
                    }
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false }
                    ) {
                        if (!isVaultMedia) {
                            DropdownMenuItem(
                                text = { Text("Set as Wallpaper") },
                                leadingIcon = { Icon(Icons.Rounded.Wallpaper, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    showWallpaperDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Rename") },
                                leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    showRenameDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Open with...") },
                                leadingIcon = { Icon(Icons.Rounded.OpenInNew, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    onOpenWith(currentPath)
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Info & EXIF") },
                            leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                showInfoSheet = true
                            }
                        )
                    }
                }
            }
        }

        // Bottom executive action bar
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ViewerActionChip(Icons.Rounded.RotateRight, "Rotate") {
                    rotationDeg = (rotationDeg + 90f) % 360f
                }
                if (!isVaultMedia) {
                    ViewerActionChip(Icons.Rounded.Wallpaper, "Wallpaper") {
                        showWallpaperDialog = true
                    }
                    ViewerActionChip(Icons.Rounded.Share, "Share") {
                        onShare(currentPath)
                    }
                }
                ViewerActionChip(Icons.Rounded.Info, "EXIF") {
                    showInfoSheet = true
                }
                if (!isVaultMedia) {
                    ViewerActionChip(Icons.Rounded.DeleteOutline, "Trash", tint = Color(0xFFFCA5A5)) {
                        scope.launch {
                            val target = currentPath
                            container.fileRepository.moveToTrash(listOf(target)).fold(
                                onSuccess = {
                                    onMessage("Moved to Recycle Bin")
                                    imagePaths.remove(target)
                                    if (imagePaths.isEmpty()) onBack()
                                },
                                onFailure = { onMessage(it.message ?: "Delete failed") }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showWallpaperDialog) {
        WallpaperTargetDialog(
            isTv = isTv,
            onSelect = { target ->
                showWallpaperDialog = false
                scope.launch {
                    WallpaperHelper.setWallpaper(context, currentPath, target).fold(
                        onSuccess = { onMessage("Wallpaper updated (${target.label})") },
                        onFailure = { onMessage(it.message ?: "Failed to set wallpaper") }
                    )
                }
            },
            onDismiss = { showWallpaperDialog = false }
        )
    }

    if (showRenameDialog) {
        TextInputDialog(
            title = "Rename Image",
            label = "New name",
            initialValue = currentFile.name,
            confirmLabel = "Rename",
            onConfirm = { newName ->
                showRenameDialog = false
                scope.launch {
                    val idx = pagerState.currentPage
                    container.fileRepository.rename(currentPath, newName).fold(
                        onSuccess = { renamed ->
                            if (idx in imagePaths.indices) imagePaths[idx] = renamed.path
                            onMessage("Renamed to \"${renamed.name}\"")
                        },
                        onFailure = { onMessage(it.message ?: "Rename failed") }
                    )
                }
            },
            onDismiss = { showRenameDialog = false }
        )
    }

    if (showInfoSheet) {
        val extras = DnexTheme.extras
        ModalBottomSheet(
            onDismissRequest = { showInfoSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = extras.surfaceElevated
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Image Details & EXIF", style = MaterialTheme.typography.headlineSmall, color = extras.textPrimary)
                HairlineDivider()
                val meta = metadata
                if (meta == null) {
                    Text("Reading metadata…", style = MaterialTheme.typography.bodySmall, color = extras.textSecondary)
                } else {
                    MetadataLine("Name", meta.fileName)
                    MetadataLine("Resolution", meta.resolutionText)
                    MetadataLine("Size", meta.sizeText)
                    MetadataLine("Type", meta.mimeType)
                    MetadataLine("Modified", meta.modifiedText)
                    MetadataLine("Path", meta.filePath)
                    if (meta.exifItems.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        HairlineDivider()
                        Text("Camera EXIF", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        meta.exifItems.forEach { (k, v) ->
                            MetadataLine(k, v)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomableImagePage(
    path: String,
    rotationDeg: Float,
    onTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var scale by remember(path) { mutableFloatStateOf(1f) }
    var offset by remember(path) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(scale) {
        onZoomChanged(scale > 1.05f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(path) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (scale > 1.15f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                    }
                )
            }
            .pointerInput(path) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        val pointerCount = event.changes.size

                        if (pointerCount >= 2 || scale > 1.05f) {
                            val nextScale = (scale * zoomChange).coerceIn(1f, 5f)
                            scale = nextScale
                            offset = if (nextScale > 1.05f) {
                                Offset(offset.x + panChange.x, offset.y + panChange.y)
                            } else {
                                Offset.Zero
                            }
                            if (pointerCount >= 2 || scale > 1.05f) {
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(File(path))
                .crossfade(true)
                .build(),
            contentDescription = File(path).name,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y,
                    rotationZ = rotationDeg
                )
        )
    }
}

@Composable
private fun ViewerActionChip(
    icon: ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = Color.White.copy(alpha = 0.08f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.tvFocusable(shape = RoundedCornerShape(14.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(3.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = tint)
        }
    }
}

@Composable
private fun MetadataLine(label: String, value: String) {
    val extras = DnexTheme.extras
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = extras.textSecondary)
        Text(value, style = MaterialTheme.typography.bodySmall, color = extras.textPrimary)
    }
}
