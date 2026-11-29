package dev.red74.prismplayer.data

import java.util.IdentityHashMap
import java.util.TimeZone

/** The three kinds of featured events, as streaming platforms group them. */
/** The pages of "In evidenza", in this order: Sport, Film, Serie, Entertainment. */
enum class HighlightKind { SPORT, FILM, SERIES, ENTERTAINMENT }

/** The sport of a featured event (a label under the title). */
enum class SportTopic { FOOTBALL, TENNIS, MOTORS, BASKETBALL, RUGBY, CYCLING, VOLLEYBALL, GOLF, COMBAT, AMERICAN_FOOTBALL, HOCKEY, OLYMPICS }

/** One featured programme, with the channels of the user's list that carry it (best first, at most [MAX_CHANNELS]). */
data class HighlightEvent(
    val kind: HighlightKind,
    val title: String,
    val topic: SportTopic?,
    val startMs: Long,
    val endMs: Long,
    val score: Int,
    val channels: List<Channel>,
) {
    fun isLive(nowMs: Long): Boolean = startMs <= nowMs && nowMs < endMs

    /** How far the programme has got (0..1) while it is on air; null when it is not on air or its times make no sense. */
    fun progress(nowMs: Long): Float? =
        if (!isLive(nowMs) || endMs <= startMs) null else ((nowMs - startMs).toFloat() / (endMs - startMs)).coerceIn(0f, 1f)

    /** Whole minutes since the programme began (never negative). */
    fun minutesSinceStart(nowMs: Long): Int = ((nowMs - startMs) / 60_000L).coerceAtLeast(0L).toInt()

    companion object {
        const val MAX_CHANNELS = 4
    }
}

/** Featured events found in the guide, computed once in the background when the guide arrives. */
class HighlightsData(private val byKind: Map<HighlightKind, List<HighlightEvent>>) {
    val isEmpty: Boolean get() = byKind.values.all { it.isEmpty() }

    fun events(kind: HighlightKind): List<HighlightEvent> = byKind[kind].orEmpty()

    /** Kinds that have at least one event, in the fixed order Sport, Film, Series, Entertainment. */
    fun kinds(): List<HighlightKind> = HighlightKind.entries.filter { events(it).isNotEmpty() }

    companion object {
        val Empty = HighlightsData(emptyMap())
    }
}

/** A row of the page: events already on air, or those starting [day] days from today (0 = today). */
data class HighlightRow(val live: Boolean, val day: Int, val events: List<HighlightEvent>, val forYou: Boolean = false)

/**
 * Picks the most awaited events out of the programme guide the list already carries: no network, no other service.
 * Only channels of the user's list are looked at, so every event shown can be watched.
 */
object Highlights {
    /** Events kept per kind: more than the page shows, so favourite sports and teams can still be found. */
    const val PER_KIND = 120

    /** Events the page shows per kind besides those picked for the viewer. */
    const val SHOWN = 30
    const val FOR_YOU_MAX = 12

    /** How far ahead the guide reaches; equal to the download window in the view model. */
    const val FUTURE_MS = 36L * 60 * 60 * 1000
    private const val MIN_MS = 40L * 60_000
    private const val DAY_MS = 86_400_000L

    fun build(
        epg: EpgData,
        channels: List<Channel>,
        nowMs: Long,
        zone: TimeZone = TimeZone.getDefault(),
    ): HighlightsData {
        // Channels sharing one guide entry (HD/SD/regional copies) share the same list: classify it once.
        val groups = IdentityHashMap<List<Programme>, MutableList<Channel>>()
        for (channel in channels) {
            val list = epg.programmes(channel)
            if (list.isNotEmpty()) groups.getOrPut(list) { ArrayList() } += channel
        }
        val merged = HashMap<String, Candidate>()
        for ((list, owners) in groups) {
            val sportChannel = owners.any { isSportChannel(it) }
            val seriesChannel = !sportChannel && owners.any { isSeriesChannel(it) }
            val filmChannel = !sportChannel && (seriesChannel || owners.any { isFilmChannel(it) })
            for (programme in list) {
                if (programme.endMs <= nowMs || programme.startMs > nowMs + FUTURE_MS) continue
                if (programme.endMs - programme.startMs < MIN_MS) continue
                val found = classify(programme, sportChannel, filmChannel, zone, seriesChannel) ?: continue
                // Sport is shown only on DAZN, Sky Sport and Sky Calcio (never Sport Italia): nothing else carries it.
                val carriers = if (found.kind == HighlightKind.SPORT) owners.filter { isSportCarrier(it) } else owners
                if (carriers.isEmpty()) continue
                val key = found.kind.name + "|" + (EpgData.normalize(programme.title) ?: continue) + "|" + programme.startMs / 300_000L
                val existing = merged[key]
                if (existing == null) {
                    merged[key] = Candidate(found, programme, carriers.toMutableList())
                } else {
                    existing.channels += carriers
                }
            }
        }
        val result = HashMap<HighlightKind, List<HighlightEvent>>()
        for (kind in HighlightKind.entries) {
            val picked = merged.values.filter { it.found.kind == kind }
                .map { it.toEvent() }
                .sortedWith(compareByDescending<HighlightEvent> { it.score }.thenBy { it.startMs })
                .take(PER_KIND)
            if (picked.isNotEmpty()) result[kind] = picked
        }
        return HighlightsData(result)
    }

    /** Events not yet over, as rows: on air first, then each day. Inside a row the best events come first when on air, else by time. */
    fun rows(events: List<HighlightEvent>, nowMs: Long, zone: TimeZone = TimeZone.getDefault()): List<HighlightRow> {
        val offset = zone.getOffset(nowMs).toLong()
        val today = Math.floorDiv(nowMs + offset, DAY_MS)
        val upcoming = events.filter { it.endMs > nowMs }
        val live = upcoming.filter { it.isLive(nowMs) }.sortedWith(compareByDescending<HighlightEvent> { isPriority(it) }.thenByDescending { it.score })
        val later = upcoming.filter { !it.isLive(nowMs) }.groupBy {
            (Math.floorDiv(it.startMs + zone.getOffset(it.startMs).toLong(), DAY_MS) - today).toInt().coerceAtLeast(0)
        }
        val rows = ArrayList<HighlightRow>()
        if (live.isNotEmpty()) rows += HighlightRow(true, 0, live)
        for (day in later.keys.sorted()) rows += HighlightRow(false, day, later.getValue(day).sortedBy { it.startMs })
        return rows
    }

    /**
     * The rows of one kind: first "for you" (events matching the favourite sports/teams, or carried by channels from
     * the groups watched most), then the best [SHOWN] events by day.
     */
    fun pageRows(
        all: List<HighlightEvent>,
        nowMs: Long,
        prefs: SportPrefs,
        likedGroups: Set<String>,
        zone: TimeZone = TimeZone.getDefault(),
    ): List<HighlightRow> {
        val forYou = all.filter { it.endMs > nowMs && isForYou(it, prefs, likedGroups) }
            .sortedWith(compareBy<HighlightEvent> { !it.isLive(nowMs) }.thenBy { !(it.isLive(nowMs) && isPriority(it)) }.thenBy { it.startMs })
            .take(FOR_YOU_MAX)
        // What is on air on DAZN or Sky Sport is never cut by the limit, even when other events score higher.
        val ranked = all.sortedBy { !(it.isLive(nowMs) && isPriority(it)) }
        val main = rows(ranked.take(SHOWN), nowMs, zone)
        return if (forYou.isEmpty()) main else listOf(HighlightRow(forYou.any { it.isLive(nowMs) }, 0, forYou, forYou = true)) + main
    }

    /**
     * Sport: only what the viewer follows (sports, teams) is "for you"; the groups watched most say nothing about a
     * team, and on a sports list they would make every match "for you". Films and shows: the groups watched most.
     */
    fun isForYou(event: HighlightEvent, prefs: SportPrefs, likedGroups: Set<String>): Boolean =
        if (event.kind == HighlightKind.SPORT) prefs.matches(event)
        else likedGroups.isNotEmpty() && event.channels.any { it.group != null && it.group in likedGroups }

    // --- classification -------------------------------------------------------------------------------------

    internal class Found(val kind: HighlightKind, val topic: SportTopic?, val score: Int)

    private class Candidate(val found: Found, val programme: Programme, val channels: MutableList<Channel>) {
        fun toEvent(): HighlightEvent {
            val unique = channels.distinctBy { it.url }
            val best = unique.sortedWith(
                compareBy<Channel> { !isPriorityFor(found.kind, it) }.thenBy { if (isLowQuality(it.name)) 1 else 0 },
            ).take(HighlightEvent.MAX_CHANNELS)
            val extra = ((unique.size.coerceAtMost(4)) - 1) * 4
            val platform = if (found.kind == HighlightKind.SPORT) 0 else if (unique.any { isPremiumScreenChannel(it) }) PREMIUM_BONUS else if (unique.any { isGoodScreenChannel(it) }) GOOD_BONUS else 0
            return HighlightEvent(found.kind, programme.title, found.topic, programme.startMs, programme.endMs, found.score + extra + platform, best)
        }
    }

    /** Channels the viewer wants first for live sport: DAZN, Sky Sport and Sky Calcio. */
    internal fun isPriorityChannel(channel: Channel): Boolean = clean(channel.name).let { name ->
        "dazn" in name || "sky sport" in name || "sky calcio" in name
    }

    /** Whether a channel may carry featured sport: DAZN, Sky Sport or Sky Calcio by name or group, and never Sport Italia (any spelling). */
    internal fun isSportCarrier(channel: Channel): Boolean {
        val name = clean(channel.name)
        if (name.replace(" ", "").contains("sportitalia")) return false
        val padded = " $name ${clean(channel.group.orEmpty())} "
        return "dazn" in padded || "sky sport" in padded || "sky calcio" in padded
    }

    /** Channels of the big film, series and show platforms (Sky Cinema, Sky Atlantic, Sky Serie, Sky Uno, HBO...). */
    internal fun isPremiumScreenChannel(channel: Channel): Boolean = hasAny(" " + clean(channel.name) + " ", PREMIUM_SCREEN)

    /** Well liked secondary channels for films and shows (Rai Movie, Iris, Cine34, Paramount, Warner, the generalist ones...). */
    internal fun isGoodScreenChannel(channel: Channel): Boolean = hasAny(" " + clean(channel.name) + " ", GOOD_SCREEN)

    private fun isPriorityFor(kind: HighlightKind, channel: Channel): Boolean =
        if (kind == HighlightKind.SPORT) isPriorityChannel(channel) else isPremiumScreenChannel(channel)

    /** An event carried by a priority channel (sport: DAZN/Sky Sport; films, series, shows: the premium platforms); it goes first among those on air. */
    fun isPriority(event: HighlightEvent): Boolean = event.channels.any { isPriorityFor(event.kind, it) }

    private fun isLowQuality(name: String): Boolean = clean(name).let { it.endsWith(" sd") || " sd " in it }

    internal fun classify(programme: Programme, sportChannel: Boolean, filmChannel: Boolean, zone: TimeZone, seriesChannel: Boolean = false): Found? {
        val title = clean(programme.title)
        val text = " " + title + " " + clean(programme.description.orEmpty().take(200)) + " "
        val padded = " $title "
        val hour = (Math.floorMod(programme.startMs + zone.getOffset(programme.startMs).toLong(), DAY_MS) / 3_600_000L).toInt()
        val primeTime = hour in 20..22
        val minutes = (programme.endMs - programme.startMs) / 60_000L

        if (sportChannel || topicOf(padded) != null) {
            val topic = topicOf(padded)
            if (hasAny(padded, EXCLUDE_SPORT)) return null
            val versus = hasAny(padded, VERSUS) || " - " in programme.title || " – " in programme.title
            val accepted = if (sportChannel) topic != null || versus else topic != null && (hasAny(padded, LIVE_WORDS) || versus)
            if (accepted) {
                var score = 10
                if (hasAny(padded, BIG_EVENTS)) score += 30
                if (padded.contains(" serie a ")) score += 12
                score += when (topClubs(padded)) { 0 -> 0; 1 -> 10; else -> 22 }
                if (topic == SportTopic.MOTORS) {
                    if (hasAny(padded, listOf("gara", "gran premio", "race"))) score += 15
                    if (hasAny(padded, listOf("prove libere", "practice"))) score -= 10
                }
                if (hasAny(padded, LIVE_WORDS)) score += 4
                if (primeTime) score += 6
                return Found(HighlightKind.SPORT, topic, score)
            }
            if (sportChannel) return null
        }
        if (filmChannel && (minutes in 70..240 || seriesChannel && minutes in 40..90) && !hasAny(padded, EXCLUDE_FILM)) {
            var score = 10
            if (primeTime) score += 25
            if (hasAny(text, PREMIERE)) score += 15
            if (!programme.description.isNullOrBlank()) score += 3
            // A series episode (short, or named as one) has a page of its own, apart from the films.
            val episode = seriesChannel && minutes <= 90 || hasAny(text, EPISODE_WORDS)
            return Found(if (episode) HighlightKind.SERIES else HighlightKind.FILM, null, score)
        }
        if (!sportChannel && minutes in 45..300 && hasAny(padded, ENTERTAINMENT)) {
            var score = 15
            if (hasAny(padded, listOf("finale", "eurovision", "sanremo", "capodanno", "concertone"))) score += 20
            if (primeTime) score += 15
            return Found(HighlightKind.ENTERTAINMENT, null, score)
        }
        return null
    }

    fun isSportChannel(channel: Channel): Boolean = hasAny(" " + clean(channel.name) + " " + clean(channel.group.orEmpty()) + " ", SPORT_CHANNEL)

    fun isSeriesChannel(channel: Channel): Boolean = hasAny(" " + clean(channel.name) + " ", SERIES_CHANNEL)

    fun isFilmChannel(channel: Channel): Boolean = hasAny(" " + clean(channel.name) + " " + clean(channel.group.orEmpty()) + " ", FILM_CHANNEL)

    /** Lower case, every run of non-letters/digits turned into one space. */
    internal fun clean(text: String): String {
        val out = StringBuilder(text.length)
        var space = true
        for (c in text.lowercase()) {
            if (c.isLetterOrDigit()) { out.append(c); space = false } else if (!space) { out.append(' '); space = true }
        }
        return out.toString().trimEnd()
    }

    private fun hasAny(padded: String, words: List<String>): Boolean = words.any { padded.contains(" $it ") }

    private fun topClubs(padded: String): Int = TOP_CLUBS.count { padded.contains(" $it ") }

    private fun topicOf(padded: String): SportTopic? {
        for ((topic, words) in TOPICS) if (hasAny(padded, words)) return topic
        return null
    }

    private val SPORT_CHANNEL = listOf("sport", "sports", "dazn", "eurosport", "tennis", "f1", "motogp", "calcio", "nba", "golf", "supertennis", "bein", "bein sports")
    private val FILM_CHANNEL = listOf("cinema", "film", "films", "movie", "movies", "cine", "hollywood")
    private const val PREMIUM_BONUS = 25
    private const val GOOD_BONUS = 8
    private val SERIES_CHANNEL = listOf("sky atlantic", "sky serie", "sky collection", "sky investigation", "hbo")
    private val PREMIUM_SCREEN = listOf("sky cinema", "sky atlantic", "sky serie", "sky uno", "sky collection", "premium cinema", "premium crime", "hbo", "mediaset infinity")
    private val GOOD_SCREEN = listOf(
        "rai movie", "iris", "cine34", "la7 cinema", "paramount network", "warner tv", "top crime", "topcrime", "giallo",
        "tv8", "nove", "27 twentyseven", "rai 1", "canale 5", "italia 1", "rai 2", "rai 3", "la7",
    )
    private val VERSUS = listOf("vs", "v", "contro")
    private val LIVE_WORDS = listOf("diretta", "live", "in diretta")
    private val EXCLUDE_SPORT = listOf(
        "replay", "differita", "magazine", "studio", "notizie", "highlights", "sintesi", "rivivi", "rubrica", "tg",
        "news", "prepartita", "postpartita", "pre partita", "post partita", "moviola", "processo", "best of", "classic",
    )
    private val EXCLUDE_FILM = listOf("tg", "notiziario", "televendita", "telegiornale", "documentario", "cartoni", "cartoon")
    private val EPISODE_WORDS = listOf("stagione", "episodio", "puntata", "season", "episode", "saison", "episodes")
    private val PREMIERE = listOf("prima tv", "anteprima", "prima visione", "in prima", "premiere", "prima serata")
    private val BIG_EVENTS = listOf(
        "derby", "finale", "final", "champions league", "europa league", "supercoppa", "clasico", "el clasico",
        "gran premio", "wimbledon", "roland garros", "us open", "australian open", "mondiali", "europei", "nations league",
        "coppa italia", "olimpiadi", "super bowl", "ryder cup", "giro d italia", "tour de france", "sei nazioni", "six nations",
        "atp finals", "wta finals", "semifinale", "quarti di finale",
    )
    private val TOP_CLUBS = listOf(
        "juventus", "inter", "milan", "napoli", "roma", "lazio", "atalanta", "fiorentina", "italia",
        "real madrid", "barcellona", "barcelona", "bayern", "psg", "paris saint germain", "manchester city",
        "manchester united", "liverpool", "arsenal", "chelsea", "ferrari", "sinner",
    )
    private val ENTERTAINMENT = listOf(
        "x factor", "amici", "grande fratello", "gf vip", "sanremo", "festival", "isola dei famosi", "masterchef", "bake off",
        "ballando con le stelle", "tale e quale show", "the voice", "got talent", "striscia la notizia", "le iene",
        "che tempo che fa", "concerto", "concertone", "eurovision", "capodanno", "talent", "reality", "show", "serata finale",
    )
    private val TOPICS: List<Pair<SportTopic, List<String>>> = listOf(
        SportTopic.FOOTBALL to listOf(
            "serie a", "serie b", "serie c", "champions league", "europa league", "conference league", "coppa italia",
            "supercoppa", "premier league", "la liga", "liga", "bundesliga", "ligue 1", "mondiali", "europei", "nations league",
            "qualificazioni", "amichevole", "calcio", "football", "soccer",
        ),
        SportTopic.TENNIS to listOf("atp", "wta", "wimbledon", "roland garros", "us open", "australian open", "davis cup", "tennis", "atp finals"),
        SportTopic.MOTORS to listOf("formula 1", "f1", "gran premio", "motogp", "moto gp", "moto2", "moto3", "superbike", "wrc", "formula e", "gp"),
        SportTopic.BASKETBALL to listOf("nba", "basket", "eurolega", "euroleague", "lega basket"),
        SportTopic.RUGBY to listOf("rugby", "six nations", "sei nazioni"),
        SportTopic.CYCLING to listOf("giro d italia", "tour de france", "vuelta", "ciclismo", "tirreno adriatico", "milano sanremo"),
        SportTopic.VOLLEYBALL to listOf("volley", "pallavolo", "superlega"),
        SportTopic.GOLF to listOf("golf", "ryder cup", "pga tour"),
        SportTopic.COMBAT to listOf("boxe", "pugilato", "ufc", "mma"),
        SportTopic.AMERICAN_FOOTBALL to listOf("nfl", "super bowl"),
        SportTopic.HOCKEY to listOf("nhl"),
        SportTopic.OLYMPICS to listOf("olimpiadi", "olympics"),
    )
}
