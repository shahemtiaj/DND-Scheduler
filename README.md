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
  <b>v2.0</b> · Android 7.0+ · English &amp; বাংলা · Works offline
</p>

<p align="center">
  <img src="docs/screenshots/01_quiet_hours.png" width="19%">
  <img src="docs/screenshots/02_schedules.png" width="19%">
  <img src="docs/screenshots/04_salah.png" width="19%">
  <img src="docs/screenshots/05_insights.png" width="19%">
  <img src="docs/screenshots/07_widgets.png" width="19%">
</p>

---

## What's new in 2.0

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
  widget/    Glance widgets      tile/  Quick Settings tile      notify/  notifications
```

## Build

1. Open the project in Android Studio and let Gradle sync.
2. Run the `app` configuration on a device or emulator (Android 7.0 / API 24 or newer).
3. Unit tests: `./gradlew testDebugUnitTest`
4. Screenshots: `./gradlew testDebugUnitTest --tests '*ScreenshotTest*' -Proborazzi.record=true`

Release builds must be signed with the original upload key. The keystore is not part of this repository.

## Permissions

Do Not Disturb access · Alarms & reminders · Notifications · Run at startup

The app has no internet access, no ads and no tracking. Your schedules stay on your phone.

## Author

**Shah Emtiaj**: [shahemtiaj.com](https://shahemtiaj.com) · [GitHub](https://github.com/shahemtiaj)

## License

MIT. Inter typeface © The Inter Project Authors, SIL Open Font License 1.1.
