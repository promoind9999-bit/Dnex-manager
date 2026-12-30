package com.dnex.manager.ui.screens.viewer

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dnex.manager.data.media.AudioRepeatMode
import com.dnex.manager.data.media.MediaExifHelper
import com.dnex.manager.data.media.MediaPlaybackManager
import com.dnex.manager.ui.components.SecureMediaEffect
import com.dnex.manager.ui.components.StatusPill
import com.dnex.manager.ui.components.tvFocusable
import com.dnex.manager.ui.theme.DnexTheme
import java.io.File

@Composable
fun AudioPlayerScreen(
    filePath: String,
    isVaultMedia: Boolean,
    playbackManager: MediaPlaybackManager,
    onBack: () -> Unit,
    onOpenWith: (String) -> Unit
) {
    val extras = DnexTheme.extras
    val state by playbackManager.state.collectAsState()

    // Enforce FLAG_SECURE while viewing encrypted Vault audio
    SecureMediaEffect(isVaultMedia = isVaultMedia, tempFilePathToDelete = null)

    LaunchedEffect(filePath, isVaultMedia) {
        if (filePath.isNotBlank()) {
            playbackManager.playFile(filePath, isVaultMedia = isVaultMedia)
        }
    }

    val currentPath = state.currentPath.ifBlank { filePath }
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (extras.isDark) {
                        listOf(Color(0xFF141824), MaterialTheme.colorScheme.background)
                    } else {
                        listOf(extras.accentTint, MaterialTheme.colorScheme.background)
                    }
                )
            )
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (isVaultMedia) {
                        playbackManager.stopAndRelease(clearVaultOnly = true)
                    }
                    onBack()
                },
                modifier = Modifier.tvFocusable(shape = CircleShape)
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = extras.textPrimary)
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (isVaultMedia) "Vault Audio" else "Now Playing",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = extras.textSecondary
                )
                if (state.playlist.size > 1) {
                    Text(
                        text = "Track ${state.currentIndex + 1} of ${state.playlist.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = extras.textTertiary
                    )
                }
            }
            if (!isVaultMedia) {
                IconButton(onClick = { onOpenWith(currentPath) }, modifier = Modifier.tvFocusable(shape = CircleShape)) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = "Open with", tint = extras.textPrimary)
                }
            } else {
                Spacer(modifier = Modifier.width(48.dp))
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Album Art / Luxury Badge
        Surface(
            shape = RoundedCornerShape(28.dp),
            shadowElevation = 12.dp,
            color = extras.surfaceElevated,
            modifier = Modifier.size(256.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF0F172A), Color(0xFF1E293B))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (state.albumArt != null) {
                    Image(
                        bitmap = state.albumArt!!.asImageBitmap(),
                        contentDescription = "Album Art",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = extras.goldAccent,
                        modifier = Modifier.size(92.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        if (isVaultMedia) {
            StatusPill("ENCRYPTED PLAYBACK", extras.warning, extras.warningTint)
            Spacer(modifier = Modifier.height(10.dp))
        }

        Text(
            text = state.title.ifBlank { File(currentPath).nameWithoutExtension },
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = extras.textPrimary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = state.artist.ifBlank { File(currentPath).extension.uppercase() },
            style = MaterialTheme.typography.bodyMedium,
            color = extras.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(28.dp))

        // Seek bar
        Slider(
            value = progress,
            onValueChange = { frac ->
                playbackManager.seekTo((frac * state.durationMs).toLong())
            },
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(MediaExifHelper.formatDuration(state.positionMs), style = MaterialTheme.typography.labelMedium, color = extras.textSecondary)
            Text(MediaExifHelper.formatDuration(state.durationMs), style = MaterialTheme.typography.labelMedium, color = extras.textSecondary)
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Transport Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { playbackManager.toggleShuffle() },
                modifier = Modifier.tvFocusable(shape = CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (state.shuffleEnabled) MaterialTheme.colorScheme.primary else extras.textTertiary
                )
            }
            IconButton(
                onClick = { playbackManager.previousTrack() },
                modifier = Modifier
                    .size(52.dp)
                    .tvFocusable(shape = CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = extras.textPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }
            Surface(
                onClick = { playbackManager.togglePlayPause() },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(74.dp)
                    .tvFocusable(shape = CircleShape)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
            IconButton(
                onClick = { playbackManager.nextTrack() },
                modifier = Modifier
                    .size(52.dp)
                    .tvFocusable(shape = CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = extras.textPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }
            IconButton(
                onClick = { playbackManager.cycleRepeatMode() },
                modifier = Modifier.tvFocusable(shape = CircleShape)
            ) {
                val icon = if (state.repeatMode == AudioRepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
                val tint = if (state.repeatMode != AudioRepeatMode.OFF) MaterialTheme.colorScheme.primary else extras.textTertiary
                Icon(imageVector = icon, contentDescription = "Repeat", tint = tint)
            }
        }

        Spacer(modifier = Modifier.weight(1f))
    }
}
