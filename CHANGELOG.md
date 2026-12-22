# Changelog

All notable changes to this project are documented here.

## [Unreleased]

### Added

- Settings for the server address over the equipment network (Ethernet) and over the Wi-Fi of the wall screen, with the choice of path (automatic, or only one of them).
- Connection state from the health route of the server: connecting, connected, old data, or not connected with the reason, and the age of the last answer. It sends no token and no order.
- Safe defaults: nothing is configured, only HTTPS, the certificate can be fixed by its SHA-256 fingerprint (required over the Wi-Fi of the screen), and nothing runs in the background.
- Permission to reach the local network, asked from Android 17 on. Texts in eight languages and tests of the settings, the state and the TLS check.

### Changed

- The name and e-mail of the author are now in the file headers and in an author section of the README in the eight languages.
- README (eight languages): SYNWAVE-UPDATER added to the related repositories.
- The workflows use the newer pinned versions of the actions they call.

## [0.0.1]

- Repository skeleton: Jetpack Compose application that shows it is not connected, in eight languages; unit test.
