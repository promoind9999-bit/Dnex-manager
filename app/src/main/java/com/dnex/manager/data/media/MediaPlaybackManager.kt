package com.dnex.manager.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class AudioRepeatMode {
    OFF, ALL, ONE
}

data class AudioPlaybackState(
    val isActive: Boolean = false,
    val isPlaying: Boolean = false,
    val currentPath: String = "",
    val title: String = "",
    val artist: String = "",
    val albumArt: Bitmap? = null,
    val playlist: List<String> = emptyList(),
    val currentIndex: Int = 0,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: AudioRepeatMode = AudioRepeatMode.OFF,
    val isVaultMedia: Boolean = false,
    val miniPlayerDismissed: Boolean = false
)

/**
 * App-scoped Media3 ExoPlayer audio engine powering both AudioPlayerScreen
 * and the collapsible MiniAudioPlayerBar while browsing files.
 */
class MediaPlaybackManager(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var player: ExoPlayer? = null
    private var progressJob: Job? = null
    private var vaultTempPathToDelete: String? = null

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        return ExoPlayer.Builder(appContext).build().also { exo ->
            exo.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _state.update { it.copy(isPlaying = isPlaying) }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) {
                        _state.update { it.copy(durationMs = exo.duration.coerceAtLeast(0L)) }
                    } else if (playbackState == Player.STATE_ENDED) {
                        handleTrackEnded()
                    }
                }
            })
            player = exo
            startProgressTicker()
        }
    }

    fun playFile(filePath: String, isVaultMedia: Boolean = false) {
        val current = _state.value
        if (current.isActive && current.currentPath == filePath && current.isVaultMedia == isVaultMedia) {
            _state.update { it.copy(miniPlayerDismissed = false) }
            return
        }

        // Cleanup any previous vault temp file if switching to a different file
        if (vaultTempPathToDelete != null && vaultTempPathToDelete != filePath) {
            deleteVaultTempFile(vaultTempPathToDelete!!)
            vaultTempPathToDelete = null
        }

        val file = File(filePath)
        val playlist = if (isVaultMedia) {
            listOf(filePath)
        } else {
            val siblings = file.parentFile?.listFiles()
                ?.filter { it.isFile && isAudioFile(it.name) }
                ?.sortedBy { it.name.lowercase() }
                ?.map { it.absolutePath }
                .orEmpty()
            if (siblings.isEmpty()) listOf(filePath) else siblings
        }
        val startIdx = playlist.indexOf(filePath).coerceAtLeast(0)

        if (isVaultMedia) {
            vaultTempPathToDelete = filePath
        }

        loadTrack(playlist, startIdx, isVaultMedia)
    }

    private fun loadTrack(playlist: List<String>, index: Int, isVaultMedia: Boolean) {
        val path = playlist.getOrNull(index) ?: return
        val file = File(path)
        val exo = ensurePlayer()
        exo.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
        exo.prepare()
        exo.play()

        _state.update {
            it.copy(
                isActive = true,
                isPlaying = true,
                currentPath = path,
                title = file.nameWithoutExtension,
                artist = if (isVaultMedia) "Encrypted Vault Audio" else file.parentFile?.name.orEmpty(),
                albumArt = null,
                playlist = playlist,
                currentIndex = index,
                positionMs = 0L,
                durationMs = 0L,
                isVaultMedia = isVaultMedia,
                miniPlayerDismissed = false
            )
        }

        scope.launch {
            val meta = withContext(Dispatchers.IO) { readAudioMetadata(file) }
            if (_state.value.currentPath == path) {
                _state.update {
                    it.copy(
                        title = meta.first ?: it.title,
                        artist = meta.second ?: it.artist,
                        albumArt = meta.third
                    )
                }
            }
        }
    }

    fun togglePlayPause() {
        val exo = player ?: return
        if (exo.isPlaying) exo.pause() else exo.play()
    }

    fun seekTo(positionMs: Long) {
        val exo = player ?: return
        val clamped = positionMs.coerceIn(0L, exo.duration.coerceAtLeast(0L))
        exo.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun seekBy(deltaMs: Long) {
        val exo = player ?: return
        seekTo(exo.currentPosition + deltaMs)
    }

    fun nextTrack() {
        val st = _state.value
        if (st.playlist.isEmpty()) return
        val nextIdx = if (st.shuffleEnabled && st.playlist.size > 1) {
            val candidates = st.playlist.indices.filter { it != st.currentIndex }
            candidates.random()
        } else {
            (st.currentIndex + 1) % st.playlist.size
        }
        loadTrack(st.playlist, nextIdx, st.isVaultMedia)
    }

    fun previousTrack() {
        val st = _state.value
        val exo = player
        if (exo != null && exo.currentPosition > 3000L) {
            seekTo(0L)
            return
        }
        if (st.playlist.isEmpty()) return
        val prevIdx = if (st.currentIndex - 1 < 0) st.playlist.lastIndex else st.currentIndex - 1
        loadTrack(st.playlist, prevIdx, st.isVaultMedia)
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeatMode() {
        _state.update { st ->
            val next = when (st.repeatMode) {
                AudioRepeatMode.OFF -> AudioRepeatMode.ALL
                AudioRepeatMode.ALL -> AudioRepeatMode.ONE
                AudioRepeatMode.ONE -> AudioRepeatMode.OFF
            }
            st.copy(repeatMode = next)
        }
    }

    fun dismissMiniPlayer() {
        _state.update { it.copy(miniPlayerDismissed = true) }
    }

    fun stopAndRelease(clearVaultOnly: Boolean = false) {
        val current = _state.value
        if (clearVaultOnly && !current.isVaultMedia) return
        progressJob?.cancel()
        progressJob = null
        player?.release()
        player = null
        vaultTempPathToDelete?.let { deleteVaultTempFile(it) }
        vaultTempPathToDelete = null
        _state.value = AudioPlaybackState()
    }

    private fun handleTrackEnded() {
        val st = _state.value
        when (st.repeatMode) {
            AudioRepeatMode.ONE -> {
                player?.seekTo(0L)
                player?.play()
            }
            AudioRepeatMode.ALL -> nextTrack()
            AudioRepeatMode.OFF -> {
                if (st.currentIndex < st.playlist.lastIndex) {
                    nextTrack()
                } else {
                    _state.update { it.copy(isPlaying = false, positionMs = it.durationMs) }
                }
            }
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (true) {
                val exo = player
                if (exo != null && _state.value.isActive) {
                    _state.update {
                        it.copy(
                            positionMs = exo.currentPosition.coerceAtLeast(0L),
                            durationMs = exo.duration.coerceAtLeast(it.durationMs)
                        )
                    }
                }
                delay(300L)
            }
        }
    }

    private fun readAudioMetadata(file: File): Triple<String?, String?, Bitmap?> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() }
            val artBytes = retriever.embeddedPicture
            val art = artBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            Triple(title, artist, art)
        } catch (_: Exception) {
            Triple(null, null, null)
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun deleteVaultTempFile(path: String) {
        try {
            val file = File(path)
            if (file.exists()) file.delete()
        } catch (_: Exception) {
        }
    }

    companion object {
        private val audioExts = setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "wma")
        fun isAudioFile(name: String): Boolean {
            val ext = name.substringAfterLast('.', "").lowercase()
            return ext in audioExts
        }
    }
}
