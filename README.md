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
  <img src="docs/screenshots/v3/02_quick_focus.png" width="19%">
  <img src="docs/screenshots/v3/03_schedule_menu.png" width="19%">
  <img src="docs/screenshots/v3/05_dark.png" width="19%">
  <img src="docs/screenshots/v3/06_bangla.png" width="19%">
</p>

<p align="center">
  <img src="docs/screenshots/v3/07_widgets.png" width="96%" alt="The seven home screen widgets">
</p>

---

## What's new in 3.0

Version 3 is about making every button do what it says. See [CHANGELOG.md](CHANGELOG.md) for the full list.

- **Buttons that work every time.** In 2.0, Quick Focus, End and the master switch sometimes did nothing, because background actions read old settings. Fixed at the root, with tests that tap every button on the home screen.
- **Shows the phone's real state.** If Do Not Disturb was turned on from Quick Settings or another app, the home screen says so and offers to turn it off. Quick Focus can take over from it.
- **Clear feedback** after every action, with Undo where it makes sense.
- **A visible ⋯ menu** on each schedule for Edit, Skip next, Duplicate and Delete.
- **"Coming up"** list for the next 24 hours, and +15 / +30 / +1 h buttons while Quick Focus is running.
- **4 new widgets** (7 in total): Next prayer, Week schedule, One-tap DND (1×1) and Focus stats.
- **Salah Silence** now covers all 64 district towns of Bangladesh (80 cities in total) and shows times in the city's own time zone.
- The Haptics switch now works, and the time wheels no longer jump back to an old value.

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

Release builds must be signed with the original upload key. The keystore is not part of this repository.

## Permissions

Do Not Disturb access · Alarms & reminders · Notifications · Run at startup

The app has no internet access, no ads and no tracking. Your schedules stay on your phone.

## Author

**Shah Emtiaj**: [shahemtiaj.com](https://shahemtiaj.com) · [GitHub](https://github.com/shahemtiaj)

## License

MIT. Inter typeface © The Inter Project Authors, SIL Open Font License 1.1.
