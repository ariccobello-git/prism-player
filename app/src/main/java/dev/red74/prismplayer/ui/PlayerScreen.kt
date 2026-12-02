package dev.red74.prismplayer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.ui.PlayerView
import dev.red74.prismplayer.R
import dev.red74.prismplayer.data.Availability
import dev.red74.prismplayer.data.CatchUp
import dev.red74.prismplayer.data.CatchUpMarks
import dev.red74.prismplayer.data.Programme
import dev.red74.prismplayer.data.StreamAttempt
import dev.red74.prismplayer.data.StreamFallback
import dev.red74.prismplayer.data.Channel
import dev.red74.prismplayer.data.ChannelNames
import dev.red74.prismplayer.data.ContentType
import dev.red74.prismplayer.device.DeviceProfile
import dev.red74.prismplayer.data.TextCleaner
import dev.red74.prismplayer.data.WatchProgress
import dev.red74.prismplayer.player.AspectMode
import dev.red74.prismplayer.player.FastScan
import dev.red74.prismplayer.player.PreviewPlayers
import dev.red74.prismplayer.player.StreamConnections
import coil.imageLoader
import coil.request.ImageRequest
import dev.red74.prismplayer.player.Neighbours
import dev.red74.prismplayer.player.StreamIdentity
import dev.red74.prismplayer.player.ZapHistory
import dev.red74.prismplayer.player.TrackPolicy
import dev.red74.prismplayer.player.DisplayRate
import dev.red74.prismplayer.player.StallStats
import dev.red74.prismplayer.player.createPlayer
import dev.red74.prismplayer.player.playbackItem
import dev.red74.prismplayer.player.AudioSafety
import dev.red74.prismplayer.player.SleepTimer
import dev.red74.prismplayer.data.ProviderHosts
import dev.red74.prismplayer.data.StreamHold
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private enum class PlayStatus { Loading, Ready, Ended, Error }

/** The "last channel" key of TV remotes. */
private val LAST_CHANNEL_KEY = Key(android.view.KeyEvent.KEYCODE_LAST_CHANNEL)

/** A programme opened from its start: the addresses to try (see [CatchUp.addresses]) and the programme. */
private class CatchUpRun(val addresses: List<String>, val programme: Programme)

/** The tries to open [channel]: the form of the address and the identity, in order (see [StreamFallback.plan]). */
private fun planFor(channel: Channel, catchUp: CatchUpRun?): List<StreamAttempt> {
    if (catchUp == null) {
        return StreamFallback.plan(channel.url, channel.type == ContentType.LIVE, StreamIdentity.preferred, StreamIdentity.CANDIDATES)
    }
    val agent = StreamIdentity.preferred
    val other = StreamIdentity.CANDIDATES.firstOrNull { it != agent }
    return catchUp.addresses.mapIndexed { i, url -> StreamAttempt(agent, url, i + 1) } + StreamAttempt(other, catchUp.addresses.first(), 1)
}
private enum class Panel { None, Tracks, Episodes, Channels, Info }

private const val SKIP_MS = 10_000L

/** Holding Left or Right skips further and further: remotes without rewind and fast-forward keys rely on it. */
private fun holdStep(repeatCount: Int): Long = when {
    repeatCount >= 12 -> 60_000L
    repeatCount >= 4 -> 30_000L
    else -> SKIP_MS
}
private const val NEXT_COUNTDOWN_S = 8

/**
 * Pause after a change of channel before the new one connects: holding Up or Down runs through the channels and
 * only the one the viewer stops on opens a connection.
 */
private const val ZAP_SETTLE_MS = 300L
/**
 * Pause before trying a content again with the safer sound: the sound card closes the failed track and the panel
 * notices that the old connection is gone (sooner, some answer with an unreadable page instead of the video).
 */
private const val AUDIO_RETRY_DELAY_MS = 2_000L
private const val LIVE_EDGE_MS = 6_000L
private const val CHANNEL_BANNER_MS = 4_000L

/** A selectable audio or subtitle track. */
private class TrackChoice(val label: String, val selected: Boolean, val select: () -> Unit)

/**
 * Full-screen player with Netflix-style controls: play/pause, 10-second skips, a timeline with elapsed and
 * remaining time, episodes, audio and subtitles, next episode, and for live streams a LIVE marker that jumps back
 * to the live edge. Left/Right skip, Up/Down zap between channels, OK shows the controls.
 */
@Composable
fun PlayerScreen(
    channels: List<Channel>,
    startIndex: Int,
    aspect: AspectMode,
    onAspectChange: (AspectMode) -> Unit,
    onIndexChange: (Int) -> Unit,
    onExit: () -> Unit,
    onPlaybackWorked: (Channel) -> Unit = {},
    onPlaybackFailed: (Channel, Availability.Trouble, Boolean) -> Unit = { _, _, _ -> },
    /** The programme on air on a live channel (from the guide), shown in the banner after a change of channel. */
    nowTitle: (Channel) -> String? = { null },
    /** The programme on air on a live channel, for catch-up ("from the start"). */
    nowProgramme: (Channel) -> Programme? = { null },
) {
    val context = LocalContext.current
    var index by remember { mutableIntStateOf(startIndex.coerceIn(0, channels.lastIndex)) }
    var overlayVisible by remember { mutableStateOf(true) }
    var interaction by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf(PlayStatus.Loading) }
    var errorName by remember { mutableStateOf<String?>(null) }
    var trouble by remember { mutableStateOf<Availability.Trouble?>(null) }
    var troubleHttp by remember { mutableStateOf<Int?>(null) }
    /** Tries of the current channel (see [StreamFallback.plan]) and a request for the next one. */
    var attempt by remember { mutableIntStateOf(0) }
    var plan by remember { mutableStateOf(planFor(channels[startIndex.coerceIn(0, channels.lastIndex)], null)) }
    /** The programme being watched from its start (catch-up), or null while the channel plays live. */
    var catchUp by remember { mutableStateOf<CatchUpRun?>(null) }
    var retryRequest by remember { mutableIntStateOf(0) }
    // The sleep timer: when it runs out the player closes (the same as Back). It keeps running with the overlay hidden.
    var sleepMinutes by remember { mutableIntStateOf(0) }
    var sleepEndsAt by remember { mutableLongStateOf(0L) }
    var sleepNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(sleepEndsAt) {
        if (sleepEndsAt <= 0L) return@LaunchedEffect
        while (System.currentTimeMillis() < sleepEndsAt) {
            sleepNow = System.currentTimeMillis()
            kotlinx.coroutines.delay(minOf(15_000L, (sleepEndsAt - System.currentTimeMillis()).coerceAtLeast(50L)))
        }
        onExit()
    }
    var startedOk by remember { mutableStateOf(false) }
    /** Audio and subtitles follow [TrackPolicy] until the viewer picks them in the panel. */
    var autoTracks by remember { mutableStateOf(true) }
    val appliedTracks = remember { arrayOfNulls<String>(1) }
    var isPlaying by remember { mutableStateOf(false) }
    var formatToast by remember { mutableStateOf<AspectMode?>(null) }
    var skipToast by remember { mutableStateOf<String?>(null) }
    var panel by remember { mutableStateOf(Panel.None) }
    var tracks by remember { mutableStateOf(Tracks.EMPTY) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(C.TIME_UNSET) }
    var canSeek by remember { mutableStateOf(false) }
    var liveFlag by remember { mutableStateOf(false) }
    var behindLiveMs by remember { mutableLongStateOf(0L) }
    var countdown by remember { mutableIntStateOf(-1) }
    /** Fast scan like other players: 0 normal, +2 up to +128 faster forward, -2 up to -128 backwards (see FastScan.SPEEDS). */
    var scan by remember { mutableIntStateOf(0) }
    /** Where the scan clock is while scanning by pictures (see [FastScan]), -1 otherwise. */
    var scanPosMs by remember { mutableLongStateOf(-1L) }
    /** True when 2x could not keep up with real playback and moved to the scan clock. */
    var scanBySeeking by remember { mutableStateOf(false) }
    /** "Buffering" appears only when loading lasts, not for every short seek. */
    var showBuffering by remember { mutableStateOf(false) }
    /** Pictures put on screen after a seek; a counter outside Compose state so it never redraws the screen. */
    val framesShown = remember { intArrayOf(0) }

    val player = remember { createPlayer(context) }
    val hold = remember { StreamHold() }
    val zaps = remember { ZapHistory() }
    val remote = remember { DeviceProfile.get() }
    val rootFocus = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }
    val panelFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    /** [0]: the first content has been set up (later runs are channel changes). [1]: the app is in the background. */
    val flags = remember { booleanArrayOf(false, false) }
    /** True when the stream was closed because the app went to the background; it reconnects when it comes back. */
    var parked by remember { mutableStateOf(false) }
    /** Bumped at each change of live channel: the banner with the channel's name shows for a few seconds. */
    var bannerRequest by remember { mutableIntStateOf(0) }
    var bannerVisible by remember { mutableStateOf(false) }

    val current = channels[index]
    /** The programme on air, when catch-up can restart it (see [CatchUp.offered]); looked at again whenever the controls open. */
    val onAirNow = remember(index, overlayVisible, catchUp) {
        if (current.type != ContentType.LIVE || catchUp != null || !overlayVisible) null
        else nowProgramme(current)?.takeIf { CatchUp.offered(current.url, it, System.currentTimeMillis(), CatchUpMarks.noArchive(current.url)) }
    }
    val isSeries = current.type == ContentType.SERIES
    val hasNext = isSeries && index < channels.lastIndex
    // A programme watched from its start is a stretch of video like a film: it can be skipped and scanned.
    val isLiveStream = (liveFlag || current.type == ContentType.LIVE) && catchUp == null
    val currentChannels by rememberUpdatedState(channels)
    val worked by rememberUpdatedState(onPlaybackWorked)
    /** Films and episodes remember where they were left (see [WatchProgress]); live channels do not. */
    val keepsProgress = current.type != ContentType.LIVE
    val failed by rememberUpdatedState(onPlaybackFailed)

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        status = PlayStatus.Loading
                        if (startedOk) StallStats.log.record(System.currentTimeMillis())
                    }
                    Player.STATE_READY -> {
                        status = PlayStatus.Ready
                        errorName = null
                        if (!startedOk) {
                            startedOk = true
                            StreamIdentity.preferred = StreamIdentity.current
                            val playing = currentChannels.getOrNull(index)
                            if (playing != null && catchUp == null) {
                                // A form of the address that worked is tried first next time (see StreamFallback).
                                plan.getOrNull(attempt)?.let { StreamFallback.remember(playing.url, it.url) }
                            }
                            playing?.let(worked)
                            // A programme that opened from its start: this provider has an archive.
                            if (playing != null && catchUp != null) CatchUpMarks.worked(playing.url)
                        }
                    }
                    // The programme watched from its start is over: the channel goes on live.
                    Player.STATE_ENDED -> if (catchUp != null) catchUp = null else {
                        status = PlayStatus.Ended
                        currentChannels.getOrNull(index)?.let { WatchProgress.clear(it.url) }
                    }
                    else -> Unit
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onRenderedFirstFrame() {
                framesShown[0]++
            }

            override fun onTracksChanged(newTracks: Tracks) {
                tracks = newTracks
                DisplayRate.apply(context, newTracks)
                if (autoTracks) applyTrackPolicy(player, newTracks, appliedTracks)
            }

            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
                liveFlag = player.isCurrentMediaItemLive
                canSeek = player.isCurrentMediaItemSeekable
            }

            override fun onPlayerError(error: PlaybackException) {
                // A live channel paused for long falls out of the provider's window: it simply goes back to live.
                if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                    player.seekToDefaultPosition()
                    if (flags[1]) parked = true else player.prepare()
                    return
                }
                // Sound the TV could not open: tried again at once with the safer sound (see AudioSafety).
                if (AudioSafety.switchOn(context, error.errorCode)) {
                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                        .setMaxAudioChannelCount(2)
                        .build()
                    scope.launch {
                        delay(AUDIO_RETRY_DELAY_MS)
                        if (flags[1]) { parked = true; return@launch }
                        StreamConnections.awaitNone()
                        if (player.playerError != null) player.prepare()
                    }
                    return
                }
                val http = generateSequence(error.cause) { it.cause }
                    .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
                    .firstOrNull()?.responseCode
                val kind = Availability.classify(error.errorCode, http)
                // HTTP errors are tried again silently: a moment later, then with the other identities.
                if (!startedOk && Availability.retries(kind) && attempt < plan.lastIndex) {
                    attempt++
                    retryRequest++
                    return
                }
                // A programme that cannot be opened from its start (no archive on this channel) is not a fault of the
                // channel: it is remembered, and the channel goes on live.
                val asked = catchUp
                if (asked != null && !startedOk) {
                    currentChannels.getOrNull(index)?.let { if (Availability.retries(kind)) CatchUpMarks.mark(it.url) }
                    skipToast = context.getString(R.string.catchup_unavailable)
                    catchUp = null
                    return
                }
                currentChannels.getOrNull(index)?.let { failed(it, kind, attempt >= plan.lastIndex) }
                trouble = kind
                troubleHttp = http
                // Only the error code name is shown: exception messages can contain the stream URL.
                errorName = error.errorCodeName
                status = PlayStatus.Error
                overlayVisible = true
            }
        }
        player.addListener(listener)
        onDispose {
            DisplayRate.restore(context)
            player.removeListener(listener)
            player.release()
            hold.release()
        }
    }

    // Declared after the listener effect, so on leaving it saves before the player is released.
    DisposableEffect(index) {
        val url = channels[index].url
        onDispose { if (keepsProgress) saveProgress(player, url) }
    }

    // In the background (Home key, TV switched to standby) the stream is closed, not just paused: the list's one
    // connection is never left open while nobody watches. Coming back reconnects at the same point, paused.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        flags[1] = true
        player.pause()
        if (keepsProgress) saveProgress(player, current.url)
        if (player.playbackState != Player.STATE_IDLE) {
            player.stop()
            parked = true
        }
        hold.release()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        flags[1] = false
        val resume = parked
        parked = false
        if (resume) overlayVisible = true
        scope.launch {
            // Back in front, the player holds the line again (no list or guide download while it is open).
            hold.acquire()
            if (!resume) return@launch
            StreamConnections.awaitNone()
            if (flags[1]) { parked = true; hold.release(); return@launch }
            if (player.isCurrentMediaItemLive) player.seekToDefaultPosition()
            player.prepare()
        }
    }

    // The channels next to this one are prepared while it plays: their logos from other servers are loaded ahead (a
    // logo on the provider's own server would be a second connection, so it is left alone, see ProviderImages).
    // No stream is opened for them: the provider allows one connection per list.
    LaunchedEffect(index, startedOk) {
        if (!startedOk || current.type != ContentType.LIVE) return@LaunchedEffect
        for (n in Neighbours.around(index, channels.size)) {
            val logo = channels[n].logo ?: continue
            val host = runCatching { java.net.URI(logo).host }.getOrNull() ?: continue
            if (host in ProviderHosts) continue
            context.imageLoader.enqueue(ImageRequest.Builder(context).data(logo).build())
        }
    }

    // While playing, the point is kept every few seconds, in case the TV is switched off.
    LaunchedEffect(index, isPlaying) {
        if (!keepsProgress || !isPlaying) return@LaunchedEffect
        while (true) {
            delay(PROGRESS_SAVE_MS)
            saveProgress(player, channels[index].url)
        }
    }

    LaunchedEffect(index, catchUp) {
        val zapping = flags[0]
        flags[0] = true
        // Changing channel: the old one is closed at once (its connection ends on the player's own thread).
        if (zapping) player.stop()
        onIndexChange(index)
        errorName = null
        trouble = null
        attempt = 0
        startedOk = false
        plan = planFor(channels[index], catchUp)
        StreamIdentity.current = plan.first().agent
        // Panels often allow one connection per account: the preview's must be closed before this one opens.
        PreviewPlayers.stopAll()
        // Any list, guide or plot request still talking to the panel is closed before the stream opens.
        hold.acquire()
        ProviderHosts.noteUrl(plan.first().url)
        // Every content starts in Italian without subtitles (see TrackPolicy); the tracks decide the rest.
        autoTracks = true
        appliedTracks[0] = null
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverrides()
            .setPreferredAudioLanguage(TrackPolicy.ITALIAN)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .setMaxAudioChannelCount(if (AudioSafety.on) 2 else Int.MAX_VALUE)
            .build()
        countdown = -1
        status = PlayStatus.Loading
        scanPosMs = -1L
        scan = 0
        player.setPlaybackSpeed(1f)
        liveFlag = false
        canSeek = false
        positionMs = 0L
        durationMs = C.TIME_UNSET
        if (zapping) delay(ZAP_SETTLE_MS)
        // The preview's or the previous channel's connection must be really closed before this one opens.
        StreamConnections.awaitNone()
        val resumeMs = if (keepsProgress) WatchProgress.get(channels[index].url)?.let(WatchProgress::resumeFrom) else null
        if (resumeMs != null && resumeMs > 0) {
            player.setMediaItem(playbackItem(plan.first().url), resumeMs)
            skipToast = context.getString(R.string.resume_toast, formatTime(resumeMs))
        } else {
            player.setMediaItem(playbackItem(plan.first().url))
        }
        player.playWhenReady = true
        // Gone to the background meanwhile: it connects when the app comes back.
        if (flags[1]) {
            parked = true
            hold.release()
            return@LaunchedEffect
        }
        player.prepare()
    }

    LaunchedEffect(retryRequest) {
        if (retryRequest == 0) return@LaunchedEffect
        val tryIndex = index
        delay(if (attempt == 1) Availability.RETRY_DELAY_MS else Availability.NEXT_IDENTITY_DELAY_MS)
        if (tryIndex != index) return@LaunchedEffect
        val next = plan[attempt.coerceAtMost(plan.lastIndex)]
        StreamIdentity.current = next.agent
        // In the background: the errored player keeps its item and tries again when the app comes back.
        if (flags[1]) { parked = true; return@LaunchedEffect }
        hold.acquire()
        // The failed connection is closed before the next try opens: never two at once.
        StreamConnections.awaitNone()
        ProviderHosts.noteUrl(next.url)
        val resumeMs = if (keepsProgress) WatchProgress.get(channels[index].url)?.let(WatchProgress::resumeFrom) else null
        if (resumeMs != null && resumeMs > 0) {
            player.setMediaItem(playbackItem(next.url), resumeMs)
        } else {
            player.setMediaItem(playbackItem(next.url))
        }
        player.prepare()
        player.playWhenReady = true
    }

    // Progress ticker while the controls are visible.
    LaunchedEffect(overlayVisible, index) {
        while (overlayVisible) {
            positionMs = if (scanPosMs >= 0L) scanPosMs else player.currentPosition.coerceAtLeast(0L)
            durationMs = player.duration
            canSeek = player.isCurrentMediaItemSeekable
            behindLiveMs = if (player.isCurrentMediaItemLive) {
                player.currentLiveOffset.takeIf { it != C.TIME_UNSET } ?: 0L
            } else {
                0L
            }
            delay(500)
        }
    }

    // After the end of an episode the next one starts by itself unless Back is pressed.
    LaunchedEffect(status, index) {
        if (status == PlayStatus.Ended && hasNext) {
            overlayVisible = true
            for (left in NEXT_COUNTDOWN_S downTo 1) {
                countdown = left
                delay(1_000)
                if (countdown < 0) return@LaunchedEffect // cancelled with Back
            }
            countdown = -1
            index += 1
        }
    }

    LaunchedEffect(overlayVisible, panel) {
        withFrameNanos { }
        runCatching {
            when {
                panel != Panel.None -> panelFocus.requestFocus()
                overlayVisible -> playFocus.requestFocus()
                else -> rootFocus.requestFocus()
            }
        }
    }

    LaunchedEffect(overlayVisible, interaction, errorName, panel, isPlaying) {
        if (overlayVisible && errorName == null && panel == Panel.None && isPlaying && countdown < 0) {
            delay(5_000)
            overlayVisible = false
        }
    }

    LaunchedEffect(formatToast) {
        if (formatToast != null) {
            delay(1_600)
            formatToast = null
        }
    }
    LaunchedEffect(status, scan) {
        showBuffering = false
        if (status == PlayStatus.Loading && scan == 0) {
            delay(700)
            showBuffering = true
        }
    }

    // Fast scan (see FastScan): 2x plays for real while the stream keeps up; 4x, 8x and every rewind move a clock at
    // exactly the chosen speed and show a key frame near it each time the previous picture is on screen.
    LaunchedEffect(scan, scanBySeeking) {
        if (scan == 0) {
            if (scanBySeeking) scanBySeeking = false
            player.setSeekParameters(SeekParameters.DEFAULT)
            player.setPlaybackSpeed(1f)
            player.volume = 1f
            if (scanPosMs >= 0L) {
                player.seekTo(scanPosMs)
                positionMs = scanPosMs
                scanPosMs = -1L
                player.play()
            }
            return@LaunchedEffect
        }
        if (FastScan.playsForReal(scan) && !scanBySeeking) {
            player.setSeekParameters(SeekParameters.DEFAULT)
            if (scanPosMs >= 0L) {
                player.seekTo(scanPosMs)
                scanPosMs = -1L
            }
            // No sound while scanning: sped-up audio is only noise.
            player.volume = 0f
            player.setPlaybackSpeed(scan.toFloat())
            player.play()
            var wasReady = false
            var stalledMs = 0L
            while (true) {
                delay(100)
                positionMs = player.currentPosition.coerceAtLeast(0L)
                durationMs = player.duration
                when (player.playbackState) {
                    Player.STATE_READY -> { wasReady = true; stalledMs = 0L }
                    Player.STATE_BUFFERING -> stalledMs += 100
                    Player.STATE_ENDED -> { scan = 0; return@LaunchedEffect }
                    else -> Unit
                }
                val offset = if (player.isCurrentMediaItemLive) player.currentLiveOffset else C.TIME_UNSET
                if (offset != C.TIME_UNSET && offset < LIVE_EDGE_MS) { scan = 0; return@LaunchedEffect }
                // Before the first picture a longer wait is normal (the stream is still starting).
                val allowed = if (wasReady) FastScan.STALL_FALLBACK_MS else FastScan.STALL_FALLBACK_MS * 4
                if (stalledMs >= allowed) { scanBySeeking = true; return@LaunchedEffect }
            }
        }
        player.setPlaybackSpeed(1f)
        player.pause()
        // Key frames only: no decoding from the key frame up to the exact position, which is what makes seeks slow.
        player.setSeekParameters(SeekParameters.CLOSEST_SYNC)
        var pos = if (scanPosMs >= 0L) scanPosMs else player.currentPosition.coerceAtLeast(0L)
        scanPosMs = pos
        var last = withFrameMillis { it }
        var lastSeekAt = last - FastScan.MAX_SEEK_WAIT_MS
        var framesAtSeek = framesShown[0]
        var lastShownAt = 0L
        var lastTarget = -1L
        while (true) {
            val now = withFrameMillis { it }
            pos = FastScan.advance(pos, scan, now - last)
            last = now
            val limit = FastScan.forwardLimit(player.duration.takeIf { it != C.TIME_UNSET && it > 0L })
            val reachedEnd = pos <= 0L || (limit != null && pos >= limit)
            pos = pos.coerceAtLeast(0L).let { if (limit != null) it.coerceAtMost(limit) else it }
            if (reachedEnd) {
                scanPosMs = pos
                scan = 0
                return@LaunchedEffect
            }
            val pictureShown = framesShown[0] != framesAtSeek || player.playbackState == Player.STATE_READY
            // Jumps by whole blocks (see FastScan.blockMs): a slow answer skips blocks, the speed never drops.
            val target = FastScan.blockTarget(pos, scan).let { if (limit != null) it.coerceAtMost(limit) else it }
            if (target != lastTarget && FastScan.shouldSeek(now - lastSeekAt, pictureShown)) {
                framesAtSeek = framesShown[0]
                player.seekTo(target)
                lastTarget = target
                lastSeekAt = now
            }
            if (now - lastShownAt >= 100L) {
                scanPosMs = pos
                positionMs = pos
                durationMs = player.duration
                lastShownAt = now
            }
        }
    }

    // Each new press keeps the banner up: it goes a few seconds after the last change of channel.
    LaunchedEffect(bannerRequest) {
        if (bannerRequest == 0) return@LaunchedEffect
        bannerVisible = true
        delay(CHANNEL_BANNER_MS)
        bannerVisible = false
    }

    LaunchedEffect(skipToast) {
        val toast = skipToast
        if (toast != null) {
            // "+10"/"-10" from skips flash by; the resume note stays long enough to be read.
            delay(if (toast.startsWith("+") || toast.startsWith("-")) 900 else 2_500)
            skipToast = null
        }
    }

    BackHandler {
        when {
            scan != 0 -> scan = 0
            countdown >= 0 -> countdown = -1
            panel != Panel.None -> panel = Panel.None
            overlayVisible && errorName == null -> overlayVisible = false
            else -> onExit()
        }
    }

    fun goTo(target: Int) {
        zaps.moved(index, target)
        // A programme watched from its start belongs to the channel it was opened on.
        catchUp = null
        index = target
    }

    fun changeChannel(delta: Int) {
        goTo((index + delta + channels.size) % channels.size)
        if (channels[index].type == ContentType.LIVE) bannerRequest++
    }

    /** The channel watched before this one (the remote's "last channel" key): pressing again goes back and forth. */
    fun lastChannel() {
        val back = zaps.target(index, channels.size) ?: return
        goTo(back)
        if (channels[index].type == ContentType.LIVE) bannerRequest++
    }

    /** Opens the programme on air from its start; the live stream is closed first, only one connection is ever open. */
    fun startCatchUp(programme: Programme) {
        val url = channels[index].url
        val offset = CatchUp.offsetFor(url, java.util.TimeZone.getDefault().getOffset(programme.startMs).toLong())
        val addresses = CatchUp.addresses(url, programme, offset)
        if (addresses.isEmpty()) return
        skipToast = context.getString(R.string.catchup_starting)
        overlayVisible = false
        catchUp = CatchUpRun(addresses, programme)
    }

    fun changeAspect(next: AspectMode) {
        onAspectChange(next)
        formatToast = next
    }

    fun skip(deltaMs: Long) {
        if (!player.isCurrentMediaItemSeekable) return
        val from = if (scanPosMs >= 0L) scanPosMs else player.currentPosition
        scanPosMs = -1L
        scan = 0
        val duration = player.duration
        var target = from + deltaMs
        if (duration != C.TIME_UNSET) target = target.coerceAtMost(duration)
        player.seekTo(target.coerceAtLeast(0L))
        positionMs = target.coerceAtLeast(0L)
        skipToast = (if (deltaMs > 0) "+" else "-") + (kotlin.math.abs(deltaMs) / 1000) + " s"
    }

    /** Each press goes one step further (2x up to 128x, see FastScan.SPEEDS), then back to normal speed. */
    fun cycleScan(direction: Int) {
        if (!player.isCurrentMediaItemSeekable) return
        scan = FastScan.next(scan, direction)
    }

    fun goLive() {
        scanPosMs = -1L
        scan = 0
        player.seekToDefaultPosition()
        player.play()
    }

    /**
     * After an error (the line dropped, the provider refused) Play tries again: a film or an episode goes on from
     * where it stopped, a live channel from its live point.
     */
    fun retryAfterError() {
        errorName = null
        trouble = null
        troubleHttp = null
        status = PlayStatus.Loading
        attempt = 0
        startedOk = false
        plan = planFor(current, catchUp)
        StreamIdentity.current = plan.first().agent
        if (isLiveStream) {
            // A live channel starts over from the first try (and from the form of the address that is tried first).
            player.setMediaItem(playbackItem(plan.first().url))
        }
        player.playWhenReady = true
        scope.launch {
            hold.acquire()
            StreamConnections.awaitNone()
            if (flags[1]) { parked = true; hold.release(); return@launch }
            player.prepare()
        }
    }

    fun play() {
        if (status == PlayStatus.Error && player.playbackState == Player.STATE_IDLE) retryAfterError() else player.play()
    }

    fun togglePlay() {
        // Ending a scan resumes normal playback from where the scan arrived.
        if (scan != 0) { scan = 0; player.play(); return }
        if (player.isPlaying) player.pause() else play()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) interaction++
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                // Media keys of the remote work whatever is on screen.
                when (event.key) {
                    Key.MediaPlayPause -> { togglePlay(); return@onPreviewKeyEvent true }
                    Key.MediaPlay -> { play(); return@onPreviewKeyEvent true }
                    Key.MediaPause -> { player.pause(); return@onPreviewKeyEvent true }
                    Key.MediaFastForward -> { cycleScan(+1); return@onPreviewKeyEvent true }
                    Key.MediaStepForward -> { skip(SKIP_MS); return@onPreviewKeyEvent true }
                    Key.MediaRewind -> { cycleScan(-1); return@onPreviewKeyEvent true }
                    Key.MediaStepBackward -> { skip(-SKIP_MS); return@onPreviewKeyEvent true }
                    Key.MediaNext, Key.ChannelUp -> {
                        if (channels.size > 1) changeChannel(+1)
                        return@onPreviewKeyEvent true
                    }
                    Key.MediaPrevious, Key.ChannelDown -> {
                        if (channels.size > 1) changeChannel(-1)
                        return@onPreviewKeyEvent true
                    }
                    Key.Info -> {
                        overlayVisible = true
                        panel = if (panel == Panel.Info) Panel.None else Panel.Info
                        return@onPreviewKeyEvent true
                    }
                    LAST_CHANNEL_KEY, Key.Zero -> {
                        if (current.type == ContentType.LIVE) lastChannel()
                        return@onPreviewKeyEvent true
                    }
                    else -> Unit
                }
                if (overlayVisible) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Menu -> {
                        overlayVisible = true
                        true
                    }
                    Key.DirectionLeft -> {
                        if (canSeek) skip(-holdStep(event.nativeKeyEvent.repeatCount)) else overlayVisible = true
                        true
                    }
                    Key.DirectionRight -> {
                        if (canSeek) skip(holdStep(event.nativeKeyEvent.repeatCount)) else overlayVisible = true
                        true
                    }
                    Key.DirectionUp -> {
                        if (isLiveStream && channels.size > 1) changeChannel(+1) else overlayVisible = true
                        true
                    }
                    Key.DirectionDown -> {
                        if (isLiveStream && channels.size > 1) changeChannel(-1) else overlayVisible = true
                        true
                    }
                    else -> false
                }
            }
            .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        val videoModifier = aspect.ratio
            ?.let { Modifier.aspectRatio(it) }
            ?: Modifier.fillMaxSize()

        val exoPlayer = player
        AndroidView(
            modifier = videoModifier,
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    isFocusable = false
                    isFocusableInTouchMode = false
                    descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    keepScreenOn = true
                    setShutterBackgroundColor(Color.Black.toArgb())
                    setPlayer(exoPlayer)
                }
            },
            update = { view ->
                view.resizeMode = when {
                    aspect.zoom -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    aspect.stretch -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
        )

        if (showBuffering && errorName == null) {
            StatusChip(
                text = stringResource(R.string.player_buffering),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(32.dp),
            )
        }

        formatToast?.let { mode ->
            StatusChip(
                text = stringResource(R.string.player_format, aspectLabel(mode)),
                modifier = Modifier.align(Alignment.Center),
            )
        }

        if (scan != 0) {
            ScanBadge(
                scan = scan,
                time = durationMs.takeIf { !isLiveStream && it != C.TIME_UNSET && it > 0L }
                    ?.let { formatTime(positionMs) + " / " + formatTime(it) },
                modifier = Modifier.align(Alignment.Center),
            )
        }

        skipToast?.let {
            StatusChip(text = it, modifier = Modifier.align(Alignment.Center))
        }

        // The controls show the name themselves, so the banner stays out of their way.
        AnimatedVisibility(
            visible = bannerVisible && !overlayVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopStart),
        ) {
            ChannelBanner(number = index + 1, channel = current, programme = remember(current) { nowTitle(current) })
        }

        if (countdown >= 0) {
            GlassPanel(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 48.dp, bottom = 190.dp),
                cornerRadius = 20.dp,
            ) {
                Column(Modifier.padding(horizontal = 26.dp, vertical = 16.dp)) {
                    PrismText(text = stringResource(R.string.np_next_episode), size = 20.sp, weight = FontWeight.Bold)
                    PrismText(text = countdown.toString() + " s", size = 18.sp, color = PrismColors.TextSecondary)
                }
            }
        }

        AnimatedVisibility(visible = overlayVisible, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.70f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.85f),
                            ),
                        ),
                    ),
            ) {
                // Top: what is playing on the left; audio and subtitles, format and info on one line on the right.
                Row(
                    Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .padding(40.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        // Only when there is something to choose: another audio language or any subtitles.
                        if (hasTrackChoice(tracks)) {
                            GlassButton(
                                text = stringResource(R.string.np_audio_subs),
                                onClick = { panel = Panel.Tracks },
                            )
                        }
                        GlassButton(
                            text = stringResource(R.string.np_format),
                            onClick = { changeAspect(aspect.next()) },
                        )
                        GlassButton(
                            text = stringResource(R.string.sleep_button),
                            subtitle = if (sleepEndsAt <= 0L) stringResource(R.string.sleep_off)
                            else stringResource(R.string.sleep_in, SleepTimer.remainingMinutes(sleepEndsAt, sleepNow)),
                            onClick = {
                                sleepMinutes = SleepTimer.next(sleepMinutes)
                                sleepNow = System.currentTimeMillis()
                                sleepEndsAt = SleepTimer.endsAt(sleepMinutes, sleepNow)
                            },
                        )
                        InfoButton(onClick = { panel = Panel.Info })
                    }
                }

                // Bottom: the timeline and then every transport control on a single line.
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        // A dark veil exactly behind the title and the controls: on live the stack is taller and the title
                        // would otherwise sit in the clear middle of the picture, unreadable over a bright scene.
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.28f to Color.Black.copy(alpha = 0.60f),
                                0.55f to Color.Black.copy(alpha = 0.85f),
                                1f to Color.Black.copy(alpha = 0.94f),
                            ),
                        )
                        .padding(start = 56.dp, end = 56.dp, top = 40.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // What is playing, large and at the bottom left just above the bar (like the Apple TV player).
                    val onAirTitle = if (current.type == ContentType.LIVE) remember(current, overlayVisible) { nowTitle(current) } else null
                    val subtitleLine = playerSubtitle(
                        series = isSeries,
                        season = current.season,
                        episode = current.episode,
                        seasonText = stringResource(R.string.season_n, current.season),
                        episodeText = stringResource(R.string.episode_n, current.episode),
                        catchUpTitle = catchUp?.programme?.title,
                        onAir = onAirTitle,
                        group = ChannelNames.cleanGroup(current.group),
                        name = ChannelNames.clean(current.name),
                    )
                    PlayerTitleBlock(
                        title = playerTitle(isSeries, current.seriesTitle, if (current.type == ContentType.LIVE) ChannelNames.clean(current.name) else current.name, catchUp?.programme?.title, onAirTitle),
                        subtitle = subtitleLine,
                        catchUp = catchUp != null,
                    )
                    errorName?.let {
                        PrismText(
                            // The code name is added for unreadable streams too: it tells what Media3 saw (never the URL).
                            text = troubleText(trouble, troubleHttp)
                                ?.let { text -> if (trouble == Availability.Trouble.BAD_STREAM) "$text ($it)" else text }
                                ?: stringResource(R.string.player_error, it),
                            size = 20.sp,
                            color = PrismColors.Danger,
                        )
                        PrismText(text = stringResource(R.string.player_retry_hint), size = 16.sp, color = PrismColors.TextSecondary)
                    }
                    Timeline(
                        positionMs = positionMs,
                        durationMs = durationMs,
                        canSeek = canSeek,
                        live = isLiveStream,
                        behindLiveMs = behindLiveMs,
                        onSkip = ::skip,
                        onGoLive = ::goLive,
                    )
                    // What can be pressed is shown, nothing else. Transport, centred like on the other platforms:
                    // previous, rewind, play/pause, fast forward, next.
                    val shown = playerControls(
                        live = current.type == ContentType.LIVE,
                        series = isSeries,
                        channelCount = channels.size,
                        hasNext = hasNext,
                        hasCatchUp = catchUp != null,
                        hasOnAir = onAirNow != null,
                        hasLastChannel = zaps.target(index, channels.size) != null,
                    )
                    val zapChannels = shown.zap
                    Row(
                        Modifier.align(Alignment.CenterHorizontally),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (zapChannels) {
                            TransportButton(
                                icon = TransportIcon.SKIP_PREVIOUS,
                                onClick = { changeChannel(-1) },
                                description = stringResource(R.string.player_previous),
                            )
                        }
                        if (canSeek) {
                            TransportButton(icon = TransportIcon.REWIND, onClick = { cycleScan(-1) })
                        }
                        TransportButton(
                            icon = if (isPlaying) TransportIcon.PAUSE else TransportIcon.PLAY,
                            onClick = { togglePlay() },
                            focusRequester = playFocus,
                            selected = true,
                        )
                        if (canSeek) {
                            TransportButton(icon = TransportIcon.FAST_FORWARD, onClick = { cycleScan(+1) })
                        }
                        if (hasNext || zapChannels) {
                            TransportButton(
                                icon = TransportIcon.SKIP_NEXT,
                                onClick = { changeChannel(+1) },
                                description = stringResource(if (hasNext) R.string.np_next_episode else R.string.player_next),
                            )
                        }
                    }
                    // The actions of the content, only the ones that apply right now.
                    if (shown.episodes || shown.catchUp || shown.lastChannel || shown.zap) {
                        Row(
                            Modifier.align(Alignment.CenterHorizontally),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (shown.episodes) {
                                GlassButton(text = stringResource(R.string.np_episodes), onClick = { panel = Panel.Episodes })
                            }
                            // The list of the channels around this one, each with what is on now (like a mini guide).
                            if (shown.zap) {
                                GlassButton(text = stringResource(R.string.np_channels), onClick = { panel = Panel.Channels })
                            }
                            if (catchUp != null) {
                                GlassButton(
                                    text = stringResource(R.string.catchup_back_to_live),
                                    onClick = { catchUp = null; overlayVisible = false },
                                    emphasized = true,
                                )
                            } else if (onAirNow != null && shown.catchUp) {
                                GlassButton(text = stringResource(R.string.catchup_from_start), onClick = { startCatchUp(onAirNow) })
                            }
                            if (shown.lastChannel) {
                                GlassButton(text = stringResource(R.string.player_last_channel), onClick = ::lastChannel)
                            }
                        }
                    }
                    PrismText(
                        text = playerHint(
                            seek = canSeek,
                            zap = isLiveStream && channels.size > 1,
                            seekText = stringResource(if (remote.minimalRemote) R.string.player_hint_seek_hold else R.string.player_hint_seek),
                            zapText = stringResource(R.string.player_hint_zap),
                            baseText = stringResource(R.string.player_hint_base),
                        ),
                        size = 15.sp,
                        color = PrismColors.TextSecondary,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }

                if (panel != Panel.None) {
                    SidePanel(
                        modifier = Modifier.align(Alignment.CenterEnd),
                    ) {
                        when (panel) {
                            Panel.Tracks -> TracksPanel(tracks, player, panelFocus, onPicked = { autoTracks = false }) { panel = Panel.None }
                            Panel.Episodes -> EpisodesPanel(channels, index, panelFocus) {
                                goTo(it)
                                panel = Panel.None
                            }
                            Panel.Channels -> ChannelsPanel(channels, index, panelFocus, nowTitle) {
                                goTo(it)
                                bannerRequest++
                                panel = Panel.None
                                overlayVisible = false
                            }
                            Panel.Info -> InfoPanel(player, panelFocus) { panel = Panel.None }
                            Panel.None -> Unit
                        }
                    }
                }
            }
        }
    }
}

// --- timeline -----------------------------------------------------------------------------------------------

private const val PROGRESS_SAVE_MS = 10_000L

/** Only a real position is kept: before the content starts the player reports 0 and no duration. */
private fun saveProgress(player: Player, url: String) {
    if (player.playbackState == Player.STATE_IDLE || player.isCurrentMediaItemLive) return
    val duration = player.duration
    WatchProgress.save(url, player.currentPosition, if (duration == C.TIME_UNSET) 0L else duration)
}

/** True when the content offers a choice in the audio and subtitles panel: another audio track, or any subtitles. */
/** Which of the contextual controls the player shows right now: only what can really be pressed. */
internal data class ShownControls(val zap: Boolean, val episodes: Boolean, val catchUp: Boolean, val lastChannel: Boolean)

internal fun playerControls(
    live: Boolean,
    series: Boolean,
    channelCount: Int,
    hasNext: Boolean,
    hasCatchUp: Boolean,
    hasOnAir: Boolean,
    hasLastChannel: Boolean,
): ShownControls = ShownControls(
    // Previous / next channel only make sense when zapping a live list, never for a film or a single stream.
    zap = live && channelCount > 1,
    // The episode list is useless when the series has a single episode.
    episodes = series && channelCount > 1,
    catchUp = live && (hasCatchUp || hasOnAir),
    lastChannel = live && hasLastChannel,
)

/**
 * The big line of the player: the show for episodes; on live the programme on air (usually the film), or the programme
 * watched from its start; else the name of the film or channel. Never empty when a name exists.
 */
/**
 * The title and subtitle of the player, bottom-left over the dark veil. The title is kept to two lines with a tight
 * line height and a bounded width, so a very long live programme name (a whole match description) wraps as a tidy block
 * instead of running edge to edge across the picture. Used by the player and rendered on its own in a test.
 */
@Composable
internal fun PlayerTitleBlock(title: String, subtitle: String?, catchUp: Boolean, modifier: Modifier = Modifier) {
    Column(modifier.widthIn(max = 880.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        PrismText(text = title, size = 34.sp, weight = FontWeight.Bold, maxLines = 2, lineHeight = 37.sp)
        if (subtitle != null) {
            PrismText(
                text = if (catchUp) "↺ $subtitle" else subtitle,
                size = 20.sp,
                color = if (catchUp) PrismColors.Accent else PrismColors.TextSecondary,
                maxLines = 1,
            )
        }
    }
}

internal fun playerTitle(series: Boolean, seriesTitle: String?, name: String, catchUpTitle: String? = null, onAir: String? = null): String =
    when {
        series -> seriesTitle?.takeIf { it.isNotBlank() } ?: name
        !catchUpTitle.isNullOrBlank() -> catchUpTitle
        !onAir.isNullOrBlank() -> onAir
        else -> name
    }

/** The small line under the title: season and episode; the channel when the title is its programme; else the group. */
internal fun playerSubtitle(
    series: Boolean,
    season: Int,
    episode: Int,
    seasonText: String,
    episodeText: String,
    catchUpTitle: String?,
    onAir: String?,
    group: String?,
    name: String = "",
): String? = when {
    series && season > 0 && episode > 0 -> "$seasonText · $episodeText"
    series && episode > 0 -> episodeText
    !catchUpTitle.isNullOrBlank() || !onAir.isNullOrBlank() -> name.takeIf { it.isNotBlank() }
    else -> group?.takeIf { it.isNotBlank() }
}

internal fun hasTrackChoice(tracks: Tracks): Boolean {
    var audio = 0
    var text = 0
    for (group in tracks.groups) {
        for (i in 0 until group.length) {
            if (!group.isTrackSupported(i)) continue
            when (group.type) {
                C.TRACK_TYPE_AUDIO -> audio++
                C.TRACK_TYPE_TEXT -> text++
            }
        }
    }
    return audio > 1 || text > 0
}

/** The line of key hints under the controls: only what works on this content (no seeking on a live channel, no zapping on a film). */
internal fun playerHint(seek: Boolean, zap: Boolean, seekText: String, zapText: String, baseText: String): String =
    listOfNotNull(seekText.takeIf { seek }, zapText.takeIf { zap }, baseText).joinToString(" · ")

internal fun formatTime(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

@Composable
private fun Timeline(
    positionMs: Long,
    durationMs: Long,
    canSeek: Boolean,
    live: Boolean,
    behindLiveMs: Long,
    onSkip: (Long) -> Unit,
    onGoLive: () -> Unit,
) {
    val hasDuration = durationMs != C.TIME_UNSET && durationMs > 0
    if (!hasDuration && !live) return
    var focused by remember { mutableStateOf(false) }
    val atEdge = live && behindLiveMs < LIVE_EDGE_MS

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (hasDuration && canSeek) {
            // The elapsed time is the hero number of the bar; the remaining time stays small on the right.
            PrismText(text = formatTime(positionMs), size = 24.sp, weight = FontWeight.Normal)
            // A bar with a round knob that appears when the bar has the cursor (as on Apple TV and YouTube): thin at
            // rest, thicker and with the knob when it is being moved. Drawn only, nothing here is blurred.
            val fraction = (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
            Box(
                Modifier
                    .weight(1f)
                    .height(28.dp)
                    .onFocusChanged { focused = it.isFocused }
                    .onKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                        when (event.key) {
                            Key.DirectionLeft -> { onSkip(-SKIP_MS); true }
                            Key.DirectionRight -> { onSkip(SKIP_MS); true }
                            else -> false
                        }
                    }
                    .focusable()
                    .drawWithContent {
                        drawContent()
                        if (focused) {
                            val radius = 11.dp.toPx()
                            val x = (size.width * fraction).coerceIn(radius, size.width - radius)
                            drawCircle(Color.White, radius, Offset(x, size.height / 2))
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (focused) {
                    // The time under the knob, as on YouTube: it follows the bar while it is being moved.
                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().align(Alignment.TopStart)) {
                        val x = (maxWidth * fraction - 28.dp).coerceIn(0.dp, (maxWidth - 56.dp).coerceAtLeast(0.dp))
                        PrismText(
                            text = formatTime(positionMs),
                            size = 15.sp,
                            weight = FontWeight.Bold,
                            modifier = Modifier.offset(x = x, y = (-22).dp).width(56.dp),
                        )
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(if (focused) 10.dp else 6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White.copy(alpha = 0.25f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .background(PrismColors.Accent),
                    )
                }
            }
            PrismText(
                text = if (live) formatTime(durationMs) else "-" + formatTime(durationMs - positionMs),
                size = 16.sp,
                color = PrismColors.TextSecondary,
            )
        } else {
            Box(Modifier.weight(1f))
        }
        if (live) {
            if (canSeek && !atEdge) {
                // Behind the live edge: the button goes back to it.
                GlassButton(text = "● " + stringResource(R.string.np_live), onClick = onGoLive)
            } else {
                // At the live edge (or a stream that cannot go back): only a sign, nothing to press.
                PrismText(text = "● " + stringResource(R.string.np_live), size = 20.sp, weight = FontWeight.Bold, color = PrismColors.Danger)
            }
        }
    }
}

// --- panels ---------------------------------------------------------------------------------------------------

@Composable
private fun SidePanel(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    GlassPanel(
        modifier
            .padding(end = 40.dp)
            .width(420.dp)
            .fillMaxHeight(0.7f),
        cornerRadius = 24.dp,
    ) {
        Column(Modifier.padding(22.dp).confineFocus(), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

@Composable
private fun trackName(group: Tracks.Group, i: Int, number: Int): String {
    val format = group.getTrackFormat(i)
    val language = format.language?.takeIf { it != "und" }
        ?.let { Locale.forLanguageTag(it).getDisplayLanguage(Locale.getDefault()) }
        ?.takeIf { it.isNotBlank() }
    val base = TextCleaner.cleanOrNull(format.label) ?: language?.replaceFirstChar { it.uppercase() }
        ?: stringResource(R.string.np_track_default, number)
    val channels = format.channelCount.takeIf { it > 0 && group.type == C.TRACK_TYPE_AUDIO }
    return if (channels != null) "$base · ${channelLabel(channels)}" else base
}

private fun channelLabel(count: Int): String = when (count) {
    1 -> "1.0"
    2 -> "2.0"
    6 -> "5.1"
    8 -> "7.1"
    else -> count.toString()
}

/**
 * Applies [TrackPolicy] to the tracks a content offers: Italian audio when there is one, and the subtitles it
 * asks for (Italian, else English, else none). Tracks can appear in steps (subtitles found later in a stream),
 * so this runs on each change; [applied] keeps the last choice so nothing is set twice.
 */
private fun applyTrackPolicy(player: Player, tracks: Tracks, applied: Array<String?>) {
    var italianAudio: Tracks.Group? = null
    var italianAudioIndex = 0
    val audioLanguages = ArrayList<String?>()
    val textLanguages = ArrayList<String?>()
    for (group in tracks.groups) {
        for (i in 0 until group.length) {
            if (!group.isTrackSupported(i)) continue
            val language = group.getTrackFormat(i).language
            when (group.type) {
                C.TRACK_TYPE_AUDIO -> {
                    audioLanguages += language
                    if (italianAudio == null && TrackPolicy.normalize(language) == TrackPolicy.ITALIAN) {
                        italianAudio = group
                        italianAudioIndex = i
                    }
                }
                C.TRACK_TYPE_TEXT -> textLanguages += language
            }
        }
    }
    if (audioLanguages.isEmpty() && textLanguages.isEmpty()) return
    val subtitles = TrackPolicy.subtitles(audioLanguages, textLanguages)
    val decision = "${italianAudio != null}|$subtitles|${audioLanguages.size}|${textLanguages.size}"
    if (applied[0] == decision) return
    applied[0] = decision
    val builder = player.trackSelectionParameters.buildUpon().clearOverrides()
    italianAudio?.let { builder.setOverrideForType(TrackSelectionOverride(it.mediaTrackGroup, italianAudioIndex)) }
    if (subtitles == null) {
        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
    } else {
        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setPreferredTextLanguage(subtitles)
            .setSelectUndeterminedTextLanguage(false)
        val group = tracks.groups.firstOrNull { g ->
            g.type == C.TRACK_TYPE_TEXT && (0 until g.length).any { g.isTrackSupported(it) && TrackPolicy.normalize(g.getTrackFormat(it).language) == subtitles }
        }
        if (group != null) {
            val index = (0 until group.length).first { group.isTrackSupported(it) && TrackPolicy.normalize(group.getTrackFormat(it).language) == subtitles }
            builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index))
        }
    }
    player.trackSelectionParameters = builder.build()
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.TracksPanel(
    tracks: Tracks,
    player: Player,
    focus: FocusRequester,
    onPicked: () -> Unit,
    onClose: () -> Unit,
) {
    val audio = ArrayList<TrackChoice>()
    val subs = ArrayList<TrackChoice>()
    var anyTextSelected = false
    var n = 0
    for (group in tracks.groups) {
        if (group.type != C.TRACK_TYPE_AUDIO && group.type != C.TRACK_TYPE_TEXT) continue
        for (i in 0 until group.length) {
            if (!group.isTrackSupported(i)) continue
            n++
            val label = trackName(group, i, n)
            val selected = group.isTrackSelected(i)
            if (group.type == C.TRACK_TYPE_TEXT && selected) anyTextSelected = true
            val choice = TrackChoice(label, selected) {
                onPicked()
                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(group.type, false)
                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, i))
                    .build()
            }
            if (group.type == C.TRACK_TYPE_AUDIO) audio += choice else subs += choice
        }
    }
    val off = TrackChoice(stringResource(R.string.np_subtitles_off), !anyTextSelected) {
        onPicked()
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
    }

    PrismText(text = stringResource(R.string.np_audio_subs), size = 24.sp, weight = FontWeight.Bold)
    if (audio.isEmpty() && subs.isEmpty()) {
        PrismText(text = stringResource(R.string.np_no_tracks), size = 18.sp, color = PrismColors.TextSecondary)
        GlassButton(text = stringResource(R.string.np_close), onClick = onClose, focusRequester = focus)
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
        item { PrismText(text = stringResource(R.string.np_audio), size = 18.sp, color = PrismColors.Accent) }
        itemsIndexed(audio) { i, choice -> TrackRow(choice, if (i == 0) focus else null, onClose) }
        item { PrismText(text = stringResource(R.string.np_subtitles), size = 18.sp, color = PrismColors.Accent) }
        itemsIndexed(listOf(off) + subs) { i, choice ->
            TrackRow(choice, if (audio.isEmpty() && i == 0) focus else null, onClose)
        }
    }
}

@Composable
private fun TrackRow(choice: TrackChoice, focus: FocusRequester?, onClose: () -> Unit) {
    GlassSurface(
        onClick = {
            choice.select()
            onClose()
        },
        modifier = Modifier.fillMaxWidth(),
        selected = choice.selected,
        focusRequester = focus,
        focusScale = 1.02f,
    ) {
        PrismText(
            text = (if (choice.selected) "✓ " else "") + choice.label,
            size = 18.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.EpisodesPanel(channels: List<Channel>, current: Int, focus: FocusRequester, onPick: (Int) -> Unit) {
    PrismText(text = stringResource(R.string.np_episodes), size = 24.sp, weight = FontWeight.Bold)
    // Opens on the episode being watched (an item that is not on screen cannot take the cursor).
    val state = androidx.compose.foundation.lazy.rememberLazyListState(initialFirstVisibleItemIndex = (current - 2).coerceAtLeast(0))
    LazyColumn(state = state, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
        itemsIndexed(channels) { i, episode ->
            GlassSurface(
                onClick = { onPick(i) },
                modifier = Modifier.fillMaxWidth(),
                selected = i == current,
                focusRequester = if (i == current) focus else null,
                focusScale = 1.02f,
            ) {
                PrismText(
                    text = (if (episode.episode > 0) "%02d  ".format(episode.episode) else "") + episode.name,
                    size = 18.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

/** The channels of the list, opened on the one being watched, each with the programme on air (the mini guide). */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.ChannelsPanel(
    channels: List<Channel>,
    current: Int,
    focus: FocusRequester,
    nowTitle: (Channel) -> String?,
    onPick: (Int) -> Unit,
) {
    PrismText(text = stringResource(R.string.np_channels), size = 24.sp, weight = FontWeight.Bold)
    val state = androidx.compose.foundation.lazy.rememberLazyListState(initialFirstVisibleItemIndex = (current - 2).coerceAtLeast(0))
    LazyColumn(state = state, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
        itemsIndexed(channels) { i, channel ->
            GlassSurface(
                onClick = { onPick(i) },
                modifier = Modifier.fillMaxWidth(),
                selected = i == current,
                focusRequester = if (i == current) focus else null,
                focusScale = 1.02f,
            ) {
                Column {
                    PrismText(text = "%d  %s".format(i + 1, channel.name), size = 18.sp, maxLines = 1)
                    // Only the rows on screen ask for the programme, so a list of thousands costs nothing.
                    val now = remember(channel) { nowTitle(channel) }
                    if (!now.isNullOrBlank()) {
                        PrismText(text = now, size = 15.sp, color = PrismColors.TextSecondary, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.InfoPanel(player: Player, focus: FocusRequester, onClose: () -> Unit) {
    PrismText(text = stringResource(R.string.np_info), size = 24.sp, weight = FontWeight.Bold)
    val exo = player as? androidx.media3.exoplayer.ExoPlayer
    val video = exo?.videoFormat
    val audio = exo?.audioFormat
    fun mime(value: String?) = value?.substringAfter('/')?.uppercase().orEmpty()
    val lines = buildList {
        if (video != null && video.width > 0) {
            add("${video.width}x${video.height}" + (if (video.frameRate > 0) " · %.0f fps".format(video.frameRate) else ""))
            add(mime(video.sampleMimeType) + (if (video.bitrate > 0) " · ${video.bitrate / 1000} kb/s" else ""))
        }
        if (audio != null) {
            add(mime(audio.sampleMimeType) + (if (audio.channelCount > 0) " · ${channelLabel(audio.channelCount)}" else ""))
        }
    }
    for (line in lines) PrismText(text = line, size = 18.sp, color = PrismColors.TextSecondary)
    GlassButton(text = stringResource(R.string.np_close), onClick = onClose, focusRequester = focus)
}

/** A plain explanation of what went wrong on the provider's side, or null for the other errors. */
@Composable
private fun troubleText(trouble: Availability.Trouble?, http: Int?): String? {
    val code = http?.toString() ?: "?"
    return when (trouble) {
        Availability.Trouble.REFUSED -> stringResource(R.string.player_trouble_refused, code)
        Availability.Trouble.MISSING -> stringResource(R.string.player_trouble_missing, code)
        Availability.Trouble.SERVER -> stringResource(R.string.player_trouble_server, code)
        Availability.Trouble.NO_ANSWER -> stringResource(R.string.player_trouble_no_answer)
        Availability.Trouble.BAD_STREAM -> stringResource(R.string.player_trouble_bad_stream)
        Availability.Trouble.OTHER, null -> null
    }
}

/** Number, logo, name and programme of the channel just tuned to, at the top left of the picture. */
@Composable
private fun ChannelBanner(number: Int, channel: Channel, programme: String?) {
    GlassPanel(Modifier.padding(40.dp).width(560.dp), cornerRadius = 22.dp) {
        Row(
            Modifier.padding(horizontal = 22.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PrismText(text = number.toString(), size = 40.sp, weight = FontWeight.Normal, color = PrismColors.Accent)
            Poster(channel.logo, Modifier.width(64.dp).height(64.dp), fit = true)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PrismText(text = ChannelNames.clean(channel.name), size = 26.sp, weight = FontWeight.Bold, maxLines = 1)
                val second = programme ?: channel.group
                if (!second.isNullOrBlank()) {
                    PrismText(text = second, size = 18.sp, color = PrismColors.TextSecondary, maxLines = 1)
                }
            }
        }
    }
}

/** The 2x...128x sign in the middle of the picture, with the time it has reached. */
@Composable
private fun ScanBadge(scan: Int, time: String?, modifier: Modifier = Modifier) {
    GlassPanel(modifier, cornerRadius = 28.dp) {
        Column(
            Modifier.padding(horizontal = 40.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PrismText(
                text = (if (scan > 0) "▶▶  " else "◀◀  ") + kotlin.math.abs(scan) + "×",
                size = 44.sp,
                weight = FontWeight.Bold,
            )
            time?.let { PrismText(text = it, size = 20.sp, color = PrismColors.TextSecondary) }
        }
    }
}

@Composable
private fun StatusChip(text: String, modifier: Modifier = Modifier) {
    GlassPanel(modifier, cornerRadius = 20.dp) {
        PrismText(
            text = text,
            size = 20.sp,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
        )
    }
}

@Composable
fun aspectLabel(mode: AspectMode): String = mode.label ?: stringResource(
    when (mode) {
        AspectMode.FIT_SCREEN -> R.string.aspect_fit_screen
        AspectMode.ZOOM -> R.string.aspect_zoom
        else -> R.string.aspect_auto
    },
)
