# Changelog

## 5.0.4 (versionCode 12)
- Location disclosure rewritten for Google Play's Prominent Disclosure rule. Before Android asks for location, the app now says plainly that it collects and uses location data, for what (auto-silence at saved mosques, also when the app is closed or not in use, and finding mosques near you), that an approximate position (about 1 km) is sent to Google Maps and OpenStreetMap for the mosque search, and that it is not stored by us, sold or used for ads. "Agree" and "No thanks", with a link to the privacy policy.
- New: the online mosque search asks first. If you haven't agreed yet, "Mosques near me" and "Search a wider area" explain what is sent and offer "Built-in list only", which searches only the list on your phone.
- New: "Use my location" for prayer times explains, before Android's prompt, that the location is read once to find your city and stays on your phone.

## 5.0.3 (versionCode 11)
- Fixed: mosques shared from the Google Maps app (links like maps.app.goo.gl/…, which open a named place with no coordinates) are now read with their exact spot. The app loads the place's details the way the Maps page does, asks for them in readable form (signed links come back in a binary format) and unpacks gzip answers itself. Tested 30 times in a row on a real shared link.
- Fixed: "Mosques near me" now lists the mosques Google Maps knows around you (in Gunoi, Habiganj, twenty within 3 km where OpenStreetMap has none within 5 km), together with OpenStreetMap and the built-in list. Only a position rounded to about 1 km is sent. "Search online" is now "Search a wider area".
- Privacy policy updated for the Google Maps search.

## 5.0.2 (versionCode 10)
- Fixed: auto-silence at mosques. Google Maps shares of a named place (the usual share from the Maps app) carry no coordinates; the app now looks the place up by its Google place id, so they work. Pages with a stray "%" no longer break the link reader.
- Fixed: mosques weren't found in many towns and villages. "Mosques near me" now looks up to 10 km in the built-in list and searches OpenStreetMap by itself when the list has none close by; online search widens from 2 to 5 to 10 km, also finds mosques mapped as buildings or by name, and tries three servers.
- More reliable arrival and leaving: on top of Google's geofences, the app checks the phone's location every 15 minutes while the feature is on (GPS only near a saved mosque), every 5 minutes while you're at a mosque, and when a prayer's quiet time starts. Rough readings never switch the sound on and off.
- New on the mosques screen: "Watching your mosques" shows the last check and your distance to the nearest saved mosque, with a "Check now" button. If the phone's location or Google Location Accuracy is off, it says so and turns it on in one tap.
- Only an approximate position (about 1 km) is sent to OpenStreetMap when searching online.
- Simplified Chinese (thanks to @ys1907), and special nights that already passed no longer show "In -1 days".
- Privacy policy rewritten in full (location, Health Connect, activity, calendar, notifications, online requests), with a link from the app.

## 5.0.1 (versionCode 9)
- New: Sleep tracker page (Settings › Sleep tracker, also from Automations and search). Last night's sleep with the app it came from, the past week on an 8 pm to noon chart, your usual hours, "Keep it matched", the live "Quiet when I fall asleep" switch, a quiet morning summary, and the watch setup, all in one place.
- Sleep is now checked every 30 minutes in the background (WorkManager) while a Health Connect watch is chosen, not only when the app is open. Android 14+ asks for "read in the background" once; older phones read when the app opens.
- Works the same for every watch brand: nights from the chosen watch's own apps come first (Mi Fitness and Mi Health for Xiaomi, Samsung Health, Zepp, Fitbit, Garmin Connect, Huawei Health…), copies of the same night from a second app are dropped, naps under 2 hours are ignored, and app names are shown instead of package names.
- Reliability: the steps now depend on the phone maker. Autostart shows only on phones that have it (Xiaomi/Redmi/POCO, Oppo/realme, OnePlus, Vivo/iQOO, Huawei/Honor, Tecno/Infinix/itel, Asus); Samsung gets "Never sleeping apps"; Pixel, Motorola, Nokia and others only need the battery step.
- Reliability: Xiaomi, Redmi and POCO phones report autostart, so it ticks itself the moment you turn it on. Steps no phone can report (lock in recent apps, autostart elsewhere) tick themselves after 4 on-time changes over 2 days; two late changes in a week bring them back. You can still tick them yourself.

## 5.0.0 (versionCode 8) "Sukoon"
- New: Auto-silence at mosques. Geofences (Google Play services, 80–250 m, default 120 m) around up to 30 saved mosques; arriving turns quiet on (Priority by default), leaving turns it off, with a 3-hour safety cap. Option "Only around prayer times" for homes and shops next to a mosque. Mosques come from 12,246 Bangladesh mosques built in (OpenStreetMap, ODbL, assets/mosques_bd.tsv, about 0.2 MB once compressed in the APK), an online OpenStreetMap search anywhere, a place shared from Google Maps (coordinates read from the link, short links opened), or "I'm at the mosque now". Needs precise + background location, behind a prominent disclosure. Geofences come back after reboot and update.
- New: Islamic calendar screen (Hijri month grid with Gregorian dates, upcoming days): New Year, Ashura, Shab-e-Miraj, Shab-e-Barat, Ramadan, Laylatul Qadr odd nights, Eid ul-Fitr, Arafah, Eid ul-Adha, white days. Optional quiet on special nights (after Isha until Fajr). Reminders: fasting the evening before (Ashura, Arafah, optional white days), Surah Al-Kahf on Friday at 8:30, "get ready for Jumu'ah" 75 minutes before, and a note on the evening of special nights.
- New: Sleep from your watch. Health Connect sleep sessions (Mi Fitness, Zepp, Samsung Health, Fitbit…) give the usual bedtime and wake-up (median of the last two weeks, 3+ hour nights); one tap or "Keep it matched" (daily) moves the Sleep schedule. "Your watch" picker (Xiaomi/Redmi, Wear OS, Samsung, Amazfit, Fitbit, Garmin, Huawei/Honor, other, none) with each brand's own setup steps (open Mi Fitness/Zepp/Samsung Health…, allow Health Connect, check last night's sync with the app it came from). "Quiet when I fall asleep" is live from the Wear OS watch app (:wear module, Health Services asleep state) on Wear OS watches; for every other brand it uses the phone's own sleep detection (Play services Sleep API): two readings in a row of 75%+ near the usual bedtime learned from the watch's nights (90 minutes before bedtime to wake-up), 85%+ at other night hours (8 pm to 6 am), never in the day; 30% or less turns it off (14-hour cap).
- New: Qaza planner (daily goal 0–10, progress ring, days to finish) and milestones (3, 7, 21, 40, 100, 365-day streaks; all qaza made up) with a notification and a shareable 4:5 card.
- New: Quiet while driving (Activity Recognition transitions, IN_VEHICLE; 4-hour cap).
- New: Summary after quiet time (notification listener): counts of calls, messages and other notifications and the top apps, shown once when quiet ends. Only counts are kept.
- New: Prayer tracker widget (tap to mark) and Hijri date widget.
- New: Sehri alarm in the Ramadan card: pick 30, 45, 60 or 90 minutes before Sehri ends; the Clock app opens with a daily alarm early enough for every remaining day of Ramadan.
- Heads-up before a prayer is now a live countdown (chronometer; promoted on Android 16).
- Backup now also includes the tracker, saved mosques, calendar, milestones and automation choices.
- Privacy policy updated for location, activity, Health Connect, notification access and the two online features. INTERNET permission added (online mosque search and Google Maps links only).
- TRANSLATING.md and a "Help translate" row in About.

### Easier to use
- Search at the top of Settings finds any setting or feature in English or Bangla ("qibla", "কিবলা", "battery", "গাড়ি") and goes straight to it.
- Salah tab: today's times now come right after the next prayer. The tracker shows today's five prayers and the streak; history, stats and the qaza goal open with one tap. Qibla, mosques, the Islamic calendar and the poster sit together in one Tools grid.
- "Ask after each prayer" moved to Salah › Setup with the other Salah settings.
- Settings lists Auto-silence at mosques and the Islamic calendar under Prayer and quiet.
- Home: "Coming up" shows the next three (always including the next prayer), with "Show all".
- Insights greets new users with a short note instead of a page of zeros. The Islamic calendar groups the Laylatul Qadr nights into one row, shows Bangla digits in dates, and its day grid no longer clips the small Gregorian dates. Saved mosques open on the map instead of showing coordinates. Rows show their whole description.
- Reliability: a new list of features that are on but still miss a permission (location, physical activity, notification access, Health Connect), each one tap from its fix.

## 4.2.0 (versionCode 7) "Ramadan-ready"
- New: Prayer tracker on the Salah tab. Tap a prayer to mark it prayed, missed, or clear it. A streak counts whole days with all five done (an unfinished today doesn't break it). A 30-day grid, the best streak, 30-day percentage, and qaza still owed with "Made one up" (clears the oldest first). Optional quiet "Did you pray Asr?" notification with Prayed / Missed when each prayer's silence ends (not for Tahajjud or Eid). Kept on the phone only.
- New: Qibla compass (rotation sensor plus magnetic declination, so it points to true north) with "Turn left/right N°", a vibration when facing the Qibla, a calibration hint, and the distance to the Kaaba. Phones with no compass get the bearing in degrees.
- New: Mosque poster. A print-ready A4 image (150 dpi) of the jamaat times and Jumu'ah, with the mosque code as a QR. Shared as a PNG.
- New: Smart suggestions. If Quick Focus or the timer started within the same half hour on 4+ different days in the last 3 weeks, and no schedule covers that time, the home screen offers an every-day schedule (Undo available; "Not now" hides it for 30 days).
- New: Travel prompt. When the phone's time zone changes and the prayer city's clock differs, a notification and a home card offer a city in the new zone (the nearest city if location was already allowed, otherwise the main city of that zone). "Keep my city" stops asking for that zone.
- New: "I'm at the mosque". One tap silences the phone until the current prayer's quiet time ends (or the next one, if it starts within the hour), plus 10 minutes; otherwise 45 minutes. Works even with automatic Salah silence off. On the home card (when Salah silence is on), on the wide Salah widget, and as an app-icon shortcut. The notification, home card and widgets call it "I'm at the mosque".
- New: Tahajjud silence (off by default): a set length ending a set time before Fajr.
- New: Eid prayer silence (on by default) on Eid ul-Fitr and Eid ul-Adha mornings, from the Hijri date; time and length are adjustable (default 8:00 for 1 hour).
- New: app-icon shortcuts (long-press): Quiet for your usual length, I'm at the mosque, Sleep now.
- Phone check-up: Xiaomi/HyperOS opens the app's own page first (Autostart and battery on one screen); new battery pages for Oppo/realme (ColorOS) and Vivo/iQOO.
- New: crash report. If the app crashes, the next start offers to send a short report (version, phone, Android version, error) by email. Nothing is sent unless you tap Send.
- Tests: V42FeaturesTest (Tahajjud and Eid windows, Eid dates in 2027, saved settings, mosque timing rules, the mosque button, crash log).

## 4.1.0 (versionCode 6)
- Fixed: crash on opening the app on some phones (Xiaomi HyperOS): the splash-screen library fails when a custom exit animation is set and the system gives no icon view. The app now fades in by itself instead.
- Fixed: widget buttons did nothing on phones that block background broadcasts to a sleeping app (Xiaomi, Oppo, Vivo with Autostart off). Every widget button now opens an invisible screen that does the job and closes at once, and shows a short confirmation. Covered by tests that tap the real rendered buttons.
- Widgets redesigned ("Night Glass"): rich gradients per family (cobalt for focus, emerald with a mosque skyline for Salah, indigo with stars for Bedtime), two soft lights that drift in circles behind them (faster while quiet), glass shine, glass orb with a turning ring, big numbers, pill buttons.
- Home: when nothing is running, the top card has one-tap lengths (30m / 1h / 2h / More), so going quiet takes one tap from the top.
- Floating glass tab bar with a sliding highlight.
- Widgets come alive: a slow comet ring turns around the moon while quiet (Quick Focus, One-tap), a dot sends out pings for "quiet now" (Status, Up next, Prayer, Salah times, Bedtime), and info lines take turns sliding up (next prayer / quiet from / Hijri date, alarm / hours of sleep, "tap a time" / what is next). All run by the launcher, with no extra updates.
- App: going quiet spreads the night colour out from the dial like ink, stars twinkle on the card, the moon floats; stats count up, the week chart and reliability days grow in, the score ring fills; schedule cards slide into place and fade when switched; the splash screen's moon grows and fades into the app.
- Onboarding: "What should go quiet?" now has a slowly circling picture whose icons light up as you choose.
- Widgets: every widget reloads its data right after a tap. Before, Android kept the old widget session alive for about a minute, so Start/End looked like they did nothing.
- Widgets: live countdown that ticks every second (a Chronometer, so no extra updates or battery).
- New widgets: Bedtime (time to bed, Sleep now, wake time) and Salah times (all five in one row).
- Motion: home cards slide in once, the dial draws itself in and its "now" dot breathes, a slow light moves behind the hero while quiet, the hero countdown rolls each second, the Salah ring fills in, tabs hop, light haptics on start/stop. All of it is off when the phone's "Remove animations" setting is on.

- Every Bangla line rewritten in everyday Bangla, based on how Bangladeshi news sites, Islamic pages and users write about phones. Prayer names follow the Islamic Foundation: জোহর and ইশা (were যোহর and এশা).
- The reliability log shows prayer names in the app's current language, including older entries.
- Ramadan: the next-prayer widget counts down to Sehri's end and to Iftar.
- New home card when silence started or ended late at least twice in a week, naming the fix for that phone brand.
- Reliability screen: a 14-day strip of on-time, late and failed days.
- Home: when nothing is silent, the hero names the next quiet time.
- Developer page: story up to 4.1, what's coming next, thanks to testers, and "Report a problem" that attaches the reliability log.
- Google Play's own review card, once, after two good weeks; Play's full-screen update when an update has waited 14 days.
- Newer androidx.fragment (Play flagged 1.1.0 as outdated); removed deprecated status/navigation bar colours.

## 4.0.0 (versionCode 5)

The release is about one thing first: prayer silence that starts and ends on time on every phone. 3.0 could start a few minutes late, sometimes not start at all, and sometimes never switch off. The causes were found in the code and each one is fixed.

### Reliability (the 3.1 plan, shipped inside 4.0)
- **The app's own Do Not Disturb modes** (Android 10+): "Salah time", "Sleep" and "Focus time" (plus "alarms only" / "total silence" variants when used). The app turns its own mode on and off instead of flipping the phone's global DND switch, so a phone that reports a slightly different filter (Xiaomi turns "Alarms only" into "Priority"; Android 15 mixes modes) can no longer look like a hand change and stop the app from ending the window. Your own DND and other modes stay untouched.
- **Clock-style alarms** for every start and end (`setAlarmClock`), which Android never postpones and which wake the phone from deep sleep. Reminders, live-card updates and checks use their own alarms, so they can never push a start back. Can be turned off in Settings → Reliability.
- **The next three changes are planned**, not just the next one, so one lost alarm can't break the chain.
- **Switch first, everything else after**: DND changes before notifications, widgets and history are updated.
- **A check one minute after every change**: if the phone isn't in the right state it is fixed and logged.
- **Turning it off by hand skips only that window**; the next prayer starts as usual. A mode switched off in the phone's settings is respected and shown on the home screen.
- **Phones that ignore DND modes** are detected on the first try and fall back to the classic switch (with the 3.0 bug fixed: only "DND is off" counts as a hand change).
- **Reliability screen** with a setup score: DND access, Alarms & reminders, notifications, battery, background limits, and for Xiaomi, Oppo, Realme, Vivo, Samsung, Huawei, OnePlus and Transsion phones the exact autostart and battery pages plus "lock in recent apps" steps.
- **Reliability log**: every planned start and end with when it ran, how late, and why anything was skipped. Kept 14 days on the phone; can be shared as plain text.
- **Home screen warning** when something will make prayers late (Alarms & reminders off, a mode switched off, background limits), and a gentle "Finish phone setup" nudge on phones that stop apps.
- Upgrading in the middle of a window hands 3.0's classic switch back cleanly; Android 15's leftover "DND Scheduler" mode from 3.0 is removed once.
- Oldest Android supported is now 8.0.

### New
- **Summer and Ramadan mosque timetables**: save each once; the app switches on the dates you set (Bangladesh summer defaults included).
- **Share mosque times by QR code or message**: others read the QR with their phone's own camera and share the text to the app, or paste the message. No scanner library, no camera permission, no internet.
- **Update popup**: when Google Play has a newer version, a popup offers it (once per version, then at most every 3 days; "Later" always works). Play downloads it in the background and the popup offers a restart when it's ready.
- **+10 minutes** for a running prayer or schedule, from the home card, the notification and the widgets.
- **Who can reach you**: calls, messages, repeat callers, priority conversations, alarms and media for the app's modes only; the phone's own DND settings stay as they are.
- **Calm screen** (Android 15+): grey screen, dim wallpaper and dark theme while the app keeps you quiet, for prayer, sleep or focus.
- **Friday summary**: prayers kept quiet, focus time and whether everything ran on time.
- **Kalpurush** ships inside the app (SIL Open Font License) for Bangla text, so every phone shows the same letters; English stays in Inter.

### Redesign
- **Home**: one status card with "+10 min" and "Turn off now", one-tap Quick Focus with every other option in a sheet, the day's plan as a simple list, status chips gone.
- **Salah**: Today (next prayer, five prayers) and Setup (three numbered steps: place, mosque times, how long), a guided three-step setup the first time Salah Silence is turned on, calculation settings under "More".
- **Settings**: reliability first, then Prayer and quiet, Automations, App, Support; backup, haptics, wallpaper colours and the tour under "More settings".
- **First run**: what the app does, what should go quiet (prayer times, your own schedules or both), permissions with ticks.

## 3.0.0 (versionCode 4)

Location hardware is optional (the app falls back to city search), so no phone or tablet that ran 2.0 loses updates. Build 3 was uploaded to Play but never released.

### New
- **Quiet at your mosque's jamaat time.** Choose "At jamaat" and set each prayer's jamaat as a fixed time (Fajr 6:00, Dhuhr 1:30, Asr 4:00, Isha 7:00 by default in Bangladesh) or minutes after adhan (Maghrib 5 min). The phone goes quiet 15 minutes before and comes back 15 minutes after; both are adjustable, Jumu'ah has its own time and lead. A jamaat set earlier than the adhan or past the prayer's end is kept inside the prayer's time. Bangladesh starts in jamaat mode, other countries at adhan.
- **Permissions asked when the app opens**: a short sheet lists what is missing (DND access and notifications every time until allowed; alarms and battery at most once a week) with an Allow button for each.
- **Live notifications**: Quick Focus, the focus timer and every schedule or prayer window show a line that fills as time passes, with the window's own icon riding along it (mosque, moon, stopwatch, bolt, calendar) and a "quiet" bell at the start and a "rings again" bell at the end. At jamaat time the line is split at the jamaat with a gold dot marking when it starts, and the notification shows the jamaat time. The timer shows each round and break. The line moves every 15 seconds for short windows and once a minute for long ones, only while the screen is on. On Android 16 they are promoted live updates with a time-left chip in the status bar.
- **Bangla rewritten in everyday language.** Every Bangla line was checked again. Common words people already use (সেটিংস, নোটিফিকেশন, পারমিশন, অ্যাপ, অপশন, ব্যাকআপ, আপডেট, ডিলিট) are kept as they are, formal words like স্বয়ংক্রিয়, নীরব and বিজ্ঞপ্তি are gone, "সাইলেন্ট" is used throughout, and the developer name is শাহ ইমতিয়াজ.
- **Salah tab** with a live "next prayer" ring, today's five times, and every prayer setting in one place.
- **Prayer times anywhere**: about 7,000 cities worldwide (works offline) or the phone's location, asked once and kept on the phone.
- **Islamic Foundation Bangladesh** timetable for Bangladesh: 18° Fajr and Isha, Hanafi Asr, and 3 minutes of caution on Fajr, Dhuhr and Maghrib (checked against the published Dhaka times to within 2 minutes). Other countries get their own method automatically: Umm al-Qura, Diyanet, JAKIM, MUIS, Kemenag, ISNA, MWL, Egypt, Gulf, Dubai, Kuwait, Qatar, Tehran, UOIF, Russia, Karachi. You can still choose by hand.
- **Quiet from adhan for 30 minutes** by default. v2 users who never changed the timing are moved to the new default; custom timings are kept.
- **Ramadan mode** (auto by Hijri date, or on/off): Sehri and Iftar card with countdown, extra quiet for Taraweeh after Isha, Umm al-Qura's 120-minute Isha in Ramadan.
- **Hijri date** on the home screen, Salah tab and Next prayer widget, with a ±2 day adjustment for local moon sighting.
- **Heads-up 5 minutes before prayer silence**, with "Skip this one".
- **Focus timer**: rounds of focus and break (25/5 × 4 by default, all adjustable), live card and notification, DND only during focus.
- **Sleep when charging**: plugging in at night starts sleep mode until morning.
- **Quiet during meetings**: calendar events (busy only, all-day and declined events skipped), read on the phone only.
- **Bedtime wind-down** nudge before your sleep schedule, with "Start now".
- **Vacation pause**: pause every schedule through a date, optionally keeping Salah Silence on.
- **Important calls**: choose who gets through in Priority only (anyone, contacts, starred), repeat callers, alarms, media and more, right inside the app.
- **Backup and restore** of schedules and settings to a file.
- **New home screen**: greeting with the date and Hijri date, Quick start card, live status chips, Salah card.
- **Short spotlight tour** for new users (4 steps, skippable, can be replayed from Settings).
- **Google Play in-app updates** (flexible flow) and a "What's new" sheet after updating.
- **New About the developer** page and an updated privacy policy (location and calendar explained).
- No dash characters anywhere in the app's text.

### Fixed
- **Bangla titles broke in the middle of words** ("নামা / জ", "সেটিং / স") on Xiaomi and other phones. The English font's tight letter spacing made Android measure Bangla words narrower than it drew them. Bangla now uses normal spacing and taller lines, never hyphenates, and big titles stay on one line, shrinking slightly if needed.
- **Asks for your mosque's times** when Salah Silence is turned on: a short popup explains that calculated times may not match the local mosque, with a button that switches to jamaat times and scrolls to them.
- **Bangladesh is always on Islamic Foundation + Hanafi** by default, including phones upgraded from v2 that had saved another method or Shafi'i Asr (switched once; later choices are kept). The Asr setting now shows Hanafi or Shafi'i directly instead of "Auto".
- **Rate and More apps now open Google Play itself**, not the phone maker's own store (Xiaomi, Oppo, Vivo, Huawei and Samsung phones redirected market links).
- About page photo was cropped too tight; the full photo now sits inside a slowly turning Moon Dial ring with a soft glow.
- Time ranges no longer break across lines in the middle ("5:45 -" / "6:15 AM").
- Every switch and +/- button now has a name for TalkBack.
- **Quick Focus, End and the master switch sometimes did nothing.** Background actions read settings from a cache that had not caught up yet, so the app re-planned with old values and left Do Not Disturb unchanged. Settings are now read straight from storage and the cache updates the moment something is saved. Covered by new tests that run actions on a background thread.
- Quick Focus did nothing when DND was already on from Quick Settings or another app. It now takes over.
- **Turn off now** only paused the schedule when DND had been turned on elsewhere. It now always turns DND off.
- Without DND access, Quick Focus pretended to start. The app now asks for access first.
- The home card showed the app's plan instead of the phone's real DND state.
- Skip next did nothing while automatic schedules were off. It is now disabled with a reason.
- The Haptics switch had no effect.
- Time wheels in the schedule editor jumped back to an old value after changing another wheel or picking a template.
- Fast taps on +/− in Salah Silence could be lost.
- The Quick Settings tile showed "on" while a schedule was paused, and tapping it did nothing.
- Widgets showed the plan instead of the real DND state.
- Prayer times in widgets mixed the phone's time zone and the city's time zone.

### Also new
- Four new widgets: **Next prayer**, **Week schedule**, **One-tap DND (1×1)** and **Focus stats**, with picker previews. There are now seven widgets.
- Visible ⋯ menu on each schedule: Edit, Skip next (with the reason when it can't), Duplicate, Delete.
- Short confirmations after every action, with Undo.
- "Coming up" list for the next 24 hours.
- While Quick Focus runs, the quick buttons become +15 min, +30 min and +1 h.
- "Paused" state on the home card with a Resume button.
- "What's new in 3.0" sheet after updating.
- Salah Silence: all 64 district towns of Bangladesh (80 cities in total). The city list shows full country names.
- Insights and the stats widget count the session that is running now.
- Widgets that show time refresh every 5 minutes, only while one of them is on the home screen (no wake-ups).

### Under the hood
- One shared `FocusStatus` for the app, widgets and tile, so they always agree.
- 85 unit and UI tests (engine actions, prayer times against the IFB timetable, Hijri, focus timer, vacation, charging, reminders, backup, settings migration, city search, every home screen button, the Salah tab, Automations and Important calls).
- Screenshots of every screen and every widget in English/Bangla and light/dark.

## 2.0 (versionCode 2)
Full rebuild: repeating schedules, Salah Silence, Quick Focus, 24-hour dial, Insights, three widgets, Quick Settings tile, English and Bangla.
