# Calculator

## Project overview

A clean, offline Android calculator built with Java and AndroidX. It evaluates
standard arithmetic with correct operator precedence, supports decimals,
negatives, and percentages, keeps a persistent calculation history, and lets the
user choose a light, dark, or system theme.

This project is part of the OIBSIP Android app collection.

## Features

- Basic arithmetic: add, subtract, multiply, and divide.
- Correct operator precedence (for example, `2 + 3 × 4 = 14`).
- Decimal and negative-number input.
- Percentage support:
  - `200 + 10% = 220`
  - `200 − 10% = 180`
  - `200 × 10% = 20`
- Backspace and clear (`AC`) controls.
- Clear error handling for division by zero, overflow, and invalid expressions.
- Live result preview while typing, with an accessibility live region.
- Automatic, locally persisted calculation history (up to the 100 most recent).
- History screen with relative timestamps, empty state, and clear-all.
- Tap a history entry to reuse its result.
- Settings screen with System / Light / Dark theme selection that applies app-wide.
- Responsive portrait and landscape layouts.
- Fully offline: the app declares no `INTERNET` permission.

## Technologies used

- Java 17
- AndroidX AppCompat, Material Components, ConstraintLayout
- `SharedPreferences` for theme and JSON-encoded history persistence
- Gradle (Groovy DSL) with the Gradle wrapper
- JUnit 4 + `org.json` for JVM unit tests

## Screenshots

Screenshots and a functional demonstration video still need to be captured on a
physical device or emulator. They are intentionally not included here rather
than being fabricated.

## Installation

A debug APK can be built locally (see below) and produced at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Install it on a connected Android device (API 24+) with:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Alternatively, transfer the APK to the phone and install it after allowing
installation from unknown sources.

## Build instructions

Requirements:

- JDK 17
- Android SDK Platform 36 and Build Tools 36
- An `ANDROID_HOME` or `local.properties` file containing `sdk.dir` pointing at
  your Android SDK (this file is git-ignored and must not be committed)

From the `Calculator/` directory:

```bash
# Build the debug APK
./gradlew assembleDebug

# Run the JVM unit tests
./gradlew testDebugUnitTest

# Run Android lint
./gradlew lintDebug
```

The project builds successfully with `./gradlew clean assembleDebug`.

## Project structure

```text
Calculator/
├── app/
│   ├── build.gradle
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/oibsip/calculator/
│       │   │   ├── MainActivity.java          # Calculator screen and keypad wiring
│       │   │   ├── BaseActivity.java          # Theme + system-inset handling
│       │   │   ├── calculator/                # Engine, parser, formatter, input model
│       │   │   ├── history/                   # Repository, JSON codec, screen, adapter
│       │   │   ├── settings/                  # Settings screen
│       │   │   └── utils/                     # PreferencesManager
│       │   └── res/                           # Layouts, drawables, values, themes
│       └── test/                              # JVM unit tests
├── gradle/wrapper/
├── build.gradle
├── settings.gradle
├── gradlew
└── README.md
```

## Testing

- 69 JVM unit tests cover the calculation engine, number formatting, input
  model, history JSON codec and repository, and preference persistence.
- Android lint reports 0 errors.

## Known limitations

- No physical-device or emulator test has been performed yet because no device,
  AVD, or system image is available in the build environment. Rendering,
  touch interaction, lifecycle restoration, and on-device persistence therefore
  still require manual verification.
- Screenshots and a demonstration video are pending that device verification.
- Very large or very small results are shown in scientific notation.
- History is capped at the 100 most recent calculations.
- The UI accepts a single expression at a time; it is not a multi-line
  expression editor.
- Dependency versions are pinned; lint reports newer available versions but no
  upgrade has been applied.
