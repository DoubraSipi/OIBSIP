# Iyexa — Convert. Calculate. Connect.

Native Android app (Java + XML) for unit, time, currency and multi-target conversion, with reusable QuickSpace workspaces and on-device Scan-to-Convert. The application ID remains `com.oibsip.unitconverter`; **Iyexa** is the user-facing name only.

## Modules

- **Convert → Unit** — Length, Weight, Temperature and Volume. Existing conversion math is preserved unchanged. One input, one source and up to eight independent targets; per-result copy, persisted preferred targets and concise history.
- **Convert → Currency** — 14 currencies with live/cached/manual rates, offline conversion, rate source/timestamp/stale labels, favourites, history, and the same multi-target workflow as Unit.
- **Time → Duration** — unit conversion (milliseconds → years) plus an add/subtract H:M:S calculator.
- **Time → Time Zone** — editable date/time entry with pickers, previous/next-day controls, a searchable global IANA `ZoneId` list, fixed UTC offsets including fractional/second values, explicit DST gap/overlap choices, day-change labels, arbitrary-zone favourites and a world clock.
- **QuickSpace** — versioned JSON workspaces for saving/reopening any conversion setup, favourites, recents (max 30), rename/delete with confirmation, and corrupt-store recovery with a user notice. Stored in `unit_converter_workspaces`; no Room database.
- **Scan to Convert** — capture or pick a photo, recognize Latin-script text with **bundled on-device ML Kit Text Recognition**, review and edit the detected values, then confirm to open the conversion. No image or text ever leaves the device.
- **Settings / History / About** — theme, font size, precision, number format, haptics, string-based conversion history and brand information.

## Navigation

Exactly two primary sections: **CONVERT** and **TIME**. CONVERT hosts the Unit and Currency sub-sections in `MultiConvertActivity`; TIME hosts Duration and Time Zone in `TimeActivity`. Standalone `MainActivity`/`CurrencyActivity` remain for compatibility but are no longer primary destinations. QuickSpace is reachable from the shared header (not a third tab), with Scan plus Settings/History/About still available. Headers use one compact brand mark, one-line titles and 44–48 dp icon/button targets.

## Branding

- Launcher: mark only, deep navy `#002255` background, teal identity, adaptive icons (API 26/33) plus legacy PNG buckets for API 23–25, monochrome layer for themed icons, centred artwork without clipping.
- Wordmark: horizontal lockup; reversed light/ice version on dark surfaces, original navy/teal on light surfaces. The mark is used in compact headers and the splash screen.
- The original source image is `branding/Iyexa.jpg` and is never modified; all derived assets live under `app/src/main/res/`.

## Shared conversion configuration

`ConversionConfig` is a versioned, validated JSON description (`UNIT`, `CURRENCY`, `TIME`, `TIMEZONE`, `CALC`) used by navigation, QuickSpace reopen and Scan handoff. Invalid JSON is rejected rather than handed to a converter. It contains no conversion logic.

## Currency API configuration

The app uses the open-access endpoint:

```
https://open.er-api.com/v6/latest/{BASE}
```

- No API key is required. Verified reachable with all required currencies.
- The endpoint is isolated in `CurrencyApiService.java`; the repository layer is `CurrencyRepository.java`.
- Rates are never hardcoded. Provider responses are validated (`result`, `base_code`, `rates`) before use.
- If switching to a keyed provider, do not put the key in source control. Use a local file excluded from version control and expose it via `BuildConfig`.
- The last successful rates are cached in `SharedPreferences` and used when the network is unavailable; manual rates take precedence and are never labelled stale.

## Persistence

`SharedPreferences` stores:

- settings (theme, font size, decimal precision, number format, default category, haptics)
- currency cache, manual rates, favourite currencies and cities
- string-based conversion history (max 50; no migration was required)
- preferred Multi-Convert targets (`unit_converter_multi`, max 8 per category/source)
- versioned QuickSpace workspace JSON (`unit_converter_workspaces`, atomic `commit()` writes)

QuickSpace is independent of history. Corrupt workspace stores are backed up, reset to empty, and reported to the user once.

## Time-zone and duration notes

- Conversions use `java.time.ZoneId`, `ZonedDateTime` and IANA `ZoneRules`; any platform `ZoneId` or explicit UTC/GMT offset can be selected. Curated cities are quick presets, not a limit.
- Fixed offsets never observe DST, including fractional values such as `UTC+05:45` and historical second-level offsets.
- Nonexistent local times (spring-forward gaps) and repeated local times (autumn overlaps) are confirmed with an explicit choice instead of being silently adjusted.
- Previous/next-day controls and custom date/time entry work alongside the pickers and the current-time action.
- Duration months/years use average durations (1 month = 30.436875 days, 1 year = 365.2425 days); calendar-based month/year arithmetic is not applied.

## Scan privacy, permissions and compatibility

- **On-device only.** Bundled ML Kit `com.google.mlkit:text-recognition:16.0.1` (Latin script, API 23+). The model is statically linked, works offline, and is not downloaded from Google Play Services. No image or recognized text is uploaded.
- **No CAMERA permission.** Photos are captured with `ACTION_IMAGE_CAPTURE` and a `FileProvider` content URI. A narrow `<queries>` entry lets the app discover a camera app.
- **No broad storage permission.** The Photo Picker (`ACTION_PICK_IMAGES`, API 33+) is used with an `ACTION_GET_CONTENT` fallback on older APIs.
- Temporary images live only in the app cache (`cacheDir/scan`) and are deleted after decoding, on cancel, and on screen destruction. Unreadable/blurry images show a clear retry message.
- **ABI / page size:** the bundled OCR `.so` ships for `arm64-v8a`, `armeabi-v7a`, `x86` and `x86_64`. The 64-bit libraries (arm64-v8a, x86_64) use 16 KB ELF segment alignment (`p_align = 0x4000`), and the APK passes `zipalign -c -P 16`. 32-bit binaries remain 4 KB aligned as expected; 16 KB devices use the 64-bit paths.
- **APK impact:** native libraries are packaged uncompressed: 41,033,660 bytes across four ABIs, plus 1,284,049 bytes of ML Kit models. The Phase 3 baseline debug APK was 51,357,390 bytes; the final Phase 3 debug APK is 51,124,250 bytes, a reduction of 233,140 bytes (0.45%). Google's published "≈4 MB per script per architecture" figure refers to compressed distribution size. The bundled model remains available immediately and offline.
- **Investigated, not removed:** directly dropping `androidx.constraintlayout` resolved Material's transitive copy to 2.0.1 and made the APK larger; excluding it entirely broke resource linking because Material 1.12.0's own time-picker layouts reference its attributes. Version 2.2.0 is therefore retained. No OCR model, currency path, offline support or ABI was removed for size.

`INTERNET` is retained for currency rates; `ACCESS_NETWORK_STATE` and the dynamic-receiver permission are contributed by support/ML Kit libraries. No permission grants access to user photos or the camera directly.

## Build

```bash
cd UnitConverter
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

APK output:

```
UnitConverter/app/build/outputs/apk/debug/app-debug.apk
```

The ARM64-specific AAPT2 executable override is configured in the developer's local Gradle user configuration, not committed to this repository.

Gradle wrapper: 8.13. Compile/target SDK 36, minSdk 23, Java 17 source with core-library desugaring. JVM tests use JUnit 4 and `org.json:json` (test-only; Android runtime uses platform `org.json`).

## Verification status

- Phase 3 is complete. A clean `testDebugUnitTest assembleDebug` run passes.
- 104 JVM tests pass across 12 test suites, covering conversion math, time zones, navigation structure, config validation/serialisation for all five types, multi-convert aggregation/staleness, workspace serialization/recovery, Scan text parsing and Scan-to-converter handoff.
- Launcher icon density buckets and launcher activity were checked with AAPT2 dumps.
- 16 KB zip alignment of the final APK was verified with `zipalign -c -P 16`.
- The original `branding/Iyexa.jpg` hash is unchanged.
- Currency endpoint reachability was checked from the host.
- Brand previews were validated programmatically, not visually.
- The app has been installed and exercised on a physical Android phone. Primary navigation and the Time screen were tested; Scan-to-Convert recognized a sample containing `2000 km`. The latest low-confidence confirmation and edit handoff should receive a final phone retest. Camera/Photo Picker edge cases, broader OCR accuracy, haptics, theme rendering, DST dialogs and persistence round-trips have not all been exhaustively verified.
