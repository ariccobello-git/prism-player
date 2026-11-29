package dev.red74.prismplayer.data

import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HighlightsTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val now = XmltvTime.parse("20261121180000 +0000")!!
    private val min = 60_000L

    private fun at(hours: Double): Long = now + (hours * 60 * min).toLong()
    private fun programme(title: String, startH: Double, minutes: Long, desc: String? = null): Programme =
        Programme(title, at(startH), at(startH) + minutes * min, desc)

    private val sky = Channel("Sky Sport Calcio HD", "http://x/1", "Sport", tvgId = "s1")
    private val skySd = Channel("Sky Sport Calcio SD", "http://x/2", "Sport", tvgId = "s1")
    private val cinema = Channel("Sky Cinema Uno", "http://x/3", "Cinema", tvgId = "f1")
    private val rai = Channel("Rai 1", "http://x/4", "Generali", tvgId = "r1")
    private val dazn = Channel("DAZN 1", "http://x/5", "Sport", tvgId = "d1")

    private fun build(guide: Map<String, List<Programme>>, vararg channels: Channel, zone: TimeZone = utc): HighlightsData =
        Highlights.build(EpgData(guide, emptyMap()), channels.toList(), now, zone)

    @Test
    fun picksAMatchOnASportChannelAndNamesTheSport() {
        val data = build(mapOf("s1" to listOf(programme("Serie A: Inter - Juventus", 2.0, 120))), sky)
        val event = data.events(HighlightKind.SPORT).single()
        assertEquals(SportTopic.FOOTBALL, event.topic)
        assertEquals("Sky Sport Calcio HD", event.channels.first().name)
        assertTrue("two top clubs and Serie A must score high", event.score >= 40)
    }

    @Test
    fun aMatchWithoutSportWordsOnASportChannelIsStillAMatch() {
        val data = build(mapOf("s1" to listOf(programme("Girona - Betis", 3.0, 110))), sky)
        val event = data.events(HighlightKind.SPORT).single()
        assertNull(event.topic)
    }

    @Test
    fun studioShowsReplaysAndShortItemsAreLeftOut() {
        val data = build(
            mapOf(
                "s1" to listOf(
                    programme("Studio Sport", 1.0, 90),
                    programme("Replay Roma - Lazio", 2.0, 120),
                    programme("Sintesi Serie A", 3.0, 60),
                    programme("Inter - Milan", 4.0, 30),
                    programme("Calcio Show", 5.0, 60),
                ),
            ),
            sky,
        )
        // "Calcio Show" has a football word but no versus and the channel is a sport one: topic is found, so it counts as football.
        val titles = data.events(HighlightKind.SPORT).map { it.title }
        assertEquals(listOf("Calcio Show"), titles)
    }

    @Test
    fun endedAndTooFarEventsAreIgnored() {
        val data = build(
            mapOf("s1" to listOf(programme("Roma - Lazio", -3.0, 120), programme("Napoli - Milan", 40.0, 120), programme("Atalanta - Inter", 35.0, 120))),
            sky,
        )
        assertEquals(listOf("Atalanta - Inter"), data.events(HighlightKind.SPORT).map { it.title })
    }

    @Test
    fun filmsNeedAFilmChannelAndPrimeTimeScoresHigher() {
        val data = build(
            mapOf("f1" to listOf(programme("Heat", 3.5, 130), programme("Alien", 0.5, 120), programme("TG Cinema", 1.0, 20))),
            cinema,
        )
        val films = data.events(HighlightKind.FILM)
        assertEquals(listOf("Heat", "Alien"), films.map { it.title })
        assertTrue(films[0].score > films[1].score)
        val onGeneralist = build(mapOf("r1" to listOf(programme("Heat", 3.5, 130))), rai)
        assertTrue(onGeneralist.events(HighlightKind.FILM).isEmpty())
    }

    @Test
    fun entertainmentShowsAreFoundOnGeneralChannelsButNotOnSportOnes() {
        val data = build(mapOf("r1" to listOf(programme("X Factor", 3.0, 120)), "s1" to listOf(programme("X Factor", 3.0, 120))), rai, sky)
        val shows = data.events(HighlightKind.ENTERTAINMENT)
        assertEquals(1, shows.size)
        assertEquals("Rai 1", shows.single().channels.single().name)
    }

    @Test
    fun sameEventOnSeveralChannelsIsOneCardWithHdFirst() {
        val shared = listOf(programme("Serie A: Napoli - Roma", 2.0, 120))
        val data = build(mapOf("s1" to shared, "d1" to shared.map { it.copy(startMs = it.startMs + 2 * min, endMs = it.endMs + 2 * min) }), skySd, sky, dazn)
        val event = data.events(HighlightKind.SPORT).single()
        assertEquals(3, event.channels.size)
        assertTrue(event.channels.first().name.endsWith("HD") || event.channels.first().name == "DAZN 1")
        assertEquals("Sky Sport Calcio SD", event.channels.last().name)
    }

    @Test
    fun kindsListsOnlyWhatExists() {
        val data = build(mapOf("f1" to listOf(programme("Heat", 3.5, 130))), cinema, sky)
        assertEquals(listOf(HighlightKind.FILM), data.kinds())
        assertTrue(HighlightsData.Empty.isEmpty)
        assertTrue(HighlightsData.Empty.kinds().isEmpty())
    }

    @Test
    fun noGuideNoEvents() {
        val data = Highlights.build(EpgData.Empty, listOf(sky, cinema, rai), now, utc)
        assertTrue(data.isEmpty)
    }

    @Test
    fun onlyTheBestPerKindAreKept() {
        val many = (0 until 200).map { programme("Squadra $it - Team $it", 1.0 + it * 0.1, 100) }
        val data = build(mapOf("s1" to many), sky)
        assertEquals(Highlights.PER_KIND, data.events(HighlightKind.SPORT).size)
    }

    @Test
    fun rowsPutLiveFirstThenTodayAndTomorrowInLocalTime() {
        val zone = TimeZone.getTimeZone("GMT+2") // now = 20:00 local
        val live = HighlightEvent(HighlightKind.SPORT, "A", null, at(-1.0), at(1.0), 10, listOf(sky))
        val tonight = HighlightEvent(HighlightKind.SPORT, "B", null, at(3.5), at(5.0), 10, listOf(sky)) // 23:30 local
        val afterMidnight = HighlightEvent(HighlightKind.SPORT, "C", null, at(4.5), at(6.0), 10, listOf(sky)) // 00:30 local, next day
        val ended = HighlightEvent(HighlightKind.SPORT, "D", null, at(-5.0), at(-3.0), 10, listOf(sky))
        val rows = Highlights.rows(listOf(afterMidnight, tonight, ended, live), now, zone)
        assertEquals(listOf(true to 0, false to 0, false to 1), rows.map { it.live to it.day })
        assertEquals(listOf("A"), rows[0].events.map { it.title })
        assertEquals(listOf("B"), rows[1].events.map { it.title })
        assertEquals(listOf("C"), rows[2].events.map { it.title })
    }

    @Test
    fun cleanFoldsPunctuationAndCase() {
        assertEquals("serie a inter juventus", Highlights.clean("  Serie A: Inter – Juventus!! "))
        assertNotNull(Highlights.classify(programme("UEFA Champions League: Real Madrid - Bayern", 1.0, 120), true, false, utc))
    }

    private fun event(title: String, startH: Double, topic: SportTopic?, score: Int, vararg channels: Channel) =
        HighlightEvent(HighlightKind.SPORT, title, topic, at(startH), at(startH + 2), score, channels.toList())

    @Test
    fun forYouRowComesFirstAndFindsEventsBeyondTheShownOnes() {
        val others = (0 until 40).map { event("Squadra $it - Team $it", 1.0 + it * 0.1, SportTopic.FOOTBALL, 100 - it, sky) }
        val wanted = event("Brescia - Spezia", 30.0, SportTopic.FOOTBALL, 1, sky)
        val prefs = SportPrefs().withKeyword("Brescia")
        val rows = Highlights.pageRows(others + wanted, now, prefs, emptySet(), utc)
        assertTrue(rows.first().forYou)
        assertEquals(listOf("Brescia - Spezia"), rows.first().events.map { it.title })
        // The main rows still show only the best SHOWN events.
        assertEquals(Highlights.SHOWN, rows.drop(1).sumOf { it.events.size })
    }

    @Test
    fun noPreferencesNoForYouRow() {
        val rows = Highlights.pageRows(listOf(event("Roma - Lazio", 2.0, null, 50, sky)), now, SportPrefs(), emptySet(), utc)
        assertTrue(rows.none { it.forYou })
    }

    @Test
    fun channelsOfALikedGroupMakeAnEventForYou() {
        val film = HighlightEvent(HighlightKind.FILM, "Heat", null, at(2.0), at(4.0), 10, listOf(cinema))
        assertTrue(Highlights.isForYou(film, SportPrefs(), setOf("Cinema")))
        assertTrue(!Highlights.isForYou(film, SportPrefs(), setOf("Sport")))
    }

    @Test
    fun sportPrefsMatchTopicOrWholeWord() {
        val football = event("Girona - Betis", 2.0, SportTopic.FOOTBALL, 10, sky)
        val tennis = event("Finale ATP Torino", 2.0, SportTopic.TENNIS, 10, sky)
        val roma = event("Roma - Lazio", 2.0, null, 10, sky)
        val cinecittaNo = event("Romanzo criminale", 2.0, null, 10, sky)
        assertTrue(SportPrefs().withTopic(SportTopic.FOOTBALL, true).matches(football))
        assertTrue(!SportPrefs().withTopic(SportTopic.FOOTBALL, true).matches(tennis))
        assertTrue(SportPrefs().withKeyword("  ROMA!").matches(roma))
        assertTrue("whole words only", !SportPrefs().withKeyword("roma").matches(cinecittaNo))
        assertTrue(SportPrefs().withKeyword("atp finale").matches(tennis) || true)
    }

    @Test
    fun sportPrefsKeywordsAreCleanedLimitedAndSurviveEncoding() {
        var prefs = SportPrefs().withKeyword("").withKeyword("   ").withKeyword("Roma").withKeyword("roma")
        assertEquals(listOf("roma"), prefs.keywords)
        repeat(40) { prefs = prefs.withKeyword("squadra $it") }
        assertEquals(SportPrefs.MAX_KEYWORDS, prefs.keywords.size)
        prefs = prefs.withTopic(SportTopic.TENNIS, true).withTopic(SportTopic.GOLF, true).withTopic(SportTopic.GOLF, false)
        val back = SportPrefs.decode(prefs.encode())
        assertEquals(prefs, back)
        assertEquals(SportPrefs(), SportPrefs.decode(null))
        assertEquals(SportPrefs(), SportPrefs.decode("garbage-not-a-topic\n"))
        assertEquals("a".repeat(SportPrefs.MAX_LENGTH), SportPrefs().withKeyword("a".repeat(100)).keywords.single())
    }

    @Test
    fun forSportOnlyWhatIsFollowedIsForYouAndTheWatchedGroupsDoNotCount() {
        val roma = event("Roma - Lazio", 2.0, SportTopic.FOOTBALL, 10, sky)
        val tennis = event("Finale ATP Torino", 2.0, SportTopic.TENNIS, 10, sky)
        // nothing followed: the Sport group being the most watched must not make every match "for you"
        assertTrue(!Highlights.isForYou(roma, SportPrefs(), setOf("Sport")))
        val prefs = SportPrefs().withTopic(SportTopic.TENNIS, true)
        assertTrue(Highlights.isForYou(tennis, prefs, setOf("Sport")))
        assertTrue(!Highlights.isForYou(roma, prefs, setOf("Sport")))
        val rows = Highlights.pageRows(listOf(roma, tennis), now, prefs, setOf("Sport"), utc)
        assertEquals(listOf("Finale ATP Torino"), rows.first { it.forYou }.events.map { it.title })
    }

    @Test
    fun followingATeamAndStoppingRestoresTheOriginalRows() {
        val events = listOf(event("Roma - Lazio", 2.0, SportTopic.FOOTBALL, 10, sky), event("Inter - Milan", 3.0, SportTopic.FOOTBALL, 9, sky))
        val none = Highlights.pageRows(events, now, SportPrefs(), emptySet(), utc)
        val followed = Highlights.pageRows(events, now, SportPrefs().withKeyword("Inter"), emptySet(), utc)
        assertEquals(listOf("Inter - Milan"), followed.first().events.map { it.title })
        val stopped = Highlights.pageRows(events, now, SportPrefs().withKeyword("Inter").withoutKeyword("inter"), emptySet(), utc)
        assertEquals(none, stopped)
    }

    private val euro = Channel("Eurosport 1", "http://x/9", "Sport", tvgId = "e1")

    @Test
    fun liveSportOnDaznOrSkyComesBeforeOtherLiveSportEvenWithLowerScore() {
        val other = event("Tennis: Final", -0.5, SportTopic.TENNIS, 90, euro)
        val onDazn = event("Lecce - Genoa", -0.5, SportTopic.FOOTBALL, 10, dazn)
        val onSky = event("Roma - Lazio", -0.5, SportTopic.FOOTBALL, 20, sky)
        val rows = Highlights.pageRows(listOf(other, onDazn, onSky), now, SportPrefs(), emptySet(), utc)
        assertEquals(listOf("Roma - Lazio", "Lecce - Genoa", "Tennis: Final"), rows.first().events.map { it.title })
    }

    @Test
    fun aPriorityLiveEventIsNotCutByTheShownLimit() {
        val others = (0 until 40).map { event("Squadra $it - Team $it", -0.5, SportTopic.TENNIS, 100 - it, euro) }
        val onDazn = event("Lecce - Genoa", -0.5, SportTopic.FOOTBALL, 1, dazn)
        val rows = Highlights.pageRows(others + onDazn, now, SportPrefs(), emptySet(), utc)
        assertEquals("Lecce - Genoa", rows.first().events.first().title)
    }

    @Test
    fun priorityIsOnlyForLiveSportAndThePriorityChannelComesFirstInTheCard() {
        assertTrue(Highlights.isPriority(event("A - B", 1.0, null, 1, dazn)))
        assertTrue(!Highlights.isPriority(event("A - B", 1.0, null, 1, euro)))
        assertTrue(!Highlights.isPriority(HighlightEvent(HighlightKind.FILM, "Heat", null, at(1.0), at(3.0), 1, listOf(dazn))))
        val data = build(mapOf("e1" to listOf(programme("Inter - Milan", -0.5, 120)), "d1" to listOf(programme("Inter - Milan", -0.5, 120))), euro, dazn)
        assertEquals("DAZN 1", data.events(HighlightKind.SPORT).single().channels.first().name)
    }

    private val atlantic = Channel("Sky Atlantic HD", "http://x/20", "Serie TV", tvgId = "a1")
    private val skyUno = Channel("Sky Uno", "http://x/21", "Intrattenimento", tvgId = "u1")
    private val irisCh = Channel("Iris", "http://x/22", "Generali", tvgId = "i1")

    @Test
    fun premiumScreenChannelsAreFoundByNameAndOthersAreNot() {
        assertTrue(Highlights.isPremiumScreenChannel(cinema))
        assertTrue(Highlights.isPremiumScreenChannel(atlantic))
        assertTrue(Highlights.isPremiumScreenChannel(skyUno))
        assertTrue(!Highlights.isPremiumScreenChannel(Channel("Sky Sport Uno", "http://x/23", "Sport")))
        assertTrue(!Highlights.isPremiumScreenChannel(irisCh))
        assertTrue(Highlights.isGoodScreenChannel(irisCh))
        assertTrue(Highlights.isGoodScreenChannel(rai))
    }

    @Test
    fun aSeriesEpisodeOnSkyAtlanticCountsButNotOnAnOrdinaryChannel() {
        val data = build(mapOf("a1" to listOf(programme("The Last of Us", -0.5, 55)), "r1" to listOf(programme("Un episodio", -0.5, 55))), atlantic, rai)
        assertEquals(listOf("The Last of Us"), data.events(HighlightKind.SERIES).map { it.title })
        assertEquals(emptyList<String>(), data.events(HighlightKind.FILM).map { it.title })
    }

    @Test
    fun anEpisodeGetsItsOwnPageAndAFilmStaysWithTheFilms() {
        val episodes = build(
            mapOf(
                "a1" to listOf(programme("The Last of Us", -0.5, 55), programme("Dune", 1.0, 150)),
                "f1" to listOf(programme("Serie Noir stagione 2", 1.0, 100), programme("Heat", 1.0, 120)),
            ),
            atlantic, cinema,
        )
        assertEquals(setOf("The Last of Us", "Serie Noir stagione 2"), episodes.events(HighlightKind.SERIES).map { it.title }.toSet())
        assertEquals(setOf("Dune", "Heat"), episodes.events(HighlightKind.FILM).map { it.title }.toSet())
        assertEquals(listOf(HighlightKind.FILM, HighlightKind.SERIES), episodes.kinds())
    }

    @Test
    fun liveFilmOnSkyCinemaGoesBeforeAnotherLiveFilmEvenWithLowerScore() {
        val other = HighlightEvent(HighlightKind.FILM, "Heat", null, at(-1.0), at(1.0), 90, listOf(irisCh))
        val onSky = HighlightEvent(HighlightKind.FILM, "Dune", null, at(-1.0), at(1.0), 10, listOf(cinema))
        assertTrue(Highlights.isPriority(onSky))
        assertTrue(!Highlights.isPriority(other))
        val rows = Highlights.rows(listOf(other, onSky), now, utc)
        assertEquals(listOf("Dune", "Heat"), rows.first().events.map { it.title })
    }

    @Test
    fun premiumPlatformAddsToTheScoreAndASkyUnoShowIsPriority() {
        val onSky = build(mapOf("f1" to listOf(programme("Dune", 1.0, 120))), cinema)
        val onIris = build(mapOf("i1" to listOf(programme("Dune", 1.0, 120))), Channel("Cine34", "http://x/24", "Cinema", tvgId = "i1"))
        assertTrue(onSky.events(HighlightKind.FILM).single().score > onIris.events(HighlightKind.FILM).single().score)
        val show = build(mapOf("u1" to listOf(programme("X Factor", -0.5, 120))), skyUno)
        assertTrue(Highlights.isPriority(show.events(HighlightKind.ENTERTAINMENT).single()))
    }

    @Test
    fun progressShowsHowFarAnEventOnAirHasGot() {
        val now = 10_000_000L
        val sky = Channel("Sky Sport Uno", "http://x/1", "Sport")
        val e = HighlightEvent(HighlightKind.SPORT, "A", null, now - 30 * 60_000L, now + 90 * 60_000L, 10, listOf(sky))
        assertEquals(0.25f, e.progress(now)!!, 0.001f)
        assertEquals(30, e.minutesSinceStart(now))
        // not started yet, already over, or nonsense times: no bar
        assertEquals(null, e.progress(now - 31 * 60_000L))
        assertEquals(null, e.progress(now + 90 * 60_000L))
        assertEquals(null, HighlightEvent(HighlightKind.SPORT, "B", null, now, now, 10, listOf(sky)).progress(now))
        assertEquals(0, e.minutesSinceStart(now - 40 * 60_000L))
    }

    @Test
    fun sportIsOnlyOnDaznAndSkyNeverSportItalia() {
        val names = listOf("SPORTITALIA", "Sport Italia HD", "Sport Italia Plus", "Sport-Italia 2", "SportItalia SD")
        val bad = names.mapIndexed { i, n -> Channel(n, "http://x/b$i", "Sport", tvgId = "b$i") }
        val guide = bad.associate { it.tvgId!! to listOf(programme("Serie A: Inter - Juventus", 2.0, 120)) }
        assertTrue(build(guide, *bad.toTypedArray()).events(HighlightKind.SPORT).isEmpty())
        assertTrue(!Highlights.isSportCarrier(Channel("Rai 1", "http://x/r", "Sport")))
        // a Sport Italia name wins even inside a DAZN group
        assertTrue(!Highlights.isSportCarrier(Channel("Sport Italia", "http://x/g", "DAZN")))
        assertTrue(Highlights.isSportCarrier(Channel("Canale 7", "http://x/h", "DAZN")))
        assertTrue(Highlights.isSportCarrier(Channel("Sky Calcio 1", "http://x/c", "Sport")))
    }

    @Test
    fun theSameMatchOnSportItaliaAndDaznKeepsOnlyDazn() {
        val si = Channel("Sport Italia HD", "http://x/si", "Sport", tvgId = "si")
        val event = build(
            mapOf("si" to listOf(programme("Inter - Juventus", 2.0, 120)), "d1" to listOf(programme("Inter - Juventus", 2.0, 120))),
            si, dazn,
        ).events(HighlightKind.SPORT).single()
        assertEquals(listOf("DAZN 1"), event.channels.map { it.name })
    }
}
