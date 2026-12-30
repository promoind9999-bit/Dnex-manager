package com.dnex.manager.ui.screens.viewer

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.dnex.manager.data.db.PlaybackPositionEntity
import com.dnex.manager.data.local.FileUtils
import com.dnex.manager.data.media.MediaExifHelper
import com.dnex.manager.di.AppContainer
import com.dnex.manager.domain.model.FileCategory
import com.dnex.manager.ui.components.SecureMediaEffect
import com.dnex.manager.ui.components.StatusPill
import com.dnex.manager.ui.components.tvFocusable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class ResizeOption(val label: String, val mode: Int) {
    FIT("Fit", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    FILL("Fill", AspectRatioFrameLayout.RESIZE_MODE_FILL),
    ZOOM("Zoom", AspectRatioFrameLayout.RESIZE_MODE_ZOOM)
}

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    filePath: String,
    isVaultMedia: Boolean,
    isTv: Boolean,
    container: AppContainer,
    onBack: () -> Unit,
    onOpenWith: (String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val focusRequester = remember { FocusRequester() }

    SecureMediaEffect(
        isVaultMedia = isVaultMedia,
        tempFilePathToDelete = if (isVaultMedia) filePath else null
    )

    val playlist = remember(filePath, isVaultMedia) {
        if (isVaultMedia) listOf(filePath)
        else {
            val initial = File(filePath)
            initial.parentFile?.listFiles()
                ?.filter { it.isFile && FileUtils.classify(it.name, false) == FileCategory.VIDEO }
                ?.sortedBy { it.name.lowercase() }
                ?.map { it.absolutePath }
                .orEmpty()
                .ifEmpty { listOf(filePath) }
        }
    }

    var currentIndex by remember { mutableIntStateOf(playlist.indexOf(filePath).coerceAtLeast(0)) }
    val currentPath = playlist.getOrNull(currentIndex) ?: filePath

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build()
    }

    var isPlaying by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var showControls by remember { mutableStateOf(true) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var resizeOption by remember { mutableStateOf(ResizeOption.FIT) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var isLandscapeLocked by remember { mutableStateOf(false) }
    var gestureHudText by remember { mutableStateOf<String?>(null) }
    var gestureHudIsBrightness by remember { mutableStateOf(false) }
    var seekFeedback by remember { mutableStateOf<String?>(null) }

    val saveCurrentPosition: (String) -> Unit = { path ->
        if (!isVaultMedia) {
            val pos = exoPlayer.currentPosition
            val dur = exoPlayer.duration
            if (dur > 0L) {
                scope.launch(Dispatchers.IO) {
                    if (pos > dur * 0.95) {
                        container.database.dnexDao().clearPlaybackPosition(path)
                    } else if (pos > 2000L) {
                        container.database.dnexDao().savePlaybackPosition(
                            PlaybackPositionEntity(path, pos, dur)
                        )
                    }
                }
            }
        }
    }

    // Load media & restore saved Room DB playback position
    LaunchedEffect(currentPath) {
        exoPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(File(currentPath))))
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
        exoPlayer.prepare()
        if (!isVaultMedia) {
            val saved = withContext(Dispatchers.IO) {
                runCatching { container.database.dnexDao().getPlaybackPosition(currentPath) }.getOrNull()
            }
            if (saved != null && saved.positionMs > 3000L && saved.positionMs < saved.durationMs * 0.95) {
                exoPlayer.seekTo(saved.positionMs)
                onMessage("Resumed at ${MediaExifHelper.formatDuration(saved.positionMs)}")
            }
        }
        exoPlayer.playWhenReady = true
    }

    // Player listener
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
        }
    }

    // Proper lifecycle pause/resume/release + orientation restore
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    saveCurrentPosition(currentPath)
                    exoPlayer.pause()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            saveCurrentPosition(currentPath)
            exoPlayer.release()
            if (isLandscapeLocked) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    // Progress ticker
    LaunchedEffect(exoPlayer, isPlaying) {
        while (true) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(durationMs)
            delay(350L)
        }
    }

    // Auto-hide HUD controls
    LaunchedEffect(showControls, isPlaying, showSpeedMenu) {
        if (showControls && isPlaying && !showSpeedMenu && !isTv) {
            delay(4000L)
            showControls = false
        }
    }

    LaunchedEffect(gestureHudText) {
        if (gestureHudText != null) {
            delay(900L)
            gestureHudText = null
        }
    }

    LaunchedEffect(seekFeedback) {
        if (seekFeedback != null) {
            delay(650L)
            seekFeedback = null
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val seekBy: (Long) -> Unit = { delta ->
        val next = (exoPlayer.currentPosition + delta).coerceIn(0L, exoPlayer.duration.coerceAtLeast(0L))
        exoPlayer.seekTo(next)
        positionMs = next
        seekFeedback = if (delta > 0) "+${delta / 1000}s" else "${delta / 1000}s"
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
                        seekBy(10_000L)
                        showControls = true
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        seekBy(-10_000L)
                        showControls = true
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        showControls = !showControls
                        true
                    }
                    else -> false
                }
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = resizeOption.mode
                }
            },
            update = { view ->
                view.resizeMode = resizeOption.mode
            },
            modifier = Modifier.fillMaxSize()
        )

        // Touch gesture layer (tap to toggle HUD, double-tap left/right ±10s, vertical drag Brightness/Volume)
        if (!isTv) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { showControls = !showControls },
                            onDoubleTap = { offset ->
                                if (offset.x < size.width / 2f) {
                                    seekBy(-10_000L)
                                } else {
                                    seekBy(10_000L)
                                }
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        var isLeftSide = true
                        detectVerticalDragGestures(
                            onDragStart = { start ->
                                isLeftSide = start.x < size.width / 2f
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val deltaFraction = -dragAmount / (size.height.coerceAtLeast(1) * 0.7f)
                                if (isLeftSide) {
                                    val win = activity?.window ?: return@detectVerticalDragGestures
                                    val attrs = win.attributes
                                    val cur = if (attrs.screenBrightness < 0f) 0.5f else attrs.screenBrightness
                                    val next = (cur + deltaFraction).coerceIn(0.05f, 1f)
                                    attrs.screenBrightness = next
                                    win.attributes = attrs
                                    gestureHudIsBrightness = true
                                    gestureHudText = "${(next * 100).toInt()}%"
                                } else {
                                    val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                    val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                    val step = if (deltaFraction > 0.03f) 1 else if (deltaFraction < -0.03f) -1 else 0
                                    if (step != 0) {
                                        val nextVol = (curVol + step).coerceIn(0, maxVol)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                        gestureHudIsBrightness = false
                                        gestureHudText = "${((nextVol.toFloat() / maxVol) * 100).toInt()}%"
                                    }
                                }
                            }
                        )
                    }
            )
        }

        // Brightness / Volume gesture pill
        gestureHudText?.let { value ->
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (gestureHudIsBrightness) Icons.Rounded.Brightness6 else Icons.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }

        // Double-tap seek feedback pill
        seekFeedback?.let { label ->
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 86.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFFD4AF37),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }

        // Overlay HUD controls
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent))
                        )
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.tvFocusable(shape = CircleShape)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = File(currentPath).name,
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
                        if (playlist.size > 1) {
                            Text(
                                text = "Video ${currentIndex + 1} of ${playlist.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }

                    // Speed Selector
                    Box {
                        IconButton(onClick = { showSpeedMenu = true }, modifier = Modifier.tvFocusable(shape = CircleShape)) {
                            Icon(Icons.Rounded.Speed, contentDescription = "Speed", tint = Color.White)
                        }
                        DropdownMenu(expanded = showSpeedMenu, onDismissRequest = { showSpeedMenu = false }) {
                            listOf(0.5f, 1f, 1.25f, 1.5f, 2f).forEach { speed ->
                                DropdownMenuItem(
                                    text = { Text("${speed}x${if (playbackSpeed == speed) " ✓" else ""}") },
                                    onClick = {
                                        showSpeedMenu = false
                                        playbackSpeed = speed
                                        exoPlayer.playbackParameters = PlaybackParameters(speed)
                                    }
                                )
                            }
                        }
                    }

                    // Aspect Ratio Toggle
                    IconButton(
                        onClick = {
                            val entries = ResizeOption.entries
                            resizeOption = entries[(entries.indexOf(resizeOption) + 1) % entries.size]
                            onMessage("Aspect: ${resizeOption.label}")
                        },
                        modifier = Modifier.tvFocusable(shape = CircleShape)
                    ) {
                        Icon(Icons.Rounded.AspectRatio, contentDescription = "Aspect Ratio", tint = Color.White)
                    }

                    // Rotation Toggle (Phones/Tablets)
                    if (!isTv) {
                        IconButton(
                            onClick = {
                                isLandscapeLocked = !isLandscapeLocked
                                activity?.requestedOrientation = if (isLandscapeLocked) {
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                } else {
                                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ScreenRotation,
                                contentDescription = "Rotate",
                                tint = if (isLandscapeLocked) Color(0xFFD4AF37) else Color.White
                            )
                        }
                    }

                    if (!isVaultMedia) {
                        IconButton(onClick = { onOpenWith(currentPath) }, modifier = Modifier.tvFocusable(shape = CircleShape)) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = "Open with", tint = Color.White)
                        }
                    }
                }

                // Center Transport Controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (playlist.size > 1) {
                        IconButton(
                            onClick = {
                                saveCurrentPosition(currentPath)
                                currentIndex = if (currentIndex - 1 < 0) playlist.lastIndex else currentIndex - 1
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .tvFocusable(shape = CircleShape)
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White)
                        }
                    }

                    IconButton(
                        onClick = { seekBy(-10_000L) },
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .tvFocusable(shape = CircleShape)
                    ) {
                        Icon(Icons.Rounded.Replay10, contentDescription = "-10s", tint = Color.White, modifier = Modifier.size(28.dp))
                    }

                    IconButton(
                        onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFD4AF37))
                            .tvFocusable(shape = CircleShape)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color(0xFF0B0D12),
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    IconButton(
                        onClick = { seekBy(10_000L) },
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .tvFocusable(shape = CircleShape)
                    ) {
                        Icon(Icons.Rounded.Forward10, contentDescription = "+10s", tint = Color.White, modifier = Modifier.size(28.dp))
                    }

                    if (playlist.size > 1) {
                        IconButton(
                            onClick = {
                                saveCurrentPosition(currentPath)
                                currentIndex = (currentIndex + 1) % playlist.size
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .tvFocusable(shape = CircleShape)
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White)
                        }
                    }
                }

                // Bottom Scrub Bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f)))
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Slider(
                        value = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                        onValueChange = { frac ->
                            val target = (frac * durationMs).toLong()
                            exoPlayer.seekTo(target)
                            positionMs = target
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFFD4AF37),
                            activeTrackColor = Color(0xFFD4AF37),
                            inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = MediaExifHelper.formatDuration(positionMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                        Text(
                            text = "${playbackSpeed}x · ${resizeOption.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCBD5E1)
                        )
                        Text(
                            text = MediaExifHelper.formatDuration(durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}
