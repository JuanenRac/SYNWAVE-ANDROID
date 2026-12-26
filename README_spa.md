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
  <b>Español</b> |
  <a href="README_deu.md">Deutsch</a> |
  <a href="README_fra.md">Français</a> |
  <a href="README_ita.md">Italiano</a> |
  <a href="README_jpn.md">日本語</a> |
  <a href="README_zho.md">简体中文</a> |
  <a href="README_por.md">Português</a>
</p>

**La aplicación Android para supervisar y controlar SYNWAVE desde un móvil o una tableta.**

<p align="center">
  <img src="https://img.shields.io/badge/License-GPL%203.0--or--later-D90429.svg" alt="GPL-3.0-or-later">
  <img src="https://img.shields.io/badge/Language-Kotlin-5E656E.svg" alt="Language: Kotlin">
  <img src="https://img.shields.io/badge/Version-0.0.6-D90429.svg" alt="Version: 0.0.6">
  <img src="https://img.shields.io/badge/Maturity-scaffolding-0B0B0D.svg" alt="Maturity: scaffolding">
</p>

---

**Estado real:** Este repositorio está en una fase inicial. Solo está implementado lo que se indica abajo y nada se ha probado en hardware real de SYNWAVE.

---

## 📋 De un vistazo

| | |
|---|---|
| Versión | `0.0.6` |
| Madurez | Fase inicial |
| Tecnología | Kotlin, Jetpack Compose |
| Destino | Móviles y tabletas Android |
| Licencia | GPL-3.0-or-later |
| Pruebas | 147 (`gradle test`) |

## 📡 Qué es

La aplicación Android para supervisar y controlar SYNWAVE desde un móvil o una tableta.

SYNWAVE es un proyecto de transmisor y excitador digital FM (87-108 MHz) y DAB (174-230 MHz) con salida RF de bajo nivel para amplificadores externos. Son objetivos de diseño, no cifras medidas.

## 🧩 Arquitectura

<p align="center">
  <img src="images/architecture.svg" alt="Arquitectura" width="100%">
</p>

Es un cliente de SYNWAVE-SERVER sin acceso a los buses del hardware. Las órdenes críticas nunca se encolan cuando no hay conexión.

## 🔧 Qué hay hoy

Ajustes de la dirección del servidor por la red del equipo y por la Wi-Fi de la pantalla mural, por HTTPS, o por HTTP sin cifrar solo hacia una dirección de red privada, avisando de que nada va cifrado. Inicio de sesión con usuario, contraseña y código de un solo uso (o un token de acceso, que solo lee), con varios servidores guardados. Páginas de estado, programación, alarmas, ajustes y programa del servidor; el rol decide qué se ofrece y cada orden se confirma, entre ellas la petición de silenciar la RF, borrar un fallo, la anulación manual y un cambio de configuración. Solo la página de emisión lleva a transmitir: armar y después emitir, dos órdenes confirmadas del rol operador, en un servidor con el armado activado (hoy solo con un supervisor simulado); ninguna de ellas se vuelve a enviar sola, y un botón de parar que no pide confirmación queda siempre a la vista. Un administrador puede gestionar actualizaciones y copias de seguridad, y la sesión se puede pasar al reloj. Ocho idiomas y pruebas unitarias. No se ha probado en un teléfono ni contra un servidor en marcha. Las alarmas cerradas muestran cuándo se cerraron, y se pueden activar avisos en el teléfono de las nuevas alarmas graves mientras la aplicación está abierta. Una página de emisoras DAB+ muestra cada emisora de streaming del servidor con su fuente, textos, vúmetros y alarmas, y hace sonar una en el móvil mientras la página está abierta; las emisoras se añaden y se cambian en SYNWAVE-STUDIO.

Muestra además el histórico de una lectura con sus valores mínimo y máximo y exportación a CSV, un informe mensual, las comprobaciones antes de salir al aire, la lista de nodos y medidores de nivel. Un bloqueo opcional con el del teléfono (apagado de fábrica) puede proteger la apertura de la aplicación y las órdenes que cambian algo; nunca retiene la parada. Desde el teléfono se pueden fijar además la red de un múltiplex DAB y el codificador externo de una emisora, cada cosa con su interruptor (apagado de fábrica) y tras confirmar. Su vista de todas las salidas enciende o apaga las 8 FM y las 4 DAB, simuladas, tras una confirmación.

El RDS se edita con cuatro perfiles de editor, el horario del nivel de salida como una rejilla semanal y de fechas, y la recepción EDI tiene sus interruptores (apagados de fábrica). Los vúmetros son estéreo segmentados, alimentados por el flujo rápido de niveles del servidor, y el servidor se puede buscar en la red local o configurar con el texto de su código de emparejamiento. Desde el teléfono se eligen el codificador de cada emisora y su idioma DAB, un administrador edita los ajustes del servidor, y hay páginas de sincronización horaria y de red, techo de nivel, canales de alarma y cifras de FM. Todo cambio desde el teléfono que es nuevo aquí viene apagado de fábrica. Necesita un SYNWAVE-SERVER con estas rutas.

Las páginas Continuidad y Grabador muestran las ofertas tras un corte de red eléctrica o como reserva y la grabadora con su línea de tiempo y las capturas de la caja negra; hay además una página Roles (administrador, solo lectura) y el plan de portadoras RDS2 en la página RDS. Solo pruebas unitarias; no probado contra un servidor en marcha.

## 📸 Capturas de pantalla

Tomadas de la aplicación en marcha en un emulador de Android con `tools/screenshots.py` (workflow `Screenshots`). El servidor es SYNWAVE-SERVER con su subsistema simulado, detrás de un proxy TLS creado para la captura: nada de lo que se ve viene de hardware.

<p align="center">
  <img src="docs/screenshots/not-configured.png" alt="Primer arranque: sin servidor configurado" width="40%">
  <br>
  <sub>Primer arranque: sin servidor configurado</sub>
</p>

<p align="center">
  <img src="docs/screenshots/connected.png" alt="Conectada al servidor (simulado)" width="40%">
  <br>
  <sub>Conectada al servidor (simulado)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/mute-request.png" alt="Tras una petición de silenciar la RF (simulado)" width="40%">
  <br>
  <sub>Tras una petición de silenciar la RF (simulado)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/on-air.png" alt="La página En antena (simulada)" width="40%">
  <br>
  <sub>La página En antena (simulada)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/alarms.png" alt="Alarmas (simuladas)" width="40%">
  <br>
  <sub>Alarmas (simuladas)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/more.png" alt="La página Más: el resto de páginas de la aplicación" width="40%">
  <br>
  <sub>La página Más: el resto de páginas de la aplicación</sub>
</p>

<p align="center">
  <img src="docs/screenshots/checks.png" alt="Comprobaciones: lo que la aplicación ha verificado (simulado)" width="40%">
  <br>
  <sub>Comprobaciones: lo que la aplicación ha verificado (simulado)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/sync.png" alt="Sincronización: referencia de tiempo y alarmas de reloj (simulado)" width="40%">
  <br>
  <sub>Sincronización: referencia de tiempo y alarmas de reloj (simulado)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/network.png" alt="Red: descubrimiento, vinculación y salidas (simulado)" width="40%">
  <br>
  <sub>Red: descubrimiento, vinculación y salidas (simulado)</sub>
</p>

## 📊 Estado del proyecto

| Elemento | Estado |
|---|---|
| Estructura, pruebas y CI | 🟡 |
| Funciones | 🟡 |
| Validación en hardware real | 🔴 |

🟡 empezado, 💡 previsto, 🔴 sin hacer.

## 📂 Estructura del repositorio

```text
SYNWAVE-ANDROID/
├── .github/
│       # Flujos de trabajo y plantillas
├── app/
│       # Módulo de la aplicación
├── docs/
│       # Documentación y fuentes de las figuras
├── gradle/
│       # Envoltorio de Gradle
├── images/
│       # Banner, icono y figuras
├── tools/
│       # Herramientas y validador del repositorio
├── README.md, README_deu.md, README_fra.md, README_ita.md
│   README_jpn.md, README_por.md, README_spa.md, README_zho.md
│       # Este documento en ocho idiomas
├── CODE_OF_CONDUCT.md, CONTRIBUTING.md, SECURITY.md
│   SUPPORT.md
│       # Contribución, conducta, seguridad y soporte
├── .gitattributes, .gitignore
│       # Ajustes de Git
├── build.gradle.kts, gradle.properties, gradlew, gradlew.bat
│   settings.gradle.kts
│       # Configuración de compilación
├── build-test.bat, build-test.sh, build.bat, build.sh
│   test.bat, test.sh
│       # Lanzadores para compilar, probar y ejecutar
├── CHANGELOG.md
│       # Historial de cambios
├── LICENSE
│       # Texto de la licencia
└── synwave.project.json
        # Manifiesto del proyecto
```

<p align="center">
  <img src="images/repository-structure.svg" alt="Estructura del repositorio" width="100%">
</p>

## 🚀 Primeros pasos

Comprueba el repositorio y después compílalo y pruébalo. Las compilaciones se ejecutan además en GitHub Actions.

```bash
python tools/synwave_ci_validate.py
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

## 🛡️ Seguridad

Nada transmite por defecto. Armar es distinto de configurar, la inhibición de RF por hardware, independiente, tiene la última palabra y un dato caducado o ausente es desconocido, nunca correcto. Transmitir requiere licencia en la mayoría de países.

## 🔗 Repositorios relacionados

**SYNWAVE** está formado por repositorios independientes. Cada uno tiene su versión, sus pruebas y su README; esta es la familia completa:

* **[SYNWAVE-CORE](https://github.com/JuanenRac/SYNWAVE-CORE)** - El modelo común de SYNWAVE: los contratos y definiciones sobre los que se construyen los demás repositorios.
* **[SYNWAVE-DOCS](https://github.com/JuanenRac/SYNWAVE-DOCS)** - La documentación pública de SYNWAVE y las herramientas que dibujan la marca y escriben los README de todos los repositorios.
* **[SYNWAVE-SERVER](https://github.com/JuanenRac/SYNWAVE-SERVER)** - El servidor de SYNWAVE: el punto único con el que hablan los clientes para la API, el estado y la orquestación.
* **[SYNWAVE-STUDIO](https://github.com/JuanenRac/SYNWAVE-STUDIO)** - La aplicación web para configurar y operar SYNWAVE desde un ordenador.
* **[SYNWAVE-HMI](https://github.com/JuanenRac/SYNWAVE-HMI)** - La consola local del equipo, en una pantalla táctil ESP32-P4.
* **SYNWAVE-ANDROID** (este repositorio) - La aplicación Android para supervisar y controlar SYNWAVE desde un móvil o una tableta.
* **[SYNWAVE-IOS](https://github.com/JuanenRac/SYNWAVE-IOS)** - La aplicación para iPhone para supervisar y controlar SYNWAVE, adaptación de la de Android.
* **[SYNWAVE-WATCH-ANDROID](https://github.com/JuanenRac/SYNWAVE-WATCH-ANDROID)** - La aplicación Wear OS para alertas y un resumen breve del estado en la muñeca.
* **[SYNWAVE-MEDIA](https://github.com/JuanenRac/SYNWAVE-MEDIA)** - Ingesta de medios: fuentes, búferes, remuestreo y metadatos antes de codificar.
* **[SYNWAVE-ENCODER](https://github.com/JuanenRac/SYNWAVE-ENCODER)** - Los motores de codificación de SYNWAVE, desarrollados por el proyecto.
* **[SYNWAVE-MUX](https://github.com/JuanenRac/SYNWAVE-MUX)** - Multiplexación según cada estándar de difusión, para FM y DAB.
* **[SYNWAVE-BROADCAST](https://github.com/JuanenRac/SYNWAVE-BROADCAST)** - Planificación y coordinación de los servicios en emisión: perfiles, continuidad y conmutación por fallo.
* **[SYNWAVE-CONTROL](https://github.com/JuanenRac/SYNWAVE-CONTROL)** - La frontera entre los servicios y el hardware: abstracción, controladores y supervisión.
* **[SYNWAVE-FPGA](https://github.com/JuanenRac/SYNWAVE-FPGA)** - El diseño de la FPGA: la parte de tiempo real del camino de la señal y sus protecciones en hardware.
* **[SYNWAVE-RF](https://github.com/JuanenRac/SYNWAVE-RF)** - Control de RF: perfiles, permiso para transmitir, datos de calibración y telemetría.
* **[SYNWAVE-RF-ANALYZER](https://github.com/JuanenRac/SYNWAVE-RF-ANALYZER)** - Adquisición y medida sobre una muestra acoplada de la señal de salida.
* **[SYNWAVE-HARDWARE](https://github.com/JuanenRac/SYNWAVE-HARDWARE)** - Los ficheros de diseño de la placa portadora: conversores, relojes, RF de bajo nivel y enclavamiento.
* **[SYNWAVE-PA](https://github.com/JuanenRac/SYNWAVE-PA)** - El diseño de las etapas de potencia FM y DAB por separado, con sus filtros y refrigeración.
* **[SYNWAVE-POWER](https://github.com/JuanenRac/SYNWAVE-POWER)** - El diseño de las fuentes, la distribución en continua, las protecciones y el orden de encendido.
* **[SYNWAVE-FIRMWARE](https://github.com/JuanenRac/SYNWAVE-FIRMWARE)** - El firmware de los controladores de los módulos: etapas de potencia, fuentes y supervisor auxiliar.
* **[SYNWAVE-OS](https://github.com/JuanenRac/SYNWAVE-OS)** - La imagen Linux del módulo de cómputo, con sus servicios, actualización y recuperación.
* **[SYNWAVE-INFRA](https://github.com/JuanenRac/SYNWAVE-INFRA)** - Entrega: empaquetado, firma, listas de componentes, despliegue y vuelta atrás.
* **[SYNWAVE-TOOLS](https://github.com/JuanenRac/SYNWAVE-TOOLS)** - Herramientas de desarrollo: validadores, diagnóstico, análisis de registros y ayudas de laboratorio.
* **[SYNWAVE-TEST](https://github.com/JuanenRac/SYNWAVE-TEST)** - Simuladores, vectores de conformidad y bancos de prueba para todo el ecosistema.
* **[SYNWAVE-SDK](https://github.com/JuanenRac/SYNWAVE-SDK)** - Librerías cliente para programas que usan la API pública de SYNWAVE.
* **[SYNWAVE-UPDATER](https://github.com/JuanenRac/SYNWAVE-UPDATER)** - Busca, instala y actualiza los repositorios de SYNWAVE en un ordenador, un proyecto cada vez, desde la línea de comandos o una ventana en ocho idiomas.

## 👤 Autor

**JuanenRac (Electro Hobby 3D)** · electrohobby3d@gmail.com

## 📄 Licencia

Consulte [LICENSE](LICENSE) (GPL-3.0-or-later).
