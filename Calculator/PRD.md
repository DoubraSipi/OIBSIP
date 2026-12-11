# CALCULATOR

## Product Requirements Document (PRD)

* **Project:** OIBSIP Android App Development Internship
* **Application:** Calculator
* **Version:** 1.0
* **Platform:** Android
* **Repository:** `OIBSIP`
* **Project Directory:** `Calculator/`
* **Status:** Planned

---

## 1. Product Overview

Calculator is a lightweight, modern Android application designed to provide users with a reliable and intuitive interface for performing everyday mathematical calculations.

The application will prioritise accuracy, ease of use, responsive design, and a clean user experience.

It will function entirely offline and will not require user registration, internet connectivity, or external services.

---

## 2. Product Objectives

The application should:

1. Provide accurate results for common mathematical operations.
2. Offer an intuitive and visually appealing calculator interface.
3. Support continuous calculations and expression editing.
4. Handle invalid expressions and mathematical errors gracefully.
5. Work reliably across different Android screen sizes.
6. Provide a smooth, responsive experience without unnecessary complexity.

---

## 3. Target Users

* Students and learners.
* Professionals.
* Business owners.
* Everyday smartphone users.
* Anyone requiring quick mathematical calculations.

---

## 4. Functional Requirements

### 4.1 Basic Arithmetic

The calculator must support:

* Addition (`+`)
* Subtraction (`−`)
* Multiplication (`×`)
* Division (`÷`)
* Decimal numbers.
* Negative numbers.
* Percentage calculations.

### 4.2 Input Controls

The interface must provide:

* Number buttons (`0–9`).
* Decimal point.
* Arithmetic operators.
* Equals button.
* Clear button (`AC`).
* Delete/backspace button.
* Positive/negative toggle (`±`).
* Percentage button (`%`).

### 4.3 Expression Handling

Users should be able to:

* Enter mathematical expressions.
* Edit the current expression before evaluation.
* Perform chained calculations.
* Continue calculating using a previous result.
* Correct input using the backspace button.

### 4.4 Calculation and Results

The application must:

* Evaluate expressions correctly.
* Respect mathematical operator precedence.
* Display results clearly.
* Avoid unnecessary trailing decimal zeros.
* Handle division by zero.
* Prevent invalid input from crashing the application.
* Handle excessively large or small values gracefully.

### 4.5 Calculation History

The application should maintain a local history of recent calculations.

Each history entry should contain:

* The original expression.
* The calculated result.
* The time of calculation.

Users should be able to:

* View previous calculations.
* Select a previous result for reuse.
* Clear calculation history.

History must persist locally between application sessions.

### 4.6 User Interface

The interface should include:

* A clear display area for the current expression.
* A prominent result display.
* A well-organised numerical keypad.
* Visually distinct arithmetic operators.
* A clearly identifiable equals button.
* Accessible clear and delete controls.

### 4.7 Theme Support

The application should support:

* Light theme.
* Dark theme.
* Consistent colours and contrast.
* Appropriate visual feedback for selected and pressed controls.

### 4.8 Offline Functionality

* All calculation operations must work without internet connectivity.
* Calculation history and user preferences should be stored locally.

---

## 5. Non-Functional Requirements

### Performance

* Buttons should respond immediately.
* Calculations should execute without noticeable delay.
* The application should avoid unnecessary background processing.

### Accuracy

* Calculations must use appropriate numeric precision.
* Floating-point representation issues should be handled appropriately.
* Operator precedence must be respected.

### Reliability

* Invalid input must not crash the application.
* Division by zero must produce a controlled error state.
* Application state should be maintained appropriately during configuration changes.

### Usability

* Buttons should be sufficiently large for touch interaction.
* Text must remain readable on small screens.
* The layout should adapt to different screen sizes and orientations.

### Maintainability

* The codebase should follow clear separation of concerns.
* Calculation logic should be independent of UI presentation.
* Components should be reusable and testable.

---

## 6. Technical Requirements

* Native Android application.
* Java programming language.
* XML layouts.
* Android Gradle build system.
* AndroidX components where appropriate.
* Local persistent storage for history and preferences.
* No mandatory external backend.
* No account or authentication requirement.

---

## 7. Proposed Application Screens

### Main Calculator Screen

Displays the expression, result, and keypad.

### Calculation History

Displays previous expressions and results.

### Settings

Provides theme selection and history management.

---

## 8. Acceptance Criteria

The application will be considered ready when:

1. All basic arithmetic operations work correctly.
2. Decimal and negative number calculations work.
3. Percentage calculations behave consistently.
4. Chained expressions respect operator precedence.
5. Backspace and clear controls work correctly.
6. Division by zero is handled safely.
7. Calculation history is saved and restored.
8. Light and dark themes work correctly.
9. The interface adapts to supported screen sizes.
10. The application works offline.
11. The APK builds successfully.
12. Core functionality passes the relevant tests.

---

## 9. Scope Exclusions

The initial release will not include:

* Scientific calculator functions.
* Graph plotting.
* Equation solving.
* Cloud synchronisation.
* User accounts.
* Online calculation services.
* Advertising or monetisation.

*These features may be considered for future versions.*

---

## 10. Success Definition

The project is successful when it delivers a functional, accurate, attractive, and reliable Android calculator that demonstrates good software engineering practices and satisfies the requirements of the OIBSIP Android development task.