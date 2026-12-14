# CalcNow

**Calculate. Simply. Instantly.**

## Project overview

CalcNow is a clean, offline Android calculator built with Java and AndroidX. It evaluates
standard arithmetic with correct operator precedence, supports decimals,
negatives, and percentages, and adds a full scientific mode with trigonometry,
logarithms, powers, factorial, constants, and scientific notation. It keeps a
persistent calculation history and lets the user choose a light, dark, or system
theme.

This project is part of the OIBSIP Android app collection. The application ID
remains `com.oibsip.calculator`.

## Brand identity

The CalcNow identity is derived from [`CalcNow.jpg`](CalcNow.jpg). The symbol
mark from the left of the lockup is used for launcher and splash icons; the
full wordmark keeps its original proportions and is referenced in brand
documentation rather than stretched into a launcher asset.

| Role | Light | Dark |
|---|---|---|
| Primary | `#6424EC` | `#B99CFF` |
| On primary | `#FFFFFF` | `#1B1035` |
| Primary container | `#EDE9FE` | `#2E1A5E` |
| Background | `#F8F7FC` | `#0D0A19` |
| Surface | `#FFFFFF` | `#171226` |
| Ink / primary text | `#141434` | `#F6F3FF` |
| Secondary | `#5B21B6` | `#C4B5FD` |
| Outline | `#D8D3EA` | `#3D3358` |
| Number keys | `#F2EFFB` | `#211936` |
| Operator keys | `#E4D8FF` | `#2E1A5E` |
| Equals key | `#6424EC` | `#7C3AED` |
| Error | `#B3261E` | `#FFB4AB` |

Launcher assets:

- Adaptive definitions: `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
  and `ic_launcher_round.xml`.
- Adaptive background: `app/src/main/res/drawable/ic_launcher_background.xml`
  (linear gradient `#141434` → `#6424EC`).
- Density foreground/legacy PNGs: `app/src/main/res/mipmap-{m,h,xh,xxh,xxxh}dpi/ic_launcher*.png`.
- Android 12+ splash theme: `app/src/main/res/values-v31/themes.xml` and
  `values-night-v31/themes.xml` using the branded icon and background colour.

## Features

- Basic arithmetic: add, subtract, multiply, and divide.
- Correct operator precedence (for example, `2 + 3 × 4 = 14`).
- Decimal and negative-number input.
- Percentage support:
  - `200 + 10% = 220`
  - `200 − 10% = 180`
  - `200 × 10% = 20`
- Backspace and clear (`AC`) controls.
- Clear error handling for division by zero, overflow, domain errors, invalid
  factorials, and invalid expressions.
- Live result preview while typing, with an accessibility live region.
- Automatic, locally persisted calculation history (up to the 100 most recent).
- History screen with relative timestamps, empty state, and clear-all.
- Tap a history entry to reuse its result.
- Settings screen with System / Light / Dark theme selection that applies app-wide.
- Responsive portrait and landscape layouts.
- Fully offline: the app declares no `INTERNET` permission.

### Scientific mode

- `SCI` toggle in portrait; landscape always exposes the scientific keypad.
- Functions: `sin`, `cos`, `tan`, `asin`, `acos`, `atan`, `sqrt`, `log`, `ln`.
- `INV` swaps the three trig keys between direct and inverse functions.
- `DEG` / `RAD` angle mode, persisted across rotation and app restarts.
- Power (`x^y`, `x²`) with right-associative `^`, factorial `!`, and `1/x`.
- Constants `π` and `e`, grouping parentheses, and uppercase `E` scientific
  notation (`2.5E4`).
- Explicit multiplication: `2 × π` is valid; implicit `2π` and `2(3+4)` are
  rejected by design.
- Correct precedence, including `2^3^2 = 512`, `-2^2 = -4`, and `3!^2 = 36`.
- Scientific results are cleaned to 15 significant digits and displayed through
  the existing formatter, so `sin(30) = 0.5` in DEG mode.
- All existing Basic Mode behaviour, percentages, history format, themes, and
  accessibility conventions are preserved.

### Example expressions

| Expression | Result | Notes |
|---|---:|---|
| `2 + 3 × 4` | `14` | Basic precedence |
| `200 + 10%` | `220` | Preserved v1 percentage rule |
| `sin(30)` | `0.5` | DEG mode |
| `asin(0.5)` | `30` | DEG mode; `INV` then `asin` |
| `sqrt(81)` | `9` | `√` key |
| `2^3^2` | `512` | Right-associative power |
| `5!` | `120` | Factorial |
| `log(1000)` | `3` | Base-10 logarithm |
| `2.5E4` | `25000` | `EXP` key |
| `1 ÷ (5)` | `0.2` | `1/x` on `5` |

## Technologies used

- Java 17
- AndroidX AppCompat, Material Components, ConstraintLayout
- `SharedPreferences` for theme and JSON-encoded history persistence
- Gradle (Groovy DSL) with the Gradle wrapper
- JUnit 4 + `org.json` for JVM unit tests

## Screenshots and demo

Screenshots and a functional demonstration video still need to be captured on a
physical device or emulator. They are intentionally not included here rather
than being fabricated.

A manual demo script for that capture session is available in
[`RELEASE_NOTES.md`](RELEASE_NOTES.md#manual-demo-script). It covers portrait
Basic, portrait Scientific, landscape Scientific, `DEG`/`RAD`, `INV`, history
reuse, rotation, and each theme.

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
│       │   │   ├── calculator/                # Engine, parser, input model, AngleMode
│       │   │   ├── history/                   # Repository, JSON codec, screen, adapter
│       │   │   ├── settings/                  # Settings screen
│       │   │   └── utils/                     # PreferencesManager
│       │   └── res/                           # Layouts, drawables, values, themes
│       └── test/                              # JVM unit tests
├── gradle/wrapper/
├── build.gradle
├── settings.gradle
├── gradlew
├── CalcNow.jpg                                # Master brand logo (source of truth)
├── SCIENTIFIC_MODE_SPEC.md                    # Locked scientific-mode specification
├── RELEASE_NOTES.md                           # v2.0 release notes and demo script
└── README.md
```

## Testing

- 109 JVM unit tests cover the basic and scientific calculation engine, number
  formatting, input model, history JSON codec and repository, and preference
  persistence. All pass with 0 failures and 0 errors.
- Android lint reports 0 errors and 6 warnings (pinned dependency update
  advisories plus the existing nested-weight warning).
- A debug APK builds successfully with `./gradlew assembleDebug`.

## Known limitations

- No physical-device or emulator test has been performed yet because no device,
  AVD, or system image is available in the build environment. Rendering,
  touch interaction, lifecycle restoration, and on-device persistence therefore
  still require manual verification.
- Screenshots and a demonstration video are pending device verification.
- Very large or very small results are shown in scientific notation.
- History is capped at the 100 most recent calculations.
- The UI accepts a single expression at a time; it is not a multi-line
  expression editor.
- Scientific functions use `double` and clean results to 15 significant digits;
  basic arithmetic remains exact `BigDecimal`.
- Implicit multiplication is intentionally unsupported: use `2 × π`, not `2π`.
- Factorial accepts non-negative integers up to `170`; complex numbers and
  gradians are not supported.
- `tan` at a true singularity reports a domain error instead of returning an
  extremely large value.
- Dependency versions are pinned; lint reports newer available versions but no
  upgrade has been applied.
