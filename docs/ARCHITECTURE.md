# SYNWAVE-ANDROID architecture

The Android application to supervise and control SYNWAVE from a phone or tablet.

It is a client of SYNWAVE-SERVER with no access to hardware buses. Critical orders are never queued while there is no connection.

Flow: Phone (Android) -> SYNWAVE-ANDROID (client) -> SYNWAVE-SERVER (public API).

## Today

Server address settings over the equipment network (Ethernet) and over the Wi-Fi of the wall screen, and the connection state with the age of the last answer, over HTTPS only and with no order sent. With an optional access token, kept in memory only, it also reads whether a request to mute was confirmed. The themes are the ones of SYNWAVE-STUDIO, with the white, silver, red and black of the logo as the main one. Eight languages and unit tests. It builds in GitHub Actions only.

![Architecture](../images/architecture.svg)
