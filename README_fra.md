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
  <b>Français</b> |
  <a href="README_ita.md">Italiano</a> |
  <a href="README_jpn.md">日本語</a> |
  <a href="README_zho.md">简体中文</a> |
  <a href="README_por.md">Português</a>
</p>

**L'application Android pour superviser et piloter SYNWAVE depuis un téléphone ou une tablette.**

<p align="center">
  <img src="https://img.shields.io/badge/License-GPL%203.0--or--later-D90429.svg" alt="GPL-3.0-or-later">
  <img src="https://img.shields.io/badge/Language-Kotlin-5E656E.svg" alt="Language: Kotlin">
  <img src="https://img.shields.io/badge/Version-0.0.5-D90429.svg" alt="Version: 0.0.5">
  <img src="https://img.shields.io/badge/Maturity-scaffolding-0B0B0D.svg" alt="Maturity: scaffolding">
</p>

---

**État réel:** Ce dépôt en est à ses débuts. Seul ce qui est indiqué ci-dessous est implémenté, et rien n'a fonctionné sur du matériel SYNWAVE réel.

---

## 📋 En un coup d'œil

| | |
|---|---|
| Version | `0.0.5` |
| Maturité | Phase initiale |
| Technologies | Kotlin, Jetpack Compose |
| Cible | Téléphones et tablettes Android |
| Licence | GPL-3.0-or-later |
| Tests | 147 (`gradle test`) |

## 📡 De quoi il s'agit

L'application Android pour superviser et piloter SYNWAVE depuis un téléphone ou une tablette.

SYNWAVE est un projet d'émetteur-excitateur numérique FM (87-108 MHz) et DAB (174-230 MHz) avec une sortie RF bas niveau pour amplificateurs externes. Ce sont des objectifs de conception, non des mesures.

## 🧩 Architecture

<p align="center">
  <img src="images/architecture.svg" alt="Architecture" width="100%">
</p>

C'est un client de SYNWAVE-SERVER sans accès aux bus matériels. Les ordres critiques ne sont jamais mis en file sans connexion.

## 🔧 Ce qui existe aujourd'hui

Réglages de l'adresse du serveur par le réseau de l'équipement et par le Wi-Fi de l'écran mural, en HTTPS, ou en HTTP non chiffré seulement vers une adresse de réseau privé, avec un avertissement que rien n'est chiffré. Connexion avec utilisateur, mot de passe et code à usage unique (ou un jeton d'accès, en lecture seule), avec plusieurs serveurs enregistrés. Pages d'état, de programmation, d'alarmes, de réglages et du programme serveur ; le rôle décide de ce qui est proposé et chaque ordre est confirmé, dont la demande de coupure RF, l'effacement d'un défaut, le forçage manuel et un changement de configuration. Seule la page d'émission mène à émettre : armer puis émettre, deux ordres confirmés du rôle opérateur, sur un serveur où l'armement est activé (aujourd'hui avec un superviseur simulé uniquement) ; aucun d'eux n'est renvoyé de lui-même, et un bouton d'arrêt sans confirmation reste en vue. Un administrateur peut gérer les mises à jour et les sauvegardes, et la session peut être transmise à la montre. Huit langues et tests unitaires. Pas essayée sur un téléphone ni avec un serveur en marche. Les alarmes closes indiquent quand elles se sont terminées, et des avis sur le téléphone pour les nouvelles alarmes graves peuvent être activés tant que l'application est ouverte. Une page des stations DAB+ montre chaque station en streaming du serveur avec sa source, ses textes, ses vumètres et ses alarmes, et en joue une sur le téléphone tant que la page est ouverte ; les stations s'ajoutent et se modifient dans SYNWAVE-STUDIO.

Elle montre aussi l'historique d'une mesure avec ses valeurs minimale et maximale et l'export CSV, un rapport mensuel, les vérifications avant l'antenne, la liste des nœuds et des vumètres. Un verrouillage facultatif par celui du téléphone (désactivé en usine) peut protéger l'ouverture de l'application et les ordres qui modifient quelque chose ; il ne retient jamais l'arrêt. Le téléphone permet aussi de régler le réseau d'un multiplex DAB et l'encodeur externe d'une station, chacun avec son interrupteur (désactivé en usine) et après confirmation. Sa vue de toutes les sorties active ou coupe les 8 sorties FM et les 4 DAB, simulées, après confirmation.

Le RDS se modifie avec quatre profils d'édition, l'horaire du niveau de sortie comme une grille de la semaine et des dates, et la réception EDI a ses interrupteurs (désactivés d'origine). Les vumètres sont stéréo segmentés, alimentés par le flux rapide de niveaux du serveur, et le serveur peut être trouvé sur le réseau local ou réglé à partir du texte de son code d'appairage. Depuis le téléphone on choisit l'encodeur de chaque station et sa langue DAB, un administrateur modifie les réglages du serveur, et il y a des pages de synchronisation horaire et de réseau, le plafond de niveau, les canaux d'alarme et les valeurs FM. Tout changement depuis le téléphone qui est nouveau ici est désactivé d'origine. Il faut un SYNWAVE-SERVER avec ces routes.

Les pages Continuité et Enregistreur montrent les propositions après une coupure de secteur ou en secours, et l'enregistreur avec sa ligne de temps et les captures de la boîte noire ; s'y ajoutent une page Rôles (administrateur, lecture seule) et le plan des porteuses RDS2 sur la page RDS. Tests unitaires seulement ; non essayé contre un serveur en marche.

## 📸 Captures d'écran

Prises sur l'application en fonctionnement dans un émulateur Android par `tools/screenshots.py` (workflow `Screenshots`). Le serveur est SYNWAVE-SERVER avec son sous-système simulé, derrière un proxy TLS créé pour la capture : rien ne provient d'un matériel.

<p align="center">
  <img src="docs/screenshots/not-configured.png" alt="Premier démarrage : aucun serveur configuré" width="40%">
  <br>
  <sub>Premier démarrage : aucun serveur configuré</sub>
</p>

<p align="center">
  <img src="docs/screenshots/connected.png" alt="Connectée au serveur (simulé)" width="40%">
  <br>
  <sub>Connectée au serveur (simulé)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/mute-request.png" alt="Après une demande de coupure de la RF (simulé)" width="40%">
  <br>
  <sub>Après une demande de coupure de la RF (simulé)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/on-air.png" alt="La page À l&#x27;antenne (simulée)" width="40%">
  <br>
  <sub>La page À l'antenne (simulée)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/alarms.png" alt="Alarmes (simulées)" width="40%">
  <br>
  <sub>Alarmes (simulées)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/more.png" alt="La page Plus : les autres pages de l&#x27;application" width="40%">
  <br>
  <sub>La page Plus : les autres pages de l'application</sub>
</p>

<p align="center">
  <img src="docs/screenshots/checks.png" alt="Vérifications : ce que l&#x27;application a contrôlé (simulé)" width="40%">
  <br>
  <sub>Vérifications : ce que l'application a contrôlé (simulé)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/sync.png" alt="Synchronisation : référence de temps et alarmes d&#x27;horloge (simulé)" width="40%">
  <br>
  <sub>Synchronisation : référence de temps et alarmes d'horloge (simulé)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/network.png" alt="Réseau : découverte, appairage et sorties (simulé)" width="40%">
  <br>
  <sub>Réseau : découverte, appairage et sorties (simulé)</sub>
</p>

## 📊 État du projet

| Élément | État |
|---|---|
| Structure, tests et CI | 🟡 |
| Fonctions | 🟡 |
| Validation sur matériel réel | 🔴 |

🟡 commencé, 💡 prévu, 🔴 non fait.

## 📂 Structure du dépôt

```text
SYNWAVE-ANDROID/
├── .github/
│       # Flux de travail et modèles
├── app/
│       # Module de l'application
├── docs/
│       # Documentation et sources des figures
├── gradle/
│       # Wrapper Gradle
├── images/
│       # Bannière, icône et figures
├── tools/
│       # Outils et validateur du dépôt
├── README.md, README_deu.md, README_fra.md, README_ita.md
│   README_jpn.md, README_por.md, README_spa.md, README_zho.md
│       # Ce document en huit langues
├── CODE_OF_CONDUCT.md, CONTRIBUTING.md, SECURITY.md
│   SUPPORT.md
│       # Contribution, conduite, sécurité et assistance
├── .gitattributes, .gitignore
│       # Réglages Git
├── build.gradle.kts, gradle.properties, gradlew, gradlew.bat
│   settings.gradle.kts
│       # Configuration de compilation
├── build-test.bat, build-test.sh, build.bat, build.sh
│   test.bat, test.sh
│       # Lanceurs de compilation, test et exécution
├── CHANGELOG.md
│       # Historique des changements
├── LICENSE
│       # Texte de la licence
└── synwave.project.json
        # Manifeste du projet
```

<p align="center">
  <img src="images/repository-structure.svg" alt="Structure du dépôt" width="100%">
</p>

## 🚀 Prise en main

Vérifiez le dépôt, puis compilez et testez. Les compilations s'exécutent aussi sur GitHub Actions.

```bash
python tools/synwave_ci_validate.py
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

## 🛡️ Sécurité

Rien n'émet par défaut. L'armement est distinct de la configuration, l'inhibition RF matérielle indépendante a le dernier mot, et une valeur périmée ou absente est inconnue, jamais valide. Émettre exige une autorisation dans la plupart des pays.

## 🔗 Dépôts liés

**SYNWAVE** est composé de dépôts indépendants. Chacun a sa version, ses tests et son README ; voici toute la famille :

* **[SYNWAVE-CORE](https://github.com/JuanenRac/SYNWAVE-CORE)** - Le modèle commun de SYNWAVE : les contrats et définitions sur lesquels reposent les autres dépôts.
* **[SYNWAVE-DOCS](https://github.com/JuanenRac/SYNWAVE-DOCS)** - La documentation publique de SYNWAVE et les outils qui dessinent la marque et écrivent les README de tous les dépôts.
* **[SYNWAVE-SERVER](https://github.com/JuanenRac/SYNWAVE-SERVER)** - Le serveur de SYNWAVE : le point unique auquel les clients s'adressent pour l'API, l'état et l'orchestration.
* **[SYNWAVE-STUDIO](https://github.com/JuanenRac/SYNWAVE-STUDIO)** - L'application web pour configurer et exploiter SYNWAVE depuis un ordinateur.
* **[SYNWAVE-HMI](https://github.com/JuanenRac/SYNWAVE-HMI)** - La console locale de l'équipement, sur un écran tactile ESP32-P4.
* **SYNWAVE-ANDROID** (ce dépôt) - L'application Android pour superviser et piloter SYNWAVE depuis un téléphone ou une tablette.
* **[SYNWAVE-IOS](https://github.com/JuanenRac/SYNWAVE-IOS)** - L'application iPhone pour superviser et piloter SYNWAVE, portage de l'application Android.
* **[SYNWAVE-WATCH-ANDROID](https://github.com/JuanenRac/SYNWAVE-WATCH-ANDROID)** - L'application Wear OS pour les alertes et un bref résumé de l'état au poignet.
* **[SYNWAVE-MEDIA](https://github.com/JuanenRac/SYNWAVE-MEDIA)** - Acquisition des médias : sources, tampons, rééchantillonnage et métadonnées avant l'encodage.
* **[SYNWAVE-ENCODER](https://github.com/JuanenRac/SYNWAVE-ENCODER)** - Les moteurs d'encodage de SYNWAVE, développés par le projet.
* **[SYNWAVE-MUX](https://github.com/JuanenRac/SYNWAVE-MUX)** - Multiplexage selon la norme de diffusion, pour la FM et le DAB.
* **[SYNWAVE-BROADCAST](https://github.com/JuanenRac/SYNWAVE-BROADCAST)** - Planification et coordination des services diffusés : profils, continuité et bascule.
* **[SYNWAVE-CONTROL](https://github.com/JuanenRac/SYNWAVE-CONTROL)** - La frontière entre les services et le matériel : abstraction, pilotes et supervision.
* **[SYNWAVE-FPGA](https://github.com/JuanenRac/SYNWAVE-FPGA)** - La conception FPGA : la partie temps réel du trajet du signal et ses protections matérielles.
* **[SYNWAVE-RF](https://github.com/JuanenRac/SYNWAVE-RF)** - Contrôle RF : profils, autorisation d'émettre, données d'étalonnage et télémétrie.
* **[SYNWAVE-RF-ANALYZER](https://github.com/JuanenRac/SYNWAVE-RF-ANALYZER)** - Acquisition et mesure sur un échantillon couplé du signal de sortie.
* **[SYNWAVE-HARDWARE](https://github.com/JuanenRac/SYNWAVE-HARDWARE)** - Les fichiers de conception de la carte porteuse : convertisseurs, horloges, RF bas niveau et verrouillage.
* **[SYNWAVE-PA](https://github.com/JuanenRac/SYNWAVE-PA)** - La conception d'étages de puissance FM et DAB séparés, avec filtres et refroidissement.
* **[SYNWAVE-POWER](https://github.com/JuanenRac/SYNWAVE-POWER)** - La conception des alimentations, de la distribution continue, des protections et de l'ordre de mise sous tension.
* **[SYNWAVE-FIRMWARE](https://github.com/JuanenRac/SYNWAVE-FIRMWARE)** - Le micrologiciel des contrôleurs des modules : étages de puissance, alimentations et superviseur auxiliaire.
* **[SYNWAVE-OS](https://github.com/JuanenRac/SYNWAVE-OS)** - L'image Linux du module de calcul, avec ses services, ses mises à jour et sa récupération.
* **[SYNWAVE-INFRA](https://github.com/JuanenRac/SYNWAVE-INFRA)** - Livraison : empaquetage, signature, listes de composants, déploiement et retour arrière.
* **[SYNWAVE-TOOLS](https://github.com/JuanenRac/SYNWAVE-TOOLS)** - Outils de développement : validateurs, diagnostic, analyse de journaux et aides de laboratoire.
* **[SYNWAVE-TEST](https://github.com/JuanenRac/SYNWAVE-TEST)** - Simulateurs, vecteurs de conformité et bancs d'essai pour tout l'écosystème.
* **[SYNWAVE-SDK](https://github.com/JuanenRac/SYNWAVE-SDK)** - Bibliothèques clientes pour les programmes qui utilisent l'API publique de SYNWAVE.
* **[SYNWAVE-UPDATER](https://github.com/JuanenRac/SYNWAVE-UPDATER)** - Trouve, installe et met à jour les dépôts SYNWAVE sur un ordinateur, un projet à la fois, en ligne de commande ou dans une fenêtre en huit langues.

## 👤 Auteur

**JuanenRac (Electro Hobby 3D)** · electrohobby3d@gmail.com

## 📄 Licence

Voir [LICENSE](LICENSE) (GPL-3.0-or-later).
