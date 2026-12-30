# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

"Lịch Nhà Nông" is a Vietnamese lunar calendar and weather app for Android: Kotlin, classic Views (no Compose), a single `:app` module, package `com.example.thoitiet`, minSdk 26. The only runtime dependencies are androidx core, activity and work; JSON uses `org.json` and HTTP uses `HttpURLConnection`.

## Commands

Needs JDK 17+ and Android SDK 35 (`local.properties` points to the SDK).

**Non-ASCII path:** when the checkout path contains Vietnamese characters, `gradlew` and `gradlew.bat` fail on Windows with `ClassNotFoundException: GradleWrapperMain`. Call the Gradle 8.11.1 binary directly instead (Git Bash):

```bash
G=$(echo ~/.gradle/wrapper/dists/gradle-8.11.1-bin/*/gradle-8.11.1/bin/gradle)   # JAVA_HOME must be set
"$G" assembleRelease   # -> app/build/outputs/apk/release/app-release-unsigned.apk
```

Tests and lint must additionally run from a copy at an ASCII-only path. Copy `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `local.properties`, `app/build.gradle.kts` and `app/src`, then from there:

```bash
"$G" --parallel :app:testDebugUnitTest :app:lintDebug --continue
"$G" :app:testDebugUnitTest --tests "com.example.thoitiet.LunarCalendarTest.tetNguyenDan"   # single test
```

From an ASCII path, `./gradlew` works as usual. The release build is minified and has no signing config: sign the APK with `apksigner` before installing.

Tests are plain JVM JUnit 4 with no Robolectric, so only logic that doesn't touch Android framework classes is testable. Keep such logic in pure objects (`LunarCalendar`, `LunarRules`, `Almanac`, `Holidays`, `Advice`, `RandomOrder`...) and pass the date in as a parameter.

## Conventions

- Code comments are Vietnamese **without diacritics**. User-facing text is Vietnamese with diacritics, mostly hardcoded in Kotlin and layouts rather than in `strings.xml`.
- `versionName` in `app/build.gradle.kts` deliberately includes the author's name (shown on Android's app info screen).

## Architecture

**State lives in SharedPreferences.** There is no database or ViewModel. `WeatherRepository` is both the weather client/cache and the settings store (prefs `weather`); it is cheap to construct, so callers create one wherever needed. Other prefs files: `previews` (forecasts of saved places), `places`, `events`, `notify` (what has already been sent), `wallpaper`, `calendar_widget`, `tear_widget`.

**Weather data flow.** `fetch()` stores the raw Open-Meteo JSON; `cached()`/`latest()` parse it again on read, relative to the current time. Past hours therefore drop off, and after 3 hours "current" readings are replaced by the forecast for this hour (`isForecast`). Newly added fields must be parsed as optional, because caches written by older app versions lack them. `cached()` returns null once the forecast has run out; `latest()` still returns it so the UI can say so. `fetch()` is for the current location only; saved places go through `preview()`, which must not overwrite that cache.

**Background work.** `WeatherWorker` (periodic plus one-shot `NOW`) fetches, redraws the widgets and calls `Notifier.run`. `NotifyAlarm` fires at the user's chosen time so that date reminders work offline, then triggers a refresh. `BootReceiver` reschedules both. `Notifier.run` can be called from any of them: it is synchronized and dedupes through the `notify` prefs.

**Widgets.** The providers are `WeatherWidget`, `CalendarWidget`, `TearWidget` (tear-off "lịch bloc") and three small variants in `TearMiniWidget.kt`.
- After a change to data or appearance, call `WeatherWidget.updateAll` and `CalendarWidget.updateAll`; the latter also redraws every tear-off widget.
- `WeatherWidget`, `CalendarWidget` and `TearWidget` do their work on the single `WidgetThread` (in `WeatherWidget.kt`), with `goAsync()` in `onReceive`.
- Never enqueue WorkManager work from `onUpdate`: WorkManager triggers `onUpdate` again, causing an infinite loop.
- Browsing to another day or month is temporary: an alarm returns `CalendarWidget` and `TearWidget` to today after 30 seconds, and another alarm redraws at midnight.
- `TearWidget` page flips use `partiallyUpdateAppWidget` so the old sheet can slide out, followed by a full redraw about 900 ms later.

**App UI.** `MainActivity` hosts three tabs (calendar, weather, settings) in one layout, `activity_main.xml`. `CalendarTab` owns the calendar tab; the weather and settings tabs are handled in `MainActivity` itself.

**Appearance** is the combination of three things:
- `UiStyle` (NORMAL/CLEAR/FROST), applied through `Glass`. The live glass shader needs Android 13+ and more than 3 GB of RAM; everything else falls back to static drawables. Check both paths when changing it, since small emulators only show the fallback.
- `Wallpaper`: `selected` is the user's choice, `chosen` lets a holiday override it, and `effective` also resolves "random" to today's picture. Use `effective` for what is actually on screen.
- Text and calendar colours: the user's choice, otherwise the palette bundled with the picture (`Palette.holidays`, then `PicturePalettes`), otherwise a colour computed from the image.

**Lunar calendar.** `LunarCalendar` implements Hồ Ngọc Đức's algorithm at UTC+7, so results intentionally differ from the Chinese calendar in some years. `LunarRules` holds the edge cases for remembered dates: leap months never match, day 30 falls back to 29 in short months, and 29/2 falls back to 28/2.

## Adding a picture

The `lich_*` images in `drawable-nodpi` serve both the tear-off calendar and the random wallpaper library. A new one needs:
1. An entry in `TearPhotos.ALL`. Order matters: consecutive days must not show the same place. Wallpaper keys are indices into this array.
2. A name at the same index in `PictureGallery.NAMES`.
3. A palette in `PicturePalettes.kt`, which is generated by `tranh-ve/art/g/bang_mau.py`, a script kept outside this repo.

New non-holiday `wall_*` presets in `Wallpaper.presets` also need a palette, in either `Palette.holidays` or `PicturePalettes`. `FeatureTest` checks that palettes exist and that the name count matches (it also hardcodes the size of `Palette.holidays`), but not that each name sits at the right index. The README states the size of the picture library (174), so update it too.
