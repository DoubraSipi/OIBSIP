# Calculator v2 — Scientific Mode: Mathematical & Behavioural Specification

Status: **Implemented** — Phases 0–7 complete; Phase 8 (release prep) in progress
Baseline: `77b5a35 Add OIBSIP Calculator app` (Basic Calculator, v1.0)
Branch: `feature/scientific-mode`
Scope: baseline specification for the implemented scientific mode. Latest verification: 109 JVM
tests pass, lint reports 0 errors, and the debug APK builds. Device/emulator QA is still pending.

This document locks the semantics that Phases 2–7 will implement and test. Where a rule is a
judgement call it is marked **[decision]** so it can be approved or changed before code is written.

---

## 1. Baseline invariants (must not regress)

These behaviours of the current Basic Calculator are preserved exactly:

1. `+`, `−`, `×`, `÷`, decimal numbers, unary `+`/`−`, parentheses, `%`, `=`, clear and backspace.
2. Operator precedence: `×`/`÷` before `+`/`−`.
3. Current percentage semantics (see §5).
4. `BigDecimal` arithmetic for basic operations, division at `MathContext(20, HALF_UP)`.
5. Magnitude guard: `|value| ≤ 1E1000` and `scale ≤ 1000`, otherwise `OVERFLOW`.
6. Display formatting: 16 significant digits, max 10 fraction digits, scientific notation at
   `|x| ≥ 1E12` or `|x| < 1E-9` (`NumberFormatter` unchanged unless §8 requires it).
7. History record shape `(id, expression, result, timestamp)`, max 100, newest-first,
   result reuse through `HistoryActivity.EXTRA_SELECTED_RESULT`.
8. Theme handling (`PreferencesManager` + `BaseActivity`) and system-bar inset handling.
9. Portrait display protection (ScrollView + top `Space` + deterministic `result_height`).
10. All 69 existing JVM tests stay green **without modification**.

---

## 2. Lexical model

### 2.1 Display characters (what the input model writes)

| Meaning | Display char(s) |
|---|---|
| add / subtract | `+` / `−` (U+2212) |
| multiply / divide | `×` (U+00D7) / `÷` (U+00F7) |
| decimal point | `.` |
| percent | `%` |
| power | `^` |
| factorial | `!` |
| grouping | `(` `)` |
| pi | `π` |
| Euler's number | `e` |
| scientific notation | uppercase `E` (e.g. `2.5E-4`) |
| functions | `sin(` `cos(` `tan(` `asin(` `acos(` `atan(` `sqrt(` `log(` `ln(` |

The parser also accepts ASCII `-`, `*`, `/`, `+` and the identifiers `pi` / `e`, so persisted or
restored expressions remain parseable. `π` and `pi` are synonyms.

### 2.2 Number grammar

```
NUMBER := ( DIGIT+ ( '.' DIGIT* )? | '.' DIGIT+ )
          ( 'E' ( '+' | '−' | '-' )? DIGIT+ )?
```

- At most one decimal point.
- At least one mantissa digit (`.5` is valid; `.` alone is `INVALID_NUMBER`).
- Exponent is digits only; `1E3.5` is `INVALID_NUMBER`.
- `E` is **uppercase only** inside a literal. Lowercase `e` is always the constant. This removes
  the `2e3` ambiguity.
- `|exponent| ≤ 1000`; a larger exponent is `OVERFLOW` (prevents pathological `BigDecimal` scale).
- Whitespace between tokens is ignored.

### 2.3 Identifiers

- `sin cos tan asin acos atan sqrt log ln` — function names, lowercase, case-sensitive.
- `pi` and `π` — pi; `e` — Euler's number.
- An identifier not in this list is `UNKNOWN_FUNCTION` (e.g. `foo(2)`), or `SYNTAX_ERROR` when
  it appears in operand position without `(`.

---

## 3. Grammar and precedence

Precedence, highest to lowest, as required by the V2 plan:

| Tier | Operators | Associativity | Example |
|---|---|---|---|
| 1 | parentheses / primary values | — | `(2+3)` |
| 2 | functions and constants | — | `sin(30)`, `π`, `e` |
| 3 | factorial `!` | postfix, single | `5!` |
| 4 | exponentiation `^` | **right** | `2^3^2 = 512` |
| 5 | unary `+` / `−` | prefix | `-2^2 = -4` |
| 6 | percentage `%` | postfix, single | `50% = 0.5` |
| 7 | `×` / `÷` | left | `2×3÷4` |
| 8 | `+` / `−` | left | `2+3−4` |

Recursive-descent grammar (this is the intended `ExpressionParser` shape):

```
expression := term ( ( '+' | '−' ) term )*
term       := percentage ( ( '×' | '÷' ) percentage )*
percentage := unary ( '%' )?
unary      := ( '+' | '−' ) unary | power
power      := postfix ( '^' unary )?
postfix    := primary ( '!' )?
primary    := NUMBER
            | CONSTANT
            | FUNCTION '(' expression ')'
            | '(' expression ')'
```

Consequences that are part of the contract:

- `2^3^2 = 512` (right-associative).
- `2^-2 = 0.25` (exponent accepts a unary sign).
- `-2^2 = -4` and `(-2)^2 = 4`.
- `3!^2 = 36` (factorial binds tighter than power).
- `2^3! = 64` (i.e. `2^(3!)`).
- `3!!` is `SYNTAX_ERROR` (no double factorial). Use `(3!)!` if ever needed.
- `%` may appear at most once per percentage operand. `%^`, `%!`, `%%` are `SYNTAX_ERROR`.
  Use `(50%)^2` when a percentage must be raised to a power.
- `2%3`, `2(3)`, `2π`, `2sin(30)`, `)3`, `2 3` are `SYNTAX_ERROR`: **implicit multiplication is
  excluded from V2**. Every multiplication must be an explicit `×`.

---

## 4. Functions, constants and powers

### 4.1 Functions

Each function takes exactly one expression argument in parentheses: `sin(30+15)`.

| Function | Domain | Definition / result |
|---|---|---|
| `sin(x)` | all reals | sine of `x` in current angle mode |
| `cos(x)` | all reals | cosine of `x` in current angle mode |
| `tan(x)` | all reals except singularities | tangent in current angle mode; singularity policy §4.4 |
| `asin(x)` | −1 ≤ x ≤ 1 | inverse sine, output in current angle mode |
| `acos(x)` | −1 ≤ x ≤ 1 | inverse cosine, output in current angle mode |
| `atan(x)` | all reals | inverse tangent, output in current angle mode |
| `sqrt(x)` | x ≥ 0 | `Math.sqrt` |
| `log(x)` | x > 0 | base-10 logarithm |
| `ln(x)` | x > 0 | natural logarithm |

Nested calls are allowed: `sin(cos(0))`, `sqrt(log(100))`.
`sin 30`, `sin()`, `sin(30` are `SYNTAX_ERROR` / incomplete as appropriate.
Domain violations produce `DOMAIN_ERROR` (see §9) and never a crash or `NaN`/`Infinity` display.

### 4.2 Constants

- `π` / `pi` = `3.14159265358979323846` (BigDecimal literal, 21 significant digits).
- `e` = `2.71828182845904523536` (BigDecimal literal, 21 significant digits).
- Constants are exact BigDecimal values inside the expression; they are converted to `double` only
  when passed to a `Math` function (§8).
- `π` and `e` are values, so `2 × π` is required; `2π` is rejected.

### 4.3 Powers and roots

- `^` is right-associative and accepts a unary exponent (`2^-2`).
- If the exponent is an integer in `[-999, 999]`, evaluate with `BigDecimal.pow` semantics
  (exact for non-negative exponents; reciprocal at division context for negative ones) and then
  magnitude-check. This keeps `2^10 = 1024` exact.
- Otherwise evaluate with `Math.pow(double, double)` and apply §8 cleanup.
- `9^0.5 = 3`, `2^0.5 = 1.4142135623731` (15 significant digits, trailing zeros stripped).
- Negative base with a non-integer exponent (e.g. `(-8)^(1/3)`) → `DOMAIN_ERROR`
  (no complex numbers in V2).
- `0^negative` → `DIVIDE_BY_ZERO`.
- `0^0 = 1` **[decision]** (follows `Math.pow`; documented and tested). Change to `DOMAIN_ERROR`
  if the reviewer prefers strict indeterminacy.
- `x²` key inserts `^2`; `√` key inserts `sqrt(`.
- `1/x` key: inserts `1÷(` when the expression is empty or ends mid-operand; when the expression
  ends with a complete numeric literal it wraps it, e.g. `5` → `1÷(5)`. **[decision]**

### 4.4 Tangent singularity policy

`tan(x)` is undefined where `cos(x) = 0`. Because the argument passes through `double`, compare
`|cos(radians)| < 1E-12` and raise `DOMAIN_ERROR`. This makes `tan(90)` in DEG and `tan(π/2)` in
RAD errors instead of returning `1.63E16`, while genuine near-singular values outside the
tolerance remain valid. The tolerance is a named constant so it can be tuned. **[decision]**

---

## 5. Percentage semantics (preserved and extended)

The existing engine treats a right-hand term as a "simple percentage" only when the term consists of
exactly one factor with a trailing `%` and no `×`/`÷` in that term. The same rule is retained.

| Expression | Result | Rule |
|---|---:|---|
| `50%` | `0.5` | standalone percentage = value / 100 |
| `200 + 10%` | `220` | `A + A×B/100` |
| `200 − 10%` | `180` | `A − A×B/100` |
| `200 × 10%` | `20` | `A × (B/100)` |
| `200 ÷ 10%` | `2000` | `A ÷ (B/100)` |
| `10% × 2` | `0.2` | compound term, no additive rule |
| `200 + (10%)` | `200.1` | parentheses break the additive rule |
| `200 + 10% × 2` | `200.2` | compound right term (`0.1 × 2`) |
| `sin(30)%` | `0.005` | percentage of a function result |
| `5!%` | `1.2` | percentage of a factorial |
| `2^3%` | `0.08` | percentage applies after power (`8%`) |
| `-50%` | `-0.5` | unary sign then percentage |

Additional rules:

- `%` is a postfix on a percentage operand; it cannot be followed by `^` or `!` without parentheses.
- The additive rule triggers for `A ± B%` where the *right term* is a simple percentage; this
  includes scientific operands (`200 + sin(30)% = 201`). This is consistent but must be tested.
- `200 + 10%%` and `10%2` are `SYNTAX_ERROR`.

---

## 6. Factorial

- Domain: non-negative integers `n`, `0 ≤ n ≤ 170`.
- `0! = 1`, `1! = 1`, `5! = 120`, `10! = 3628800`, `170!` is the largest supported.
- Negative or non-integer argument → `INVALID_FACTORIAL` (`3.5!`, `(-1)!`, `(1÷3)!`).
- `n > 170` → `OVERFLOW` (170 is the largest factorial within IEEE-754 double range; results above
  it are outside practical calculator use). **[decision]**
- Computed exactly with a `BigDecimal` loop, so no `double` rounding artefact.
- Factorial binds tighter than `^` (§3). Double factorial `!!` is rejected.

---

## 7. Scientific notation (EXP)

- The `EXP` key appends uppercase `E` to the **current numeric literal**.
- Valid only when the literal already has at least one mantissa digit (`2`, `2.5`, `.5`); otherwise
  the key is ignored.
- Only one `E` per literal. After `E`, digits are appended; `±` toggles the exponent sign;
  decimal point is ignored (`1E2.5` cannot be produced by the keys and is `INVALID_NUMBER`).
- Backspace: removes a trailing exponent digit; then the exponent sign; then the `E`; then normal
  mantissa editing.
- Incomplete input (`2E`, `2E−`) shows a neutral preview and yields `INVALID_NUMBER` on `=`.
- `1E3 = 1000`, `2.5E4 = 25000`, `1E−3 = 0.001`.
- Display of results continues to use `NumberFormatter` (scientific above `1E12` or below `1E-9`).

---

## 8. Angle modes and precision policy

### 8.1 Angle modes

- `enum AngleMode { DEG, RAD }` in the `calculator` package; **DEG is the default**.
- Trig input: DEG converts degrees→radians (`Math.toRadians`) before calling `Math`.
- Inverse trig output: radians→degrees (`Math.toDegrees`) in DEG mode.
- Engine API: keep `evaluate(String)` / `calculate(String)` working (defaults to DEG) and add
  `evaluate(String, AngleMode)` / `calculate(String, AngleMode)`. The engine never reads Android
  preferences.
- Mode is persisted (`PreferencesManager`, key `angle_mode`, values `deg`/`rad`) and saved in
  instance state. The UI must always show the active mode.
- Changing the mode re-evaluates the preview of an **unevaluated** expression. An already evaluated
  result (`=` pressed) is left as-is until a new calculation.

### 8.2 Numeric policy

1. Basic arithmetic stays in `BigDecimal` exactly as today.
2. Scientific functions (`sin cos tan asin acos atan sqrt log ln`, non-integer power) evaluate in
   `double`.
3. Convert the `double` result with `BigDecimal.valueOf(result)` (shortest round-trippable decimal),
   then round to **15 significant digits, HALF_UP**.
   - `sin(30)` → `0.49999999999999994` → `0.5`
   - `cos(60)` → `0.5000000000000001` → `0.5`
   - `tan(45)` → `0.9999999999999999` → `1`
   - `asin(0.5)` DEG → `30.000000000000004` → `30`
   - `sqrt(2)` → `1.4142135623731` internally, displayed as `1.4142135624`
   - `log(1000)` → `2.9999999999999996` → `3`
4. Reject `NaN` and `Infinity` after every function/exponent evaluation → `PRECISION_ERROR`.
5. Normalize `-0` to `0`.
6. Constants keep their 21-digit literals; the 15-digit cleanup applies only to function outputs.
7. The formatter then applies its existing 16-significant-digit/10-fraction-digit rules. Cleanup to
   15 digits is deliberate: it removes binary artefacts and keeps chained calculations accurate,
   while the existing 10-fraction-digit display policy (locked by the v1 formatter tests) is kept
   for consistency. The 15-digit value is retained for subsequent operations even when the display
   shows 10 decimal places. **[decision]**

---

## 9. Error taxonomy

Existing reasons are retained. New reasons and their user-facing strings:

| Reason | Trigger | Proposed string |
|---|---|---|
| `DOMAIN_ERROR` | `sqrt(-1)`, `log(0)`, `ln(-1)`, `asin(2)`, `acos(2)`, `tan(90°)`, negative base with fractional exponent, `0^0` if changed | `Invalid input for this function` |
| `INVALID_FACTORIAL` | negative or non-integer factorial | `Factorial needs a non-negative integer` |
| `UNKNOWN_FUNCTION` | unrecognised identifier, e.g. `foo(2)` | `Unknown function` |
| `INVALID_EXPONENT` | malformed exponent literal or unsupported exponent form | `Invalid exponent` |
| `PRECISION_ERROR` | `NaN` / `Infinity` result that passed a domain check | `Result is not a valid number` |
| existing `DIVIDE_BY_ZERO` | `A ÷ 0`, `0^negative` | `Cannot divide by zero` |
| existing `OVERFLOW` | magnitude > `1E1000`, scale > 1000, factorial > 170, `|EXP| > 1000` | `Number is too large` |
| existing `SYNTAX_ERROR` / `INVALID_NUMBER` / `EMPTY_EXPRESSION` | malformed input | `Invalid expression` |

`MainActivity.errorMessage` maps every reason; no mathematical input may crash the app.
New strings go in `values/strings.xml` only (no hard-coded UI text).

---

## 10. Input model contract (Phase 3 target)

The model remains platform-independent (pure Java, JVM-testable). New/changed API:

```java
void insertFunction(String name)      // "sin", "cos", ... -> writes "sin("
void insertConstant(char constant)    // 'π' or 'e'
void inputOpenParenthesis()
void inputCloseParenthesis()
void inputPower()                     // '^'
void inputFactorial()                 // '!'
void inputScientificNotation()        // 'E'
void setAngleMode(AngleMode mode)
AngleMode getAngleMode()
```

Rules:

1. **Start of input.** If `evaluated` or an error is present, the first scientific key resets the
   editor, matching the current digit/operator behaviour.
2. **Explicit multiplication.** When a value already ends the expression (`digit`, `.`, `)`, `%`,
   `!`, `π`, `e`), inserting a function, constant or `(` prepends `×` in the expression string:
   `2` + SIN → `2×sin(`. The parser never infers multiplication. **[decision]**
3. **Function tokens.** Backspace removes a complete trailing function opener (`sin(`, `sqrt(`, …)
   in one press; otherwise it removes one character. `π` and `e` are removed one character at a time.
4. **Parentheses.** `)` is ignored unless there is an unmatched `(` and the expression does not end
   with an operator, `(`, `^` or `E`.
5. **Power / factorial.** `^` is accepted after a value; `!` is accepted after a value and ignored
   if `!` is already the last character. Neither is accepted at the start of an expression.
6. **Percent.** Extend the current rule to allow `%` after `)`, `!`, `π` and `e` (not only digits).
7. **EXP.** Only after a numeric mantissa; see §7.
8. **Sign toggle (`±`).** Keep existing numeric behaviour; after `E` it toggles the exponent sign;
   for scientific values it toggles the sign of the trailing numeric/constant operand when
   unambiguous, otherwise it is ignored rather than corrupting a token.
9. **Preview.** Partial input must never crash or show a wrong value. The preview strips incomplete
   trailing tokens (`+ − × ÷ ^ ( . E E−`) until a parse succeeds; if none succeeds the preview is
   blank (neutral), matching today’s behaviour for `sin(`.
10. **State.** `restoreState(...)` gains the angle mode (and `MainActivity` also restores scientific
    panel state). Existing saved-state keys remain valid; missing keys fall back to DEG/Basic.

Key mapping for Phase 4/5:

| Key label | Inserts |
|---|---|
| `sin` `cos` `tan` | `sin(` `cos(` `tan(` |
| `INV` (2nd) | swaps the three trig keys to `asin(` `acos(` `atan(` |
| `√` | `sqrt(` |
| `x²` | `^2` |
| `x^y` | `^` |
| `log` `ln` | `log(` `ln(` |
| `π` `e` | `π` `e` |
| `EXP` | `E` |
| `( )` | parentheses |
| `!` | `!` |
| `1/x` | `1÷(` or wraps the trailing literal (§4.3) |
| `DEG`/`RAD` | toggles angle mode |

---

## 11. UI, layout and state contract (Phases 4–6)

This section is a contract for later phases, not an implementation.

### 11.1 Portrait

- Basic Mode keeps the current 4×5 keypad, key sizes and touch targets unchanged.
- An `SCI` toggle in the header switches to Scientific Mode and back; the toggle state is visible
  (selected state + content description) and persisted for the portrait session/app restart.
- Recommended scientific presentation: a mode-switched compact grid (5 columns) that still contains
  every basic operation, with an `INV` toggle for inverse trig. This avoids stacking a second panel
  on top of the already height-constrained 5×72dp keypad.
- Fallback if measurement shows insufficient height: a single horizontally scrollable scientific
  strip (52dp high) above the basic keypad, with the display card given a `minHeight`.
- No key may fall below the 48dp touch target. Do not shrink the Basic Mode keypad.
- The display must remain fully visible in both modes, including long expressions; the existing
  ScrollView + top `Space` + `result_height` treatment is the baseline and must not be weakened.

### 11.2 Landscape

- Landscape always exposes scientific functions automatically.
- Proposed right-hand keypad: 6 columns × 5–6 rows at ≥48dp; `INV` swaps trig to inverse.
- The left display column must receive the **same** display protection as portrait (ScrollView +
  top `Space` + `result_height`); the current `layout-land` still has the old bottom-gravity /
  `wrap_content` auto-size result and is a known parity bug.
- `SCI` toggle is hidden or disabled in landscape (functions always available).

### 11.3 State and persistence

- `MainActivity` saved instance state adds `angleMode` and `scientificMode` (portrait); existing
  expression/evaluated/lastValue/error keys are unchanged.
- `PreferencesManager` adds `angle_mode` (`deg`/`rad`, default `deg`) and
  `portrait_scientific_mode` (`basic`/`scientific`, default `basic`); keep the injectable
  `PreferenceStore` pattern so it stays unit-testable.
- Orientation changes preserve the unfinished expression, result, error state, angle mode and
  portrait SCI preference. Landscape ignores the portrait preference for layout selection.
- Angle-mode changes are persisted immediately.

### 11.4 Accessibility

- New keys get explicit `contentDescription`s (`sine`, `inverse sine`, `square root`,
  `factorial`, `pi`, `Euler's number`, `scientific notation`, `angle mode degrees`, …).
- `SCI` toggle exposes its checked state; `DEG`/`RAD` is communicated as text, not colour alone.
- Expression/result keep `textIsSelectable` / `accessibilityLiveRegion`.

### 11.5 History

- Storage format is unchanged: expression string + formatted result string + timestamp.
- Scientific expressions are stored exactly as displayed (`sin(30) = 0.5`,
  `sqrt(81) = 9`, `5! = 120`).
- Result reuse already parses both plain and scientific (`BigDecimal` accepts `1.5E20`), so no
  history migration is required.

---

## 12. Test matrix (Phase 2/3 deliverables)

All expected values are compared through `NumberFormatter.format` (string equality) or
`BigDecimal.compareTo`, so 15-digit cleanup is part of the assertions.

### 12.1 Regression (must stay green)

Every existing test in `CalculatorEngineTest`, `CalculatorInputModelTest`, `NumberFormatterTest`,
`CalculationExceptionTest`, history-codec/repository and preferences tests.

### 12.2 Trigonometry — DEG

| Expression | Expected |
|---|---|
| `sin(0)` | `0` |
| `sin(30)` | `0.5` |
| `cos(0)` | `1` |
| `cos(60)` | `0.5` |
| `tan(45)` | `1` |
| `sin(90)` | `1` |
| `cos(90)` | `0` |
| `tan(90)` | `DOMAIN_ERROR` |
| `sin(30+60)` | `1` |
| `2+sin(30)×4` | `4` |
| `-sin(30)` | `-0.5` |

### 12.3 Trigonometry — RAD

| Expression | Expected |
|---|---|
| `sin(π÷6)` | `0.5` |
| `cos(π)` | `-1` |
| `tan(π÷4)` | `1` |
| `tan(π÷2)` | `DOMAIN_ERROR` |

### 12.4 Inverse trigonometry

| Expression | Mode | Expected |
|---|---|---|
| `asin(0.5)` | DEG | `30` |
| `asin(0.5)` | RAD | `0.5235987756` |
| `acos(1)` | either | `0` |
| `acos(0)` | DEG | `90` |
| `atan(1)` | DEG | `45` |
| `atan(1)` | RAD | `0.7853981634` |
| `asin(2)` | either | `DOMAIN_ERROR` |
| `acos(-2)` | either | `DOMAIN_ERROR` |

### 12.5 Powers and roots

| Expression | Expected |
|---|---|
| `2^3` | `8` |
| `2^0` | `1` |
| `2^10` | `1024` |
| `9^0.5` | `3` |
| `2^0.5` | `1.4142135624` |
| `2^-2` | `0.25` |
| `2^3^2` | `512` |
| `-2^2` | `-4` |
| `(-2)^2` | `4` |
| `sqrt(81)` | `9` |
| `sqrt(0)` | `0` |
| `sqrt(-1)` | `DOMAIN_ERROR` |
| `(-8)^(0.5)` | `DOMAIN_ERROR` |
| `0^-1` | `DIVIDE_BY_ZERO` |
| `0^0` | `1` (§4.3 decision) |

### 12.6 Logarithms and constants

| Expression | Expected |
|---|---|
| `log(100)` | `2` |
| `log(1000)` | `3` |
| `ln(e)` | `1` |
| `ln(1)` | `0` |
| `log(0)` | `DOMAIN_ERROR` |
| `ln(-1)` | `DOMAIN_ERROR` |
| `π` | `3.1415926536` |
| `2×π` | `6.2831853072` |
| `e^1` | `2.7182818285` |

### 12.7 Factorial

| Expression | Expected |
|---|---|
| `0!` | `1` |
| `1!` | `1` |
| `5!` | `120` |
| `10!` | `3628800` |
| `3.5!` | `INVALID_FACTORIAL` |
| `(-1)!` | `INVALID_FACTORIAL` |
| `171!` | `OVERFLOW` |
| `3!!` | `SYNTAX_ERROR` |

### 12.8 Scientific notation

| Expression | Expected |
|---|---|
| `1E3` | `1000` |
| `2.5E4` | `25000` |
| `1E−3` | `0.001` |
| `1E3+2` | `1002` |
| `1E1001` | `OVERFLOW` |
| `2E` | `INVALID_NUMBER` on `=` |
| `1E2.5` | `INVALID_NUMBER` |

### 12.9 Mixed expressions and precedence

| Expression | Expected |
|---|---|
| `sqrt(25)+log(100)` | `7` |
| `(2+3)×4` | `20` |
| `200+10%` | `220` |
| `200−10%` | `180` |
| `200×10%` | `20` |
| `200÷10%` | `2000` |
| `200+(10%)` | `200.1` |
| `sin(30)%` | `0.005` |
| `5!%` | `1.2` |
| `2^3%` | `0.08` |
| `2π` | `SYNTAX_ERROR` |
| `2(3+4)` | `SYNTAX_ERROR` |
| `sin 30` | `SYNTAX_ERROR` |
| `foo(2)` | `UNKNOWN_FUNCTION` |
| `(` | `SYNTAX_ERROR` (or empty/incomplete) |

### 12.10 Input-model tests

- Digit/decimal/operator behaviour unchanged.
- `insertFunction("sin")` writes `sin(`; after a value it writes `×sin(`.
- `insertConstant('π')` writes `π`; after a value writes `×π`.
- `insertFunction` after `=` starts a fresh expression.
- Backspace removes `sin(` as one token; removes `π` as one character; removes `E−` safely.
- Open/close parenthesis rules and unmatched `)` ignoring.
- `^`/`!` rejected at the start and after operators.
- EXP entry: `2` `EXP` `−` `3` → `2E−3`; backspace sequence is coherent.
- Preview for `sin(`, `sqrt(`, `2^`, `log(`, `2.5E` is blank and never throws.
- Angle-mode set/get and `restoreState` round-trip.
- Result reuse of `1.5E20` and `0.5` works.

### 12.11 Manual UI/device tests (Phase 7, blocked in this environment)

Portrait Basic, portrait Scientific, SCI toggle, landscape automatic scientific, rotation with an
unfinished expression, each theme, small-screen height, long expression visibility, 48dp targets,
haptics, history reuse, accessibility labels. A successful Gradle build is not evidence of UI
correctness; these must be run on a device/emulator before release.

---

## 13. Implementation phases and complexity

| Phase | Deliverable | Complexity | Main risk |
|---|---|---|---|
| 0 | Feature branch, baseline APK/commit verified | Low | dirty working tree (unrelated projects) |
| 1 | This specification, approved | Low–Medium | ambiguous percent/EXP/factorial semantics |
| 2 | Parser/engine: grammar, functions, constants, power, factorial, DEG/RAD, errors, tests | **High** | preserving additive-percent flag through the new tiers; BigDecimal/double boundary |
| 3 | Input model: tokens, EXP, parentheses, power, factorial, backspace, preview, angle state, tests | **High** | current char-based helpers (`toggleSign`, `trailingNumberStart`, `refreshPreview`) assume single-char tokens |
| 4 | Portrait UI: SCI toggle, scientific keypad, DEG/RAD, display protection | Medium–High | height-constrained layout, 48dp targets, clipping regression |
| 5 | Landscape UI: automatic scientific layout, display parity fix | Medium | crowding, parity with portrait fix |
| 6 | Persistence/integration: angle mode, SCI preference, rotation state, history, formatting | Low | state-key compatibility |
| 7 | Regression + lint + build + device QA | Medium | no device/emulator available here |
| 8 | Release prep: APK, README, screenshots, demo, notes | Low–Medium | evidence capture |

Phase 2 and Phase 3 are the critical path. They should land before any UI work so the UI can be
wired to a tested model rather than driving parser changes.

---

## 14. Acceptance gates

V2 is not releasable until all of the following hold:

1. All existing tests pass unchanged; new scientific tests cover §12.
2. Basic arithmetic, percentage and history behave exactly as v1.
3. DEG/RAD is correct for trig and inverse trig; mode survives rotation and restart.
4. Functions, constants, powers, factorial and EXP match this specification.
5. Invalid input always surfaces a typed error and never crashes.
6. Portrait Basic, portrait Scientific and landscape Scientific are usable on small and large
   screens, with the expression and result fully visible and ≥48dp touch targets.
7. The landscape display parity bug is fixed.
8. Themes, accessibility and history reuse are verified on a device/emulator.
9. Lint has no new errors; debug APK builds; no new runtime dependency is introduced.

---

## 15. Decisions to confirm before Phase 2

1. `0^0 = 1` (vs `DOMAIN_ERROR`).
2. Factorial limit `n ≤ 170` with `OVERFLOW` above it.
3. Tangent singularity tolerance `|cos| < 1E-12`.
4. 15-significant-digit cleanup for scientific function results.
5. Uppercase `E` only in numeric literals; lowercase `e` is the constant.
6. Auto-insert an explicit `×` when a function/constant/`(` is inserted after a value.
7. `1/x` wraps a trailing literal as `1÷(5)` when possible.
8. Portrait scientific presentation: mode-switched compact 5-column grid (recommended) versus
   horizontally scrollable strip above the basic keypad.
9. New error strings as listed in §9.
