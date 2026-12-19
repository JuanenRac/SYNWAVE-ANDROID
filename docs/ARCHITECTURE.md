# SYNWAVE-ANDROID architecture

The Android application to supervise and control SYNWAVE from a phone or tablet.

It is a client of SYNWAVE-SERVER with no access to hardware buses. Critical orders are never queued while there is no connection.

Flow: Phone (Android) -> SYNWAVE-ANDROID (client) -> SYNWAVE-SERVER (public API).

## Today

A Jetpack Compose screen that says it is not connected, in eight languages, and a unit test of the connection state. It builds in GitHub Actions only.

![Architecture](../images/architecture.svg)
