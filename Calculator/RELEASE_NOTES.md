# CalcNow 2.0 — Scientific Mode

**Calculate. Simply. Instantly.**

Release date: **2026-12-12**
Branch: `feature/scientific-mode`
Baseline: `77b5a35 Add OIBSIP Calculator app` (Basic Calculator v1.0)
Application ID: `com.oibsip.calculator` (unchanged)

## Summary

CalcNow 2.0 adds a complete scientific mode without changing the existing
Basic Calculator behaviour. Basic arithmetic, percentage rules, history,
themes, settings, and persistence keep their v1 semantics. The app is now
branded as **CalcNow** with the tagline **Calculate. Simply. Instantly.**

## Branding

- Application label: `CalcNow`; product descriptor: Android Calculator.
- Application ID: `com.oibsip.calculator` (unchanged).
- Master logo: `CalcNow.jpg`; the left symbol mark is used for launcher icons.
- Launcher icons: adaptive definitions in `app/src/main/res/mipmap-anydpi-v26/`
  with a `#141434` → `#6424EC` gradient background and density PNGs in
  `mipmap-{m,h,xh,xxh,xxxh}dpi/`.
- Splash: Android 12+ platform splash (`values-v31` / `values-night-v31`) using
  the branded icon and background; no SplashScreen dependency was added.
- Palette: primary `#6424EC`, ink `#141434`, container `#EDE9FE`, background
  `#F8F7FC`, operator `#E4D8FF`/`#4C1D95`, equals `#6424EC`, with dark-mode
  equivalents (`#B99CFF`, `#F6F3FF`, `#2E1A5E`, `#0D0A19`, `#7C3AED`).

## Highlights

- Portrait `SCI` toggle with a compact scientific keypad; landscape always shows
  the scientific keypad.
- Trigonometry: `sin`, `cos`, `tan`, `asin`, `acos`, `atan`, with `DEG` / `RAD`
  angle mode and an `INV` toggle for inverse functions.
- `sqrt`, `log`, `ln`, powers (`x^y`, `x²`), factorial, and `1/x`.
- Constants `π` and `e`, grouping parentheses, and uppercase `E` scientific
  notation.
- Right-associative powers: `2^3^2 = 512`; unary precedence: `-2^2 = -4`.
- Explicit multiplication only: `2 × π` is valid, while `2π` and `2(3+4)` are
  rejected by design.
- Scientific results are cleaned to 15 significant digits; basic arithmetic
  remains exact `BigDecimal`.
- Angle mode and the portrait scientific/basic choice survive rotation and app
  restarts.
- History storage format is unchanged; scientific expressions are stored as
  displayed and can be reused.

## Compatibility and upgrade

- Version: `versionCode 2`, `versionName "2.0"`.
- Minimum Android version: API 24. Target/compile SDK: 36.
- The application ID is unchanged, so the new APK upgrades the existing app in
  place and keeps its preferences and history.
- No new runtime dependency was added.

Install a locally built debug APK with:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Behaviour notes

- Default angle mode is `DEG`.
- `0! = 1`; factorial accepts integers from `0` to `170`. Values above that
  report an overflow error.
- `0^0 = 1`.
- `tan` at a true singularity reports a domain error instead of a huge number.
- Domain violations such as `sqrt(-1)`, `log(0)`, or `asin(2)` report an error
  and never display `NaN` or `Infinity`.
- Uppercase `E` is scientific notation; lowercase `e` is Euler's number.
- The display keeps the v1 formatter policy (10 fraction digits), so `sqrt(2)`
  displays as `1.4142135624` while the retained value has 15 significant digits.

## Validation performed

- **109 JVM unit tests**, 0 failures, 0 errors, 0 skipped.
- `lintDebug`: **0 errors**, 6 warnings (pinned dependency update advisories and
  the existing nested-weight warning).
- `assembleDebug`: successful; debug APK produced at
  `app/build/outputs/apk/debug/app-debug.apk`.
- Packaged APK label verified as `CalcNow`; application ID remains
  `com.oibsip.calculator`.
- Launcher and adaptive-icon resources verified inside the APK.

### Not yet verified

No Android device or emulator is available in this environment (`adb devices`
is empty and no AVD is installed). Therefore the following remain **unverified
on hardware** and must be checked before a production release:

- Launcher icon appearance (legacy, round, adaptive, and themed monochrome).
- Android 12+ splash rendering in light and dark themes.
- Rendering and clipping on small/large screens in portrait and landscape.
- Real touch targets, haptics, and keypad reachability.
- Rotation/lifecycle restoration and on-device persistence.
- Themes, accessibility services, and APK installation/upgrade.

No screenshots, demo video, or device test result is claimed in this document.

## Manual demo script

Use this script for the pending device/emulator capture session. Start from a
fresh app launch unless a step says otherwise.

### 1. Portrait Basic regression

1. Confirm the app opens in portrait Basic mode with `0` shown and `AC` present.
2. Tap `2`, `+`, `3`, `×`, `4`, `=`. Verify the expression `2 + 3 × 4` and the
   result `14`.
3. Tap `AC`, then `200`, `+`, `10`, `%`, `=`. Verify `220`.
4. Tap `AC`, then `200`, `−`, `10`, `%`, `=`. Verify `180`.
5. Open History and confirm the calculations are listed newest-first with
   relative timestamps.

### 2. Portrait Scientific mode

1. Tap `SCI`. Confirm the scientific keypad replaces the basic keypad, the
   toggle shows a selected state, and the angle key reads `DEG`.
2. Enter `sin(30)` and press `=`. Verify `0.5`.
3. Tap `INV`, then `asin`, enter `0.5`, close the parenthesis, and press `=`.
   Verify `30`.
4. Tap `INV` again to return to direct trig.
5. Tap `DEG` so the key reads `RAD`. Enter `sin(π ÷ 2)` and press `=`. Verify
   `1` (within the display precision). Tap `RAD` to return to `DEG`.
6. Enter `sqrt(81)` and press `=`. Verify `9`.
7. Enter `5!` and press `=`. Verify `120`.
8. Enter `2^3^2` and press `=`. Verify `512`.
9. Enter `log(1000)` and press `=`. Verify `3`.
10. Enter `2.5`, tap `EXP`, enter `4`, and press `=`. Verify `25000`.
11. Enter `5`, tap `1/x`, and press `=`. Verify the expression wraps the value
    as `1 ÷ (5)` and the result is `0.2`.

### 3. Error handling

1. Enter `sqrt(-1)` and press `=`. Verify the domain-error message, not a crash
   or a numeric result.
2. Enter `3.5!` and press `=`. Verify the factorial message.
3. Enter `tan(90)` in `DEG` and press `=`. Verify the domain-error message.
4. Enter `2π` and press `=`. Verify an invalid-expression error, then clear.

### 4. History, rotation, and lifecycle

1. Enter an unfinished scientific expression such as `sin(30)+`.
2. Rotate to landscape. Verify the expression, preview/result, and angle mode
   survive rotation, and the scientific keypad is shown automatically with no
   `SCI` toggle.
3. Rotate back to portrait. Verify Scientific mode is still selected.
4. Open History and tap a scientific entry. Verify its result is reused in the
   calculator.
5. Force-stop and relaunch the app. Verify the angle mode and portrait
   Basic/Scientific choice are restored.

### 5. Landscape and display protection

1. In landscape, verify the display and keypad are fully visible without
   clipping.
2. Enter a long expression and confirm the expression scrolls while the result
   remains readable and key targets stay at least 48dp.
3. Check that the landscape display treatment matches portrait (top spacing,
   scrollable expression, deterministic result height).

### 6. Themes and accessibility

1. Open Settings and select System, Light, and Dark in turn.
2. In each theme, check portrait Basic, portrait Scientific, landscape
   Scientific, History, and Settings for readable contrast and no clipped keys.
3. With TalkBack enabled, confirm scientific keys announce meaningful labels
   (for example “sine”, “inverse sine”, “square root”, “factorial”, “pi”,
   “Euler's number”, “scientific notation”, and the current angle mode).

### 7. Evidence to capture

- Portrait Basic after a calculation.
- Portrait Scientific with `DEG` and direct trig keys.
- Portrait Scientific with `INV` active.
- Landscape Scientific with a long expression.
- History and Settings in light and dark themes.
- A short screen recording covering Basic arithmetic, scientific functions,
  angle-mode switching, rotation, and history reuse.

## Files of interest

- `SCIENTIFIC_MODE_SPEC.md` — locked semantics, grammar, test matrix, gates.
- `app/src/main/java/com/oibsip/calculator/calculator/ExpressionParser.java` —
  scientific grammar and evaluator.
- `app/src/main/java/com/oibsip/calculator/calculator/CalculatorInputModel.java` —
  scientific input tokens, preview, backspace, and state.
- `app/src/main/java/com/oibsip/calculator/calculator/CalculatorEngine.java` —
  DEG/RAD evaluation entry points.
- `app/src/main/java/com/oibsip/calculator/calculator/AngleMode.java` — angle
  mode enum.
- `app/src/main/java/com/oibsip/calculator/MainActivity.java` — scientific UI
  wiring, persistence, rotation state, and error mapping.
- `app/src/main/res/layout/activity_main.xml` and
  `app/src/main/res/layout-land/activity_main.xml` — portrait and landscape
  scientific layouts.
- `app/src/test/java/com/oibsip/calculator/calculator/ScientificEngineTest.java`
  and `CalculatorInputModelScientificTest.java` — scientific coverage.
