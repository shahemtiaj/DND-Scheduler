# Changelog

## 3.0.0 (versionCode 3)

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

### New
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
- 34 new tests: engine actions, widget logic and taps on every home screen button.
- Screenshots of every screen and every widget in English/Bangla and light/dark.

## 2.0 (versionCode 2)
Full rebuild: repeating schedules, Salah Silence, Quick Focus, 24-hour dial, Insights, three widgets, Quick Settings tile, English and Bangla.
