# OASIS INFOBYTE Android App Development Internship

This repository contains three Android applications developed as practical projects during the **Oasis Infobyte (OIBSIP) Android App Development Internship**.

Each project is maintained on its own Git branch and includes source code, documentation and a downloadable APK.

## Internship Projects

| Task | Application | Description | Source Code | APK |
|---|---|---|---|---|
| Unit Converter | **Iyexa** | Unit, currency, duration and time-zone conversion, multi-target results, saved workspaces and Scan-to-Convert. | [UnitConverter](UnitConverter/) | [Download APK](UnitConverter/releases/Iyexa-v2.0.0-debug.apk) |
| Productivity App | **ETO** | Organise goals, plans, tasks, notes and progress in one workspace. | [ToDoApp](https://github.com/DoubraSipi/OIBSIP/tree/submission/eto/ToDoApp) | [Download APK](https://github.com/DoubraSipi/OIBSIP/raw/refs/heads/submission/eto/ToDoApp/releases/ETO-v1.0.0-debug.apk) |
| Calculator | **CalcNow** | Everyday arithmetic and scientific calculator functionality. | [Calculator](https://github.com/DoubraSipi/OIBSIP/tree/submission/calnow/Calculator) | [Download APK](https://github.com/DoubraSipi/OIBSIP/raw/refs/heads/submission/calnow/Calculator/releases/CalcNow-v1.0.0.apk) |

## 1. Iyexa – Unit Converter

Iyexa is a native Android application built with Java and XML. It supports unit, currency, duration and time-zone conversion, multi-target results, saved workspaces and on-device Scan-to-Convert.

- **Branch:** `main`
- **Project:** [UnitConverter](UnitConverter/)
- **Documentation:** [UnitConverter/README.md](UnitConverter/README.md)
- **APK:** [Iyexa v2.0.0](UnitConverter/releases/Iyexa-v2.0.0-debug.apk)

## 2. ETO – Productivity App

ETO takes its name from the Yoruba word *Ètò*, meaning plan, arrangement or organisation. It brings goals, plans, tasks, notes and progress together in one productivity workspace.

- **Branch:** [`submission/eto`](https://github.com/DoubraSipi/OIBSIP/tree/submission/eto)
- **Project:** [ToDoApp](https://github.com/DoubraSipi/OIBSIP/tree/submission/eto/ToDoApp)
- **APK:** [ETO v1.0.0](https://github.com/DoubraSipi/OIBSIP/raw/refs/heads/submission/eto/ToDoApp/releases/ETO-v1.0.0-debug.apk)

The project built successfully and its Gradle unit-test task was run. It has not been physically tested on a device.

## 3. CalcNow – Calculator

CalcNow combines everyday arithmetic with scientific calculator functionality.

- **Branch:** [`submission/calnow`](https://github.com/DoubraSipi/OIBSIP/tree/submission/calnow)
- **Project:** [Calculator](https://github.com/DoubraSipi/OIBSIP/tree/submission/calnow/Calculator)
- **APK:** [CalcNow v1.0.0](https://github.com/DoubraSipi/OIBSIP/raw/refs/heads/submission/calnow/Calculator/releases/CalcNow-v1.0.0.apk)

The project passed 109 JVM unit tests, and lint reported zero errors and six warnings. It has not been physically tested on a device.

## Development and Learning

These projects involved application planning, interface design, implementation, debugging, testing, build configuration, APK generation and Git/GitHub version control.

A notable part of this experience was carrying out much of the development workflow using an Android smartphone with a Linux development environment.

## Repository Structure

The repository contains three projects maintained on separate branches.

### main – Iyexa

```text
OIBSIP/
├── README.md
└── UnitConverter/
    ├── app/
    ├── branding/
    ├── releases/
    └── README.md
