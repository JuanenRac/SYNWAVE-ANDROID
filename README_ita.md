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
  <a href="README_deu.md">Deutsch</a> |
  <a href="README_fra.md">Français</a> |
  <b>Italiano</b> |
  <a href="README_jpn.md">日本語</a> |
  <a href="README_zho.md">简体中文</a> |
  <a href="README_por.md">Português</a>
</p>

**L'app Android per supervisionare e controllare SYNWAVE da telefono o tablet.**

<p align="center">
  <img src="https://img.shields.io/badge/License-GPL%203.0--or--later-D90429.svg" alt="GPL-3.0-or-later">
  <img src="https://img.shields.io/badge/Language-Kotlin-5E656E.svg" alt="Language: Kotlin">
  <img src="https://img.shields.io/badge/Version-0.0.5-D90429.svg" alt="Version: 0.0.5">
  <img src="https://img.shields.io/badge/Maturity-scaffolding-0B0B0D.svg" alt="Maturity: scaffolding">
</p>

---

**Stato reale:** Questo repository è in una fase iniziale. È implementato solo quanto elencato sotto e nulla è stato eseguito su hardware SYNWAVE reale.

---

## 📋 In breve

| | |
|---|---|
| Versione | `0.0.5` |
| Maturità | Fase iniziale |
| Tecnologie | Kotlin, Jetpack Compose |
| Destinazione | Telefoni e tablet Android |
| Licenza | GPL-3.0-or-later |
| Test | 147 (`gradle test`) |

## 📡 Che cos'è

L'app Android per supervisionare e controllare SYNWAVE da telefono o tablet.

SYNWAVE è un progetto di trasmettitore ed eccitatore digitale FM (87-108 MHz) e DAB (174-230 MHz) con uscita RF a basso livello per amplificatori esterni. Sono obiettivi di progetto, non valori misurati.

## 🧩 Architettura

<p align="center">
  <img src="images/architecture.svg" alt="Architettura" width="100%">
</p>

È un client di SYNWAVE-SERVER senza accesso ai bus hardware. I comandi critici non vengono mai messi in coda senza connessione.

## 🔧 Cosa c'è oggi

Impostazioni dell'indirizzo del server sulla rete dell'apparato e sul Wi-Fi dello schermo a parete, in HTTPS, o in HTTP in chiaro solo verso un indirizzo di rete privata, con l'avviso che nulla è cifrato. Accesso con utente, password e codice monouso (o un token di accesso, di sola lettura), con più server salvati. Pagine di stato, programmazione, allarmi, impostazioni e programma del server; il ruolo decide cosa è offerto e ogni comando è confermato, tra cui la richiesta di silenziare la RF, la cancellazione di un guasto, la forzatura manuale e una modifica di configurazione. Solo la pagina di emissione porta a trasmettere: armare e poi andare in onda, due comandi confermati del ruolo operatore, su un server con l'armamento attivo (oggi solo con un supervisore simulato); nessuno di essi viene ripetuto da solo, e un pulsante di arresto senza conferma resta in vista. Un amministratore può gestire aggiornamenti e backup, e la sessione si può passare all'orologio. Otto lingue e test unitari. Non provata su un telefono né con un server in funzione. Gli allarmi chiusi mostrano quando si sono chiusi, e si possono attivare avvisi sul telefono per i nuovi allarmi gravi mentre l'app è aperta. Una pagina delle stazioni DAB+ mostra ogni stazione in streaming del server con fonte, testi, indicatori di livello e allarmi, e ne riproduce una sul telefono finché la pagina è aperta; le stazioni si aggiungono e si cambiano in SYNWAVE-STUDIO.

Mostra inoltre lo storico di una lettura con i valori minimo e massimo ed esportazione CSV, un rapporto mensile, i controlli prima di andare in onda, l'elenco dei nodi e indicatori di livello. Un blocco facoltativo con quello del telefono (spento di fabbrica) può proteggere l'apertura dell'applicazione e gli ordini che modificano qualcosa; non trattiene mai l'arresto. Dal telefono si impostano anche la rete di un multiplex DAB e il codificatore esterno di un'emittente, ciascuno con il suo interruttore (spento di fabbrica) e dopo conferma. La vista di tutte le uscite accende o spegne le 8 uscite FM e le 4 DAB, simulate, dopo conferma.

L'RDS si modifica con quattro profili di editor, l'orario del livello di uscita come una griglia della settimana e delle date, e la ricezione EDI ha i suoi interruttori (spenti di fabbrica). I VU meter sono stereo a segmenti, alimentati dal flusso rapido dei livelli del server, e il server si può trovare sulla rete locale o impostare dal testo del suo codice di abbinamento. Dal telefono si scelgono l'encoder di ogni stazione e la sua lingua DAB, un amministratore modifica le impostazioni del server, e ci sono pagine per la sincronizzazione oraria e la rete, il tetto di livello, i canali di allarme e i valori FM. Ogni modifica dal telefono nuova qui è spenta di fabbrica. Serve un SYNWAVE-SERVER con queste rotte.

Le pagine Continuità e Registratore mostrano le proposte dopo un'interruzione di rete o come riserva e il registratore con la sua linea del tempo e le acquisizioni della scatola nera; ci sono anche una pagina Ruoli (amministratore, sola lettura) e il piano delle portanti RDS2 nella pagina RDS. Solo test unitari; non provato con un server in esecuzione.

## 📸 Schermate

Prese dall'app in esecuzione in un emulatore Android con `tools/screenshots.py` (workflow `Screenshots`). Il server è SYNWAVE-SERVER con il sottosistema simulato, dietro un proxy TLS creato per la cattura: nulla proviene da hardware.

<p align="center">
  <img src="docs/screenshots/not-configured.png" alt="Primo avvio: nessun server configurato" width="40%">
  <br>
  <sub>Primo avvio: nessun server configurato</sub>
</p>

<p align="center">
  <img src="docs/screenshots/connected.png" alt="Collegata al server (simulato)" width="40%">
  <br>
  <sub>Collegata al server (simulato)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/mute-request.png" alt="Dopo una richiesta di silenziare la RF (simulato)" width="40%">
  <br>
  <sub>Dopo una richiesta di silenziare la RF (simulato)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/on-air.png" alt="La pagina In onda (simulata)" width="40%">
  <br>
  <sub>La pagina In onda (simulata)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/alarms.png" alt="Allarmi (simulati)" width="40%">
  <br>
  <sub>Allarmi (simulati)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/more.png" alt="La pagina Altro: le altre pagine dell&#x27;applicazione" width="40%">
  <br>
  <sub>La pagina Altro: le altre pagine dell'applicazione</sub>
</p>

<p align="center">
  <img src="docs/screenshots/checks.png" alt="Controlli: ciò che l&#x27;applicazione ha verificato (simulato)" width="40%">
  <br>
  <sub>Controlli: ciò che l'applicazione ha verificato (simulato)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/sync.png" alt="Sincronizzazione: riferimento temporale e allarmi di orologio (simulato)" width="40%">
  <br>
  <sub>Sincronizzazione: riferimento temporale e allarmi di orologio (simulato)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/network.png" alt="Rete: rilevamento, associazione e uscite (simulato)" width="40%">
  <br>
  <sub>Rete: rilevamento, associazione e uscite (simulato)</sub>
</p>

## 📊 Stato del progetto

| Voce | Stato |
|---|---|
| Struttura, test e CI | 🟡 |
| Funzioni | 🟡 |
| Validazione su hardware reale | 🔴 |

🟡 avviato, 💡 previsto, 🔴 non fatto.

## 📂 Struttura del repository

```text
SYNWAVE-ANDROID/
├── .github/
│       # Flussi di lavoro e modelli
├── app/
│       # Modulo dell'applicazione
├── docs/
│       # Documentazione e sorgenti delle figure
├── gradle/
│       # Wrapper Gradle
├── images/
│       # Banner, icona e figure
├── tools/
│       # Strumenti e validatore
├── README.md, README_deu.md, README_fra.md, README_ita.md
│   README_jpn.md, README_por.md, README_spa.md, README_zho.md
│       # Questo documento in otto lingue
├── CODE_OF_CONDUCT.md, CONTRIBUTING.md, SECURITY.md
│   SUPPORT.md
│       # Contributi, condotta, sicurezza e supporto
├── .gitattributes, .gitignore
│       # Impostazioni Git
├── build.gradle.kts, gradle.properties, gradlew, gradlew.bat
│   settings.gradle.kts
│       # Configurazione di build
├── build-test.bat, build-test.sh, build.bat, build.sh
│   test.bat, test.sh
│       # Avviatori per compilare, provare ed eseguire
├── CHANGELOG.md
│       # Cronologia delle modifiche
├── LICENSE
│       # Testo della licenza
└── synwave.project.json
        # Manifesto del progetto
```

<p align="center">
  <img src="images/repository-structure.svg" alt="Struttura del repository" width="100%">
</p>

## 🚀 Primi passi

Controllate il repository, poi compilate e provate. Le compilazioni vengono eseguite anche su GitHub Actions.

```bash
python tools/synwave_ci_validate.py
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

## 🛡️ Sicurezza

Nulla trasmette per impostazione predefinita. Armare è distinto dal configurare, l'inibizione RF hardware indipendente ha l'ultima parola e un dato scaduto o mancante è sconosciuto, mai valido. Trasmettere richiede una licenza nella maggior parte dei paesi.

## 🔗 Repository collegati

**SYNWAVE** è formato da repository indipendenti. Ognuno ha la sua versione, i suoi test e il suo README; questa è l'intera famiglia:

* **[SYNWAVE-CORE](https://github.com/JuanenRac/SYNWAVE-CORE)** - Il modello comune di SYNWAVE: i contratti e le definizioni su cui si basano gli altri repository.
* **[SYNWAVE-DOCS](https://github.com/JuanenRac/SYNWAVE-DOCS)** - La documentazione pubblica di SYNWAVE e gli strumenti che disegnano il marchio e scrivono i README di tutti i repository.
* **[SYNWAVE-SERVER](https://github.com/JuanenRac/SYNWAVE-SERVER)** - Il server di SYNWAVE: il punto unico con cui parlano i client per API, stato e orchestrazione.
* **[SYNWAVE-STUDIO](https://github.com/JuanenRac/SYNWAVE-STUDIO)** - L'applicazione web per configurare e usare SYNWAVE da un computer.
* **[SYNWAVE-HMI](https://github.com/JuanenRac/SYNWAVE-HMI)** - La console locale dell'apparato, su un display touch ESP32-P4.
* **SYNWAVE-ANDROID** (questo repository) - L'app Android per supervisionare e controllare SYNWAVE da telefono o tablet.
* **[SYNWAVE-IOS](https://github.com/JuanenRac/SYNWAVE-IOS)** - L'app per iPhone per supervisionare e controllare SYNWAVE, adattamento di quella Android.
* **[SYNWAVE-WATCH-ANDROID](https://github.com/JuanenRac/SYNWAVE-WATCH-ANDROID)** - L'app Wear OS per avvisi e un breve riepilogo dello stato al polso.
* **[SYNWAVE-MEDIA](https://github.com/JuanenRac/SYNWAVE-MEDIA)** - Acquisizione dei contenuti: sorgenti, buffer, ricampionamento e metadati prima della codifica.
* **[SYNWAVE-ENCODER](https://github.com/JuanenRac/SYNWAVE-ENCODER)** - I motori di codifica di SYNWAVE, sviluppati dal progetto.
* **[SYNWAVE-MUX](https://github.com/JuanenRac/SYNWAVE-MUX)** - Multiplazione secondo lo standard di diffusione, per FM e DAB.
* **[SYNWAVE-BROADCAST](https://github.com/JuanenRac/SYNWAVE-BROADCAST)** - Pianificazione e coordinamento dei servizi in onda: profili, continuità e failover.
* **[SYNWAVE-CONTROL](https://github.com/JuanenRac/SYNWAVE-CONTROL)** - Il confine tra i servizi e l'hardware: astrazione, driver e supervisione.
* **[SYNWAVE-FPGA](https://github.com/JuanenRac/SYNWAVE-FPGA)** - Il progetto FPGA: la parte in tempo reale del percorso del segnale e le sue protezioni hardware.
* **[SYNWAVE-RF](https://github.com/JuanenRac/SYNWAVE-RF)** - Controllo RF: profili, permesso di trasmissione, dati di calibrazione e telemetria.
* **[SYNWAVE-RF-ANALYZER](https://github.com/JuanenRac/SYNWAVE-RF-ANALYZER)** - Acquisizione e misura su un campione accoppiato del segnale in uscita.
* **[SYNWAVE-HARDWARE](https://github.com/JuanenRac/SYNWAVE-HARDWARE)** - I file di progetto della scheda carrier: convertitori, clock, RF a basso livello e interblocco.
* **[SYNWAVE-PA](https://github.com/JuanenRac/SYNWAVE-PA)** - Il progetto di stadi di potenza FM e DAB separati, con filtri e raffreddamento.
* **[SYNWAVE-POWER](https://github.com/JuanenRac/SYNWAVE-POWER)** - Il progetto di alimentatori, distribuzione in continua, protezioni e sequenza di accensione.
* **[SYNWAVE-FIRMWARE](https://github.com/JuanenRac/SYNWAVE-FIRMWARE)** - Il firmware dei controllori nei moduli: stadi di potenza, alimentatori e supervisore ausiliario.
* **[SYNWAVE-OS](https://github.com/JuanenRac/SYNWAVE-OS)** - L'immagine Linux del modulo di calcolo, con servizi, aggiornamenti e ripristino.
* **[SYNWAVE-INFRA](https://github.com/JuanenRac/SYNWAVE-INFRA)** - Distribuzione: pacchetti, firma, elenchi dei componenti, installazione e ripristino.
* **[SYNWAVE-TOOLS](https://github.com/JuanenRac/SYNWAVE-TOOLS)** - Strumenti di sviluppo: validatori, diagnostica, analisi dei log e ausili da laboratorio.
* **[SYNWAVE-TEST](https://github.com/JuanenRac/SYNWAVE-TEST)** - Simulatori, vettori di conformità e banchi di prova per tutto l'ecosistema.
* **[SYNWAVE-SDK](https://github.com/JuanenRac/SYNWAVE-SDK)** - Librerie client per i programmi che usano l'API pubblica di SYNWAVE.
* **[SYNWAVE-UPDATER](https://github.com/JuanenRac/SYNWAVE-UPDATER)** - Trova, installa e aggiorna i repository SYNWAVE su un computer, un progetto alla volta, da riga di comando o da una finestra in otto lingue.

## 👤 Autore

**JuanenRac (Electro Hobby 3D)** · electrohobby3d@gmail.com

## 📄 Licenza

Vedi [LICENSE](LICENSE) (GPL-3.0-or-later).
