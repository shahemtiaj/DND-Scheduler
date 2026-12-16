# Changelog

## 3.0.0 (versionCode 3)

### New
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
