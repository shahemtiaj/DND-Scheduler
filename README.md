<p align="center">
  <img src="docs/icon.png" width="112" alt="DND Scheduler icon">
</p>

<h1 align="center">DND Scheduler: Focus &amp; Sleep</h1>

<p align="center">
  Puts your phone into Do Not Disturb on a schedule (for sleep, work, study and prayer) and turns it back off on its own.
</p>

<p align="center">
  <a href="https://play.google.com/store/apps/details?id=com.emtiaj.dndscheduler"><b>Get it on Google Play</b></a>
  ·
  <b>v3.0.0</b> · Android 7.0+ · English &amp; বাংলা · Works offline
</p>

<p align="center">
  <img src="docs/screenshots/v3/01_home.png" width="19%">
  <img src="docs/screenshots/v3/02_salah.png" width="19%">
  <img src="docs/screenshots/v3/03_ramadan.png" width="19%">
  <img src="docs/screenshots/v3/04_automations.png" width="19%">
  <img src="docs/screenshots/v3/05_about.png" width="19%">
</p>

<p align="center">
  <img src="docs/screenshots/v3/07_widgets.png" width="96%" alt="The seven home screen widgets">
</p>

---

## What's new in 3.0

The biggest update yet. Full list in [CHANGELOG.md](CHANGELOG.md).

**Salah, anywhere**
- A new Salah tab with a live "next prayer" ring and today's five times.
- Search about 7,000 cities worldwide (offline) or use the phone's location once.
- Bangladesh follows the **Islamic Foundation** timetable (18° Fajr and Isha, Hanafi Asr, 3 minutes of caution on Fajr, Dhuhr and Maghrib). Other countries get their own method automatically: Umm al-Qura, Diyanet, JAKIM, MUIS, Kemenag, ISNA, MWL and more.
- Quiet at your **mosque's jamaat time**: set each jamaat as a fixed time or minutes after adhan, and the phone goes quiet 15 minutes before until 15 minutes after (adjustable). Or quiet from adhan for 30 minutes. Heads-up 5 minutes before, with "Skip this one".
- Ramadan mode: Sehri and Iftar countdown, extra quiet for Taraweeh. Hijri date everywhere.

**Focus and automations**
- Focus timer (25/5 × 4, adjustable).
- Sleep when charging at night, quiet during calendar meetings, bedtime wind-down nudge.
- Vacation pause that can keep Salah Silence running.
- Important calls: choose who still gets through in Priority only.

**Everyday**
- New home screen with Quick start, live status chips and a Salah card.
- Live notifications with a progress bar for Quick Focus, the timer and every quiet window (promoted live updates on Android 16).
- Missing permissions are asked for when the app opens. Rate and More apps open Google Play directly.
- A short, skippable tour for new users. Google Play in-app updates and a "What's new" sheet.
- Backup and restore. 7 home screen widgets. Every home screen button fixed and covered by tests.

## What was new in 2.0

The app was rebuilt from scratch with a new design, a new Moon Dial icon and many new features.

- **Repeating schedules**, each with its own focus level (Priority only / Alarms only / Total silence), day presets and "skip next"
- **Salah Silence**: prayer times are calculated offline (38 cities), with a longer window for Jumu'ah
- **Quick Focus**: 15 min to 2 h, until your next alarm, or no end, with a live countdown notification
- **24-hour dial** on the Today screen to see your whole day at a glance
- **Insights**: weekly chart and focus streaks
- **Home screen widgets** (Quick Focus, Status dial, Up next) and a **Quick Settings tile**
- **English and Bangla**, light and dark themes
- **Respects manual changes**: it never turns DND off unless it was the one that turned it on

## Tech stack

Kotlin · Jetpack Compose · Material 3 · Room · Glance widgets · WorkManager · AlarmManager

```
app/src/main/java/com/emtiaj/dndscheduler/
  engine/    FocusPlanner (pure logic), FocusEngine (applies DND), PrayerTimes, alarms, safety worker
  data/      Room database (v5, with migration from older versions), settings
  ui/        Compose screens: today, editor, insights, settings, onboarding, components, theme
  widget/    7 Glance widgets    tile/  Quick Settings tile      notify/  notifications
```

## Build

1. Open the project in Android Studio and let Gradle sync.
2. Run the `app` configuration on a device or emulator (Android 7.0 / API 24 or newer).
3. Unit tests: `./gradlew testDebugUnitTest`
4. Screenshots: `./gradlew testDebugUnitTest --tests '*ScreenshotTest*' -Proborazzi.record=true`
5. Widget renders: `./gradlew testDebugUnitTest --tests '*WidgetRenderTest*' -Proborazzi.record=true` (written to `app/build/outputs/widgets`)
6. Release bundle: `./gradlew bundleRelease`, then sign it in Android Studio (Build → Generate Signed Bundle)
7. Test build that installs next to the Play version: `./gradlew assemblePreview` (package `com.emtiaj.dndscheduler.preview`, debug-signed)

Release builds must be signed with the original upload key. The keystore is not part of this repository.

## Permissions

Do Not Disturb access · Alarms & reminders · Notifications (and promoted live updates on Android 16) · Run at startup · Approximate location and Calendar (optional, only if you turn those features on)

The app has no internet access, no ads and no tracking. Your schedules stay on your phone.

## Author

**Shah Emtiaj**: [shahemtiaj.com](https://shahemtiaj.com) · [GitHub](https://github.com/shahemtiaj)

## License

MIT. Inter typeface © The Inter Project Authors, SIL Open Font License 1.1.
