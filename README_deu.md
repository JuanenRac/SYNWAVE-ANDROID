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
  <a href="README.md">English</a> |
  <a href="README_spa.md">Español</a> |
  <b>Deutsch</b> |
  <a href="README_fra.md">Français</a> |
  <a href="README_ita.md">Italiano</a> |
  <a href="README_jpn.md">日本語</a> |
  <a href="README_zho.md">简体中文</a> |
  <a href="README_por.md">Português</a>
</p>

**Die Android-App, um SYNWAVE vom Telefon oder Tablet aus zu überwachen und zu steuern.**

<p align="center">
  <img src="https://img.shields.io/badge/License-GPL%203.0--or--later-D90429.svg" alt="GPL-3.0-or-later">
  <img src="https://img.shields.io/badge/Language-Kotlin-5E656E.svg" alt="Language: Kotlin">
  <img src="https://img.shields.io/badge/Version-0.0.5-D90429.svg" alt="Version: 0.0.5">
  <img src="https://img.shields.io/badge/Maturity-scaffolding-0B0B0D.svg" alt="Maturity: scaffolding">
</p>

---

**Ehrlicher Stand:** Dieses Repository ist in einer frühen Phase. Umgesetzt ist nur, was unten aufgeführt ist, und nichts lief auf echter SYNWAVE-Hardware.

---

## 📋 Auf einen Blick

| | |
|---|---|
| Version | `0.0.5` |
| Reifegrad | Frühe Phase |
| Technik | Kotlin, Jetpack Compose |
| Ziel | Android-Telefone und -Tablets |
| Lizenz | GPL-3.0-or-later |
| Tests | 147 (`gradle test`) |

## 📡 Worum es geht

Die Android-App, um SYNWAVE vom Telefon oder Tablet aus zu überwachen und zu steuern.

SYNWAVE ist ein Projekt für einen digitalen FM- (87-108 MHz) und DAB-Sender und -Steuersender (174-230 MHz) mit HF-Kleinsignalausgang für externe Verstärker. Es sind Entwurfsziele, keine Messwerte.

## 🧩 Architektur

<p align="center">
  <img src="images/architecture.svg" alt="Architektur" width="100%">
</p>

Sie ist ein Client von SYNWAVE-SERVER ohne Zugriff auf Hardwarebusse. Kritische Befehle werden ohne Verbindung nie zwischengespeichert.

## 🔧 Was heute vorhanden ist

Einstellungen der Serveradresse über das Gerätenetz und das WLAN des Wandbildschirms, über HTTPS oder unverschlüsseltes HTTP nur zu einer Adresse im privaten Netz, mit dem Hinweis, dass nichts verschlüsselt ist. Anmeldung mit Benutzer, Passwort und Einmalcode (oder Zugriffstoken, das nur liest), mit mehreren gespeicherten Servern. Seiten für Status, Programm, Alarme, Einstellungen und das Serverprogramm; die Rolle bestimmt das Angebot und jeder Befehl wird bestätigt, darunter die Anforderung zum Stummschalten, das Löschen eines Fehlers, die manuelle Übersteuerung und eine Konfigurationsänderung. Nur die Seite Sendebetrieb führt zu einer Aussendung: erst scharfschalten, dann senden, zwei bestätigte Befehle der Rolle Bediener, auf einem Server mit aktiviertem Scharfschalten (heute nur mit simuliertem Überwacher); keiner davon wird von selbst erneut gesendet, und eine Stopp-Taste ohne Rückfrage bleibt sichtbar. Ein Administrator kann Updates und Sicherungen verwalten, und die Sitzung kann an die Uhr übergeben werden. Acht Sprachen und Unit-Tests. Nicht auf einem Telefon oder gegen einen laufenden Server erprobt. Geschlossene Alarme zeigen, wann sie endeten, und Telefonhinweise zu neuen schweren Alarmen lassen sich einschalten, solange die App offen ist. Eine Seite für DAB+-Sender zeigt jeden Streaming-Sender des Servers mit Quelle, Texten, Pegelanzeigen und Alarmen und spielt einen auf dem Telefon, solange die Seite geöffnet ist; Sender werden in SYNWAVE-STUDIO angelegt und geändert.

Außerdem zeigt sie den Verlauf eines Messwerts mit Tiefst- und Höchstwerten und CSV-Export, einen Monatsbericht, die Prüfungen vor dem Sendestart, die Liste der Knoten und Pegelanzeigen. Eine optionale Sperre mit der des Telefons (ab Werk aus) kann das Öffnen der App und ändernde Befehle schützen; das Stoppen hält sie nie auf. Vom Telefon aus lassen sich auch das Netzwerk eines DAB-Multiplex und der externe Encoder eines Senders einstellen, jeweils mit eigenem Schalter (ab Werk aus) und nach Bestätigung. Die Ansicht aller Ausgänge schaltet die 8 UKW- und 4 DAB-Ausgänge (simuliert) nach Bestätigung.

RDS wird mit vier Editorprofilen bearbeitet, der Zeitplan des Ausgangspegels als Wochen- und Datumsraster, und der EDI-Empfang hat seine Schalter (ab Werk aus). Die Pegelanzeigen sind segmentierte Stereoanzeigen aus dem schnellen Pegelstrom des Servers, und der Server lässt sich im lokalen Netz finden oder aus dem Text seines Kopplungscodes einrichten. Vom Telefon aus werden Encoder und DAB-Sprache jedes Senders gewählt, ein Administrator bearbeitet die Einstellungen des Servers, und es gibt Seiten für Zeitsynchronisation und Netzwerk, Pegelobergrenze, Alarmkanäle und FM-Werte. Jede hier neue Änderung vom Telefon aus ist ab Werk ausgeschaltet. Benötigt einen SYNWAVE-SERVER mit diesen Routen.

Die Seiten Kontinuität und Rekorder zeigen die Angebote nach einem Netzausfall oder als Reserve sowie den Mitschnitt mit Zeitleiste und die Blackbox-Aufzeichnungen; dazu kommen eine Seite Rollen (Administrator, nur lesend) und der RDS2-Trägerplan auf der RDS-Seite. Nur Unit-Tests; nicht gegen einen laufenden Server erprobt.

## 📸 Bildschirmfotos

Aufgenommen von der in einem Android-Emulator laufenden App mit `tools/screenshots.py` (Workflow `Screenshots`). Der Server ist SYNWAVE-SERVER mit seinem simulierten Teilsystem hinter einem eigens für die Aufnahme erzeugten TLS-Proxy: nichts davon stammt von Hardware.

<p align="center">
  <img src="docs/screenshots/not-configured.png" alt="Erster Start: kein Server eingerichtet" width="40%">
  <br>
  <sub>Erster Start: kein Server eingerichtet</sub>
</p>

<p align="center">
  <img src="docs/screenshots/connected.png" alt="Mit dem Server verbunden (simuliert)" width="40%">
  <br>
  <sub>Mit dem Server verbunden (simuliert)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/mute-request.png" alt="Nach einer Anforderung zum Stummschalten der HF (simuliert)" width="40%">
  <br>
  <sub>Nach einer Anforderung zum Stummschalten der HF (simuliert)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/on-air.png" alt="Die Seite „Auf Sendung“ (simuliert)" width="40%">
  <br>
  <sub>Die Seite „Auf Sendung“ (simuliert)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/alarms.png" alt="Alarme (simuliert)" width="40%">
  <br>
  <sub>Alarme (simuliert)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/more.png" alt="Die Seite „Mehr“: die übrigen Seiten der Anwendung" width="40%">
  <br>
  <sub>Die Seite „Mehr“: die übrigen Seiten der Anwendung</sub>
</p>

<p align="center">
  <img src="docs/screenshots/checks.png" alt="Prüfungen: was die Anwendung geprüft hat (simuliert)" width="40%">
  <br>
  <sub>Prüfungen: was die Anwendung geprüft hat (simuliert)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/sync.png" alt="Synchronisation: Zeitreferenz und Uhrenalarme (simuliert)" width="40%">
  <br>
  <sub>Synchronisation: Zeitreferenz und Uhrenalarme (simuliert)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/network.png" alt="Netzwerk: Erkennung, Kopplung und Ausgänge (simuliert)" width="40%">
  <br>
  <sub>Netzwerk: Erkennung, Kopplung und Ausgänge (simuliert)</sub>
</p>

## 📊 Projektstatus

| Punkt | Stand |
|---|---|
| Struktur, Tests und CI | 🟡 |
| Funktionen | 🟡 |
| Prüfung auf echter Hardware | 🔴 |

🟡 begonnen, 💡 geplant, 🔴 nicht erfolgt.

## 📂 Aufbau des Repositorys

```text
SYNWAVE-ANDROID/
├── .github/
│       # Workflows und Vorlagen
├── app/
│       # Anwendungsmodul
├── docs/
│       # Dokumentation und Grafikquellen
├── gradle/
│       # Gradle-Wrapper
├── images/
│       # Banner, Symbol und Grafiken
├── tools/
│       # Werkzeuge und Prüfskript
├── README.md, README_deu.md, README_fra.md, README_ita.md
│   README_jpn.md, README_por.md, README_spa.md, README_zho.md
│       # Dieses Dokument in acht Sprachen
├── CODE_OF_CONDUCT.md, CONTRIBUTING.md, SECURITY.md
│   SUPPORT.md
│       # Mitarbeit, Verhalten, Sicherheit und Support
├── .gitattributes, .gitignore
│       # Git-Einstellungen
├── build.gradle.kts, gradle.properties, gradlew, gradlew.bat
│   settings.gradle.kts
│       # Build-Konfiguration
├── build-test.bat, build-test.sh, build.bat, build.sh
│   test.bat, test.sh
│       # Startskripte für Bauen, Testen und Ausführen
├── CHANGELOG.md
│       # Änderungsverlauf
├── LICENSE
│       # Lizenztext
└── synwave.project.json
        # Projektmanifest
```

<p align="center">
  <img src="images/repository-structure.svg" alt="Aufbau des Repositorys" width="100%">
</p>

## 🚀 Erste Schritte

Prüfen Sie das Repository, dann bauen und testen Sie es. Builds laufen auch in GitHub Actions.

```bash
python tools/synwave_ci_validate.py
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

## 🛡️ Sicherheit

Standardmäßig wird nichts gesendet. Scharfschalten ist vom Konfigurieren getrennt, die unabhängige Hardware-HF-Sperre hat das letzte Wort, und ein veralteter oder fehlender Wert ist unbekannt, nie gültig. Senden erfordert in den meisten Ländern eine Lizenz.

## 🔗 Verwandte Repositorys

**SYNWAVE** besteht aus unabhängigen Repositorys. Jedes hat seine eigene Version, eigene Tests und ein eigenes README; das ist die ganze Familie:

* **[SYNWAVE-CORE](https://github.com/JuanenRac/SYNWAVE-CORE)** - Das gemeinsame Modell von SYNWAVE: die Verträge und Definitionen, auf denen die anderen Repositorys aufbauen.
* **[SYNWAVE-DOCS](https://github.com/JuanenRac/SYNWAVE-DOCS)** - Die öffentliche Dokumentation von SYNWAVE und die Werkzeuge, die die Marke zeichnen und die README-Dateien aller Repositorys schreiben.
* **[SYNWAVE-SERVER](https://github.com/JuanenRac/SYNWAVE-SERVER)** - Der Server von SYNWAVE: der einzige Ansprechpunkt der Clients für API, Zustand und Orchestrierung.
* **[SYNWAVE-STUDIO](https://github.com/JuanenRac/SYNWAVE-STUDIO)** - Die Webanwendung, um SYNWAVE von einem Computer aus zu konfigurieren und zu bedienen.
* **[SYNWAVE-HMI](https://github.com/JuanenRac/SYNWAVE-HMI)** - Die lokale Bedienkonsole des Geräts auf einem ESP32-P4-Touchdisplay.
* **SYNWAVE-ANDROID** (dieses Repository) - Die Android-App, um SYNWAVE vom Telefon oder Tablet aus zu überwachen und zu steuern.
* **[SYNWAVE-IOS](https://github.com/JuanenRac/SYNWAVE-IOS)** - Die iPhone-App, um SYNWAVE zu überwachen und zu steuern, eine Portierung der Android-App.
* **[SYNWAVE-WATCH-ANDROID](https://github.com/JuanenRac/SYNWAVE-WATCH-ANDROID)** - Die Wear-OS-App für Warnungen und eine kurze Statusübersicht am Handgelenk.
* **[SYNWAVE-MEDIA](https://github.com/JuanenRac/SYNWAVE-MEDIA)** - Medieneingang: Quellen, Puffer, Resampling und Metadaten vor der Codierung.
* **[SYNWAVE-ENCODER](https://github.com/JuanenRac/SYNWAVE-ENCODER)** - Die projekteigenen Codierungs-Engines von SYNWAVE.
* **[SYNWAVE-MUX](https://github.com/JuanenRac/SYNWAVE-MUX)** - Multiplexing je nach Rundfunkstandard, für FM und DAB.
* **[SYNWAVE-BROADCAST](https://github.com/JuanenRac/SYNWAVE-BROADCAST)** - Planung und Koordination der ausgestrahlten Dienste: Profile, Kontinuität und Ausfallumschaltung.
* **[SYNWAVE-CONTROL](https://github.com/JuanenRac/SYNWAVE-CONTROL)** - Die Grenze zwischen Diensten und Hardware: Abstraktion, Treiber und Überwachung.
* **[SYNWAVE-FPGA](https://github.com/JuanenRac/SYNWAVE-FPGA)** - Das FPGA-Design: der Echtzeitteil des Signalwegs und seine Schutzlogik.
* **[SYNWAVE-RF](https://github.com/JuanenRac/SYNWAVE-RF)** - HF-Steuerung: Profile, Sendefreigabe, Kalibrierdaten und Telemetrie.
* **[SYNWAVE-RF-ANALYZER](https://github.com/JuanenRac/SYNWAVE-RF-ANALYZER)** - Erfassung und Messung an einer ausgekoppelten Probe des Ausgangssignals.
* **[SYNWAVE-HARDWARE](https://github.com/JuanenRac/SYNWAVE-HARDWARE)** - Die Entwurfsdateien der Trägerplatine: Wandler, Takte, HF-Kleinsignal und Verriegelung.
* **[SYNWAVE-PA](https://github.com/JuanenRac/SYNWAVE-PA)** - Der Entwurf getrennter FM- und DAB-Endstufen mit Filtern und Kühlung.
* **[SYNWAVE-POWER](https://github.com/JuanenRac/SYNWAVE-POWER)** - Der Entwurf von Stromversorgung, Gleichstromverteilung, Schutz und Einschaltreihenfolge.
* **[SYNWAVE-FIRMWARE](https://github.com/JuanenRac/SYNWAVE-FIRMWARE)** - Die Firmware der Controller in den Modulen: Endstufenpaletten, Netzteile und Hilfsüberwachung.
* **[SYNWAVE-OS](https://github.com/JuanenRac/SYNWAVE-OS)** - Das Linux-Abbild des Rechenmoduls mit Diensten, Aktualisierung und Wiederherstellung.
* **[SYNWAVE-INFRA](https://github.com/JuanenRac/SYNWAVE-INFRA)** - Auslieferung: Paketierung, Signierung, Komponentenlisten, Bereitstellung und Rücknahme.
* **[SYNWAVE-TOOLS](https://github.com/JuanenRac/SYNWAVE-TOOLS)** - Entwicklerwerkzeuge: Prüfer, Diagnose, Protokollanalyse und Laborhilfen.
* **[SYNWAVE-TEST](https://github.com/JuanenRac/SYNWAVE-TEST)** - Simulatoren, Konformitätsvektoren und Prüfstände für das gesamte Ökosystem.
* **[SYNWAVE-SDK](https://github.com/JuanenRac/SYNWAVE-SDK)** - Client-Bibliotheken für Programme, die die öffentliche API von SYNWAVE nutzen.
* **[SYNWAVE-UPDATER](https://github.com/JuanenRac/SYNWAVE-UPDATER)** - Findet, installiert und aktualisiert die SYNWAVE-Repositorys auf einem Rechner, Projekt für Projekt, per Kommandozeile oder in einem Fenster in acht Sprachen.

## 👤 Autor

**JuanenRac (Electro Hobby 3D)** · electrohobby3d@gmail.com

## 📄 Lizenz

Siehe [LICENSE](LICENSE) (GPL-3.0-or-later).
