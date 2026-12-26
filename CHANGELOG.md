# Changelog

All notable changes to this project are documented here.

## [Unreleased]

## [0.0.6] - Multiplexer page, equipment profile, RDS profiles and more drawn pages

- RDS editor profile: basic, intermediate, advanced, complete and the new RDS2, chosen on the RDS page. RDS2 shows everything of complete and the plan of the additional carriers; the other four leave that plan out. A server that does not take the new value keeps nothing and the choice stands while the application is open. Eight languages and unit tests. Not tried on a phone or against a running server.
- Broadcast page: the supervision of the primary and the backup input is drawn, with the source on air, the counters of the output and the state and figures of each input. It only reads. Eight languages and unit tests. Not tried on a phone or against a running server.
- Multiplexer page: the path from the stations through the multiplex to the files, a level meter for every station and sub-channel, the output files with their rate, the services, memory and load of the computer, and the remote control of the DAB multiplexer (rename, programme type, inputs, EDI destinations, announcements, reload and reconfigure). The orders are off as shipped, offered only to who may configure or administer, and each one is confirmed. Eight languages and unit tests. Needs a SYNWAVE-SERVER with `/api/mux-status` and `/api/multiplex/control`. Not tried on a phone or against a running multiplexer.
- The equipment profile of the server is followed: pages, live readings, outputs and analyzer blocks of a band the unit is not for are hidden, and a factory profile is shown on the about page. Without a profile everything is shown; the air page and the stop button are never hidden. Eight languages and unit tests. Not tried on a phone or against a running server.
- More of the screens are drawn instead of written: synchronisation, network, alarm channels, nodes, system, updates and backup with state tiles, gauges and icon buttons, and help as cards that open. Nothing is removed. Not tried on a phone.
- Continuity and Recorder pages: the offers after a mains cut or as reserve drawn as steps, taken only on the air page with its own confirmations; the recorder with its status tiles, a time line of files and marks, and the captures of the black box. Adding a mark and keeping a capture are off as shipped and confirmed. Downloads and copies of a period stay in the Studio. Eight languages and unit tests. Not tried on a phone or against a running server.
- Roles page for an administrator (what each role may do and who has it, read only) and the plan of the RDS2 carriers on the RDS page, with a ring gauge and a bar for each carrier; the plan is shown and never sent. Eight languages and unit tests. Not tried on a phone or against a running server.

- Simulated data is now said once, by one discreet mark in the top corner that every page shows. The lines, suffixes and asterisks that repeated it on readings, cards and lists are gone. Eight languages and unit tests. Not tried on a phone.

- RDS page: traffic announcements of the own station and of the other networks that carry them, started for 1 to 60 minutes and stopped after a confirmation; and the RDS data sources with their state, each switched on or off. Both changes are off as shipped. Eight languages and unit tests. Not tried on a phone.
- On air and RF, to read: what the broadcasting chain says it is sending (deviation, MPX power, stereo, pilot, RDS, inputs) on the broadcast page, and the DAB spectrum mask, the RF limits, the FM deviation history and the measurement campaigns on the spectrum page. Each block has its switch and what is not measured is shown as not measured. Eight languages and unit tests. Not tried on a phone.
- Stations page: start and stop the output of the multiplex and load a saved multiplex, each after a confirmation and off as shipped. Updates page: a scheduled installation is shown and can be cancelled. Eight languages and unit tests. Not tried on a phone.
- A guard of parity with SYNWAVE-STUDIO runs in CI: every area, route and reading of Studio is in the application or is listed with its reason, apart from what is still pending (`tools/studio_parity.json`).
- Screens with more to see and touch: a main menu of large buttons with icons, state cards in colour (always with an icon or words too), the path of the signal drawn as blocks that open their detail, ring gauges, moving figure bars, small charts of what has been read since the page opened, and icons on every section. White, silver, red and black, light and dark. Nothing is removed and nothing is shown that the server did not report. Eight languages and unit tests. Not tried on a phone.
- Loudness leveller of the streaming stations: each card says what levels it now and, with its own switch (off as shipped), the leveller of the multiplex and of each station is chosen (SYNWAVE, FFmpeg loudnorm or the general one) after a confirmation. The alarm of a chosen leveller that is not installed is said in words. Eight languages and unit tests. Needs a station service that publishes its levellers. Not tried on a phone.
- Packages of the operating system (Debian) from the phone, administrator only and off as shipped: list what would change and upgrade exactly that list, confirmed twice, only with the transmitter muted and disarmed. Eight languages and unit tests. Needs a SYNWAVE-SERVER with `/api/admin/update/system` switched on (`SYNWAVE_UPDATE_SYSTEM`). Not tried on a phone.
- The alarms page shows the FM emergency warning of the server and can end it after a confirmation (ending is switched off as shipped; the warning is launched from the panel of the unit, never from the phone). Eight languages. Needs a SYNWAVE-SERVER with `/api/v1/ews`. Not tried on a phone.
- README files and architecture page (eight languages) brought up to date with what is merged.
- README files and architecture page (eight languages) brought up to date: the Continuity, Recorder and Roles pages and the RDS2 carrier plan.

## [0.0.5] - Encoder and language of each station, server settings and FM figures

- Screenshots of the README taken again in the emulator from the current application, with the pages On air, Alarms, More, Checks, Synchronisation and Network.

- The encoder of each streaming station can be chosen from those the station service declares, with its psychoacoustic model where it applies, a warning when it is not installed or does not take the bit rate, and the encoder that codes the station now.
- The DAB language of a station is chosen from the whole list of ETSI TS 101 756 (European and international languages), named in the language of the application.
- Server configuration for an administrator: every setting the server offers, in groups, with name, help, limits, factory value and origin; saving and restarting are confirmed.
- New pages: time synchronisation (reference, time left without it, renewal, clock alarms) and network (discovery, pairing with its code, station service, EDI destinations, output files, MQTT). The about page shows the server version, its services and the source code.
- Level ceiling on the broadcast page and licensed limit on the power timetable, changed only with their permission and after a confirmation.
- Alarm channels page with their state and counters, and a confirmed test notice.
- FM bars of peak deviation, pilot, RDS and multiplex power on the status page, and the FM figures the RF analyzer hears on the spectrum page.
- Every change from the phone that is new here is off as shipped and every view can be switched off. Eight languages and unit tests. Needs a SYNWAVE-SERVER with these routes. Not tried on a phone or against a running server.
- RDS is edited from the phone, with the four editor profiles (basic, intermediate, advanced, complete), and the output level timetable is edited as a grid of the week and of dates. A server that changed meanwhile refuses the write. Each section can be switched off.
- EDI reception of the server with its services and switches; the switches are off as shipped and every change is confirmed.
- Level meters are redrawn as segmented stereo meters in dBFS (-60 to 0, green, amber and red zones) with fast attack, 20 dB/s fall and peak hold, fed by the fast level stream of the server where it has one (can be switched off); with no data they stay dark, and simulated levels are marked.
- The server can be found on the local network or set from the text of its pairing code; the certificate fingerprint is checked. The pairing picture is not read with the camera yet.
- New sign-in screen.
- Eight languages and unit tests. Needs a SYNWAVE-SERVER with these routes. Not tried on a phone or against a running server.

## [0.0.4] - Certificate warnings of streaming stations

- Streaming stations: the alarm of a bad certificate and a note on each station whose certificate check is off or covers only the written address (HLS over https); the switch itself is in SYNWAVE-STUDIO and on the screen. Eight languages.

## [0.0.3] - All outputs, DAB network, application lock, history and level meters

- "All outputs" on the station page: the 8 FM stations and 4 DAB multiplexes, each switched on or off after a confirmation by who may configure; the section can be switched off. Eight languages. Simulation; needs a server with `GET /api/v1/outputs`.
- The lock of the application now counts the time the phone sleeps: it used a clock that stops then, so an application left for hours could open, or send an order, without asking.
- README (eight languages) and architecture page: what the repository does today and the current number of automated tests.
- CI: a push starts the workflow only on `main`, so a pull request is checked once.
- DAB+ stations page: the DAB network of the streaming stations and of the DAB chain (ZeroMQ encoder inputs, live multiplex changes and EDI destinations over UDP or TCP with PFT and FEC), and the external encoder of a station (ZeroMQ, TCP or UDP) with its `ZMQ_OFF` and `PORT_TAKEN` alarms and the `external` state. Each of the three changes has its own switch, off as shipped, and every order is confirmed. It needs a server with those routes. Eight languages and tests. Tried only with unit tests against a stand-in of the server: not on a device, not against a running server, and nothing is transmitted.
- Optional lock with the phone (fingerprint, face, PIN, pattern or password): to open the application, before orders that change something, and how long one check counts. Both off by factory; a phone without a screen lock is never shut out, the locked screen offers signing in again with the password, and the stop button stays under it. Stopping a transmission is never held back by it.
- History of a reading (1 h, 6 h, 24 h, 7 days) with its band of lowest and highest values and CSV export, monthly report, checks before going on air and the list of nodes, as SYNWAVE-SERVER gives them. Read only; simulated data is marked.
- Level meters on the FM inputs and on the DAB services of the status page.
- The last page of the bar is grouped (monitoring, station, application) and every new section can be switched off on the phone. Eight languages and tests. Not tried on a device.

## [0.0.2] - New sign-in, logo at start, live readings and emission page

- Spectrum page: live spectrum with average and maximum held, waterfall, up to four markers set by tapping, the signals found with their band or DAB block, and tuning of the receiver for an engineer or administrator, over the analyzer routes of SYNWAVE-SERVER. Reception only; simulated data is marked and levels are dBFS, not calibrated. Eight languages and tests. Not tried on a device or against a real receiver.
- Sign-in as the first screen, as in the other phone applications of the family: official logo, state of the link, server address and certificate fingerprint, user, password with an eye, "remember me", the one-time code as its own step, saved servers, clear errors, where the first user of a new transmitter comes from, and reading without an account. The session is kept encrypted on the phone (never the password) until it expires or the person signs out. Eight languages and tests. Not tried on a device.
- The application opens with the SYNWAVE logo, which is also its icon; the splash does not hold back the start.
- A bar at the bottom with Status, Broadcast, Stations, Programme, Alarms and More; the account is behind the icon at the top. Sources are now in `model` and `network` packages and the screens in files by their part, as in the rest of the family.
- Workflow `Debug APK` (`.github/workflows/apk-debug.yml`): builds the debug APK of each pull request and of main and keeps it with its SHA-256.
- DAB+ stations page: the meters show "no data" when the service gives no level or the reading has stopped arriving, never an old level as a live one, and the station being heard has its meters at the top of the page. The meters are drawn as in a studio, with a dBFS scale, green, amber and red zones, a smooth RMS bar and a held peak that falls, inside a panel for each station in the colours of the theme. Eight languages and tests. Not tried on a device.
- DAB+ streaming stations page: each station of the server with the source in use, stream title and text on the receiver, level meters, alarms and the multiplex, read every second, and listening to one station on the phone while the page is open. Stations are added and changed in SYNWAVE-STUDIO; nothing here transmits. It needs a server with the station service (`/api/stations`). Eight languages and tests. Not tried on a device.
- A confirmation dialog covers the screen, so it carries the stop button too, under the same conditions. Stopping from it closes it as cancelled: what it asked about is not done. Not tried on a device.
- The stop button is at the foot of every screen (the first one, account, updates, backup, help and about too) while the station is armed or on air, for who may stop, and it takes room from the page without covering it. Away from the station pages the state of the transmitter is read every three seconds, with a signed in session only and only while the application is open. Not tried on a device.
- Status page: without the time reference, whoever may arm can renew the time left, for FM only, after a confirmation, in the eight languages. The server refuses it while DAB is enabled; nothing is armed or transmitted. It needs a server with that route.

### Changed

- README (eight languages): the quick facts give the number of automated tests.
- The test run names every test in its log.

## [0.0.1] - Live readings, inputs and the emission page

- Repository skeleton: Jetpack Compose application that shows it is not connected, in eight languages; unit test.

### Added

- Broadcast page: arm and go on air as two orders of the operator role, each confirmed by a person, with the output (dummy load or antenna), the arming summary and every order shown as requested, confirmed by a reading, not confirmed or rejected. No order to arm or to go on air is ever sent again on its own. It works only with a server that has arming switched on, today with a simulated supervisor only; eight languages and tests. Not tried on a device.
- A stop button that needs no confirmation, fixed at the foot of the broadcast page and of the other station pages while the transmitter is armed or on air. A stop pressed while another order is on its way is sent again after it.
- Workflow `Release APK starts` (`.github/workflows/release-smoke.yml`, with `tools/release_smoke.sh`): builds the release APK, signs it with a throwaway key made in the run, starts it twice in an emulator and fails when the app closes. It runs on pull requests that change the app or its build, and by hand. No release key is in it.
- Basic live readings on the status page, only read: the telemetry of the server grouped and named from its catalog in the language of the phone, and one block for each FM and DAB channel (RDS, ensemble, services, ETI, EDI and TIST). Simulated values are marked as such, a value the server does not give is shown as not available, and a reading that stops arriving is shown as old. Eight languages and tests. Read again every three seconds; not tried on a device.
- Manual workflow `APK build (manual)` (`.github/workflows/apk-build.yml`): builds the release APK unsigned, twice, with `SHA256SUMS`, a build manifest and a build provenance attestation. No signing key is in the workflow; the APK is signed on the maintainer's machine. It creates no release.
- Closed alarms show when they closed, and can be acknowledged after closing.
- The role `auditor`: signed in with it, the application offers the system page only, reads nothing but the audit and keeps the session although the transmitter is closed to it.
- The audit log says whether its hash chain is intact or at which line it breaks (`GET /api/v1/audit/verify`); an older server is told as such. The transmit conditions not met, `SIGNAL_READY` among them, are shown in words. Eight languages and tests.
- Optional phone notices of new error and critical alarms in eight languages, off by default and only while the application is open. Not tried on a device.
- Pages for a signed in account, matching SYNWAVE-STUDIO and the server API: status (health, transmitter, RF, mute request, time reference, telemetry and alarms), the programme in force grouped as audio, DAB and RDS with the next change and the seven days ahead, the manual override and the editing of the timetable, alarms with acknowledge and clear fault and the recent events, settings with the configuration transaction, and the server program with its log, the audit and a restart. Each role is offered only what the server says it may do; a typed token only reads. Every order is confirmed, none starts or enables a transmission, and none is kept to be sent later. Eight languages and tests. Not tried against a real installation or on a device.
- A request to mute RF can be sent from the status page, after a confirmation, by the roles the server allows.
- Plain HTTP for a private network IPv4 address (or localhost) typed with `http://`, with a warning that nothing is encrypted; anywhere else only HTTPS. It is left out when a certificate fingerprint is given, never goes through a proxy, and is refused for a host that has already answered over HTTPS until that saved server is deleted.

- Send the signed in session to the watch (SYNWAVE-WATCH-ANDROID) through the Data Layer of Wear OS, after a confirmation: address, certificate fingerprint and session token, never the password. Signing out erases it on the watch. Both packages must be signed with the same key. Eight languages and tests. Not tried on real devices.
- Sign-in with the user name and password of SYNWAVE-SERVER, with the one-time code (or a recovery code, showing how many are left) when the account asks for it; the role is shown and decides what is offered. The session is kept in memory only, goes only to the address and certificate it came from, and with it the request to mute can be read without a token.
- "Remember me", off by default: the user and the password are sealed with a key of the Android Keystore, for one server each; the one-time code is never kept.
- For an administrator: the state of the updates, checking GitHub and sending a signed package when the server has each switched on, and installing or going back only after two confirmations, sent to the server as its two steps; the role `service` sees and orders updates too; and an encrypted backup saved to a file. Nothing here starts a transmission.
- Several saved servers, an eye to show what is typed in the secret fields, and help and about pages. Eight languages and tests. Not tried against a real installation or on a device.
- Screenshots in the README files (`docs/screenshots`), with `tools/screenshots.py` and the `Screenshots` workflow that take them again. The data shown is simulated.
- The same themes as SYNWAVE-STUDIO, with a choice that follows the light or dark setting of the system, picked at the foot of the screen and kept on the device. The main theme keeps the white, silver, red and black of the logo and banner; there are dark, light and high-contrast ones. A theme only changes colours, and every state is still told in words. Tests check that the catalogue matches the one of Studio and the WCAG AA contrast of every theme. Eight languages.
- With an optional access token the application reads the request to mute from the server and shows it as requested, confirmed by a reading or not confirmed. Without a token, with a server that does not report it, with old data or with any failure it says so, never that it is confirmed. The token is kept in memory only, goes only to the transmitter route with the same certificate check as the connection, and no order is sent. Eight languages and tests.
- Settings for the server address over the equipment network (Ethernet) and over the Wi-Fi of the wall screen, with the choice of path (automatic, or only one of them).
- Connection state from the health route of the server: connecting, connected, old data, or not connected with the reason, and the age of the last answer. The health route gets no token, and no order is sent.
- Safe defaults: nothing is configured, only HTTPS, the certificate can be fixed by its SHA-256 fingerprint (required over the Wi-Fi of the screen), and nothing runs in the background.
- Permission to reach the local network, asked from Android 17 on. Texts in eight languages and tests of the settings, the state and the TLS check.

### Changed

- The project manifest and the texts of the README files (eight languages) describe what the repository does today in place of calling it a skeleton.
- README (eight languages) brought up to date from the shared sources: what is here today and the features row of the status table now say what is in the repository.
- README (eight languages) brought up to date from the shared sources: server connection, the state of a request to mute RF and themes.
- The name and e-mail of the author are now in the file headers and in an author section of the README in the eight languages.
- README (eight languages): SYNWAVE-UPDATER added to the related repositories.
- The workflows use the newer pinned versions of the actions they call.

### Documentation

- The screenshots of the README files are taken again on the emulator, with the current first screen (server name and choice of server).

### Fixed

- The status page shows the canonical state of the transmitter (`canonical_state`) in place of the old one, which stays at stopped while the unit is armed or on air.
- The release build failed: lint refused the old `androidx.fragment` that the Wear OS Data Layer brings; the app now asks for 1.8.9.
