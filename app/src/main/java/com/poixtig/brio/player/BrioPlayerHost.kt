package com.poixtig.brio.player

import android.content.Context
import android.media.MediaCodecList
import android.net.Uri
import android.view.SurfaceView
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.poixtig.brio.data.api.BiliApiClient
import com.poixtig.brio.data.api.BiliStreamOption
import com.poixtig.brio.diag.BrioDiagnostics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient

data class BrioPlayerState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val errorMsg: String? = null
)

@OptIn(UnstableApi::class)
class BrioPlayerHost(
    context: Context,
    httpClient: OkHttpClient,
    private val onVideoEnded: () -> Unit,
    private val onErrorFallback: (String) -> Unit
) {
    private val dataSourceFactory = OkHttpDataSource.Factory(httpClient)
        .setUserAgent(BiliApiClient.USER_AGENT)
        .setDefaultRequestProperties(mapOf("Referer" to BiliApiClient.REFERER))

    private val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(12_000, 35_000, 1_500, 3_000)
        .setTargetBufferBytes(16 * 1024 * 1024)
        .build()

    val exoPlayer: ExoPlayer = ExoPlayer.Builder(context)
        .setLoadControl(loadControl)
        .build()

    private val _state = MutableStateFlow(BrioPlayerState())
    val state: StateFlow<BrioPlayerState> = _state.asStateFlow()

    private var surfaceView: SurfaceView? = null

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.value = _state.value.copy(isPlaying = isPlaying)
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                val dur = exoPlayer.duration.coerceAtLeast(0L)
                _state.value = _state.value.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    durationMs = if (dur > 0L) dur else _state.value.durationMs
                )
                if (playbackState == Player.STATE_ENDED) onVideoEnded()
            }
            override fun onPlayerError(error: PlaybackException) {
                val c1 = error.cause
                val c2 = c1?.cause
                val detail = buildString {
                    append(error.errorCodeName)
                    if (c1 != null) append(" | ${c1.javaClass.simpleName}: ${c1.message?.take(80)}")
                    if (c2 != null) append(" -> ${c2.javaClass.simpleName}: ${c2.message?.take(60)}")
                }
                BrioDiagnostics.log("Player", "Error $detail")
                _state.value = _state.value.copy(errorMsg = detail, isBuffering = false)
                onErrorFallback(detail)
            }
        })
    }

    fun attachSurface(sv: SurfaceView) {
        surfaceView = sv
        exoPlayer.setVideoSurfaceView(sv)
    }

    fun playStream(option: BiliStreamOption, startPosMs: Long, speed: Float, backupIdx: Int = 0) {
        _state.value = _state.value.copy(isBuffering = true, errorMsg = null, playbackSpeed = speed)
        val vUrl = if (backupIdx == 0) option.videoUrl else option.backupVideoUrls.getOrElse(backupIdx - 1) { option.videoUrl }
        val aUrl = if (backupIdx == 0) option.audioUrl else option.backupAudioUrls.getOrElse(backupIdx - 1) { option.audioUrl }
        val vHost = runCatching { Uri.parse(vUrl).host.orEmpty() }.getOrDefault("")
        BrioDiagnostics.log("Player", "Start qn=${option.qn} codec=${option.codecId} durl=${option.isDurlFallback} host=$vHost bIdx=$backupIdx")
        val vSrc = ProgressiveMediaSource.Factory(dataSourceFactory)
            .createMediaSource(MediaItem.fromUri(Uri.parse(vUrl)))
        val source = if (!option.isDurlFallback && aUrl.isNotBlank()) {
            val aSrc = ProgressiveMediaSource.Factory(dataSourceFactory)
                .createMediaSource(MediaItem.fromUri(Uri.parse(aUrl)))
            MergingMediaSource(vSrc, aSrc)
        } else vSrc
        exoPlayer.setMediaSource(source, startPosMs.coerceAtLeast(0L))
        exoPlayer.playbackParameters = PlaybackParameters(speed)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    fun togglePlayPause(): Boolean {
        val next = !exoPlayer.playWhenReady
        exoPlayer.playWhenReady = next
        return next
    }

    fun setSpeed(speed: Float) {
        exoPlayer.playbackParameters = PlaybackParameters(speed)
        _state.value = _state.value.copy(playbackSpeed = speed)
    }

    fun seekTo(posMs: Long) {
        exoPlayer.seekTo(posMs.coerceAtLeast(0L))
    }

    /** Strict ACodec-safe teardown sequence: pause -> clearVideoSurface -> stop -> release */
    fun releaseSafely() {
        runCatching { exoPlayer.pause() }
        runCatching { surfaceView?.let { exoPlayer.clearVideoSurfaceView(it) } }
        runCatching { exoPlayer.clearVideoSurface() }
        runCatching { exoPlayer.stop() }
        runCatching { exoPlayer.release() }
        surfaceView = null
    }

    companion object {
        fun supportsHevcHardware(): Boolean = runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any {
                !it.isEncoder && it.supportedTypes.any { t -> t.equals("video/hevc", ignoreCase = true) }
            }
        }.getOrDefault(false)
    }
}
