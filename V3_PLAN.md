# DND Scheduler v3.0.0 Plan

Goal: every button does what it says, the app explains itself, and there are more widgets.
Version: 3.0.0 (versionCode 3).

## 1. Bugs found in v2.0 (audit of every screen)

### Home (Today) screen
| # | Bug | What the user sees | Fix |
|---|-----|--------------------|-----|
| H1 | If DND was already on (turned on from Quick Settings or another app), Quick Focus never takes over | Tapping 30 min / 1 h seems to do nothing; then **End** does nothing because the app never owned DND | Taps on Quick Focus, End and Turn off now always take control of DND |
| H2 | **Turn off now** while DND was turned on outside the app only "pauses" internally | Button looks dead, DND stays on | Turn off now always turns DND off |
| H3 | Without DND access, Quick Focus pretends to start | Card says Quick Focus, but the phone isn't quiet | Ask for access first (one-tap sheet), never fake it |
| H4 | The card shows the app's plan, not the phone's real DND state | "Off" while the phone is actually in DND | Card reads the real DND state and offers "Turn off" when DND is on from elsewhere |
| H5 | Skip, Duplicate and Delete exist only behind a hidden long-press | People think these features don't exist | Visible ⋯ button on every schedule card (long-press still works) |
| H6 | Skip next silently does nothing when Automatic schedules is off | Menu item does nothing | Disabled with a reason |
| H7 | No feedback after actions | Users can't tell if a tap worked | Short confirmations ("Quiet for 30 min, until 9:40 PM", "Skipping tonight's Sleep", "Paused until 6:30 AM" with Undo) |

### Schedule editor
| # | Bug | Fix |
|---|-----|-----|
| E1 | Time wheels remember old values: change minutes, then hours, and the minutes jump back (same with AM/PM) | Wheels always use the latest value |
| E2 | Picking a template while a wheel is open leaves the wheel showing the old time | Wheel re-syncs to the new value |

### Settings / Salah Silence
| # | Bug | Fix |
|---|-----|-----|
| S1 | **Haptics** switch does nothing (vibration is always on) | Respect the setting everywhere |
| S2 | Tapping +/− fast in Salah Silence (or quick toggles) loses taps, because settings save in the background | Save instantly, then re-plan |
| S3 | Habiganj and most districts are missing from the city list | Add all 64 district towns of Bangladesh |

### Quick Settings tile / widgets
| # | Bug | Fix |
|---|-----|-----|
| T1 | While a schedule is paused, the tile still shows "on" and tapping it does nothing | Tile uses the same "paused" logic as the app |
| W1 | Widgets show the plan, not the real DND state | Show real state |

## 2. Make it more user friendly
- Clear hero card: big status, what's on, until when, and one obvious action.
- "Coming up today" list on the home screen.
- Every icon-only button gets a label for TalkBack.
- "What's new in 3.0" sheet after updating.
- Bangla text checked for natural wording.

## 3. New widgets (4 → 7 total)
1. **Next prayer**: next prayer name, time and countdown, plus whether Salah Silence will quiet it. Tap opens Salah Silence.
2. **Week schedule**: 7 rows, one per day, with the quiet hours drawn as bars on a 24-hour track.
3. **One-tap DND (1×1)**: a single moon button. Tap to start Quick Focus (tile length), tap again to end.
4. **Focus stats**: today's quiet time, this week's total and current streak.

Plus picker preview images for every widget.

## 4. Testing
- Unit tests for the engine: take-over, turn-off and paused-tile cases.
- Automated taps on every Home screen button (Robolectric + Compose UI tests).
- Screenshots of every screen and widget in English/Bangla and light/dark, checked by eye.
- Release AAB build (unsigned, for signing in Android Studio).

## 5. Delivery
- Code on GitHub branch `v3`. `main` stays as live v2.0.
- Full project copy in `DNDScheduler/v3` on the Mac.
- Changelog and Play release notes (English and Bangla).

## 6. Result (Dec 15)
- **Root cause of "buttons don't work":** `Prefs.current` returned a cached value that Android only refreshes on the main thread after a background save. Actions run in the background, so the engine re-planned with old settings and DND didn't change. Fixed: settings are read straight from storage and the cache updates on every save. Proven by two background-thread tests that fail on the v2 code and pass now.
- All H1–H7, E1–E2, S1–S3, T1, W1 items fixed.
- 7 widgets, all rendered and checked in EN/BN and light/dark.
- `testDebugUnitTest`: all green (FocusActions 12, TodayButtons 16, WidgetLogic 6, FocusPlanner 11, Migration 2, PrayerTimes 3).
- `bundleRelease` with R8: builds. Unsigned AAB, sign in Android Studio.
- Lint: 39 compose-lint "LocalContext resource" notices, the same pattern as v2; no functional issues.

## 7. Round two (Dec 16): features
Asked for after testing the first v3 build: "not a big enough update".
- Salah tab; worldwide cities (offline, ~7,000) and "use my location"; method by country with Islamic Foundation Bangladesh for BD; quiet from adhan for 30 min by default (v2 users on old defaults migrated); heads-up 5 min before.
- Ramadan mode (Sehri/Iftar, Taraweeh), Hijri date with adjustment.
- Focus timer, sleep when charging (WorkManager charging constraint), quiet during meetings (calendar, content-URI trigger), bedtime wind-down, vacation pause.
- Important calls (sets the system DND policy directly), backup and restore.
- New home screen, skippable spotlight tour, Play in-app updates (flexible), new What's new, new About the developer, privacy policy updated.
- No dash characters anywhere in app text.
- Found and fixed while testing: the place search dialog could keep re-measuring forever on some screen sizes (AlertDialog + text field), the method list didn't scroll (18 entries), prayer rows only toggled on the switch itself.
- Tests: 85 run (V3FeaturesTest, SalahScreenTest, SettingsFeaturesTest added), all green. Lint: 0 errors.
- New `preview` build type: release-like, debug-signed, installs next to the Play version.
