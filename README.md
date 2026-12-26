<!-- =============================================================================
SYNWAVE-ANDROID
Copyright (C) JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
GPL-3.0-or-later - see LICENSE
============================================================================= -->

<p align="center">
  <img src="images/SYNWAVE_BANNER.svg" alt="SYNWAVE-ANDROID banner" width="100%">
</p>

# SYNWAVE-ANDROID

<p align="center">
  <b>English</b> |
  <a href="README_spa.md">Español</a> |
  <a href="README_deu.md">Deutsch</a> |
  <a href="README_fra.md">Français</a> |
  <a href="README_ita.md">Italiano</a> |
  <a href="README_jpn.md">日本語</a> |
  <a href="README_zho.md">简体中文</a> |
  <a href="README_por.md">Português</a>
</p>

**The Android application to supervise and control SYNWAVE from a phone or tablet.**

<p align="center">
  <img src="https://img.shields.io/badge/License-GPL%203.0--or--later-D90429.svg" alt="GPL-3.0-or-later">
  <img src="https://img.shields.io/badge/Language-Kotlin-5E656E.svg" alt="Language: Kotlin">
  <img src="https://img.shields.io/badge/Version-0.0.6-D90429.svg" alt="Version: 0.0.6">
  <img src="https://img.shields.io/badge/Maturity-scaffolding-0B0B0D.svg" alt="Maturity: scaffolding">
</p>

---

**Honest status:** This repository is at an early stage. Only what is listed below is implemented, and nothing has run on real SYNWAVE hardware.

---

## 📋 At a glance

| | |
|---|---|
| Version | `0.0.6` |
| Maturity | Scaffolding |
| Stack | Kotlin, Jetpack Compose |
| Target | Android phones and tablets |
| License | GPL-3.0-or-later |
| Tests | 147 (`gradle test`) |

## 📡 What it is

The Android application to supervise and control SYNWAVE from a phone or tablet.

SYNWAVE is a digital FM (87-108 MHz) and DAB (174-230 MHz) transmitter and exciter project with a low-level RF output for external power amplifiers. These are design targets, not measured figures.

## 🧩 Architecture

<p align="center">
  <img src="images/architecture.svg" alt="Architecture" width="100%">
</p>

It is a client of SYNWAVE-SERVER with no access to hardware buses. Critical orders are never queued while there is no connection.

## 🔧 What is here today

Server address settings over the equipment network and over the Wi-Fi of the wall screen, over HTTPS, or plain HTTP only to a private network address, with a warning that nothing is encrypted. Sign-in with user, password and one-time code (or an access token, which only reads), with several saved servers. Pages for status, programme, alarms, settings and the server program; the role decides what is offered and every order is confirmed, among them the request to mute RF, clearing a fault, the manual override and a configuration change. Only the broadcast page leads to a transmission: arm and then go on air, two confirmed orders of the operator role, on a server with arming switched on (today with a simulated supervisor only); no such order is sent again on its own, and a stop button that needs no confirmation stays in view. An administrator can handle program updates and backups, and the session can be handed to the watch. Eight languages and unit tests. Not tried on a phone or against a running server. Closed alarms show when they closed, and phone notices of new serious alarms can be switched on while the application is open. A DAB+ stations page shows each streaming station of the server with its source, texts, level meters and alarms, and plays one on the phone while the page is open; stations are added and changed in SYNWAVE-STUDIO.

It also shows the history of a reading with its lowest and highest values and CSV export, a monthly report, the checks before going on air, the list of nodes and level meters. An optional lock with the phone (off from the factory) can guard opening the application and orders that change something; it never holds back the stop. The network of a DAB multiplex and the external encoder of a station can also be set from the phone, each with its own switch (off from the factory) and after a confirmation. Its All outputs view switches the 8 FM and 4 DAB outputs, simulated, after a confirmation.

RDS is edited with four editor profiles, the output level timetable as a grid of the week and of dates, and the EDI reception has its switches (off as shipped). The level meters are segmented stereo meters fed by the fast level stream of the server, and the server can be found on the local network or set from the text of its pairing code. The encoder of each streaming station and its DAB language are chosen from the phone, an administrator edits the settings of the server, and there are pages for time synchronisation and the network, the level ceiling, the alarm channels and FM figures. Every change from the phone that is new here is off as shipped. It needs a SYNWAVE-SERVER with these routes.

Continuity and Recorder pages show the offers after a mains cut or as reserve and the recorder with its time line and the black box captures; a Roles page (administrator, read only) and the RDS2 carrier plan on the RDS page are shown too. Unit tests only; not tried against a running server.

## 📸 Screenshots

Taken from the application running in an Android emulator by `tools/screenshots.py` (workflow `Screenshots`). The server is SYNWAVE-SERVER with its simulated subsystem, behind a TLS proxy made for the capture: nothing shown comes from hardware.

<p align="center">
  <img src="docs/screenshots/not-configured.png" alt="First start: no server configured" width="40%">
  <br>
  <sub>First start: no server configured</sub>
</p>

<p align="center">
  <img src="docs/screenshots/connected.png" alt="Connected to the server (simulated)" width="40%">
  <br>
  <sub>Connected to the server (simulated)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/mute-request.png" alt="After a request to mute the RF (simulated)" width="40%">
  <br>
  <sub>After a request to mute the RF (simulated)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/on-air.png" alt="The On air page (simulated)" width="40%">
  <br>
  <sub>The On air page (simulated)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/alarms.png" alt="Alarms (simulated)" width="40%">
  <br>
  <sub>Alarms (simulated)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/more.png" alt="The More page: the rest of the pages of the application" width="40%">
  <br>
  <sub>The More page: the rest of the pages of the application</sub>
</p>

<p align="center">
  <img src="docs/screenshots/checks.png" alt="Checks: what the application verified (simulated)" width="40%">
  <br>
  <sub>Checks: what the application verified (simulated)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/sync.png" alt="Synchronisation: time reference and clock alarms (simulated)" width="40%">
  <br>
  <sub>Synchronisation: time reference and clock alarms (simulated)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/network.png" alt="Network: discovery, pairing and outputs (simulated)" width="40%">
  <br>
  <sub>Network: discovery, pairing and outputs (simulated)</sub>
</p>

## 📊 Project status

| Item | State |
|---|---|
| Structure, tests and CI | 🟡 |
| Features | 🟡 |
| Validation on real hardware | 🔴 |

🟡 started, 💡 planned, 🔴 not done.

## 📂 Repository structure

```text
SYNWAVE-ANDROID/
├── .github/
│       # Workflows and templates
├── app/
│       # Application module
├── docs/
│       # Documentation and figure sources
├── gradle/
│       # Gradle wrapper
├── images/
│       # Banner, icon and figures
├── tools/
│       # Repository tools and validator
├── README.md, README_deu.md, README_fra.md, README_ita.md
│   README_jpn.md, README_por.md, README_spa.md, README_zho.md
│       # This document in eight languages
├── CODE_OF_CONDUCT.md, CONTRIBUTING.md, SECURITY.md
│   SUPPORT.md
│       # Contribution, conduct, security and support
├── .gitattributes, .gitignore
│       # Git settings
├── build.gradle.kts, gradle.properties, gradlew, gradlew.bat
│   settings.gradle.kts
│       # Build configuration
├── build-test.bat, build-test.sh, build.bat, build.sh
│   test.bat, test.sh
│       # Build, test and run launchers
├── CHANGELOG.md
│       # Change history
├── LICENSE
│       # License text
└── synwave.project.json
        # Project manifest
```

<p align="center">
  <img src="images/repository-structure.svg" alt="Repository structure" width="100%">
</p>

## 🚀 Getting started

Check the repository, then build and test it. Builds also run in GitHub Actions.

```bash
python tools/synwave_ci_validate.py
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

## 🛡️ Safety

Nothing transmits by default. Arming is separate from configuring, the independent hardware RF inhibit has the last word, and a stale or missing value is unknown, never good. Transmitting requires a licence in most countries.

## 🔗 Related repositories

**SYNWAVE** is made of independent repositories. Each one has its own version, its own tests and its own README; this is the whole family:

* **[SYNWAVE-CORE](https://github.com/JuanenRac/SYNWAVE-CORE)** - The shared model of SYNWAVE: the contracts and definitions the other repositories build on.
* **[SYNWAVE-DOCS](https://github.com/JuanenRac/SYNWAVE-DOCS)** - The public documentation of SYNWAVE and the tools that draw the brand and write the README files of every repository.
* **[SYNWAVE-SERVER](https://github.com/JuanenRac/SYNWAVE-SERVER)** - The server of SYNWAVE: the single point that clients talk to for API, state and orchestration.
* **[SYNWAVE-STUDIO](https://github.com/JuanenRac/SYNWAVE-STUDIO)** - The web application to configure and operate SYNWAVE from a computer.
* **[SYNWAVE-HMI](https://github.com/JuanenRac/SYNWAVE-HMI)** - The local console of the equipment, on an ESP32-P4 touch display.
* **SYNWAVE-ANDROID** (this repository) - The Android application to supervise and control SYNWAVE from a phone or tablet.
* **[SYNWAVE-IOS](https://github.com/JuanenRac/SYNWAVE-IOS)** - The iPhone application to supervise and control SYNWAVE, a port of the Android one.
* **[SYNWAVE-WATCH-ANDROID](https://github.com/JuanenRac/SYNWAVE-WATCH-ANDROID)** - The Wear OS application for alerts and a short status summary on the wrist.
* **[SYNWAVE-MEDIA](https://github.com/JuanenRac/SYNWAVE-MEDIA)** - Media ingest: sources, buffers, resampling and metadata before encoding.
* **[SYNWAVE-ENCODER](https://github.com/JuanenRac/SYNWAVE-ENCODER)** - The encoding engines of SYNWAVE, developed by the project.
* **[SYNWAVE-MUX](https://github.com/JuanenRac/SYNWAVE-MUX)** - Multiplexing per broadcast standard, for FM and DAB.
* **[SYNWAVE-BROADCAST](https://github.com/JuanenRac/SYNWAVE-BROADCAST)** - Scheduling and coordination of the services on air: profiles, continuity and failover.
* **[SYNWAVE-CONTROL](https://github.com/JuanenRac/SYNWAVE-CONTROL)** - The boundary between the services and the hardware: abstraction, drivers and supervision.
* **[SYNWAVE-FPGA](https://github.com/JuanenRac/SYNWAVE-FPGA)** - The FPGA design: the real-time part of the signal path and its hardware guards.
* **[SYNWAVE-RF](https://github.com/JuanenRac/SYNWAVE-RF)** - RF control: profiles, permission to transmit, calibration data and telemetry.
* **[SYNWAVE-RF-ANALYZER](https://github.com/JuanenRac/SYNWAVE-RF-ANALYZER)** - Acquisition and measurement on a coupled sample of the output signal.
* **[SYNWAVE-HARDWARE](https://github.com/JuanenRac/SYNWAVE-HARDWARE)** - The design files of the carrier board: converters, clocks, low-level RF and interlock.
* **[SYNWAVE-PA](https://github.com/JuanenRac/SYNWAVE-PA)** - The design of separate FM and DAB power amplifier stages with their filters and cooling.
* **[SYNWAVE-POWER](https://github.com/JuanenRac/SYNWAVE-POWER)** - The design of the power supplies, DC distribution, protections and power-up order.
* **[SYNWAVE-FIRMWARE](https://github.com/JuanenRac/SYNWAVE-FIRMWARE)** - The firmware of the controllers inside the modules: amplifier pallets, supplies and auxiliary supervisor.
* **[SYNWAVE-OS](https://github.com/JuanenRac/SYNWAVE-OS)** - The Linux image of the compute module, with its services, updates and recovery.
* **[SYNWAVE-INFRA](https://github.com/JuanenRac/SYNWAVE-INFRA)** - Delivery: packaging, signing, component lists, deployment and rollback.
* **[SYNWAVE-TOOLS](https://github.com/JuanenRac/SYNWAVE-TOOLS)** - Developer tools: validators, diagnostics, log analysis and laboratory helpers.
* **[SYNWAVE-TEST](https://github.com/JuanenRac/SYNWAVE-TEST)** - Simulators, conformance vectors and test benches for the whole ecosystem.
* **[SYNWAVE-SDK](https://github.com/JuanenRac/SYNWAVE-SDK)** - Client libraries for programs that use the public API of SYNWAVE.
* **[SYNWAVE-UPDATER](https://github.com/JuanenRac/SYNWAVE-UPDATER)** - Finds, installs and updates the SYNWAVE repositories on a computer, one project at a time, from the command line or a window in eight languages.

## 👤 Author

**JuanenRac (Electro Hobby 3D)** · electrohobby3d@gmail.com

## 📄 License

See [LICENSE](LICENSE) (GPL-3.0-or-later).
