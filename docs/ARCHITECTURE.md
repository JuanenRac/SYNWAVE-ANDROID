# SYNWAVE-ANDROID architecture

The Android application to supervise and control SYNWAVE from a phone or tablet.

It is a client of SYNWAVE-SERVER with no access to hardware buses. Critical orders are never queued while there is no connection.

Flow: Phone (Android) -> SYNWAVE-ANDROID (client) -> SYNWAVE-SERVER (public API).

## Accounts, updates and backup

- Sign-in with user name, password and, when asked, a one-time code. The session token lives in memory and is only sent to the address and certificate that gave it.
- "Remember me" is off by default and seals the user and the password with a key of the Android Keystore.
- The role decides what is offered; the server decides again on every request. An administrator sees updates and backup, and the role `service` the updates. An installation or a return is confirmed twice and sends the two steps the server asks for. The role `auditor` is offered the system page only, which shows the audit log and whether its hash chain is intact; the transmitter is never asked for with its token.
- Updates do what the server has switched on (GitHub, signed package), and installing or going back asks for confirmation. A step back to an older package is not offered.
- A backup is received encrypted and saved where the person chooses. Restoring is left to the console.

## Station pages

Status, programme, alarms, settings and system read `/api/v1` (and `/api/admin/system` for an administrator) again every three seconds while the page is open. What is offered comes from the permissions of `GET /api/v1/me`; the server decides again on every request. With a typed token instead of a session they only read. The status page also reads `/api/v1/telemetry`, `/telemetry/fm`, `/telemetry/dab` and, once for each server, `/telemetry/catalog` for the names of the quantities; it does not open the WebSocket. A reading without a value is shown as not available and anything whose origin is not `HARDWARE` as simulated. Orders are sent once, never queued, and need a reading no older than ten seconds, except the request to mute and the stop. The broadcast page alone arms and goes on air (`/api/v1/transmitter/arm-request`, then `activate-request` with the arming and the digest of the summary that was read), each confirmed by a person, only when `GET /api/v1/capabilities` says `arm`; an order is sent once and, without an answer, stays unconfirmed. `/api/v1/transmitter/stop` needs no confirmation. While the station is armed or on air the stop button is at the foot of every screen, for who may stop, and inside the confirmation dialogs (stopping closes the dialog as cancelled); away from the station pages the transmitter is read every three seconds with a signed in session, and only while the application is open. No other order starts or enables a transmission. Phone notices of new error and critical alarms are off until asked for on the alarms page; while the application is on screen the alarms are read every ten seconds, and nothing runs in the background. A notice with no application open needs the signed webhook of SYNWAVE-SERVER. User administration, passwords and the second factor, restoring a backup and the diagnostics file are left to SYNWAVE-STUDIO.

The server has no DAB, RDS or audio readings yet: the application shows the programme information (labels, texts, audio source and announcements), which is not linked to an encoder.

`http://` is accepted only for a private network IPv4 address or localhost, and is refused for a host that has answered over HTTPS before.

## Handing the session over to the watch

When signed in, the account page can send the session to SYNWAVE-WATCH-ANDROID through the Data Layer of Wear OS: the address, the certificate fingerprint and the session token, never the password, and only after a confirmation that names the watch and the server. It needs the fingerprint: without one nothing is offered. The message is a request that is not stored on the way, and nothing of it is logged. When the session ends on the phone (signing out, the server ending it or choosing another server) a data item without any secret tells the watch to erase it, also when the watch is reached later. If the phone application is closed by the system its session is forgotten without that order; the watch then keeps it until the server ends it.

Both applications have the identifier `es.electrohobby3d.synwave`, and the Data Layer also requires them to be signed with the same key. No release key is configured: a debug build is signed with the debug key of the computer that builds it, so the phone and watch packages must come from the same computer (or be signed afterwards with one key). The packages of two separate GitHub Actions runs have different keys and do not find each other. Both devices need Google Play services.

Tried only with unit tests and a build: not with a real phone and watch.

## Streaming stations

The stations page reads `GET /api/stations` every second while it is open and plays one station with `GET /api/stations/{id}/listen` (16 bit PCM, 48 kHz, stereo), with the session or the typed token, the same certificate check, and only while the page is open. The meters stay empty and say there is no data for a level the service does not give and for a reading that has stopped arriving, the station being heard has its meters at the top, a meter shows the RMS level as a bar and the peak as a mark held for 1.5 s that then falls 20 dB a second, amber from -18 dBFS and red from -6, and a server without the route is told as such. The application adds, changes and removes no station: that stays in SYNWAVE-STUDIO. Where the service publishes its loudness levellers, the page shows the one of the multiplex and what levels each station, and, with its own switch (off from the factory) and after a confirmation, chooses them (`POST /api/stations/leveller` and the `leveller` of a station).

The screens share a few drawn parts (`Visuals.kt`, with the pure rules in `model/Visual.kt`): the main menu of large buttons, state cards, the path of the signal whose blocks open their detail, ring gauges and small charts of the values read while a page is open. A state is never told by colour alone, and without a reading a gauge is empty and a block is idle.

## Continuity, recorder, roles and RDS2

The Continuity page draws the offers after a mains cut or as reserve as steps; an offer is only taken on the broadcast page, with its own confirmations. The Recorder page shows the state of the recorder, a time line of files and marks and the captures of the black box; adding a mark and keeping a capture are off as shipped and confirmed, and downloads and copies of a period stay in SYNWAVE-STUDIO. The Roles page shows an administrator what each role may do and who has it, read only. The RDS page shows the plan of the RDS2 carriers, which is never sent. Unit tests only; not tried on a phone or against a running server.

## Today

Server address settings over the equipment network and over the Wi-Fi of the wall screen, over HTTPS, or plain HTTP only to a private network address, with a warning that nothing is encrypted. Sign-in with user, password and one-time code (or an access token, which only reads), with several saved servers. Pages for status, programme, alarms, settings and the server program; the role decides what is offered and every order is confirmed, among them the request to mute RF, clearing a fault, the manual override and a configuration change. Only the broadcast page leads to a transmission: arm and then go on air, two confirmed orders of the operator role, on a server with arming switched on (today with a simulated supervisor only); no such order is sent again on its own, and a stop button that needs no confirmation stays in view. An administrator can handle program updates and backups, and the session can be handed to the watch. Eight languages and unit tests. Not tried on a phone or against a running server. Closed alarms show when they closed, and phone notices of new serious alarms can be switched on while the application is open. A DAB+ stations page shows each streaming station of the server with its source, texts, level meters and alarms, and plays one on the phone while the page is open; stations are added and changed in SYNWAVE-STUDIO.

It also shows the history of a reading with its lowest and highest values and CSV export, a monthly report, the checks before going on air, the list of nodes and level meters. An optional lock with the phone (off from the factory) can guard opening the application and orders that change something; it never holds back the stop. The network of a DAB multiplex and the external encoder of a station can also be set from the phone, each with its own switch (off from the factory) and after a confirmation. Its All outputs view switches the 8 FM and 4 DAB outputs, simulated, after a confirmation.

RDS is edited with four editor profiles, the output level timetable as a grid of the week and of dates, and the EDI reception has its switches (off as shipped). The level meters are segmented stereo meters fed by the fast level stream of the server, and the server can be found on the local network or set from the text of its pairing code. The encoder of each streaming station and its DAB language are chosen from the phone, an administrator edits the settings of the server, and there are pages for time synchronisation and the network, the level ceiling, the alarm channels and FM figures. Every change from the phone that is new here is off as shipped. It needs a SYNWAVE-SERVER with these routes.

Continuity and Recorder pages show the offers after a mains cut or as reserve and the recorder with its time line and the black box captures; a Roles page (administrator, read only) and the RDS2 carrier plan on the RDS page are shown too. Unit tests only; not tried against a running server.

![Architecture](../images/architecture.svg)
