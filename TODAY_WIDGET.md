# Loop Today

Loop Habit Tracker 2.3.2 plus one widget, "Today's habits", that lists every active habit
with its status for today. Licensed under GPLv3, like the original.

It has its own app ID (`org.isoron.uhabits.today`), so it installs next to the original Loop
and keeps its own data.

## Build

- **Android Studio:** open this folder, wait for the sync, press Run.
- **Command line:** `./gradlew :uhabits-android:assembleDebug`
  (output in `uhabits-android/build/outputs/apk/debug/`)
- **GitHub:** push this folder to a repository. `.github/workflows/build-apk.yml` builds the
  APK and puts it on the repository's Releases page.

## Move your habits over

1. Original Loop: Settings > Export full backup.
2. Loop Today: Settings > Import data, then pick that file.

Entries are not synced between the two apps, so use only one from then on.

## Where to change things

Paths are relative to `uhabits-android/src/main/`.

| What | File |
| --- | --- |
| Which habits appear, what counts as done | `java/org/isoron/uhabits/widgets/TodayWidgetItem.kt` |
| Completed habits hidden or shown by default, header text | `java/org/isoron/uhabits/widgets/TodayWidgetProvider.kt` |
| Row colors and icons | `java/org/isoron/uhabits/widgets/TodayWidgetService.kt` |
| Layout, text sizes | `res/layout/widget_today.xml`, `res/layout/widget_today_row.xml` |
| What a tap does | `java/org/isoron/uhabits/widgets/activities/TodayWidgetClickActivity.kt` |
| Default widget size | `res/xml/widget_today_info.xml` |

Completed habits are hidden. Tap the count at the top right of the widget to show or hide them.

Yes-or-no habits get a Skip button if Settings > Enable skip days is on. For measurable habits,
Skip is in the number picker.

The rows follow the sort order of the main screen. Sort by status there (tap it again to
reverse) to list unfinished
habits first.

`uhabits-android/debug.keystore` only keeps your own builds updatable. It uses a well-known
password, so replace it before you distribute the app to anyone.
