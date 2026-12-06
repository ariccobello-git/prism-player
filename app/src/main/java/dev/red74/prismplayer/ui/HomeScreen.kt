package dev.red74.prismplayer.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.red74.prismplayer.Notice
import dev.red74.prismplayer.R
import dev.red74.prismplayer.data.PlaylistStatus
import dev.red74.prismplayer.data.SavedPlaylist
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    playlists: List<SavedPlaylist>,
    verifying: Set<String>,
    removedCount: Int,
    notice: Notice?,
    onOpen: (String) -> Unit,
    onVerify: (String) -> Unit,
    onVerifyLists: () -> Unit,
    onDelete: (String) -> Unit,
    onAddUrl: () -> Unit,
    onPair: () -> Unit,
    onShortcuts: () -> Unit,
    onRemoved: () -> Unit,
    onSettings: () -> Unit,
    onNoticeShown: () -> Unit,
) {
    // The cursor starts on the first playlist (watching is why the app is opened) or, with none, on "Add".
    val addFocus = remember { FocusRequester() }
    val firstPlaylistFocus = remember { FocusRequester() }
    val listFocus = remember { FocusRequester() }
    // Between the menu and the playlists the cursor returns to the item it left, on either side.
    val menuMemory = remember { ReturnFocus() }
    val listMemory = remember { ReturnFocus() }
    val menuScroll = rememberScrollState()
    // The list composes its rows a frame later than the menu: ask until the first row is there.
    LaunchedEffect(Unit) { (if (playlists.isEmpty()) addFocus else firstPlaylistFocus).requestWhenReady() }
    // A list just added (by pairing or by typing it) is the next thing to open or verify: the cursor goes to it.
    val lastPlaylistFocus = remember { FocusRequester() }
    // The cursor memory (the Pair button we came from) restores a frame after the screen opens: it is told about
    // the new list too, and the request waits a few frames so that it is the one that stays.
    val focusMemory = LocalFocusMemory.current
    val screenKey = LocalScreenKey.current
    val justAdded = notice == Notice.PAIRED || notice == Notice.ADDED
    if (justAdded) playlists.lastOrNull()?.let { focusMemory.last[screenKey] = "playlist:" + it.id }
    LaunchedEffect(notice, playlists.size) {
        if (justAdded && playlists.isNotEmpty()) {
            repeat(3) { androidx.compose.runtime.withFrameNanos { } }
            (if (playlists.size == 1) firstPlaylistFocus else lastPlaylistFocus).requestWhenReady()
        }
    }
    // Two levels side by side: the menu and the playlists. Back from the playlists goes to the menu.
    var listFocused by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = listFocused) {
        UiSounds.play(UiSounds.Kind.BACK)
        runCatching { (menuMemory.target() ?: addFocus).requestFocus() }
    }

    LaunchedEffect(notice) {
        if (notice != null) {
            // Errors carry advice to read from the sofa; confirmations only need a glance.
            delay(if (notice.isError) ERROR_NOTICE_MS else NOTICE_MS)
            onNoticeShown()
        }
    }

    PrismBackground {
        Row(
            Modifier
                .fillMaxSize()
                .padding(48.dp),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
        ) {
            GlassPanel(
                Modifier
                    .weight(0.38f)
                    .fillMaxHeight()
                    .depthFocus(),
            ) {
                // Scrolls when the menu is taller than the screen, so the focused button is always brought into view.
                Column(
                    Modifier
                        .verticalScroll(menuScroll)
                        .padding(36.dp)
                        .returnSection(androidx.compose.ui.focus.FocusDirection.Right to listMemory),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Name, signature and tagline read as one block, set apart from the actions below.
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PrismText(
                            text = stringResource(R.string.app_name),
                            size = 46.sp,
                            weight = FontWeight.Bold,
                        )
                        PrismText(
                            text = stringResource(R.string.built_by),
                            size = 20.sp,
                            color = PrismColors.Accent,
                        )
                        PrismText(
                            text = stringResource(R.string.home_tagline),
                            size = 18.sp,
                            color = PrismColors.TextSecondary,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    // What to do with the playlists first; everything about the app itself lives in Settings.
                    GlassButton(
                        text = stringResource(R.string.action_add_url),
                        onClick = onAddUrl,
                        emphasized = playlists.isEmpty(),
                        modifier = Modifier.fillMaxWidth().testTag("add_url").focusMemory("add").returnItem(menuMemory, 0),
                        focusRequester = addFocus,
                    )
                    GlassButton(
                        text = stringResource(R.string.action_pair),
                        onClick = onPair,
                        modifier = Modifier.fillMaxWidth().focusMemory("pair").returnItem(menuMemory, 1),
                    )
                    if (playlists.isNotEmpty() || removedCount > 0) {
                        // Right after the check of the lists: what their renewals took away (kept 7 days).
                        GlassButton(
                            text = stringResource(R.string.action_removed),
                            subtitle = if (removedCount > 0) stringResource(R.string.removed_count, removedCount)
                            else stringResource(R.string.removed_none),
                            onClick = onRemoved,
                            modifier = Modifier.fillMaxWidth().focusMemory("removed").returnItem(menuMemory, 2),
                        )
                    }
                    GlassButton(
                        text = stringResource(R.string.action_shortcuts),
                        onClick = onShortcuts,
                        modifier = Modifier.fillMaxWidth().focusMemory("shortcuts").returnItem(menuMemory, 3),
                    )
                    GlassButton(
                        text = stringResource(R.string.action_settings),
                        onClick = onSettings,
                        modifier = Modifier.fillMaxWidth().focusMemory("settings").returnItem(menuMemory, 4),
                    )
                }
            }

            GlassPanel(
                Modifier
                    .weight(0.62f)
                    .fillMaxHeight()
                    .depthFocus(),
            ) {
                LazyColumn(
                    Modifier
                        .fillMaxSize()
                        .focusRequester(listFocus)
                        .onFocusChanged { listFocused = it.hasFocus }
                        .returnSection(androidx.compose.ui.focus.FocusDirection.Left to menuMemory)
                        .padding(28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        // Checking the lists belongs with the lists: it sits beside their title.
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PrismText(
                                text = stringResource(R.string.playlists_title),
                                size = 28.sp,
                                weight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            if (playlists.isNotEmpty()) {
                                GlassButton(
                                    text = stringResource(R.string.action_verify_lists),
                                    onClick = onVerifyLists,
                                    modifier = Modifier.testTag("verify_all").focusMemory("verify_all"),
                                )
                            }
                        }
                    }
                    if (playlists.isEmpty()) {
                        item {
                            PrismText(
                                text = stringResource(R.string.playlists_empty),
                                size = 20.sp,
                                color = PrismColors.TextSecondary,
                            )
                        }
                    } else {
                        itemsIndexed(playlists, key = { _, it -> it.id }) { index, playlist ->
                            PlaylistRow(
                                modifier = Modifier.animateItem(),
                                memory = listMemory,
                                index = index,
                                playlist = playlist,
                                focusRequester = when (index) {
                                    0 -> firstPlaylistFocus
                                    playlists.lastIndex -> lastPlaylistFocus
                                    else -> null
                                },
                                checking = playlist.id in verifying,
                                onOpen = { onOpen(playlist.id) },
                                onVerify = { onVerify(playlist.id) },
                                onDelete = { onDelete(playlist.id) },
                            )
                        }
                    }
                }
            }
        }

        // The toast rises with a spring and sinks away, like an iOS banner.
        AnimatedContent(
            targetState = notice,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 36.dp),
            transitionSpec = {
                val spring = spring<IntOffset>(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)
                (slideInVertically(spring) { it } + fadeIn(tween(220)) + scaleIn(tween(300), initialScale = 0.9f)) togetherWith
                    (slideOutVertically(spring) { it } + fadeOut(tween(200)) + scaleOut(tween(250), targetScale = 0.95f))
            },
            label = "notice",
        ) { shown ->
            if (shown != null) {
                GlassPanel(cornerRadius = 22.dp) {
                    PrismText(
                        text = noticeText(shown),
                        size = 20.sp,
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun noticeText(notice: Notice): String = when (notice) {
    Notice.ADDED -> stringResource(R.string.notice_added)
    Notice.REMOVED -> stringResource(R.string.notice_removed)
    Notice.PAIRED -> stringResource(R.string.notice_paired)
    Notice.SAVE_FAILED -> stringResource(R.string.notice_save_failed)
    Notice.DUPLICATE -> stringResource(R.string.notice_duplicate)
    Notice.VERIFY_OK -> stringResource(R.string.notice_verify_ok)
    Notice.VERIFY_FAILED -> stringResource(R.string.notice_verify_failed)
    Notice.VERIFY_ALL_OK -> stringResource(R.string.notice_verify_all_ok)
    Notice.VERIFY_SOME_FAILED -> stringResource(R.string.notice_verify_some_failed)
    Notice.UPDATE_ENGINE -> stringResource(R.string.notice_update_engine)
}

@Composable
private fun PlaylistRow(
    modifier: Modifier = Modifier,
    memory: ReturnFocus,
    index: Int,
    playlist: SavedPlaylist,
    checking: Boolean,
    focusRequester: FocusRequester? = null,
    onOpen: () -> Unit,
    onVerify: () -> Unit,
    onDelete: () -> Unit,
) {
    val failed = playlist.status == PlaylistStatus.FAILED && !checking
    val statusLabel: String
    val statusColor: androidx.compose.ui.graphics.Color
    when {
        checking -> {
            statusLabel = stringResource(R.string.status_checking)
            statusColor = PrismColors.Accent
        }
        playlist.status == PlaylistStatus.OK -> {
            statusLabel = stringResource(R.string.status_ok, playlist.channelCount)
            statusColor = PrismColors.Ok
        }
        playlist.status == PlaylistStatus.FAILED -> {
            statusLabel = loadErrorShort(playlist.lastError, playlist.lastHttpCode)
                ?: stringResource(R.string.status_failed)
            statusColor = PrismColors.Danger
        }
        else -> {
            statusLabel = stringResource(R.string.status_unverified)
            statusColor = PrismColors.Warn
        }
    }

    // Deleting asks first, on the same row: "Don't delete" has the cursor, so a double OK press never deletes by mistake.
    var confirming by remember { mutableStateOf(false) }
    val keepFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val deleteFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    var wasConfirming by remember { mutableStateOf(false) }
    LaunchedEffect(confirming) {
        if (confirming) keepFocus.requestWhenReady()
        else if (wasConfirming) deleteFocus.requestWhenReady()
        wasConfirming = confirming
    }
    androidx.activity.compose.BackHandler(enabled = confirming) { confirming = false }

    // "Verify"/"Retry" leaves the row while it runs (and for good when the list is fine): the cursor it held goes to
    // the list itself instead of falling back to the first menu button.
    val openFocus = focusRequester ?: remember { FocusRequester() }
    val showVerify = playlist.status != PlaylistStatus.OK && !checking
    val showVerifyNow by androidx.compose.runtime.rememberUpdatedState(showVerify)
    val rowHadFocus = remember { BooleanArray(1) }
    LaunchedEffect(showVerify) {
        if (!showVerify && rowHadFocus[0]) openFocus.requestWhenReady()
    }

    // Delete is rare: it shows only on the row that has the cursor. Its place stays reserved, so the row never shifts.
    var rowFocused by remember { mutableStateOf(false) }
    val deleteAlpha by animateFloatAsState(
        targetValue = if (rowFocused || confirming) 1f else 0f,
        animationSpec = tween(if (rowFocused) 160 else 220),
        label = "deleteAlpha",
    )
    Row(
        modifier.fillMaxWidth().onFocusChanged {
            rowFocused = it.hasFocus
            if (it.hasFocus) rowHadFocus[0] = true else if (showVerifyNow) rowHadFocus[0] = false
        },
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassButton(
            text = playlist.name,
            subtitle = statusLabel,
            subtitleColor = statusColor,
            tint = if (failed) PrismColors.Danger else null,
            onClick = onOpen,
            focusRequester = openFocus,
            modifier = Modifier.weight(1f).testTag("open:" + playlist.id).focusMemory("playlist:" + playlist.id).returnItem(memory, index * 3),
        )
        if (showVerify) {
            GlassButton(
                text = stringResource(
                    if (playlist.status == PlaylistStatus.FAILED) R.string.action_retry else R.string.action_verify,
                ),
                onClick = onVerify,
                emphasized = playlist.status == PlaylistStatus.UNVERIFIED,
                modifier = Modifier.testTag("verify:" + playlist.id).focusMemory("verify:" + playlist.id).returnItem(memory, index * 3 + 1),
            )
        }
        if (confirming) {
            GlassButton(
                text = stringResource(R.string.action_keep),
                onClick = { confirming = false },
                emphasized = true,
                focusRequester = keepFocus,
                modifier = Modifier.testTag("keep:" + playlist.id),
            )
            GlassButton(
                text = stringResource(R.string.action_delete),
                onClick = onDelete,
                danger = true,
                modifier = Modifier.testTag("confirmDelete:" + playlist.id),
            )
        } else {
            GlassButton(
                text = stringResource(R.string.action_delete),
                onClick = { confirming = true },
                focusRequester = deleteFocus,
                modifier = Modifier
                    .graphicsLayer { alpha = deleteAlpha }
                    .testTag("delete:" + playlist.id)
                    .returnItem(memory, index * 3 + 2),
            )
        }
    }
}

/** Fixed-height row (taller than the lifted circles) that never makes the menu scroll or shift on focus moves. */
@OptIn(ExperimentalFoundationApi::class)
internal fun Modifier.stillRow(): Modifier = height(76.dp).bringIntoViewResponder(NoScrollResponder)

/** Swallows bring-into-view requests so focus moves inside a small row never scroll or shift the menu. */
@OptIn(ExperimentalFoundationApi::class)
private object NoScrollResponder : BringIntoViewResponder {
    override fun calculateRectForParent(localRect: Rect): Rect = Rect.Zero
    override suspend fun bringChildIntoView(localRect: () -> Rect?) {}
}

/** How long a confirmation stays on screen, and an error (longer: it says what to do next). */
private const val NOTICE_MS = 3_000L
private const val ERROR_NOTICE_MS = 8_000L
