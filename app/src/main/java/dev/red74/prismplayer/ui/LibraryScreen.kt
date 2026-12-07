package dev.red74.prismplayer.ui

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import dev.red74.prismplayer.LibraryNav
import dev.red74.prismplayer.LibraryState
import dev.red74.prismplayer.LibraryTab
import dev.red74.prismplayer.R
import dev.red74.prismplayer.data.ParentalPin
import dev.red74.prismplayer.data.Catalog
import dev.red74.prismplayer.data.Channel
import dev.red74.prismplayer.data.ContentInfo
import dev.red74.prismplayer.data.EpgData
import dev.red74.prismplayer.data.EpisodeInfo
import dev.red74.prismplayer.data.FavoriteKey
import dev.red74.prismplayer.data.GroupTree
import dev.red74.prismplayer.data.SortMode
import dev.red74.prismplayer.data.SportPrefsStore
import dev.red74.prismplayer.data.ContentType
import dev.red74.prismplayer.data.NowNext
import dev.red74.prismplayer.data.Show
import dev.red74.prismplayer.data.VariantTags
import dev.red74.prismplayer.data.WatchProgress
import dev.red74.prismplayer.data.ProviderHosts
import dev.red74.prismplayer.data.StreamHold
import dev.red74.prismplayer.player.PreviewPlayers
import dev.red74.prismplayer.player.createPlayer
import dev.red74.prismplayer.player.previewItem
import dev.red74.prismplayer.data.WithoutMarked
import dev.red74.prismplayer.data.displayOrder
import dev.red74.prismplayer.data.sortedBy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Date

private const val SEARCH_LIMIT = 500
private const val PREVIEW_DELAY_MS = 700L

private typealias NavChange = ((LibraryNav) -> LibraryNav) -> Unit

/** Contents marked unavailable (see [dev.red74.prismplayer.data.Availability]) and the preview's report of a good start. */
internal class Reachability(val unavailable: Set<String>, val onPreviewWorked: (Channel) -> Unit)

internal val LocalReachability = androidx.compose.runtime.compositionLocalOf { Reachability(emptySet()) {} }

/** The favourites already found by the view model (null while the first search runs). */
private val LocalFavoriteList = androidx.compose.runtime.compositionLocalOf<dev.red74.prismplayer.data.FavoriteList?> { null }

/** Opens the page that arranges one live channel (hide it, its group, my groups); null where that does not apply. */
private val LocalOrganize = androidx.compose.runtime.compositionLocalOf<((Channel) -> Unit)?> { null }

private const val UNAVAILABLE_SIGN = "⊘"
private const val UNAVAILABLE_ALPHA = 0.45f

@Composable
fun LibraryScreen(
    state: LibraryState,
    nav: LibraryNav,
    epg: EpgData,
    favorites: Set<String>,
    onNav: NavChange,
    onPlay: (items: List<Channel>, index: Int, follow: Boolean) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    unavailable: Set<String> = emptySet(),
    onPreviewWorked: (Channel) -> Unit = {},
    favoriteList: dev.red74.prismplayer.data.FavoriteList? = null,
    highlights: dev.red74.prismplayer.data.HighlightsData = dev.red74.prismplayer.data.HighlightsData.Empty,
    highlightsLoading: Boolean = false,
    channelPrefs: dev.red74.prismplayer.data.ChannelPrefs = dev.red74.prismplayer.data.ChannelPrefs(),
    onPrefs: PrefsChange = {},
    onManage: () -> Unit = {},
    onSearchAll: () -> Unit = {},
) {
    val reachability = remember(unavailable, onPreviewWorked) { Reachability(unavailable, onPreviewWorked) }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalReachability provides reachability,
        LocalFavoriteList provides favoriteList,
        LocalHighlights provides highlights,
        LocalHighlightsLoading provides highlightsLoading,
    ) {
        LibraryContent(state, nav, epg, favorites, onNav, onPlay, onToggleFavorite, onRetry, onBack, channelPrefs, onPrefs, onManage, onSearchAll)
    }
}

@Composable
private fun LibraryContent(
    state: LibraryState,
    nav: LibraryNav,
    epg: EpgData,
    favorites: Set<String>,
    onNav: NavChange,
    onPlay: (items: List<Channel>, index: Int, follow: Boolean) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    channelPrefs: dev.red74.prismplayer.data.ChannelPrefs,
    onPrefs: PrefsChange,
    onManage: () -> Unit,
    onSearchAll: () -> Unit,
) {
    val retryFocus = remember { FocusRequester() }
    /** The live channel whose page "Organize" is open: it takes the place of the list until Back. */
    var organizing by remember { mutableStateOf<Channel?>(null) }
    // The tab row remembers the tab the cursor was on last: going back up from the content lands on the tab it came
    // from. With the featured page showing (no tab selected) the cursor starts on the first tab.
    // An on-demand list (films or series, and next to nothing live: a few Primafila events already in the Live list)
    // has no Live button at all, even when that little live content exists.
    val liveCount = remember(state.catalog) { state.catalog.live.sumOf { it.items.size } }
    val hasLive = showsLiveTab(liveCount, state.catalog.movies.isNotEmpty(), state.catalog.series.isNotEmpty())
    val firstTab = visibleTabs(state.catalog.movies.isNotEmpty(), state.catalog.series.isNotEmpty(), hasLive).first().first
    val tabMemory = remember(hasLive) { ReturnFocus(initial = firstTab.ordinal) }
    val tabTarget = { tabMemory.target() ?: tabMemory.requester(if (nav.tab == LibraryTab.HIGHLIGHTS) firstTab.ordinal else nav.tab.ordinal) }
    LaunchedEffect(hasLive, nav.tab, state.loading) {
        if (!hasLive && !state.loading && nav.tab == LibraryTab.LIVE) onNav { it.copy(tab = LibraryTab.HIGHLIGHTS, category = 0, level = 0, sub = 0, itemIndex = 0, query = "") }
    }
    RequestFocusOnEnter(retryFocus, key = state.error)
    // The tab row takes the cursor on entry, except when coming back to a content (the item played, a detail page):
    // both asking at once left the cursor on the tabs instead of the channel just watched.
    LaunchedEffect(state.loading) {
        if (nav.resume || nav.movieUrl != null || nav.showTitle != null) return@LaunchedEffect
        withFrameNanos { }
        runCatching { tabTarget().requestFocus() }
    }

    // A search never survives leaving the screen or opening an item: coming back finds the field empty.
    LaunchedEffect(Unit) {
        if (nav.query.isNotEmpty()) onNav { it.copy(query = "", itemIndex = 0, resume = false) }
    }
    LaunchedEffect(nav.movieUrl, nav.showTitle) {
        if ((nav.movieUrl != null || nav.showTitle != null) && nav.query.isNotEmpty()) onNav { it.copy(query = "") }
    }

    // Back always goes up one level: detail, then the opened category, then the main (featured) page, then the list
    // screen. Back from the tab row clears a search first. OK on a tab goes down into the content.
    var contentFocused by remember { mutableStateOf(false) }
    BackHandler(enabled = nav.query.isNotEmpty() && !contentFocused) {
        UiSounds.play(UiSounds.Kind.BACK)
        onNav { it.copy(query = "", itemIndex = 0, resume = false) }
    }
    // The featured page is the main page of the list: Back from the top of Movies, Series, Favourites or Live lands
    // right on it (the cursor on its first card); Up from there returns to the tab it came from. Back from the main
    // page itself leaves the list.
    BackHandler(enabled = contentFocused && nav.tab != LibraryTab.HIGHLIGHTS) {
        UiSounds.play(UiSounds.Kind.BACK)
        onNav {
            it.copy(
                tab = LibraryTab.HIGHLIGHTS, category = 0, level = 0, sub = 0, itemIndex = 0, season = -1, resume = true,
                origin = null, returnKey = null, played = null,
            )
        }
    }
    // The featured page is the home of the library: Back from the tab row of any other tab returns to it, and one
    // more Back leaves the screen.
    BackHandler(enabled = !contentFocused && nav.tab != LibraryTab.HIGHLIGHTS && nav.query.isEmpty() &&
        nav.movieUrl == null && nav.showTitle == null && nav.episodeUrl == null) {
        UiSounds.play(UiSounds.Kind.BACK)
        onNav {
            it.copy(
                tab = LibraryTab.HIGHLIGHTS, category = 0, level = 0, sub = 0, itemIndex = 0, season = -1, resume = false,
                origin = null, returnKey = null,
            )
        }
    }
    // A request to focus the content that found nothing to focus (empty tab) must not linger.
    LaunchedEffect(nav.resume) {
        if (nav.resume) {
            kotlinx.coroutines.delay(1_500)
            onNav { it.copy(resume = false) }
        }
    }
    // Levels: tab row > categories > items > detail. Back from the items returns to the category list.
    val groupNames = remember(state.catalog, nav.tab) {
        when (nav.tab) {
            LibraryTab.LIVE -> state.catalog.live.map { it.name }
            LibraryTab.HIGHLIGHTS -> emptyList()
            LibraryTab.MOVIES -> state.catalog.movies.map { it.name }
            LibraryTab.SERIES -> state.catalog.series.map { it.name }
            LibraryTab.FAVORITES -> emptyList()
        }
    }
    val groupCounts = remember(state.catalog, nav.tab) {
        when (nav.tab) {
            LibraryTab.LIVE -> state.catalog.live.map { it.items.size }
            LibraryTab.MOVIES -> state.catalog.movies.map { it.items.size }
            LibraryTab.SERIES -> state.catalog.series.map { it.shows.size }
            else -> emptyList()
        }
    }
    val groupTree = remember(groupNames, groupCounts) { GroupTree.build(groupNames, groupCounts) }
    val currentMain = groupTree.getOrNull(nav.category)
    val levelUp = GroupTree.levelUp(nav.level, currentMain?.hasSubLevel == true)
    BackHandler(enabled = contentFocused && levelUp >= 0 && nav.query.isEmpty() && nav.tab != LibraryTab.FAVORITES &&
        nav.movieUrl == null && nav.showTitle == null) {
        UiSounds.play(UiSounds.Kind.BACK)
        onNav { it.copy(level = levelUp, resume = true) }
    }
    // Back from a detail page goes to exactly where it was opened: Favourites or a search when it came from there,
    // otherwise its own group list.
    BackHandler(enabled = nav.movieUrl != null || nav.showTitle != null) {
        UiSounds.play(UiSounds.Kind.BACK)
        onNav { it.origin?.copy(resume = true) ?: it.copy(movieUrl = null, showTitle = null, showGroup = null, season = -1, resume = true) }
    }
    // Back from an episode page returns to the episodes of its series, with the cursor on that episode.
    BackHandler(enabled = nav.episodeUrl != null) {
        UiSounds.play(UiSounds.Kind.BACK)
        onNav { it.copy(episodeUrl = null, played = it.episodeUrl, resume = true) }
    }

    // Declared last, so it is the first to get Back: the page that arranges a channel closes before anything else.
    BackHandler(enabled = organizing != null) {
        UiSounds.play(UiSounds.Kind.BACK)
        organizing = null
        onNav { it.copy(resume = true) }
    }

    PrismBackground {
        // No glass frame around the library: the content uses the whole screen inside a safe margin (more posters).
        Box(
            Modifier
                .fillMaxSize()
                .padding(start = LibraryMargin, top = 20.dp, end = LibraryMargin, bottom = 44.dp),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(
                    Modifier.fillMaxWidth().then(if (state.loading || state.error != null) Modifier else Modifier.depthFocus().confineFocus()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                val crumb = if (nav.level >= 1 && nav.query.isEmpty() && currentMain != null) {
                    val mainName = currentMain.name.ifBlank { stringResource(R.string.category_other) }
                    if (nav.level >= 2 && currentMain.hasSubLevel && nav.sub > 0) {
                        mainName + "  ›  " + currentMain.subs.getOrNull(nav.sub - 1)?.name.orEmpty()
                    } else mainName
                } else null
                val showBar = !state.loading && state.error == null && organizing == null
                if (showBar) {
                    // Back sits in the tab row: one row less at the top, room for one more row of posters.
                    TopBar(
                        nav, onNav, tabMemory, onSearchAll, hasMovies = state.catalog.movies.isNotEmpty(),
                        hasSeries = state.catalog.series.isNotEmpty(), hasLive = hasLive,
                        leading = { GlassButton(text = stringResource(R.string.action_back), onClick = onBack) },
                    )
                    // Where we are, only when inside a group (the list name is the start of the path).
                    if (!crumb.isNullOrBlank()) {
                        PrismText(
                            text = state.playlistName + "  ›  " + crumb,
                            size = 22.sp, weight = FontWeight.SemiBold, color = PrismColors.TextSecondary, maxLines = 1,
                        )
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        GlassButton(text = stringResource(R.string.action_back), onClick = onBack)
                        PrismText(
                            text = if (crumb.isNullOrBlank()) state.playlistName else state.playlistName + "  ›  " + crumb,
                            size = 30.sp, weight = FontWeight.Bold, maxLines = 1,
                        )
                    }
                }
                }

                when {
                    state.loading -> PrismText(
                        text = if (state.loadedCount > 0) stringResource(R.string.channels_loading_count, state.loadedCount) else stringResource(R.string.channels_loading),
                        size = 22.sp,
                        color = PrismColors.TextSecondary,
                    )

                    state.error != null -> {
                        PrismText(
                            text = loadErrorText(state.error, state.httpCode),
                            size = 22.sp,
                            color = PrismColors.Danger,
                        )
                        GlassButton(
                            text = stringResource(R.string.channels_retry),
                            onClick = onRetry,
                            focusRequester = retryFocus,
                            emphasized = true,
                        )
                    }

                    else -> {
                        if (state.catalog.truncated) {
                            PrismText(
                                text = stringResource(R.string.channels_truncated, state.catalog.totalEntries),
                                size = 16.sp,
                                color = PrismColors.Warn,
                            )
                        }
                        val organized = organizing
                        if (organized != null) {
                            OrganizePanel(
                                channel = organized,
                                prefs = channelPrefs,
                                onChange = onPrefs,
                                onHidden = { groupHidden ->
                                    organizing = null
                                    // A hidden group leaves the group list: the cursor goes back to the groups.
                                    onNav {
                                        if (groupHidden) it.copy(level = 0, category = 0, sub = 0, itemIndex = 0, resume = true)
                                        else it.copy(resume = true)
                                    }
                                },
                                onManage = { organizing = null; onManage() },
                                onClose = {
                                    organizing = null
                                    onNav { it.copy(resume = true) }
                                },
                            )
                        } else Box(Modifier.fillMaxSize().onFocusChanged { contentFocused = it.hasFocus }.returnSection(androidx.compose.ui.focus.FocusDirection.Up to tabMemory).depthFocus()) {
                            androidx.compose.runtime.CompositionLocalProvider(LocalOrganize provides { channel -> organizing = channel }) {
                                LibraryBody(state.catalog, nav, epg, favorites, onNav, onPlay, onToggleFavorite)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Safe margin of the library page on a TV (overscan), now that no frame is drawn around it. */
private val LibraryMargin = 40.dp

@Composable
internal fun TopBar(nav: LibraryNav, onNav: NavChange, tabMemory: ReturnFocus, onSearchAll: () -> Unit, hasMovies: Boolean, hasSeries: Boolean, hasLive: Boolean, leading: @Composable () -> Unit = {}) {
    val searchTab = visibleTabs(hasMovies, hasSeries, hasLive).first { it.first == LibraryTab.LIVE || it.first == LibraryTab.MOVIES || it.first == LibraryTab.SERIES || it.first == LibraryTab.FAVORITES }.first
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        leading()
        for ((tab, label) in visibleTabs(hasMovies, hasSeries, hasLive)) {
            GlassButton(
                text = stringResource(label),
                onClick = {
                    UiSounds.play(UiSounds.Kind.FORWARD)
                    onNav {
                        if (it.tab == tab) it.copy(resume = true)
                        else it.copy(
                            // A search belongs to the tab it was typed in: left in place it would also filter the
                            // next tab (Favourites showed "No results").
                            tab = tab, category = 0, level = 0, sub = 0, itemIndex = 0, movieUrl = null,
                            showTitle = null, showGroup = null, episodeUrl = null, season = -1, query = "", resume = true,
                            origin = null, returnKey = null,
                            // Favourites opens on the kind of content the viewer was just browsing.
                            favVod = if (tab == LibraryTab.FAVORITES) (it.tab == LibraryTab.MOVIES || it.tab == LibraryTab.SERIES) else it.favVod,
                        )
                    }
                },
                emphasized = nav.tab == tab,
                modifier = Modifier.returnItem(tabMemory, tab.ordinal),
            )
        }
        GlassButton(text = stringResource(R.string.search_label), onClick = onSearchAll, modifier = Modifier.returnItem(tabMemory, SEARCH_ALL_ID))
        GlassTextField(
            value = nav.query,
            onValueChange = { text ->
                // The featured page has nothing to search: a search typed there looks through the live channels.
                onNav { it.copy(tab = if (it.tab == LibraryTab.HIGHLIGHTS && text.isNotEmpty()) searchTab else it.tab, query = text.take(60), itemIndex = 0) }
            },
            label = stringResource(R.string.filter_here),
            modifier = Modifier.weight(1f),
            imeAction = androidx.compose.ui.text.input.ImeAction.Search,
        )
    }
}

/** A list with films or series and only a handful of live entries is an on-demand list: no Live button. */
internal fun showsLiveTab(liveCount: Int, hasMovies: Boolean, hasSeries: Boolean): Boolean =
    !((hasMovies || hasSeries) && liveCount <= ON_DEMAND_LIVE_MAX)

private const val ON_DEMAND_LIVE_MAX = 300

/** The tabs of the top row: Film and Serie are left out when the list has none of them, Live when the list is on demand. */
internal fun visibleTabs(hasMovies: Boolean, hasSeries: Boolean, hasLive: Boolean = true): List<Pair<LibraryTab, Int>> = listOfNotNull(
    LibraryTab.HIGHLIGHTS to R.string.showcase_title,
    (LibraryTab.LIVE to R.string.tab_live).takeIf { hasLive },
    (LibraryTab.MOVIES to R.string.tab_movies).takeIf { hasMovies },
    (LibraryTab.SERIES to R.string.tab_series).takeIf { hasSeries },
    LibraryTab.FAVORITES to R.string.tab_favorites,
)

/** Id of the "search everywhere" button in the tab row's cursor memory (the tabs use their own numbers). */
private const val SEARCH_ALL_ID = 100

private data class Entry(val channel: Channel?, val show: Show?) {
    val title: String get() = channel?.name ?: show?.title.orEmpty()
    val logo: String? get() = channel?.logo ?: show?.logo
    val group: String? get() = channel?.group ?: show?.group
}

@Composable
private fun LibraryBody(
    catalog: Catalog,
    nav: LibraryNav,
    epg: EpgData,
    favorites: Set<String>,
    onNav: NavChange,
    onPlay: (List<Channel>, Int, Boolean) -> Unit,
    onToggleFavorite: (String) -> Unit,
) {
    val query = nav.query.trim()
    when (nav.tab) {
        LibraryTab.LIVE -> {
            val names = remember(catalog) { catalog.live.map { it.name } }
            val counts = remember(catalog) { catalog.live.map { it.items.size } }
            val results by produceState(emptyList<Channel>(), catalog, query) {
                value = if (query.isEmpty()) emptyList() else withContext(Dispatchers.IO) {
                    catalog.search(ContentType.LIVE, query, SEARCH_LIMIT)
                }
            }
            if (catalog.live.isEmpty()) {
                EmptyNote(R.string.library_empty)
            } else if (query.isEmpty()) {
                GroupBrowser(names, counts, nav, onNav) { cats ->
                    val all = remember(cats, catalog) { catalog.channels(ContentType.LIVE, cats) }
                    val items = sortedAsync(all, nav.sort, catalog::sorted)
                    val groups = remember(cats, names) { VariantTags.distinctGroupBadges(cats.map { names[it] }) }
                    LiveView(items, true, nav, epg, favorites, groups, onNav, onPlay, onToggleFavorite)
                }
            } else if (results.isEmpty()) {
                EmptyNote(R.string.search_none)
            } else {
                val sorted = sortedAsync(results, nav.sort, catalog::sorted)
                val groups = remember(results) { VariantTags.distinctGroupBadges(results.map { it.group }) }
                LiveView(sorted, false, nav, epg, favorites, groups, onNav, onPlay, onToggleFavorite)
            }
        }

        LibraryTab.HIGHLIGHTS -> Box(Modifier.fillMaxSize()) { HighlightsView(nav, onNav, onPlay, catalog) }

        LibraryTab.MOVIES -> {
            val names = remember(catalog) { catalog.movies.map { it.name } }
            val counts = remember(catalog) { catalog.movies.map { it.items.size } }
            val selected = nav.movieUrl
            val movie = remember(catalog, selected) {
                selected?.let { url -> catalog.find(ContentType.MOVIE, url) }
            }
            val results by produceState(emptyList<Channel>(), catalog, query) {
                value = if (query.isEmpty()) emptyList() else withContext(Dispatchers.IO) {
                    catalog.search(ContentType.MOVIE, query, SEARCH_LIMIT)
                }
            }
            when {
                movie != null -> {
                    // "More like this": other films of the same group (read lazily, only the first few), nothing if none.
                    val more by produceState(emptyList<Channel>(), catalog, movie.url) {
                        value = withContext(Dispatchers.IO) { sameGroupFilms(catalog, movie) }
                    }
                    // One page per film: opening a related film starts a new page with the cursor on Play, not on Back.
                    androidx.compose.runtime.key(movie.url) {
                        MovieDetail(movie, favorites, onNav, onPlay, onToggleFavorite, more)
                    }
                }
                catalog.movies.isEmpty() -> EmptyNote(R.string.library_empty)
                query.isNotEmpty() && results.isEmpty() -> EmptyNote(R.string.search_none)
                query.isEmpty() -> GroupBrowser(names, counts, nav, onNav) { cats ->
                    val all = remember(cats, catalog) { catalog.channels(ContentType.MOVIE, cats) }
                    val items = sortedAsync(all, nav.sort, catalog::sorted)
                    val groups = remember(cats, names) { VariantTags.distinctGroupBadges(cats.map { names[it] }) }
                    MovieGrid(items, true, favorites, groups, nav, onNav)
                }
                else -> {
                    val sorted = sortedAsync(results, nav.sort, catalog::sorted)
                    val groups = remember(results) { VariantTags.distinctGroupBadges(results.map { it.group }) }
                    MovieGrid(sorted, false, favorites, groups, nav, onNav)
                }
            }
        }

        LibraryTab.SERIES -> {
            val names = remember(catalog) { catalog.series.map { it.name } }
            val counts = remember(catalog) { catalog.series.map { it.shows.size } }
            val group = nav.showGroup
            val title = nav.showTitle
            val show = remember(catalog, group, title) {
                if (title == null) null else catalog.findShow(group, title)
            }
            val episode = remember(show, nav.episodeUrl) {
                nav.episodeUrl?.let { url -> show?.episodes?.firstOrNull { it.url == url } }
            }
            val results by produceState(emptyList<Show>(), catalog, query) {
                value = if (query.isEmpty()) emptyList() else withContext(Dispatchers.IO) {
                    catalog.searchShows(query, SEARCH_LIMIT)
                }
            }
            when {
                show != null && episode != null -> EpisodeDetail(show, episode, onNav, onPlay)
                show != null -> ShowDetail(show, nav, favorites, onNav, onPlay, onToggleFavorite)
                catalog.series.isEmpty() -> EmptyNote(R.string.library_empty)
                query.isNotEmpty() && results.isEmpty() -> EmptyNote(R.string.search_none)
                query.isEmpty() -> GroupBrowser(names, counts, nav, onNav) { cats ->
                    val all = remember(cats, catalog) { catalog.shows(cats) }
                    val items = sortedAsync(all, nav.sort, catalog::sortedShows)
                    val groups = remember(cats, names) { VariantTags.distinctGroupBadges(cats.map { names[it] }) }
                    ShowGrid(items, true, favorites, groups, nav, onNav)
                }
                else -> {
                    val sorted = sortedAsync(results, nav.sort, catalog::sortedShows)
                    val groups = remember(results) { VariantTags.distinctGroupBadges(results.map { it.group }) }
                    ShowGrid(sorted, false, favorites, groups, nav, onNav)
                }
            }
        }

        LibraryTab.FAVORITES -> {
            // The choice of sports and teams to follow lives here, on the Favourites page (the page "Followed teams" of In evidenza shows their events).
            var choosingTeams by remember { mutableStateOf(false) }
            var cameBack by remember { mutableStateOf(false) }
            if (choosingTeams) {
                BackHandler { choosingTeams = false; cameBack = true }
                FollowScreen(SportPrefsStore.current, onDone = { choosingTeams = false; cameBack = true })
            } else {
                FavoritesView(
                    query, nav, favorites, onNav, onPlay, onToggleFavorite,
                    onTeams = if (catalog.live.isNotEmpty()) ({ choosingTeams = true }) else null,
                    focusTeams = cameBack,
                )
            }
        }
    }
}

@Composable
internal fun MovieGrid(
    items: List<Channel>,
    restorable: Boolean,
    favorites: Set<String>,
    groupBadges: Map<String, List<String>>,
    nav: LibraryNav,
    onNav: NavChange,
) {
    // Films marked unavailable are not shown; the grid fills once they are left out (a moment for a big group).
    // The grid itself (and the sort button in it) stays on screen meanwhile: taking it away for that moment threw the
    // cursor off "Ordina" to the first button on the screen after every click.
    val shown = withoutUnavailable(items)
    if (shown != null && shown.isEmpty()) {
        EmptyNote(R.string.library_empty)
        return
    }
    val items = shown ?: emptyList()
    // Copies of the same film: in a search all of them (at most a few hundred results), in a group the ones next to
    // each other (a group can hold tens of thousands of films, read page by page, so it is never scanned whole).
    val searchTwins = remember(items, restorable) {
        if (restorable) null else items.groupBy { twinKey(it) }
    }
    ItemGrid(items.size, nav, onNav) { i ->
        val item = items[i]
        val key = FavoriteKey.of(item)
        val tags = VariantTags.of(item.name)
        var badges = VariantTags.merge(tags.badges, groupBadges[item.group].orEmpty())
        val own = twinKey(item)
        val twins = searchTwins?.get(own)?.filter { it !== item }
            ?: listOfNotNull(items.getOrNull(i - 1), items.getOrNull(i + 1)).filter { twinKey(it) == own }
        if (twins.isNotEmpty()) {
            // What is left to tell them apart without asking anything: the file type and the group.
            val extension = fileType(item.url)
            if (extension != null && twins.any { fileType(it.url) != extension }) badges = badges + extension
            val group = item.group?.takeIf { it.isNotBlank() }
            if (group != null && twins.any { it.group != item.group }) badges = badges + shortLabel(group)
        }
        GridEntry(
            tags.title, item.logo, key in favorites, badges = badges,
            facts = { ask -> if (ask) ContentInfo.filmBadges(item.url) else ContentInfo.savedFilmBadges(item.url) },
            factsKey = item.url,
        ) {
            onNav {
                // From a search, Back must bring the search back (see LibraryNav.origin).
                val from = if (restorable) null else it.copy(itemIndex = i, resume = true, origin = null)
                it.copy(movieUrl = item.url, itemIndex = if (restorable) i else 0, resume = true, origin = from)
            }
        }
    }
}

@Composable
private fun ShowGrid(
    items: List<Show>,
    restorable: Boolean,
    favorites: Set<String>,
    groupBadges: Map<String, List<String>>,
    nav: LibraryNav,
    onNav: NavChange,
) {
    ItemGrid(items.size, nav, onNav) { i ->
        val item = items[i]
        val tags = VariantTags.of(item.title)
        val badges = VariantTags.merge(tags.badges, groupBadges[item.group].orEmpty())
        GridEntry(tags.title, item.logo, FavoriteKey.ofShow(item) in favorites, badges = badges) {
            onNav {
                val from = if (restorable) null else it.copy(itemIndex = i, resume = true, origin = null)
                it.copy(showTitle = item.title, showGroup = item.group, season = -1, itemIndex = if (restorable) i else 0, resume = true, origin = from)
            }
        }
    }
}

/**
 * [items] without the films marked unavailable, worked out off the main thread; null while that is being done.
 * The answer is used only for the very list and marks it was built from, so a grid never shows a stale count.
 */
@Composable
private fun withoutUnavailable(items: List<Channel>): List<Channel>? {
    val marked = LocalReachability.current.unavailable
    val built = remember { mutableStateOf<Triple<List<Channel>, Set<String>, List<Channel>>?>(null) }
    LaunchedEffect(items, marked) {
        if (marked.isNotEmpty()) {
            val shown = withContext(Dispatchers.IO) { WithoutMarked.of(items, marked, FavoriteKey::of) }
            built.value = Triple(items, marked, shown)
        }
    }
    if (marked.isEmpty()) return items
    return built.value?.takeIf { it.first === items && it.second === marked }?.third
}

/** Two entries with this same key are copies of one content: same title once the tags are set aside. */
private fun twinKey(channel: Channel): String = dev.red74.prismplayer.data.PanelJson.titleKey(VariantTags.of(channel.name).title)

/** "MKV", "MP4"... from the end of a film's address, or null. */
private fun fileType(url: String): String? {
    val path = url.substringBefore('?').substringAfterLast('/')
    val dot = path.lastIndexOf('.')
    if (dot < 0) return null
    return path.substring(dot + 1).uppercase().takeIf { it.length in 2..4 && it.all { c -> c.isLetterOrDigit() } }
}

/** A group name short enough for a poster badge. */
private fun shortLabel(text: String): String = if (text.length <= 14) text else text.take(13).trimEnd() + "…"

/** How long the cursor rests on a poster before its real quality is asked of the panel. */
private const val FACTS_DWELL_MS = 900L

/** The tags of a channel's group that its name (always shown whole) does not already carry. */
private fun groupOnlyBadges(name: String, group: List<String>?): List<String> {
    if (group.isNullOrEmpty()) return emptyList()
    val own = VariantTags.of(name).badges
    return group.filter { it !in own }
}

/** Index of the entry with [url] within [radius] rows of [hint], or -1: reads at most a few pages of a long list. */
private fun nearIndex(list: List<Channel>, url: String?, hint: Int, radius: Int = 256): Int {
    if (url == null || list.isEmpty()) return -1
    val center = hint.coerceIn(0, list.lastIndex)
    for (d in 0..radius) {
        if (center + d <= list.lastIndex && list[center + d].url == url) return center + d
        if (d > 0 && center - d >= 0 && list[center - d].url == url) return center - d
        if (center + d >= list.lastIndex && center - d <= 0) break
    }
    return -1
}

/** The ⊘ next to a content the provider could not deliver lately (see [dev.red74.prismplayer.data.Availability]). */
@Composable
private fun UnavailableSign(modifier: Modifier = Modifier, size: Int = 20) {
    PrismText(text = UNAVAILABLE_SIGN, size = size.sp, weight = FontWeight.Bold, color = PrismColors.Danger, modifier = modifier)
}

@Composable
private fun EmptyNote(text: Int) {
    PrismText(text = stringResource(text), size = 20.sp, color = PrismColors.TextSecondary)
}

// --- shared pieces ---------------------------------------------------------------------------------------

private class GroupRow(val label: String, val count: Int)

/**
 * The group levels of Live, Movies and Series on one page: main groups, sub-groups, then the contents. Each level
 * is a column; going down (OK) keeps the earlier columns on the left, smaller and dimmer, and Back goes up one
 * level at a time. The arrows stay inside the column that holds the cursor.
 */
@Composable
private fun GroupBrowser(
    names: List<String>,
    counts: List<Int>,
    nav: LibraryNav,
    onNav: NavChange,
    content: @Composable (cats: List<Int>) -> Unit,
) {
    val tree = remember(names, counts) { GroupTree.build(names, counts) }
    if (tree.isEmpty()) return
    val other = stringResource(R.string.category_other)
    val all = stringResource(R.string.group_all)
    val mainIndex = nav.category.coerceIn(0, tree.lastIndex)
    val main = tree[mainIndex]
    val level = when {
        nav.level <= 0 -> 0
        nav.level == 1 && main.hasSubLevel -> 1
        else -> 2
    }
    val subIndex = nav.sub.coerceIn(0, if (main.hasSubLevel) main.subs.size else 0)
    val cats = remember(main, subIndex) {
        if (!main.hasSubLevel || subIndex == 0) main.categories else listOf(main.subs[subIndex - 1].category)
    }
    val mainRows = remember(tree, counts, other) {
        tree.map { GroupRow(it.name.ifBlank { other }, it.categories.sumOf { c -> counts[c] }) }
    }
    val subRows = remember(main, counts, all) {
        if (!main.hasSubLevel) emptyList()
        else listOf(GroupRow(all, main.categories.sumOf { c -> counts[c] })) +
            main.subs.map { GroupRow(it.name.ifBlank { other }, counts[it.category]) }
    }
    // The order the groups are shown in (the sort button of each column); "All" always stays at the top.
    val mainOrder = remember(mainRows, nav.groupSort) { displayOrder(mainRows.map { it.label }, nav.groupSort) }
    val subOrder = remember(subRows, nav.subSort) {
        if (subRows.isEmpty()) IntArray(0)
        else intArrayOf(0) + displayOrder(subRows.drop(1).map { it.label }, nav.subSort).map { it + 1 }
    }
    // Once a sub-group is open its column is only as wide as its longest label and count ([S], Tutti 69...),
    // measured once per group, so the channel names get all the rest of the room.
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val subNeed = remember(subRows, measurer, density) { compactColumnWidth(subRows, measurer, density) }
    val mainNeed = remember(mainRows, measurer, density) { compactColumnWidth(mainRows, measurer, density) }
    // An adult group asks for the PIN first (when one is set); the pick waits here until it is right.
    var waiting by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun guarded(locked: Boolean, open: () -> Unit) { if (locked) waiting = open else open() }
    waiting?.let { open -> PinUnlockDialog(onOpen = { waiting = null; open() }, onDismiss = { waiting = null }) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val subFit = (subNeed / (maxWidth - 28.dp).coerceAtLeast(1.dp)).coerceIn(0.05f, 0.34f)
    val mainFit = (mainNeed / (maxWidth - 28.dp).coerceAtLeast(1.dp)).coerceIn(0.05f, 0.3f)
    val mainWeight by animateFloatAsState(
        targetValue = when (level) { 0 -> 1f; 1 -> 0.32f; else -> mainFit },
        animationSpec = tween(320), label = "mainWeight",
    )
    val subWeight by animateFloatAsState(
        targetValue = if (level == 1) 0.68f else subFit,
        animationSpec = tween(320), label = "subWeight",
    )
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        GroupColumn(
            rows = remember(mainRows, mainOrder) { mainOrder.map { mainRows[it] } },
            selected = mainOrder.indexOf(mainIndex),
            active = level == 0,
            sort = nav.groupSort,
            onSort = { mode -> onNav { it.copy(groupSort = mode) } },
            resume = nav.resume,
            onResumed = { onNav { it.copy(resume = false) } },
            modifier = Modifier.weight(mainWeight).fillMaxHeight(),
            compact = level >= 2,
            onLeft = null,
            onPick = { position ->
                val i = mainOrder[position]
                guarded(ParentalPin.locks(tree[i].name)) {
                    onNav {
                        it.copy(category = i, sub = 0, itemIndex = 0, level = if (tree[i].hasSubLevel) 1 else 2, resume = true)
                    }
                }
            },
        )
        if (level >= 1 && main.hasSubLevel) {
            GroupColumn(
                rows = remember(subRows, subOrder) { subOrder.map { subRows[it] } },
                selected = subOrder.indexOf(subIndex),
                active = level == 1,
                sort = nav.subSort,
                onSort = { mode -> onNav { it.copy(subSort = mode) } },
                resume = nav.resume,
                onResumed = { onNav { it.copy(resume = false) } },
                modifier = Modifier.weight(subWeight).fillMaxHeight(),
                compact = level >= 2,
                onLeft = { onNav { it.copy(level = 0, resume = true) } },
                onPick = { position ->
                    val sub = subOrder[position]
                    // "All" also shows the adult sub-groups, so it asks for the PIN as well.
                    val adult = if (sub == 0) main.subs.any { ParentalPin.locks(it.name) } else ParentalPin.locks(main.subs[sub - 1].name)
                    guarded(adult) { onNav { it.copy(sub = sub, itemIndex = 0, level = 2, resume = true) } }
                },
            )
        }
        if (level >= 2) {
            // Left from the left edge of the contents goes back up one level (the arrow never gets stuck).
            val up = GroupTree.levelUp(2, main.hasSubLevel)
            Box(
                Modifier
                    .weight(if (main.hasSubLevel) 0.8f - subFit else 0.73f)
                    .fillMaxHeight()
                    .onExitFocus(androidx.compose.ui.focus.FocusDirection.Left) {
                        onNav { it.copy(level = up, resume = true) }
                    },
            ) { content(cats) }
        }
    }
    }
}

/** Text sizes of the sub-group column while a sub-group is open (it shrinks to fit them). */
/**
 * The width a group column needs once it is compact: its longest label and count (measured on the first 200 rows),
 * plus compact padding (2 x 8), the gap before the count (6) and a little room for the focus zoom, at most 240 dp.
 */
private fun compactColumnWidth(rows: List<GroupRow>, measurer: androidx.compose.ui.text.TextMeasurer, density: androidx.compose.ui.unit.Density): androidx.compose.ui.unit.Dp {
    if (rows.isEmpty()) return 0.dp
    return with(density) {
        val labelStyle = TextStyle(fontSize = COMPACT_LABEL_SP.sp, fontWeight = FontWeight.SemiBold, fontFamily = PrismFont)
        val countStyle = TextStyle(fontSize = COMPACT_COUNT_SP.sp, fontFamily = PrismFont)
        val widest = rows.take(200).maxOf { row ->
            measurer.measure(row.label, labelStyle, maxLines = 1).size.width +
                measurer.measure(row.count.toString(), countStyle, maxLines = 1).size.width
        }
        (widest.toDp() + 44.dp).coerceAtMost(240.dp)
    }
}

private const val COMPACT_LABEL_SP = 15
private const val COMPACT_COUNT_SP = 12

@Composable
private fun GroupColumn(
    rows: List<GroupRow>,
    selected: Int,
    active: Boolean,
    resume: Boolean,
    onResumed: () -> Unit,
    modifier: Modifier,
    onLeft: (() -> Unit)?,
    onPick: (Int) -> Unit,
    compact: Boolean = false,
    sort: SortMode? = null,
    onSort: (SortMode) -> Unit = {},
) {
    val focus = remember { FocusRequester() }
    var focusedIndex by remember { mutableIntStateOf(selected) }
    val current = selected.coerceIn(0, (rows.size - 1).coerceAtLeast(0))
    val state = rememberLazyListState(initialFirstVisibleItemIndex = current)
    LaunchedEffect(resume, active) {
        if (resume && active) {
            withFrameNanos { }
            runCatching { focus.requestFocus() }
            onResumed()
        }
    }
    // The sort button sits above the groups while the column is the one in use (the same one as above the contents).
    // Right opens the highlighted group (like OK); Left goes back up a level.
    Column(modifier.depthFocus().confineFocus(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    if (sort != null && active && !compact) SortButton(sort) { mode -> onSort(mode) }
    LazyColumn(
        Modifier
            .weight(1f)
            .fillMaxWidth()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionRight -> { UiSounds.play(UiSounds.Kind.FORWARD); onPick(focusedIndex); true }
                    Key.DirectionLeft -> if (onLeft != null) { UiSounds.play(UiSounds.Kind.BACK); onLeft(); true } else false
                    else -> false
                }
            },
        state = state,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(rows) { index, row ->
            GlassSurface(
                onClick = {
                    UiSounds.play(UiSounds.Kind.FORWARD)
                    onPick(index)
                },
                tint = if (index == current) PrismColors.Accent else null,
                focusRequester = if (index == current) focus else null,
                modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.hasFocus) focusedIndex = index },
                contentPadding = if (compact) PaddingValues(horizontal = 8.dp, vertical = 10.dp) else PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    PrismText(
                        text = row.label,
                        size = if (compact) COMPACT_LABEL_SP.sp else 17.sp,
                        weight = FontWeight.SemiBold,
                        maxLines = 2,
                        modifier = Modifier.weight(1f),
                    )
                    PrismText(
                        text = row.count.toString(),
                        size = if (compact) COMPACT_COUNT_SP.sp else 14.sp,
                        color = PrismColors.TextSecondary,
                        modifier = Modifier.padding(start = if (compact) 6.dp else 8.dp),
                    )
                }
            }
        }
    }
    }
}

/** The orderings offered by [SortBar], in the order the button cycles through them. */
private val SORT_OPTIONS = listOf(
    SortMode.STANDARD to R.string.sort_standard,
    SortMode.AZ to R.string.sort_az,
    SortMode.ZA to R.string.sort_za,
    SortMode.RECENT to R.string.sort_recent,
)

/**
 * The ordering of the final list: standard (as the list declares), A-Z, Z-A, latest added first.
 *
 * One button that says the current order in words ("Ordina: Standard") and, underneath, which order the next OK
 * gives. Every OK moves to the next order, round and round. The button never leaves the screen, so the cursor stays
 * on it; the user moves away with the arrows.
 */
@Composable
private fun SortBar(nav: LibraryNav, onNav: NavChange, sortFocus: FocusRequester) {
    SortButton(nav.sort, sortFocus) { mode -> onNav { it.copy(sort = mode, itemIndex = 0) } }
}

/** The sort button itself, shared by the contents, the group columns and Favourites. */
@Composable
private fun SortButton(current: SortMode, focusRequester: FocusRequester? = null, onChange: (SortMode) -> Unit) {
    val index = SORT_OPTIONS.indexOfFirst { it.first == current }.coerceAtLeast(0)
    val next = SORT_OPTIONS[(index + 1) % SORT_OPTIONS.size]
    GlassButton(
        text = stringResource(R.string.sort_button, stringResource(SORT_OPTIONS[index].second)),
        subtitle = stringResource(R.string.sort_next, stringResource(next.second)),
        onClick = { onChange(next.first) },
        focusRequester = focusRequester,
    )
}

/**
 * Back from the channels or contents puts the cursor on the sort button above them (the first Back step); a second
 * Back is then handled by the screen as usual. Only active while the cursor is inside the list.
 */
@Composable
internal fun SortBackHandler(sortFocus: FocusRequester, listFocused: Boolean) {
    BackHandler(enabled = listFocused) {
        UiSounds.play(UiSounds.Kind.BACK)
        runCatching { sortFocus.requestFocus() }
    }
}

@Composable
private fun rememberNowMs(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis()
        }
    }
    return now
}

@Composable
private fun clock(ms: Long): String {
    val context = LocalContext.current
    return remember(ms) { DateFormat.getTimeFormat(context).format(Date(ms)) }
}

// --- Live ------------------------------------------------------------------------------------------------

@Composable
private fun LiveView(
    list: List<Channel>,
    restorable: Boolean,
    nav: LibraryNav,
    epg: EpgData,
    favorites: Set<String>,
    groupBadges: Map<String, List<String>>,
    onNav: NavChange,
    onPlay: (List<Channel>, Int, Boolean) -> Unit,
    onToggleFavorite: (String) -> Unit,
) {
    // The channel watched last (also after zapping in the player) wins over the remembered row. It is looked for
    // only near that row: the list may be read from the database page by page and must never be scanned whole.
    val playedIndex = remember(list, nav.played, nav.itemIndex) { nearIndex(list, nav.played, nav.itemIndex) }
    val target = (if (playedIndex >= 0) playedIndex else nav.itemIndex).coerceIn(0, (list.size - 1).coerceAtLeast(0))
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = target)
    val sortAtStart = remember { nav.sort }
    LaunchedEffect(nav.sort) { if (nav.sort != sortAtStart) listState.scrollToItem(0) }
    val nowMs = rememberNowMs()
    var preview by remember(list) { mutableStateOf<Channel?>(null) }
    var fullscreen by remember { mutableStateOf(false) }
    // Back up from the channels to the sort button and down again lands on the channel it left.
    val rowMemory = remember(listState, nav.tab, nav.category, nav.sub) { ReturnFocus(visible = { id -> listState.layoutInfo.visibleItemsInfo.any { it.index == id } }) }
    val rowFocus = rowMemory.requester(target)
    val sortFocus = remember { FocusRequester() }
    var listFocused by remember { mutableStateOf(false) }
    SortBackHandler(sortFocus, listFocused)
    val unavailable = LocalReachability.current.unavailable
    val organize = LocalOrganize.current

    LaunchedEffect(nav.resume) {
        if (nav.resume) {
            if (listState.firstVisibleItemIndex > target || listState.layoutInfo.visibleItemsInfo.none { it.index == target }) {
                listState.scrollToItem(target)
            }
            rowFocus.requestWhenReady()
            onNav { it.copy(resume = false) }
        }
    }

    // The programme guide (channels down, time across) replaces the list and the preview until Back.
    var guide by remember { mutableStateOf(false) }
    val guideFocus = remember { FocusRequester() }
    val guideEntry = remember { FocusRequester() }
    val toggleReminder = rememberReminderToggle()
    BackHandler(enabled = guide) {
        UiSounds.play(UiSounds.Kind.BACK)
        guide = false
    }
    var guideWasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(guide) {
        if (guide) {
            guideWasOpen = true
            guideEntry.requestWhenReady()
        } else if (guideWasOpen) {
            guideWasOpen = false
            guideFocus.requestWhenReady()
        }
    }
    if (guide) {
        GuideGrid(
            channels = list,
            epg = epg,
            onPlay = { index ->
                fullscreen = true
                onNav { it.copy(itemIndex = if (restorable) index else 0, resume = restorable) }
                onPlay(list, index, restorable)
            },
            onReminder = { channel, programme -> toggleReminder(reminderFor(programme.title, programme.startMs, channel)) },
            firstFocus = guideEntry,
        )
        return
    }
    Row(Modifier.fillMaxSize().confineFocus(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(0.58f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.returnSection(androidx.compose.ui.focus.FocusDirection.Down to rowMemory)) { SortBar(nav, onNav, sortFocus) }
        if (!epg.isEmpty) GlassButton(text = stringResource(R.string.guide_button), onClick = { guide = true }, focusRequester = guideFocus)
        }
        LazyColumn(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .onFocusChanged { listFocused = it.hasFocus }
                .returnSection(),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(list, key = { index, _ -> index }) { index, channel ->
                ChannelRow(
                    channel = channel,
                    badges = groupOnlyBadges(channel.name, groupBadges[channel.group]),
                    nowNext = epg.nowNext(channel, nowMs),
                    nowMs = nowMs,
                    isFavorite = FavoriteKey.of(channel) in favorites,
                    unavailable = FavoriteKey.of(channel) in unavailable,
                    onToggleFavorite = { onToggleFavorite(FavoriteKey.of(channel)) },
                    onOrganize = organize?.let { open ->
                        {
                            // The list is left for a moment: it comes back at this channel.
                            onNav { it.copy(itemIndex = if (restorable) index else 0, played = channel.url) }
                            open(channel)
                        }
                    },
                    focusModifier = Modifier.returnItem(rowMemory, index),
                    onFocused = { preview = channel },
                    onClick = {
                        fullscreen = true
                        onNav { it.copy(itemIndex = if (restorable) index else 0, resume = restorable) }
                        onPlay(list, index, restorable)
                    },
                )
            }
        }
        }
        PreviewPane(
            channel = preview,
            nowNext = preview?.let { epg.nowNext(it, nowMs) },
            hasGuide = !epg.isEmpty,
            active = !fullscreen,
            modifier = Modifier
                .weight(0.42f)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun ChannelRow(
    channel: Channel,
    badges: List<String>,
    nowNext: NowNext,
    nowMs: Long,
    isFavorite: Boolean,
    unavailable: Boolean,
    onToggleFavorite: () -> Unit,
    onOrganize: (() -> Unit)?,
    focusModifier: Modifier,
    onFocused: () -> Unit,
    onClick: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
    GlassSurface(
        onClick = onClick,
        onFocused = onFocused,
        modifier = Modifier.weight(1f).then(focusModifier),
        focusScale = 1.02f,
    ) {
        Row(
            Modifier.fillMaxWidth().alpha(if (unavailable) UNAVAILABLE_ALPHA else 1f),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Poster(channel.logo, Modifier.size(56.dp), fit = true)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (unavailable) UnavailableSign()
                    PrismText(
                        text = channel.name,
                        modifier = Modifier.weight(1f, fill = false),
                        size = 20.sp,
                        weight = FontWeight.SemiBold,
                        maxLines = 2,
                    )
                    Badges(badges)
                }
                // The programme title is shown in full under the preview: the row keeps only the progress bar.
                nowNext.now?.let {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.15f)),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(nowNext.progress(nowMs))
                                .fillMaxHeight()
                                .background(PrismColors.Accent),
                        )
                    }
                }
            }
        }
    }
    StarButton(isFavorite, onToggleFavorite)
    if (onOrganize != null) MoreButton(onOrganize)
    }
}

@Composable
private fun PreviewPane(
    channel: Channel?,
    nowNext: NowNext?,
    hasGuide: Boolean,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    GlassPanel(modifier, cornerRadius = 22.dp) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PreviewPlayer(channel, active, Modifier.fillMaxWidth())
            if (channel != null) {
                PrismText(text = channel.name, size = 22.sp, weight = FontWeight.Bold, maxLines = 1)
                if (FavoriteKey.of(channel) in LocalReachability.current.unavailable) {
                    PrismText(text = stringResource(R.string.unavailable_note), size = 15.sp, color = PrismColors.Danger, maxLines = 2)
                }
                channel.group?.takeIf { it.isNotBlank() }?.let {
                    PrismText(text = it, size = 15.sp, color = PrismColors.Accent, maxLines = 1)
                }
                val now = nowNext?.now
                val next = nowNext?.next
                if (now != null) {
                    PrismText(
                        text = stringResource(R.string.now_label) + " " + clock(now.startMs) + "-" + clock(now.endMs),
                        size = 15.sp,
                        color = PrismColors.TextSecondary,
                    )
                    PrismText(text = now.title, size = 18.sp, weight = FontWeight.SemiBold, maxLines = 2)
                    now.description?.let {
                        PrismText(text = it, size = 15.sp, color = PrismColors.TextSecondary, maxLines = 3)
                    }
                } else if (!hasGuide || next == null) {
                    PrismText(text = stringResource(R.string.no_guide), size = 15.sp, color = PrismColors.TextSecondary)
                }
                if (next != null) {
                    PrismText(
                        text = stringResource(R.string.next_label) + " " + clock(next.startMs) + "  " + next.title,
                        size = 15.sp,
                        color = PrismColors.TextSecondary,
                        maxLines = 1,
                    )
                }
                PrismText(text = stringResource(R.string.preview_hint), size = 14.sp, color = PrismColors.TextSecondary)
            }
        }
    }
}

/** The channel preview inside the large card of In evidenza: the same player, same single connection. */
@Composable
internal fun HeroPreview(channel: Channel, active: Boolean, modifier: Modifier = Modifier) {
    // The player (and its connection) exists only while the preview plays; until then the channel's logo holds the place.
    if (active) {
        PreviewPlayer(channel, true, modifier, startDelayMs = 0L)
    } else {
        Box(
            modifier
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center,
        ) {
            Poster(channel.logo, Modifier.size(72.dp), fit = true)
        }
    }
}

/**
 * Small live preview. It starts shortly after the cursor settles on a channel, so zapping through the list does
 * not open a stream per row, and it is stopped before the full-screen player opens (panels often allow a single
 * connection per account).
 *
 * When the cursor leaves a channel its preview stops at once: the stick does not decode a stream nobody is looking
 * at while the list scrolls, and the old connection is fully closed during the wait, well before the next channel
 * connects. Until the first picture arrives the channel's logo is shown instead of a black or frozen frame.
 */
@Composable
private fun PreviewPlayer(
    channel: Channel?,
    active: Boolean,
    modifier: Modifier = Modifier,
    /** No sound: the audio is not even opened, so the picture comes sooner and the stick does less. */
    silent: Boolean = false,
    /** Waiting time before connecting; null is the usual one (the caller may have waited already). */
    startDelayMs: Long? = null,
    /** A film page's moving background: fills its box (no 16:9 frame, no rounded corners), crops to fill, shows nothing while loading or on error. */
    backdrop: Boolean = false,
) {
    val context = LocalContext.current
    val exo = remember { createPlayer(context, preview = true, silent = silent) }
    val hold = remember { StreamHold() }
    var failed by remember { mutableStateOf(false) }
    /** True once the current channel has shown its first picture. */
    var showing by remember { mutableStateOf(false) }
    val reachability = LocalReachability.current
    val currentChannel by androidx.compose.runtime.rememberUpdatedState(channel)
    val onWorked by androidx.compose.runtime.rememberUpdatedState(reachability.onPreviewWorked)
    /** The first preview after entering waits longer: the full-screen player's connection may still be counted. */
    var firstStart by remember { mutableStateOf(true) }

    DisposableEffect(exo) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                failed = true
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) currentChannel?.let(onWorked)
            }

            override fun onRenderedFirstFrame() {
                showing = true
            }
        }
        exo.addListener(listener)
        PreviewPlayers.register(exo, hold)
        onDispose {
            PreviewPlayers.unregister(exo)
            exo.removeListener(listener)
            exo.release()
            hold.release()
        }
    }
    /** False while the app is in the background (Home key, standby): the preview's connection is closed then. */
    var inFront by remember { mutableStateOf(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { inFront = false }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { inFront = true }

    LaunchedEffect(channel?.url, active, inFront) {
        failed = false
        showing = false
        // The previous channel stops right away (its line stays held, so no list or guide request slips in).
        exo.stop()
        exo.clearMediaItems()
        if (channel == null || !active || !inFront) {
            hold.release()
            return@LaunchedEffect
        }
        delay(startDelayMs ?: if (firstStart) PREVIEW_DELAY_MS * 2 else PREVIEW_DELAY_MS)
        firstStart = false
        // Any list, guide or plot request still talking to the panel is closed before the preview connects.
        hold.acquire()
        // The previous stream's connection must be really closed before this one opens.
        dev.red74.prismplayer.player.StreamConnections.awaitNone()
        ProviderHosts.noteUrl(channel.url)
        exo.setPlaybackSpeed(1f)
        exo.setMediaItem(previewItem(channel.url))
        exo.prepare()
        exo.playWhenReady = true
    }

    Box(
        if (backdrop) modifier else modifier.aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp)).background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            // A backdrop stays invisible until its first picture: the page's own background shows meanwhile.
            modifier = Modifier.fillMaxSize().alpha(if (backdrop && !showing) 0f else 1f),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    isFocusable = false
                    isFocusableInTouchMode = false
                    descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    resizeMode = if (backdrop) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(if (backdrop) android.graphics.Color.TRANSPARENT else Color.Black.toArgb())
                    setPlayer(exo)
                }
            },
        )
        if (!backdrop && channel != null && !showing && !failed) {
            Poster(channel.logo, Modifier.size(72.dp), fit = true)
        }
        if (failed && !backdrop) {
            PrismText(text = stringResource(R.string.preview_failed), size = 15.sp, color = PrismColors.TextSecondary)
        }
    }
}

// --- posters (movies, series) ------------------------------------------------------------------------------

private class GridEntry(
    val title: String,
    val logo: String?,
    val favorite: Boolean,
    /** Language and quality tags (see [VariantTags]), drawn on the poster; the [title] no longer carries them. */
    val badges: List<String> = emptyList(),
    /**
     * What the panel measured on the file (resolution, audio language), for films: `false` reads only what is
     * saved, `true` asks the panel if needed. Asked when the cursor rests on the poster for a moment.
     */
    val facts: (suspend (ask: Boolean) -> List<String>)? = null,
    val factsKey: String? = null,
    val onClick: () -> Unit,
)

@Composable
private fun ItemGrid(
    total: Int,
    nav: LibraryNav,
    onNav: NavChange,
    entry: (Int) -> GridEntry,
) {
    val gridState = rememberLazyGridState(initialFirstVisibleItemIndex = nav.itemIndex.coerceIn(0, (total - 1).coerceAtLeast(0)))
    val target = nav.itemIndex.coerceIn(0, (total - 1).coerceAtLeast(0))
    // Back up from the posters to the sort button and down again lands on the poster it left.
    val itemMemory = remember(gridState, nav.tab, nav.category, nav.sub) { ReturnFocus(visible = { id -> gridState.layoutInfo.visibleItemsInfo.any { it.index == id } }) }
    val itemFocus = itemMemory.requester(target)
    val sortFocus = remember { FocusRequester() }
    var listFocused by remember { mutableStateOf(false) }
    SortBackHandler(sortFocus, listFocused)
    val sortAtStart = remember { nav.sort }
    LaunchedEffect(nav.sort) { if (nav.sort != sortAtStart) gridState.scrollToItem(0) }
    var focusedIndex by remember { mutableIntStateOf(-1) }

    LaunchedEffect(nav.resume) {
        if (nav.resume) {
            withFrameNanos { }
            runCatching { itemFocus.requestFocus() }
            onNav { it.copy(resume = false) }
        }
    }

    Column(Modifier.fillMaxSize().depthFocus().confineFocus(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.returnSection(androidx.compose.ui.focus.FocusDirection.Down to itemMemory)) { SortBar(nav, onNav, sortFocus) }
        LazyVerticalGrid(
            // The "New films/series" card (poster beside the name): whole cards only, the name always read on two lines.
            columns = GridCells.Adaptive(ContentCardWidth),
            state = gridState,
            modifier = Modifier.weight(1f).fillMaxWidth().onFocusChanged { listFocused = it.hasFocus }.returnSection(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
        ) {
            items(total, key = { it }) { index ->
                val item = entry(index)
                var measured by remember(item.factsKey) { mutableStateOf(emptyList<String>()) }
                val facts = item.facts
                if (facts != null) {
                    LaunchedEffect(item.factsKey) { measured = facts(false) }
                    // Only the card that gains or loses the cursor recomposes, not the whole grid.
                    val focused by remember(index) { derivedStateOf { focusedIndex == index } }
                    if (focused && measured.isEmpty()) {
                        LaunchedEffect(item.factsKey) {
                            delay(FACTS_DWELL_MS)
                            measured = facts(true)
                        }
                    }
                }
                val badges = if (measured.isEmpty()) item.badges else VariantTags.withFacts(measured, item.badges)
                ContentRowCard(
                    logo = item.logo,
                    title = item.title,
                    modifier = Modifier.returnItem(itemMemory, index),
                    favorite = item.favorite,
                    badges = badges,
                    onFocused = { focusedIndex = index },
                    onClick = item.onClick,
                )
            }
        }
    }
}

@Composable
internal fun MovieDetail(
    movie: Channel,
    favorites: Set<String>,
    onNav: NavChange,
    onPlay: (List<Channel>, Int, Boolean) -> Unit,
    onToggleFavorite: (String) -> Unit,
    more: List<Channel> = emptyList(),
) {
    val playFocus = remember { FocusRequester() }
    RequestFocusOnEnter(playFocus)
    val key = FavoriteKey.of(movie)
    // True from the moment Play is pressed: the preview lets go of the line before the full-screen player opens.
    var starting by remember { mutableStateOf(false) }
    val tags = remember(movie.name) { VariantTags.of(movie.name) }
    // One panel answer gives both the plot and what the file really is (resolution, audio language).
    val info by produceState<Pair<Boolean, dev.red74.prismplayer.data.FilmInfo?>>(false to null, movie.url) {
        value = true to ContentInfo.film(movie.url)
    }
    Box(Modifier.fillMaxSize()) {
    AmbientBackdrop(movie.logo)
    Row(Modifier.fillMaxSize().confineFocus(), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
        Poster(movie.logo, Modifier.width(240.dp).aspectRatio(2f / 3f).expandsIn())
        Box(Modifier.weight(1f).fillMaxHeight()) {
        VodBackdrop(movie, stopped = starting, Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            PrismText(text = tags.title, size = titleSp(tags.title).sp, weight = FontWeight.Bold, maxLines = 2)
            info.second?.meta?.takeIf { it.isNotEmpty() }?.let {
                PrismText(text = it.joinToString("  ·  "), size = 20.sp, color = PrismColors.TextSecondary, maxLines = 1)
            }
            Badges(VariantTags.withFacts(info.second?.badges.orEmpty(), tags.badges), max = 7)
            movie.group?.takeIf { it.isNotBlank() }?.let {
                PrismText(text = it, size = 18.sp, color = PrismColors.Accent, maxLines = 1)
            }
            if (key in LocalReachability.current.unavailable) {
                PrismText(text = stringResource(R.string.unavailable_note), size = 16.sp, color = PrismColors.Danger, maxLines = 2)
            }
            val point = remember(movie.url, WatchProgress.version) { WatchProgress.get(movie.url) }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassButton(
                    text = point?.let { stringResource(R.string.action_resume, formatTime(WatchProgress.resumeFrom(it))) }
                        ?: stringResource(R.string.action_play),
                    onClick = {
                        starting = true
                        onNav { it.copy(resume = false) }
                        onPlay(listOf(movie), 0, false)
                    },
                    focusRequester = playFocus,
                    emphasized = true,
                )
                if (point != null) {
                    GlassButton(
                        text = stringResource(R.string.action_from_start),
                        onClick = {
                            starting = true
                            WatchProgress.clear(movie.url)
                            onNav { it.copy(resume = false) }
                            onPlay(listOf(movie), 0, false)
                        },
                    )
                }
                StarButton(key in favorites, { onToggleFavorite(key) })
            }
            point?.let { ProgressLine(it.fraction, Modifier.width(320.dp)) }
            PlotText(info.first, info.second?.plot, maxLines = 5, modifier = Modifier.fillMaxWidth(0.7f))
            if (more.isNotEmpty()) MoreLikeThis(more, onNav)
        }
        }
    }
    }
}

/** At most [MORE_SHOWN] other films of the movie's group, without the movie itself or a copy of it. */
internal fun sameGroupFilms(catalog: Catalog, movie: Channel): List<Channel> {
    val group = catalog.movies.indexOfFirst { it.name == movie.group }
    if (group < 0) return emptyList()
    val own = twinKey(movie)
    val out = ArrayList<Channel>()
    // Only the first rows of the group are read (a group can hold tens of thousands of films).
    for (candidate in catalog.channels(ContentType.MOVIE, listOf(group)).asSequence().take(MORE_SCAN)) {
        if (candidate.url == movie.url || twinKey(candidate) == own) continue
        if (out.none { twinKey(it) == twinKey(candidate) }) out += candidate
        if (out.size == MORE_SHOWN) break
    }
    return out
}

private const val MORE_SHOWN = 8
private const val MORE_SCAN = 80

/** A row of posters under the plot: more films of the same group. OK opens that film's page. */
@Composable
private fun MoreLikeThis(films: List<Channel>, onNav: NavChange) {
    PrismText(text = stringResource(R.string.more_like_this), size = 20.sp, weight = FontWeight.SemiBold)
    // The same card as "New films/series": a poster beside its name, so the title is read whole on two lines. The cards
    // are sized to fill the row by a whole number, so none is ever cut off at the right edge.
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 14.dp
        val avail = maxWidth - 8.dp
        val n = (((avail + gap) / (ContentCardWidth + gap)).toInt()).coerceAtLeast(1)
        val cardW = (avail - gap * (n - 1)) / n
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(gap),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
        ) {
            items(films, key = { it.url }) { film ->
                ContentRowCard(
                    logo = film.logo,
                    title = VariantTags.of(film.name).title,
                    modifier = Modifier.width(cardW),
                    compact = true,
                    onClick = { onNav { it.copy(movieUrl = film.url, resume = true) } },
                )
            }
        }
    }
}

/** Target width of a content card ("New films/series" type): a poster beside the title. */
internal val ContentCardWidth = 240.dp
private val ContentCardHeight = 138.dp
/** A slimmer card for the "Similar films" row on a film or episode page, so the moving backdrop behind it stays visible. */
private val ContentCardHeightCompact = 92.dp

/**
 * A content card in the "New films/series" style: the poster on the left, the name beside it on up to two lines so it
 * is always read whole. Shared by the film "Similar films" row and the on-demand Film and Series grids.
 * [compact] makes it a single slim row for the "Similar films" strip, so it does not cover the page's moving backdrop.
 */
@Composable
internal fun ContentRowCard(
    logo: String?,
    title: String,
    modifier: Modifier = Modifier,
    favorite: Boolean = false,
    badges: List<String> = emptyList(),
    subtitle: String? = null,
    compact: Boolean = false,
    onFocused: () -> Unit = {},
    onClick: () -> Unit,
) {
    GlassSurface(
        onClick = onClick,
        modifier = modifier.height(if (compact) ContentCardHeightCompact else ContentCardHeight),
        onFocused = onFocused,
        tint = if (favorite) PrismColors.Favorite else null,
        focusScale = 1.04f,
        glass = false,
    ) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Poster(logo, Modifier.width(if (compact) 52.dp else 72.dp).height(if (compact) 76.dp else 104.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)) {
                PrismText(text = title, size = if (compact) 15.sp else 17.sp, weight = FontWeight.SemiBold, maxLines = 2)
                if (badges.isNotEmpty()) Badges(badges, compact = true, max = 4)
                subtitle?.let { PrismText(text = it, size = 14.sp, color = PrismColors.TextSecondary, maxLines = 1) }
            }
        }
    }
}

/** How long a film or episode page is open before its preview starts. */
internal const val VOD_PREVIEW_DELAY_MS = 3_000L

/**
 * The moving background of a film or episode page (the area right of the poster): a few seconds after the page opens
 * the title's own preview plays behind the text, with sound, same single connection as every preview. A dark veil
 * from the left and from the bottom keeps the text readable. Nothing starts for a title marked unavailable, nor once
 * Play was pressed ([stopped]).
 */
@Composable
private fun VodBackdrop(channel: Channel, stopped: Boolean, modifier: Modifier = Modifier) {
    val blocked = FavoriteKey.of(channel) in LocalReachability.current.unavailable
    var on by remember(channel.url) { mutableStateOf(false) }
    LaunchedEffect(channel.url) {
        delay(VOD_PREVIEW_DELAY_MS)
        on = true
    }
    Box(modifier.clip(RoundedCornerShape(18.dp)).testTag("vodPreview")) {
        if (on && !stopped && !blocked) PreviewPlayer(channel, true, Modifier.fillMaxSize(), startDelayMs = 0L, backdrop = true)
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.88f), 0.55f to Color.Black.copy(alpha = 0.55f), 1f to Color.Black.copy(alpha = 0.15f)),
            ),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.7f)),
            ),
        )
    }
}

/** Size of a film or episode title: shorter titles are larger, and the longest still fit two lines. */
internal fun titleSp(text: String): Int = when {
    text.length <= 22 -> 40
    text.length <= 40 -> 34
    else -> 28
}

/** A thin bar with how much of a film or episode has been watched. */
@Composable
internal fun ProgressLine(fraction: Float, modifier: Modifier = Modifier) {
    Box(modifier.height(4.dp).clip(RoundedCornerShape(2.dp)).background(PrismColors.TextSecondary.copy(alpha = 0.3f))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).background(PrismColors.Accent))
    }
}

/** The plot under the title or the play button: asked of the panel when the page opens, or a "missing" note. */
@Composable
private fun Description(key: Any, maxLines: Int, load: suspend () -> String?) {
    val state by produceState<Pair<Boolean, String?>>(false to null, key) { value = true to load() }
    PlotText(state.first, state.second, maxLines)
}

/** The plot, or a "loading" or "missing" note while [loaded] is false or the panel had none. */
@Composable
private fun PlotText(loaded: Boolean, text: String?, maxLines: Int, modifier: Modifier = Modifier) {
    when {
        text != null -> PrismText(text = text, size = 18.sp, maxLines = maxLines, modifier = modifier)
        loaded -> PrismText(text = stringResource(R.string.description_missing), size = 17.sp, color = PrismColors.TextSecondary, maxLines = 1)
        else -> PrismText(text = stringResource(R.string.description_loading), size = 17.sp, color = PrismColors.TextSecondary, maxLines = 1)
    }
}

/** One episode, laid out like a film: resume or play, play from the start, and what the panel says about it. */
@Composable
private fun EpisodeDetail(
    show: Show,
    episode: Channel,
    onNav: NavChange,
    onPlay: (List<Channel>, Int, Boolean) -> Unit,
) {
    val playFocus = remember { FocusRequester() }
    RequestFocusOnEnter(playFocus, key = episode.url)
    val episodes = remember(show, episode.season) { show.episodesOf(episode.season) }
    val start = episodes.indexOfFirst { it.url == episode.url }.coerceAtLeast(0)
    var starting by remember { mutableStateOf(false) }
    val play = {
        starting = true
        onNav { it.copy(resume = false) }
        onPlay(episodes, start, false)
    }
    val info by produceState<Pair<Boolean, EpisodeInfo?>>(false to null, episode.url) {
        value = true to ContentInfo.episodeInfo(episode.url, show.title)
    }
    Row(Modifier.fillMaxSize().confineFocus(), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
        Poster(episode.logo ?: show.logo, Modifier.width(240.dp).aspectRatio(2f / 3f).expandsIn())
        Box(Modifier.weight(1f).fillMaxHeight()) {
        VodBackdrop(episode, stopped = starting, Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val showTitle = VariantTags.of(show.title).title
            PrismText(text = showTitle, size = titleSp(showTitle).sp, weight = FontWeight.Bold, maxLines = 2)
            val where = listOfNotNull(
                episode.season.takeIf { it > 0 }?.let { stringResource(R.string.season_n, it) },
                episode.episode.takeIf { it > 0 }?.let { stringResource(R.string.episode_n, it) },
            ).joinToString(" · ")
            if (where.isNotEmpty()) PrismText(text = where, size = 18.sp, color = PrismColors.Accent, maxLines = 1)
            PrismText(text = VariantTags.of(episode.name).title, size = 20.sp, maxLines = 2)
            val nameTags = remember(episode.name, show.title) { VariantTags.merge(VariantTags.of(show.title).badges, VariantTags.of(episode.name).badges) }
            Badges(VariantTags.withFacts(info.second?.badges.orEmpty(), nameTags), max = 7)
            val facts = listOfNotNull(info.second?.duration, info.second?.released).joinToString(" · ")
            if (facts.isNotEmpty()) PrismText(text = facts, size = 16.sp, color = PrismColors.TextSecondary, maxLines = 1)
            if (FavoriteKey.of(episode) in LocalReachability.current.unavailable) {
                PrismText(text = stringResource(R.string.unavailable_note), size = 16.sp, color = PrismColors.Danger, maxLines = 2)
            }
            val point = remember(episode.url, WatchProgress.version) { WatchProgress.get(episode.url) }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassButton(
                    text = point?.let { stringResource(R.string.action_resume, formatTime(WatchProgress.resumeFrom(it))) }
                        ?: stringResource(R.string.action_play),
                    onClick = play,
                    focusRequester = playFocus,
                    emphasized = true,
                )
                if (point != null) {
                    GlassButton(
                        text = stringResource(R.string.action_from_start),
                        onClick = {
                            WatchProgress.clear(episode.url)
                            play()
                        },
                    )
                }
            }
            point?.let { ProgressLine(it.fraction, Modifier.width(320.dp)) }
            PlotText(info.first, info.second?.plot, maxLines = 5, modifier = Modifier.fillMaxWidth(0.7f))
        }
        }
    }
}

@Composable
private fun ShowDetail(
    show: Show,
    nav: LibraryNav,
    favorites: Set<String>,
    onNav: NavChange,
    onPlay: (List<Channel>, Int, Boolean) -> Unit,
    onToggleFavorite: (String) -> Unit,
) {
    val seasons = show.seasons.ifEmpty { listOf(0) }
    val season = if (nav.season in seasons) nav.season else seasons.first()
    val marked = LocalReachability.current.unavailable
    // Episodes marked unavailable are not listed.
    val episodes = remember(show, season, marked) { WithoutMarked.of(show.episodesOf(season), marked, FavoriteKey::of) }
    // The cursor comes back to the season it left (and to the episode it left) when it moves between the two rows.
    val seasonMemory = remember { ReturnFocus(initial = seasons.indexOf(season)) }
    val episodeMemory = remember(show, season) { ReturnFocus() }
    // Coming back from an episode puts the cursor on it (the next one, if the player went on by itself).
    val playedIndex = remember(episodes, nav.played) { nav.played?.let { url -> episodes.indexOfFirst { it.url == url } } ?: -1 }
    val episodeTarget = playedIndex.coerceAtLeast(0)
    val seasonFocus = seasonMemory.requester(seasons.indexOf(season).coerceAtLeast(0))
    val episodeFocus = episodeMemory.requester(episodeTarget)
    val episodeState = androidx.compose.foundation.lazy.rememberLazyListState(initialFirstVisibleItemIndex = episodeTarget)
    LaunchedEffect(Unit) {
        if (playedIndex >= 0) episodeFocus.requestWhenReady() else seasonFocus.requestWhenReady()
    }
    val progressVersion = WatchProgress.version
    // "Continua a guardare" for the series: the episode left most recently, played from where it was left.
    val lastWatched = remember(show, progressVersion) {
        show.episodes.mapNotNull { e -> WatchProgress.get(e.url)?.let { e to it } }.maxByOrNull { it.second.savedAt }
    }
    val key = FavoriteKey.ofShow(show)
    var enterEpisodes by remember { mutableStateOf(false) }
    var episodesFocused by remember { mutableStateOf(false) }
    LaunchedEffect(enterEpisodes) {
        if (enterEpisodes) {
            withFrameNanos { }
            runCatching { episodeFocus.requestFocus() }
            enterEpisodes = false
        }
    }
    // Seasons (with the favourite star) above, episodes below: OK goes down into the episodes, Back comes up.
    BackHandler(enabled = episodesFocused) {
        UiSounds.play(UiSounds.Kind.BACK)
        runCatching { seasonFocus.requestFocus() }
    }

    Box(Modifier.fillMaxSize()) {
    AmbientBackdrop(show.logo)
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(Modifier.width(240.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Poster(show.logo, Modifier.fillMaxWidth().aspectRatio(2f / 3f).expandsIn())
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val tags = remember(show.title) { VariantTags.of(show.title) }
            PrismText(text = tags.title, size = 38.sp, weight = FontWeight.Bold, maxLines = 2)
            Badges(tags.badges)
            Description(show, maxLines = 4) { ContentInfo.seriesPlot(show.episodes.firstOrNull()?.url, show.title) }
            LazyRow(
                Modifier.depthFocus().returnSection(androidx.compose.ui.focus.FocusDirection.Down to episodeMemory),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 6.dp),
            ) {
                lastWatched?.let { (episode, point) ->
                    item {
                        GlassButton(
                            modifier = Modifier.returnItem(seasonMemory, RESUME_ID),
                            text = stringResource(R.string.action_resume_episode, episode.season, episode.episode, formatTime(WatchProgress.resumeFrom(point))),
                            onClick = {
                                val list = show.episodesOf(episode.season)
                                onNav { it.copy(season = episode.season, resume = false) }
                                onPlay(list, list.indexOf(episode).coerceAtLeast(0), false)
                            },
                            emphasized = true,
                        )
                    }
                }
                item { StarButton(key in favorites, { onToggleFavorite(key) }, Modifier.returnItem(seasonMemory, STAR_ID)) }
                itemsIndexed(seasons) { index, number ->
                    GlassButton(
                        modifier = Modifier.returnItem(seasonMemory, index),
                        text = if (number == 0) stringResource(R.string.season_none) else stringResource(R.string.season_n, number),
                        onClick = { onNav { it.copy(season = number) }; enterEpisodes = true },
                        onFocused = { if (number != season) onNav { it.copy(season = number) } },
                        emphasized = number == season,
                    )
                }
            }
            LazyColumn(
                Modifier.fillMaxSize().onFocusChanged { episodesFocused = it.hasFocus }.depthFocus().returnSection(androidx.compose.ui.focus.FocusDirection.Up to seasonMemory),
                state = episodeState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(episodes, key = { index, _ -> index }) { index, episode ->
                    GlassSurface(
                        // OK plays at once, as in the big apps. An episode already started opens its page instead:
                        // there the viewer chooses between resuming and starting over.
                        onClick = {
                            if (WatchProgress.get(episode.url) == null) {
                                onNav { it.copy(season = season, played = episode.url, resume = false) }
                                onPlay(episodes, index, false)
                            } else {
                                onNav { it.copy(episodeUrl = episode.url, season = season, resume = false) }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().returnItem(episodeMemory, index),
                        focusScale = 1.02f,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PrismText(
                                text = if (episode.episode > 0) "%02d".format(episode.episode) else "-",
                                size = 20.sp,
                                weight = FontWeight.Bold,
                                color = PrismColors.Accent,
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                PrismText(text = episode.name, size = 18.sp, maxLines = 1)
                                val point = remember(episode.url, progressVersion) { WatchProgress.get(episode.url) }
                                point?.let { ProgressLine(it.fraction, Modifier.width(220.dp)) }
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

/** Ids of the season row's two buttons before the seasons (the seasons use their own index). */
private const val RESUME_ID = -2
private const val STAR_ID = -1

// --- favourites -------------------------------------------------------------------------------------------------

@Composable
private fun FavoritesView(
    query: String,
    nav: LibraryNav,
    favorites: Set<String>,
    onNav: NavChange,
    onPlay: (List<Channel>, Int, Boolean) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onTeams: (() -> Unit)? = null,
    focusTeams: Boolean = false,
) {
    // The view model has already found them (see FavoriteList): the page only shows them, so it opens at once.
    val found = LocalFavoriteList.current
    val teamsFocus = remember { FocusRequester() }
    LaunchedEffect(focusTeams) { if (focusTeams && onTeams != null) teamsFocus.requestWhenReady() }
    // Live and on demand are kept apart: on demand a favourite is only a film, series or episode whose star is lit.
    var chosen by remember { mutableStateOf<Boolean?>(null) }
    var scopeChanged by remember { mutableStateOf(false) }
    val vod = chosen ?: nav.favVod ?: (found != null && found.entries.none { it.channel?.type == dev.red74.prismplayer.data.ContentType.LIVE })
    val scopeButtons: @Composable () -> Unit = {
        GlassButton(text = stringResource(R.string.tab_live), onClick = { scopeChanged = true; chosen = false }, emphasized = !vod)
        GlassButton(text = stringResource(R.string.favorites_on_demand), onClick = { scopeChanged = true; chosen = true }, emphasized = vod)
        // Followed sports and teams belong to Live only.
        if (!vod && onTeams != null) GlassButton(text = stringResource(R.string.sport_prefs_button), onClick = onTeams, focusRequester = teamsFocus)
    }
    if (favorites.isEmpty() || found == null) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { scopeButtons() }
            EmptyNote(if (favorites.isEmpty()) R.string.favorites_empty else R.string.favorites_loading)
        }
        return
    }
    val entries = remember(found, query, nav.sort, vod) {
        found.entries.map { Entry(it.channel, it.show) }
            .filter { (it.channel?.type != dev.red74.prismplayer.data.ContentType.LIVE) == vod }
            .let { all -> if (query.isEmpty()) all else all.filter { it.title.contains(query, ignoreCase = true) } }
            .sortedBy(nav.sort) { it.title }
    }
    if (entries.isEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { scopeButtons() }
            EmptyNote(if (query.isEmpty()) R.string.favorites_empty else R.string.search_none)
        }
        return
    }
    val playable = remember(entries) { entries.mapNotNull { it.channel } }
    val groupBadges = remember(entries) { VariantTags.distinctGroupBadges(entries.map { it.group }) }
    // The cursor goes to the favourite watched or opened last; when a favourite is removed, to the row that takes
    // its place, so it never disappears from the page (and Back keeps working from there).
    var focusedIndex by remember { mutableIntStateOf(-1) }
    val target = remember(entries, nav.played, nav.returnKey, focusedIndex) {
        val back = entries.indexOfFirst {
            (it.channel != null && it.channel.url == nav.played) || (it.show != null && FavoriteKey.ofShow(it.show) == nav.returnKey)
        }
        when {
            focusedIndex >= 0 -> focusedIndex.coerceAtMost(entries.lastIndex)
            back >= 0 -> back
            else -> 0
        }
    }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState(initialFirstVisibleItemIndex = target)
    // Up to the tabs and down again lands on the favourite it left.
    val rowMemory = remember(listState) { ReturnFocus(visible = { id -> listState.layoutInfo.visibleItemsInfo.any { it.index == id } }) }
    LaunchedEffect(entries.size) {
        // Switching between Live and on demand keeps the cursor on the button that was pressed.
        if (scopeChanged) { scopeChanged = false; return@LaunchedEffect }
        rowMemory.requester(target).requestWhenReady()
    }
    val sortAtStart = remember { nav.sort }
    LaunchedEffect(nav.sort) { if (nav.sort != sortAtStart) listState.scrollToItem(0) }
    val unavailable = LocalReachability.current.unavailable
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    // The same sort button as above the contents of the other tabs.
    Box(Modifier.returnSection(androidx.compose.ui.focus.FocusDirection.Down to rowMemory)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            SortButton(nav.sort) { mode -> onNav { it.copy(sort = mode) } }
            scopeButtons()
        }
    }
    LazyColumn(Modifier.weight(1f).fillMaxWidth().returnSection(), state = listState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(entries) { index, entry ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassSurface(
                onClick = {
                    val channel = entry.channel
                    if (channel != null) {
                        onPlay(playable, playable.indexOf(channel).coerceAtLeast(0), false)
                    } else if (entry.show != null) {
                        val key = FavoriteKey.ofShow(entry.show)
                        onNav {
                            // Back from the series returns here, on this row (see LibraryNav.origin).
                            val from = it.copy(resume = true, origin = null, returnKey = key)
                            it.copy(tab = LibraryTab.SERIES, showTitle = entry.show.title, showGroup = entry.show.group, season = -1, query = "", origin = from)
                        }
                    }
                },
                modifier = Modifier.weight(1f).returnItem(rowMemory, index),
                onFocused = { focusedIndex = index },
                focusScale = 1.02f,
            ) {
                val missing = entry.channel?.let { FavoriteKey.of(it) in unavailable } == true
                Row(
                    Modifier.alpha(if (missing) UNAVAILABLE_ALPHA else 1f),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (missing) UnavailableSign()
                    val live = entry.channel?.type == dev.red74.prismplayer.data.ContentType.LIVE
                    Poster(entry.logo, Modifier.size(56.dp), fit = live)
                    // Channels keep their whole name; films and series show their tags as badges instead.
                    val tags = VariantTags.of(entry.title)
                    val group = groupBadges[entry.group]
                    PrismText(
                        text = if (live) entry.title else tags.title,
                        modifier = Modifier.weight(1f, fill = false),
                        size = 20.sp,
                        weight = FontWeight.SemiBold,
                        maxLines = 2,
                    )
                    Badges(if (live) groupOnlyBadges(entry.title, group) else VariantTags.merge(tags.badges, group.orEmpty()))
                }
            }
            StarButton(
                favorite = true,
                onToggle = {
                    val key = entry.channel?.let { FavoriteKey.of(it) } ?: entry.show?.let { FavoriteKey.ofShow(it) }
                    if (key != null) onToggleFavorite(key)
                },
            )
            }
        }
    }
    }
}


/**
 * Orders a long list off the main thread: sorting a group of tens of thousands of entries on the TV stick would
 * freeze the screen, so the list is shown at once in its original order and swapped when the sort is ready.
 * [sort] is the catalog's own (the list database sorts with a query and reads only the rows shown).
 */
@Composable
private fun <T> sortedAsync(
    source: List<T>,
    mode: dev.red74.prismplayer.data.SortMode,
    sort: (List<T>, dev.red74.prismplayer.data.SortMode) -> List<T>,
): List<T> {
    val now = source.size < 2_000 || mode == dev.red74.prismplayer.data.SortMode.STANDARD ||
        mode == dev.red74.prismplayer.data.SortMode.RECENT
    val first = remember(source, mode) { if (now) sort(source, mode) else source }
    val result by produceState(initialValue = first, source, mode) {
        value = if (now) first else withContext(Dispatchers.IO) { sort(source, mode) }
    }
    return result
}
