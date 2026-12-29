package com.emtiaj.dndscheduler

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.emtiaj.dndscheduler.engine.IslamicCalendar
import com.emtiaj.dndscheduler.engine.Milestones
import com.emtiaj.dndscheduler.engine.MosqueDirectory
import com.emtiaj.dndscheduler.engine.MosquePlaces
import com.emtiaj.dndscheduler.engine.Prayer
import com.emtiaj.dndscheduler.engine.PrayerConfig
import com.emtiaj.dndscheduler.engine.QuietSource
import com.emtiaj.dndscheduler.engine.QuietWindow
import com.emtiaj.dndscheduler.engine.SmartAuto
import com.emtiaj.dndscheduler.engine.WatchSleep
import com.emtiaj.dndscheduler.model.FocusMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class V50FeaturesTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val zone = ZoneId.of("Asia/Dhaka")
    private fun at(y: Int, mo: Int, d: Int, h: Int, m: Int = 0) = ZonedDateTime.of(y, mo, d, h, m, 0, 0, zone).toInstant()

    // ---- Google Maps links ----

    @Test fun mapsLinksGiveTheirPlace() {
        val long = "https://www.google.com/maps/place/Baitul+Mukarram+National+Mosque/@23.7290,90.4120,17z/data=!3m1!4b1!4m6!3m5!1s0x0:0x0!8m2!3d23.7296!4d90.4126"
        assertEquals(23.7296 to 90.4126, MosqueDirectory.coordsIn(long))   // the pin, not the map view
        assertEquals(23.81 to 90.41, MosqueDirectory.coordsIn("https://maps.google.com/?q=23.81,90.41"))
        assertEquals(24.37 to 91.41, MosqueDirectory.coordsIn("geo:24.37,91.41?q=mosque"))
        assertNull(MosqueDirectory.coordsIn("https://maps.app.goo.gl/AbCdEf123"))
        assertEquals("Baitul Mukarram National Mosque", MosqueDirectory.nameIn("Baitul Mukarram National Mosque\nhttps://maps.app.goo.gl/AbCd"))
        assertEquals("Baitul Mukarram National Mosque", MosqueDirectory.nameIn(long))
        assertTrue(MosqueDirectory.isMapsLink("Some mosque\nhttps://maps.app.goo.gl/AbCd"))
        assertTrue(!MosqueDirectory.isMapsLink("DNDS1;F360,F810"))
    }

    @Test fun overpassAnswersAreRead() {
        val json = """{"elements":[
            {"type":"node","id":1,"lat":23.7,"lon":90.4,"tags":{"name":"বায়তুল মোকাররম","name:en":"Baitul Mukarram"}},
            {"type":"way","id":2,"center":{"lat":23.8,"lon":90.5},"tags":{"name":"Masjid Al-Noor"}},
            {"type":"node","id":3,"lat":23.9,"lon":90.6}]}"""
        val list = MosqueDirectory.parseOverpass(json)
        assertEquals(3, list.size)
        assertEquals("বায়তুল মোকাররম", list[0].name(true)); assertEquals("Baitul Mukarram", list[0].name(false))
        assertEquals(23.8, list[1].lat, 1e-9); assertEquals("Masjid Al-Noor", list[1].name(true))
        assertEquals("", list[2].name(false))
    }

    @Test fun builtInListFindsDhakaMosques() = runBlocking {
        val all = MosqueDirectory.all(ctx)
        assertTrue("got ${all.size}", all.size > 12_000)
        val near = MosqueDirectory.nearest(all, 23.7296, 90.4126, 10, 1_000.0)
        assertTrue(near.isNotEmpty())
        assertTrue(near.zipWithNext().all { it.first.second <= it.second.second })
        assertTrue(MosqueDirectory.search(all, "mukarram", 23.73, 90.41).isNotEmpty())
    }

    // ---- Mosque auto-silence ----

    @Test fun atAMosqueThePhoneIsQuietUntilTheCap() {
        val s = MosquePlaces.Settings(enabled = true)
        val p = MosquePlaces.Presence("m1", at(2026, 12, 26, 13, 5))
        val w = MosquePlaces.windows(s, p, "Baitul Mukarram", "At the mosque", emptyList(), at(2026, 12, 26, 13, 30)).single()
        assertEquals(QuietSource.PLACE, w.source); assertEquals(p.since, w.start)
        assertEquals(p.since.plusSeconds(3 * 3600), w.end)
        assertTrue(MosquePlaces.windows(s, p, "", "", emptyList(), at(2026, 12, 26, 17, 0)).isEmpty())   // past the cap
        assertTrue(MosquePlaces.windows(s.copy(enabled = false), p, "", "", emptyList(), at(2026, 12, 26, 13, 30)).isEmpty())
        assertTrue(MosquePlaces.windows(s, null, "", "", emptyList(), at(2026, 12, 26, 13, 30)).isEmpty())
    }

    @Test fun onlyAroundPrayerTimesForPeopleWhoLiveNextDoor() {
        val s = MosquePlaces.Settings(enabled = true, onlyPrayerTimes = true)
        val p = MosquePlaces.Presence("m1", at(2026, 12, 26, 12, 0))
        val dhuhr = QuietWindow(at(2026, 12, 26, 13, 15), at(2026, 12, 26, 13, 45), FocusMode.PRIORITY, QuietSource.PRAYER, "Dhuhr", prayer = Prayer.DHUHR)
        val w = MosquePlaces.windows(s, p, "", "", listOf(dhuhr), at(2026, 12, 26, 12, 30)).single()
        assertEquals(at(2026, 12, 26, 13, 0), w.start); assertEquals(at(2026, 12, 26, 14, 0), w.end)
    }

    @Test fun savedMosquesAreKeptAndDeduplicated() {
        ctx.getSharedPreferences("v50_places", Context.MODE_PRIVATE).edit().clear().commit()
        assertTrue(MosquePlaces.add(ctx, MosquePlaces.Mosque("a", "A", 23.7296, 90.4126)))
        assertTrue(MosquePlaces.add(ctx, MosquePlaces.Mosque("b", "A again", 23.72961, 90.41261)))   // 1 m away: replaces
        assertTrue(MosquePlaces.add(ctx, MosquePlaces.Mosque("c", "C", 23.80, 90.40)))
        assertEquals(listOf("b", "c"), MosquePlaces.mosques(ctx).map { it.id })
        MosquePlaces.setPresence(ctx, MosquePlaces.Presence("c", Instant.now()))
        MosquePlaces.remove(ctx, "c")
        assertNull(MosquePlaces.presence(ctx))
        MosquePlaces.setSettings(ctx, MosquePlaces.Settings(enabled = true, radius = 999))
        assertEquals(MosquePlaces.MAX_RADIUS, MosquePlaces.settings(ctx).radius)
    }

    // ---- Islamic calendar ----

    private val cfg = PrayerConfig(enabled = true)

    @Test fun ramadanAndItsOddNightsIn2027() {
        val events = IslamicCalendar.between(cfg, LocalDate.of(2027, 1, 1), 120)
        val ramadan = events.first { it.kind == IslamicCalendar.Kind.RAMADAN_START }.date
        assertTrue(ramadan.toString(), ramadan in LocalDate.of(2027, 2, 6)..LocalDate.of(2027, 2, 10))
        val qadr = events.filter { it.kind == IslamicCalendar.Kind.QADR_NIGHT }
        assertEquals(5, qadr.size); assertTrue(qadr.all { it.night })
        assertTrue(events.any { it.kind == IslamicCalendar.Kind.SHAB_E_BARAT && it.date.isBefore(ramadan) })
        assertTrue(events.none { it.kind == IslamicCalendar.Kind.WHITE_DAY && cfg.hijri(it.date).month == 9 })
    }

    @Test fun specialNightsAreQuietFromIshaToFajrOnlyWhenChosen() {
        val events = IslamicCalendar.between(cfg, LocalDate.of(2027, 1, 1), 120)
        val qadr = events.first { it.kind == IslamicCalendar.Kind.QADR_NIGHT }.date
        val from = qadr.minusDays(2).atStartOfDay(zone).toInstant(); val to = qadr.plusDays(1).atStartOfDay(zone).toInstant()
        assertTrue(IslamicCalendar.nightWindows(cfg, IslamicCalendar.Settings(), from, to) { "x" }.isEmpty())
        val w = IslamicCalendar.nightWindows(cfg, IslamicCalendar.Settings(nightQuiet = true), from, to) { it.name }.single()
        assertEquals(qadr.minusDays(1), w.start.atZone(zone).toLocalDate())     // the evening before
        assertEquals(qadr, w.end.atZone(zone).toLocalDate())                    // until Fajr
        assertTrue(w.start.atZone(zone).hour >= 20)
    }

    @Test fun fridayAndFastingReminders() {
        var d = LocalDate.of(2027, 1, 4); while (d.dayOfWeek != DayOfWeek.THURSDAY) d = d.plusDays(1)
        val now = d.atTime(21, 0).atZone(zone).toInstant()
        val n = IslamicCalendar.notices(cfg, IslamicCalendar.Settings(), now) { day -> day.atTime(13, 30).atZone(zone).toInstant() }
        assertTrue(n.any { it.kind == IslamicCalendar.NoticeKind.KAHF && it.at.atZone(zone).hour == 8 })
        assertTrue(n.any { it.kind == IslamicCalendar.NoticeKind.JUMUAH_PREP && it.at == d.plusDays(1).atTime(12, 15).atZone(zone).toInstant() })
        // Ashura's eve reminder, the evening before.
        val ashura = IslamicCalendar.between(cfg, LocalDate.of(2027, 1, 1), 400).first { it.kind == IslamicCalendar.Kind.ASHURA }.date
        val eve = IslamicCalendar.notices(cfg, IslamicCalendar.Settings(), ashura.minusDays(1).atTime(12, 0).atZone(zone).toInstant()) { null }
        assertTrue(eve.any { it.kind == IslamicCalendar.NoticeKind.FAST_EVE && it.event == IslamicCalendar.Kind.ASHURA })
        val due = IslamicCalendar.due(eve, ashura.minusDays(1).atTime(20, 40).atZone(zone).toInstant())
        assertTrue(due.any { it.event == IslamicCalendar.Kind.ASHURA })
    }

    @Test fun upcomingSkipsSpecialNightsThatAlreadyPassedLastNight() {
        val yearStart = LocalDate.of(2027, 1, 1)
        for (offset in listOf(-2, 0, 2)) {
            val c = PrayerConfig(enabled = true, hijriOffset = offset)
            val year = IslamicCalendar.between(c, yearStart, 365)
            val nights = year.filter {
                it.kind == IslamicCalendar.Kind.SHAB_E_MIRAJ ||
                    it.kind == IslamicCalendar.Kind.SHAB_E_BARAT ||
                    it.kind == IslamicCalendar.Kind.QADR_NIGHT
            }
            assertEquals("offset=$offset qadr", 5, nights.count { it.kind == IslamicCalendar.Kind.QADR_NIGHT })
            assertTrue("offset=$offset total=${nights.size}", nights.size >= 7)

            for (ev in nights) {
                val eve = ev.date.minusDays(1)
                assertEquals("offset=$offset $ev", eve, ev.occursOn)
                val onEve = IslamicCalendar.upcoming(c, eve, 8)
                assertTrue("offset=$offset onEve non-empty", onEve.isNotEmpty())
                assertTrue("offset=$offset $ev shown on eve", onEve.any { it.kind == ev.kind && it.date == ev.date })
                assertTrue("offset=$offset no white days on eve", onEve.none { it.kind == IslamicCalendar.Kind.WHITE_DAY })

                val onDate = IslamicCalendar.upcoming(c, ev.date, 8)
                assertTrue("offset=$offset onDate non-empty", onDate.isNotEmpty())
                assertTrue("offset=$offset $ev hidden on nominal date", onDate.none { it.kind == ev.kind && it.date == ev.date })
                assertTrue("offset=$offset no negative countdown", onDate.all { !it.occursOn.isBefore(ev.date) })
                assertTrue("offset=$offset no white days on nominal date", onDate.none { it.kind == IslamicCalendar.Kind.WHITE_DAY })
            }

            val dayEvent = year.first { it.kind == IslamicCalendar.Kind.ASHURA }
            val onDay = IslamicCalendar.upcoming(c, dayEvent.date, 8)
            assertEquals(dayEvent.date, dayEvent.occursOn)
            assertTrue("offset=$offset $dayEvent kept on its own day", onDay.any { it.kind == dayEvent.kind && it.date == dayEvent.date })
            assertTrue("offset=$offset no white days on day event", onDay.none { it.kind == IslamicCalendar.Kind.WHITE_DAY })
        }

        // Right boundary of the 400-day occursOn window: an event with date = today + 400 occurs on today + 399.
        val today = LocalDate.of(2027, 1, 13)
        val endExclusive = today.plusDays(400)
        val expected = IslamicCalendar.between(cfg, today, 401)
            .filter { it.isMajor && !it.occursOn.isBefore(today) && it.occursOn.isBefore(endExclusive) }
        val actual = IslamicCalendar.upcoming(cfg, today, 20)
        assertTrue(actual.any { it.night && it.date == endExclusive })
        assertEquals(expected, actual)
        assertTrue(IslamicCalendar.upcoming(cfg, today, 0).isEmpty())
    }

    // ---- Milestones and qaza ----

    @Test fun milestonesAreCelebratedOnce() {
        assertEquals(7, Milestones.reached(7, 0, 0, setOf(3)))
        assertNull(Milestones.reached(7, 0, 0, setOf(3, 7)))
        assertNull(Milestones.reached(12, 0, 0, setOf(3)))       // 7 was long ago; no late party
        assertEquals(40, Milestones.reached(41, 0, 0, setOf(3, 7, 21)))
        assertEquals(Milestones.QAZA_CLEAR, Milestones.reached(2, 1, 0, emptySet()))
        assertEquals(10, Milestones.daysToClear(19, 2)); assertNull(Milestones.daysToClear(5, 0))
    }

    // ---- Driving, summary, watch sleep ----

    @Test fun drivingAndSummaryRules() {
        val s = SmartAuto.Settings(driving = true)
        val since = at(2026, 12, 26, 9, 0)
        assertEquals(QuietSource.DRIVING, SmartAuto.drivingWindow(s, since, at(2026, 12, 26, 9, 30), "Driving")!!.source)
        assertNull(SmartAuto.drivingWindow(s, since, at(2026, 12, 26, 14, 0), "Driving"))
        assertNull(SmartAuto.drivingWindow(s.copy(driving = false), since, at(2026, 12, 26, 9, 30), "Driving"))
        assertEquals(SmartAuto.Kind.CALL, SmartAuto.classify(android.app.Notification.CATEGORY_MISSED_CALL, "com.android.dialer"))
        assertEquals(SmartAuto.Kind.MESSAGE, SmartAuto.classify(null, "com.whatsapp"))
        assertEquals(SmartAuto.Kind.OTHER, SmartAuto.classify(null, "com.example.shop"))
        SmartAuto.reset(ctx)
        SmartAuto.record(ctx, "k1", null, "com.whatsapp"); SmartAuto.record(ctx, "k1", null, "com.whatsapp")   // same one twice
        SmartAuto.record(ctx, "k2", android.app.Notification.CATEGORY_CALL, "com.android.dialer")
        val t = SmartAuto.tally(ctx)
        assertEquals(1, t.messages); assertEquals(1, t.calls); assertEquals(2, t.total); assertEquals(1, t.apps["com.whatsapp"])
    }

    @Test fun watchSleepPatternCrossesMidnight() {
        fun night(d: Int, sh: Int, sm: Int, eh: Int, em: Int) = at(2026, 12, d, sh, sm) to at(2026, 12, d + 1, eh, em)
        val nights = listOf(night(1, 23, 50, 6, 40), night(2, 0 + 23, 40, 6, 20), night(3, 23, 55, 6, 50), night(4, 23, 30, 6, 30))
        // One nap and one bad record are ignored.
        val noise = listOf(at(2026, 12, 6, 14, 0) to at(2026, 12, 6, 14, 40))
        val p = WatchSleep.pattern(nights + noise, zone)!!
        assertEquals(23 * 60 + 45, p.startMinute); assertEquals(6 * 60 + 45, p.endMinute); assertEquals(4, p.nights)
        val after = listOf(at(2026, 12, 9, 0, 20) to at(2026, 12, 9, 7, 0), at(2026, 12, 10, 0, 40) to at(2026, 12, 10, 7, 10), at(2026, 12, 11, 1, 0) to at(2026, 12, 11, 7, 30))
        assertEquals(45, WatchSleep.pattern(after, zone)!!.startMinute)
        assertNull(WatchSleep.pattern(nights.take(2), zone))
        assertNotNull(WatchSleep.liveWindow(true, at(2026, 12, 26, 23, 0), at(2026, 12, 27, 2, 0), "Asleep"))
        assertNull(WatchSleep.liveWindow(false, at(2026, 12, 26, 23, 0), at(2026, 12, 27, 2, 0), "Asleep"))
    }

    // ---- Backup ----

    @Test fun backupCarriesTheNewData() = runBlocking {
        val T = com.emtiaj.dndscheduler.engine.PrayerTracker
        ctx.getSharedPreferences("v42_tracker", Context.MODE_PRIVATE).edit().clear().commit()
        T.set(ctx, LocalDate.now(), Prayer.FAJR, com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.PRAYED)
        MosquePlaces.add(ctx, MosquePlaces.Mosque("z", "Z", 22.3, 91.8))
        MosquePlaces.setPresence(ctx, MosquePlaces.Presence("z", Instant.now()))
        val json = com.emtiaj.dndscheduler.data.Backup.export(ctx)
        ctx.getSharedPreferences("v42_tracker", Context.MODE_PRIVATE).edit().clear().commit()
        ctx.getSharedPreferences("v50_places", Context.MODE_PRIVATE).edit().clear().commit()
        assertTrue(com.emtiaj.dndscheduler.data.Backup.import(ctx, json) >= 0)
        assertEquals(com.emtiaj.dndscheduler.engine.PrayerTracker.Mark.PRAYED, T.day(ctx, LocalDate.now())[0])
        assertTrue(MosquePlaces.mosques(ctx).any { it.id == "z" })
        assertNull(MosquePlaces.presence(ctx))   // "I'm here now" belongs to the old phone
    }

    @Test fun sharedMapsTextWithCoordinatesNeedsNoInternet() = runBlocking {
        val t0 = System.currentTimeMillis()
        val r = MosqueDirectory.fromShare("Baitul Mukarram National Mosque\nhttps://www.google.com/maps/place/Baitul/@23.72,90.41,17z/data=!3d23.7296!4d90.4126")!!
        assertEquals("Baitul Mukarram National Mosque", r.name)
        assertEquals(23.7296, r.lat, 1e-6)
        assertTrue(System.currentTimeMillis() - t0 < 2000)
    }

    @Test fun posterFileCanBeShared() {
        // FileProvider caches folder paths statically; clear what earlier tests' simulated phones left.
        runCatching { androidx.core.content.FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }.let { (it.get(null) as MutableMap<*, *>).clear() } }
        val dir = java.io.File(ctx.cacheDir, "posters").apply { mkdirs() }
        val f = java.io.File(dir, "probe.png").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        assertEquals("content", uri.scheme)
        assertTrue(uri.toString(), uri.toString().contains("posters"))
    }

    @Test fun mapsLinksToANamedPlaceAreReadFromGooglesPlaceSearch() {
        // What a share from the Maps app opens: a name and Google's place id, no coordinates.
        val opened = "https://www.google.com/maps?q=Baniachang+Raj+Bari+Jame+Mosjid,+Raj+Bari+Masjid,+Baniachong&ftid=0x3751377deb3d5ddd:0xc1b1891c3aebf2c8&entry=gps"
        assertNull(MosqueDirectory.coordsIn(opened))
        assertEquals("0x3751377deb3d5ddd:0xc1b1891c3aebf2c8", MosqueDirectory.ftidIn(opened))
        assertEquals("Baniachang Raj Bari Jame Mosjid, Raj Bari Masjid, Baniachong", MosqueDirectory.queryIn(opened))
        assertNull("coordinates are not words", MosqueDirectory.queryIn("https://maps.google.com/?q=23.81,90.41"))
        // Trimmed from Google's real answer (Dec 2026): two places, the second is ours.
        val body = ")]}'\n[[\"x\",[null,null,null,null,null,[null,null,24.5263,91.3611],\"0x1111:0x2222\",\"Another\"],[null,null,24.5259824,91.360356],\"0x3751377deb3d5ddd:0xc1b1891c3aebf2c8\",\"Baniachang Raj Bari Jame Mosjid\"]]"
        assertEquals(24.5259824 to 91.360356, MosqueDirectory.coordsInPlaceSearch(body, "0x3751377deb3d5ddd:0xc1b1891c3aebf2c8"))
        assertEquals("without an id, the first place", 24.5263 to 91.3611, MosqueDirectory.coordsInPlaceSearch(body, null))
        assertNull("a different place id never matches", MosqueDirectory.coordsInPlaceSearch(body, "0xaaaa:0xbbbb"))
    }

    @Test fun webPagesWithStrayPercentSignsDontBreakTheLinkReader() {
        // 5.0.1 threw here ("100%" isn't valid URL encoding), so every Maps share failed.
        val page = "<html><style>width:100%</style><meta content=\"https://maps.google.com/maps/api/staticmap?center=24.5259%2C91.3603&zoom=16\"></html>"
        assertEquals(24.5259 to 91.3603, MosqueDirectory.coordsIn(page))
        assertNull(MosqueDirectory.coordsIn("<p>50% off</p>"))
    }

    @Test fun onlineSearchLooksForMosquesMappedInDifferentWays() {
        val q = MosqueDirectory.query(24.52331, 91.36042, 5000)
        assertTrue(q.contains("\"religion\"=\"muslim\""))
        assertTrue(q.contains("\"building\"=\"mosque\""))
        assertTrue(q.contains("মসজিদ"))
        assertTrue("only an approximate position is sent", q.contains("around:6000,24.52,91.36"))
        val twice = listOf(MosqueDirectory.Entry(24.5, 91.3, "A", ""), MosqueDirectory.Entry(24.50005, 91.30005, "A building", ""), MosqueDirectory.Entry(24.51, 91.3, "B", ""))
        assertEquals(2, MosqueDirectory.dedupe(twice).size)
    }

    @Test fun mosqueDecisionsHaveRoomForRoughReadings() {
        val m = listOf(MosquePlaces.Mosque("a", "A", 24.5259824, 91.360356))
        fun at(dLatM: Double) = 24.5259824 + dLatM / 111_195.0
        assertEquals(MosquePlaces.Change.ARRIVE, MosquePlaces.decide(m, 120, null, at(150.0), 91.360356, 40f).change)  // 150 m, 40 m rough
        assertNull(MosquePlaces.decide(m, 120, null, at(200.0), 91.360356, 40f).change)
        assertNull("inside, jitter", MosquePlaces.decide(m, 120, "a", at(190.0), 91.360356, 30f).change)
        assertEquals(MosquePlaces.Change.LEAVE, MosquePlaces.decide(m, 120, "a", at(260.0), 91.360356, 30f).change)
        assertNull("too rough to say", MosquePlaces.decide(m, 120, "a", at(400.0), 91.360356, 300f).change)
    }

    @Test fun nearMeFindsVillageMosquesUpToTenKilometresAway() = runBlocking {
        val all = MosqueDirectory.all(ctx)
        // Baniachong, Habiganj: three mapped mosques within 2 km, one more 8.7 km out.
        val near = MosqueDirectory.nearest(all, 24.519, 91.356, 30, 10_000.0)
        assertTrue(near.size >= 4)
        assertTrue(near.first().second < 1_000)
        assertTrue("the 8.7 km one is in reach", near.any { it.second in 8_000.0..9_500.0 })
    }

    @Test fun signedPlaceLinksAreAskedForInReadableForm() {
        val page = "<link href=\"/maps/preview/place?authuser=0&amp;hl=en&amp;q=X&amp;pb=%211m1&amp;sig=AMAb123\">"
        assertEquals("/maps/preview/place?authuser=0&hl=en&q=X&pb=%211m1", MosqueDirectory.embeddedLink(page, "/maps/preview/place?"))
        val esc = "\"/search?tbm=map\\u0026authuser\\u003d0\\u0026q\\u003dmosque\""
        assertEquals("/search?tbm=map&authuser=0&q=mosque", MosqueDirectory.embeddedLink(esc, "/search?tbm=map"))
        val body = ")]}'\n[null,[],null,null,[[3630.4,91.4213036,24.5057024],[0,0,0]],null,[null,null,24.5057024,91.4213036],\"0x1:0x2\"]"
        assertEquals(24.5057024 to 91.4213036, MosqueDirectory.coordsInPreviewPlace(body))
        val rows = "[null,null,24.5057024,91.4213036],\"0x37514766ae042c47:0x2f901a597fd9baa2\",\"Baitul Ahrar Jame Mosjid Gunoi\",x,[null,null,24.5046,91.4237],\"0x1:0x2\",\"\\u09ab\\u0995\\u09bf\\u09b0 \\u09ac\\u09be\\u09a1\\u09bc\\u09bf\""
        val list = MosqueDirectory.parseGooglePlaces(rows)
        assertEquals(2, list.size)
        assertEquals("Baitul Ahrar Jame Mosjid Gunoi", list[0].nameEn)
        assertEquals("ফকির বাড়ি", list[1].nameBn)
    }
}
