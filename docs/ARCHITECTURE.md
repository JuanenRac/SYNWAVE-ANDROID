# SYNWAVE-ANDROID architecture

The Android application to supervise and control SYNWAVE from a phone or tablet.

It is a client of SYNWAVE-SERVER with no access to hardware buses. Critical orders are never queued while there is no connection.

Flow: Phone (Android) -> SYNWAVE-ANDROID (client) -> SYNWAVE-SERVER (public API).

## Today

Server address settings over the equipment network (Ethernet) and over the Wi-Fi of the wall screen, and the connection state with the age of the last answer, over HTTPS only and with no order sent. With an optional access token, kept in memory only, it also reads whether a request to mute was confirmed. The themes are the ones of SYNWAVE-STUDIO, with the white, silver, red and black of the logo as the main one. Eight languages and unit tests. It builds in GitHub Actions only.

## Accounts, updates and backup

- Sign-in with user name, password and, when asked, a one-time code. The session token lives in memory and is only sent to the address and certificate that gave it.
- "Remember me" is off by default and seals the user and the password with a key of the Android Keystore.
- The role decides what is offered; the server decides again on every request. An administrator sees updates and backup, and the role `service` the updates. An installation or a return is confirmed twice and sends the two steps the server asks for.
- Updates do what the server has switched on (GitHub, signed package), and installing or going back asks for confirmation. A step back to an older package is not offered.
- A backup is received encrypted and saved where the person chooses. Restoring is left to the console.

## Handing the session over to the watch

When signed in, the account page can send the session to SYNWAVE-WATCH-ANDROID through the Data Layer of Wear OS: the address, the certificate fingerprint and the session token, never the password, and only after a confirmation that names the watch and the server. It needs the fingerprint: without one nothing is offered. The message is a request that is not stored on the way, and nothing of it is logged. When the session ends on the phone (signing out, the server ending it or choosing another server) a data item without any secret tells the watch to erase it, also when the watch is reached later. If the phone application is closed by the system its session is forgotten without that order; the watch then keeps it until the server ends it.

Both applications have the identifier `es.electrohobby3d.synwave`, and the Data Layer also requires them to be signed with the same key. No release key is configured: a debug build is signed with the debug key of the computer that builds it, so the phone and watch packages must come from the same computer (or be signed afterwards with one key). The packages of two separate GitHub Actions runs have different keys and do not find each other. Both devices need Google Play services.

Tried only with unit tests and a build: not with a real phone and watch.

![Architecture](../images/architecture.svg)
