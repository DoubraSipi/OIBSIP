# CALCULATOR

## Full Technical Implementation Plan

* **Project:** OIBSIP Android App Development Internship
* **Application:** Calculator
* **Version:** 1.0
* **Implementation Approach:** Native Android
* **Language:** Java
* **UI:** XML
* **Project Directory:** `Calculator/`

---

## PHASE 1: PROJECT INITIALISATION

### 1.1 Repository Structure

Create the project inside the existing `OIBSIP` repository:

```text
OIBSIP/
├── README.md
├── .gitignore
├── UnitConverter/
├── ToDoApp/
└── Calculator/
```

The Calculator project must remain independent of the other applications.

### 1.2 Android Project Setup

Configure:

* Android application plugin.
* Java compatibility.
* Minimum SDK appropriate for the project.
* Target SDK appropriate for the current Android development environment.
* AndroidX dependencies.
* Gradle Wrapper.
* Application ID, package name, and application name.

**Suggested application ID:** `com.oibsip.calculator`

### 1.3 Initial Validation

Before implementing features:

1. Confirm the Android SDK configuration.
2. Confirm Gradle Wrapper functionality.
3. Build the empty application.
4. Install it on an Android device.
5. Confirm the application launches successfully.

> **Deliverable:** A working Android project with a successful initial build.

---

## PHASE 2: APPLICATION ARCHITECTURE

Use a lightweight, maintainable architecture.

**Suggested structure:**

```text
Calculator/
├── app/
│   └── src/
│       ├── main/
│       │   ├── java/com/oibsip/calculator/
│       │   │   ├── MainActivity.java
│       │   │   ├── calculator/
│       │   │   │   ├── CalculatorEngine.java
│       │   │   │   ├── ExpressionParser.java
│       │   │   │   └── NumberFormatter.java
│       │   │   ├── history/
│       │   │   │   ├── HistoryActivity.java
│       │   │   │   ├── HistoryAdapter.java
│       │   │   │   ├── HistoryEntry.java
│       │   │   │   └── HistoryRepository.java
│       │   │   ├── settings/
│       │   │   │   └── SettingsActivity.java
│       │   │   └── utils/
│       │   │       └── PreferencesManager.java
│       │   ├── res/
│       │   │   ├── layout/
│       │   │   ├── drawable/
│       │   │   ├── values/
│       │   │   ├── values-night/
│       │   │   └── menu/
│       │   └── AndroidManifest.xml
│       └── test/
├── build.gradle
├── settings.gradle
├── gradle/
├── gradlew
├── gradlew.bat
├── README.md
└── PRD.md
```

*Note: OpenCode should inspect the generated Android project before creating files and adapt this structure to the actual project.*

---

## PHASE 3: UI/UX DESIGN

### 3.1 Design Direction

Develop a modern, minimalist calculator interface.

**Design principles:**

* Clean visual hierarchy.
* Comfortable spacing.
* Large, readable numerical display.
* Consistent button dimensions.
* Rounded button surfaces.
* Distinct operator colours.
* Subtle interaction feedback.

Avoid excessive decoration and unnecessary interface elements.

### 3.2 Main Screen Layout

The main calculator screen should contain:

* **Top section:**
  * Application identity.
  * History access.
  * Settings access.
* **Display section:**
  * Current mathematical expression.
  * Calculated result.
  * Appropriate text alignment.
  * Scrolling or adaptive sizing for long expressions.
* **Keypad section:**

```text
AC       ±       %       ÷
7        8       9       ×
4        5       6       −
1        2       3       +
0                .       =
```

*Note: The zero button may occupy additional horizontal space.*

### 3.3 Responsive Design

The interface must be designed mobile-first.

**Test across:**

* Small Android phones.
* Standard Android phones.
* Larger phones.
* Tablet-sized screens.
* Portrait orientation.
* Landscape orientation.

Ensure that the display and keypad remain usable without overlapping or clipping.

### 3.4 Theme Design

* Implement light and dark themes using Android resource qualifiers.
* Store the selected theme preference locally.

---

## PHASE 4: CALCULATION ENGINE

*This is the most important technical component.*

### 4.1 Expression Processing

Implement an expression parser that supports:

* Addition.
* Subtraction.
* Multiplication.
* Division.
* Parentheses where supported by the expression interface.
* Decimal numbers.
* Unary negative values.
* Percentage operations.

Use a proper expression evaluation approach. Do **not** use JavaScript evaluation, `eval`, or unsafe shortcuts.

### 4.2 Operator Precedence

The engine must respect standard mathematical precedence.

**Example:**

$$2 + 3 \times 4 = 14$$

Multiplication must be evaluated before addition.

### 4.3 Numeric Precision

Use an appropriate decimal arithmetic representation, preferably Java `BigDecimal`, to avoid common floating-point inaccuracies.

**Implement:**

* Consistent rounding.
* Result formatting.
* Trailing-zero removal.
* Scientific notation for extreme values when appropriate.

### 4.4 Percentage Behaviour

Define and test percentage semantics consistently.

**Examples:**

* $200 + 10\% = 220$
* $200 - 10\% = 180$
* $200 \times 10\% = 20$

The implementation should document how percentage input is interpreted in different expression contexts.

### 4.5 Error Handling

Handle:

* Division by zero.
* Missing operands.
* Consecutive operators.
* Invalid decimal input.
* Empty expressions.
* Malformed expressions.
* Numeric overflow or unsupported magnitude.

Errors should be displayed gracefully without crashing the application.

> **Deliverable:** A tested calculation engine independent of the Android interface.

---

## PHASE 5: MAIN CALCULATOR INTERACTION

Implement the keypad and connect it to the calculation engine.

### 5.1 Number Input

* Append digits to the current expression.
* Prevent invalid multiple decimal points in one number.
* Support multi-digit numbers.

### 5.2 Operator Input

* Append valid arithmetic operators.
* Prevent invalid operator sequences.
* Allow users to continue calculations.

### 5.3 Clear and Delete

* `AC` clears the current expression and result.
* Backspace removes the last entered character.
* Clear operations should restore the correct initial state.

### 5.4 Equals Operation

* Evaluate the expression.
* Display the formatted result.
* Preserve the expression for reference.
* Allow continued calculations using the previous result.

### 5.5 Sign and Percentage Controls

Implement positive/negative toggling and percentage conversion with clearly defined behaviour.

> **Deliverable:** Fully functional main calculator.

---

## PHASE 6: CALCULATION HISTORY

### 6.1 Local Persistence

Implement local storage for calculation history.

A history record should contain:

* Unique identifier.
* Expression.
* Result.
* Timestamp.

Use Room if the project already uses it or if a structured history database is appropriate. Otherwise, use a simpler persistent storage approach for this small application.

### 6.2 History Interface

Display previous calculations in a clean list.

Users should be able to:

* Open history.
* Reuse a previous result.
* Clear all history.
* Return to the calculator.

### 6.3 Persistence

Verify that history remains available after:

* Closing the application.
* Restarting the application.
* Navigating between screens.

> **Deliverable:** Persistent calculation history.

---

## PHASE 7: SETTINGS AND THEMES

Implement a simple settings interface.

**Features:**

* Light theme.
* Dark theme.
* System default theme.
* Clear calculation history.

Use local preferences to persist settings. Ensure theme changes are applied consistently across the application.

> **Deliverable:** Functional settings screen.

---

## PHASE 8: TESTING AND QUALITY ASSURANCE

Testing must be conducted before final packaging.

### 8.1 Calculation Tests

Test cases should include:

| Expression | Expected Result |
| :--- | :--- |
| $5 + 3$ | $8$ |
| $10 - 4$ | $6$ |
| $7 \times 8$ | $56$ |
| $20 \div 5$ | $4$ |
| $2 + 3 \times 4$ | $14$ |
| $10 \div 4$ | $2.5$ |
| $-5 + 8$ | $3$ |
| $200 + 10\%$ | $220$ |
| $200 - 10\%$ | $180$ |
| $200 \times 10\%$ | $20$ |

Also test division by zero and malformed expressions.

### 8.2 UI Tests

Verify:

* All buttons respond.
* Text remains readable.
* Long expressions are handled.
* Buttons do not overlap.
* Screen navigation works.
* Themes render correctly.

### 8.3 Persistence Tests

Verify:

* History survives application restarts.
* Theme preferences are retained.
* Clearing history works.

### 8.4 Device Tests

Install and test on a physical Android device.

**Test:**

* Portrait layout.
* Landscape layout.
* Small-screen behaviour.
* Normal touch interactions.
* Application lifecycle and state restoration.

*Do not claim device or responsive testing is complete until it has actually been performed.*

---

## PHASE 9: BUILD AND RELEASE

### 9.1 Build Validation

Use the project's Gradle Wrapper:

```bash
./gradlew clean assembleDebug
```

Confirm:

```text
BUILD SUCCESSFUL
```

### 9.2 APK Generation

Expected output:

```text
app/build/outputs/apk/debug/app-debug.apk
```

### 9.3 Installation

Transfer the APK to the Android phone. Install and perform a final manual test.

### 9.4 Release Evidence

Prepare:

* Final debug APK.
* Application screenshots.
* Functional demonstration video.
* Project README.
* GitHub repository link.

If a signed release APK is required, configure a release signing process separately. Never commit signing credentials or private keystores.

---

## PHASE 10: DOCUMENTATION AND GITHUB SUBMISSION

Create a project `README.md` containing:

1. Project overview.
2. Features.
3. Technologies used.
4. Application screenshots.
5. Installation instructions.
6. Build instructions.
7. Project structure.
8. Known limitations.

* Keep all Calculator files within the `Calculator/` directory.
* Do not commit generated build directories or unnecessary IDE files.
* Push the completed project to the existing `OIBSIP` repository.

---

## PHASE 11: FINAL ACCEPTANCE CHECKLIST

* [ ] Project builds successfully.
* [ ] APK installs successfully.
* [ ] Addition works.
* [ ] Subtraction works.
* [ ] Multiplication works.
* [ ] Division works.
* [ ] Decimal calculations work.
* [ ] Negative numbers work.
* [ ] Percentage calculations work.
* [ ] Expression precedence works.
* [ ] Backspace works.
* [ ] Clear works.
* [ ] Error handling works.
* [ ] Calculation history works.
* [ ] History persists.
* [ ] Theme selection works.
* [ ] Offline functionality works.
* [ ] Responsive layouts are tested.
* [ ] README is complete.
* [ ] Screenshots are captured.
* [ ] Demo video is recorded.
* [ ] Project is pushed to GitHub.

---

## IMPLEMENTATION RULES FOR OPENCODE

1. Inspect the project and its existing conventions before making changes.
2. Do not assume files or dependencies exist.
3. Implement in phases rather than generating the entire application in one unverified operation.
4. Separate calculation logic from UI code.
5. Write and execute tests for calculation logic.
6. Build after each major implementation phase.
7. Fix build errors before proceeding.
8. Do not leave placeholder functionality in the final application.
9. Do not claim a feature is complete without testing it.
10. Preserve the existing OIBSIP repository structure.
11. Keep the application fully functional offline.
12. Prioritise responsive design and physical-device testing.

> **Final Objective:** Deliver a polished, reliable, and fully functional native Android calculator that is ready for demonstration and OIBSIP submission.