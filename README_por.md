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
  <a href="README_ita.md">Italiano</a> |
  <a href="README_jpn.md">日本語</a> |
  <a href="README_zho.md">简体中文</a> |
  <b>Português</b>
</p>

**A aplicação Android para supervisionar e controlar o SYNWAVE a partir de um telemóvel ou tablet.**

<p align="center">
  <img src="https://img.shields.io/badge/License-GPL%203.0--or--later-D90429.svg" alt="GPL-3.0-or-later">
  <img src="https://img.shields.io/badge/Language-Kotlin-5E656E.svg" alt="Language: Kotlin">
  <img src="https://img.shields.io/badge/Version-0.0.5-D90429.svg" alt="Version: 0.0.5">
  <img src="https://img.shields.io/badge/Maturity-scaffolding-0B0B0D.svg" alt="Maturity: scaffolding">
</p>

---

**Estado real:** Este repositório está numa fase inicial. Só está implementado o indicado abaixo e nada foi executado em hardware real SYNWAVE.

---

## 📋 Resumo

| | |
|---|---|
| Versão | `0.0.5` |
| Maturidade | Fase inicial |
| Tecnologia | Kotlin, Jetpack Compose |
| Destino | Telemóveis e tablets Android |
| Licença | GPL-3.0-or-later |
| Testes | 147 (`gradle test`) |

## 📡 O que é

A aplicação Android para supervisionar e controlar o SYNWAVE a partir de um telemóvel ou tablet.

O SYNWAVE é um projeto de emissor e excitador digital FM (87-108 MHz) e DAB (174-230 MHz) com saída RF de baixo nível para amplificadores externos. São objetivos de desenho, não valores medidos.

## 🧩 Arquitetura

<p align="center">
  <img src="images/architecture.svg" alt="Arquitetura" width="100%">
</p>

É um cliente do SYNWAVE-SERVER sem acesso aos barramentos do hardware. As ordens críticas nunca são postas em fila sem ligação.

## 🔧 O que existe hoje

Definições do endereço do servidor pela rede do equipamento e pelo Wi-Fi do ecrã de parede, por HTTPS, ou por HTTP sem cifra apenas para um endereço de rede privada, com o aviso de que nada é cifrado. Início de sessão com utilizador, palavra-passe e código de uso único (ou um token de acesso, só de leitura), com vários servidores guardados. Páginas de estado, programação, alarmes, definições e programa do servidor; o perfil decide o que é oferecido e cada ordem é confirmada, entre elas o pedido de silêncio de RF, a limpeza de uma falha, a sobreposição manual e uma alteração de configuração. Só a página de emissão leva a emitir: armar e depois emitir, duas ordens confirmadas da função de operador, num servidor com o armamento ativado (hoje só com um supervisor simulado); nenhuma delas é reenviada sozinha, e um botão de parar sem confirmação fica sempre à vista. Um administrador pode gerir atualizações e cópias de segurança, e a sessão pode ser passada ao relógio. Oito idiomas e testes unitários. Não foi experimentada num telemóvel nem com um servidor em funcionamento. Os alarmes encerrados mostram quando encerraram, e podem ligar-se avisos no telemóvel de novos alarmes graves enquanto a aplicação está aberta. Uma página de estações DAB+ mostra cada estação em streaming do servidor com a fonte, os textos, os medidores de nível e os alarmes, e toca uma no telemóvel enquanto a página está aberta; as estações são adicionadas e alteradas no SYNWAVE-STUDIO.

Mostra ainda o histórico de uma leitura com os valores mínimo e máximo e exportação para CSV, um relatório mensal, as verificações antes de ir para o ar, a lista de nós e medidores de nível. Um bloqueio opcional com o do telemóvel (desligado de fábrica) pode proteger a abertura da aplicação e as ordens que alteram algo; nunca retém a paragem. No telemóvel definem-se também a rede de um múltiplex DAB e o codificador externo de uma estação, cada um com o seu interruptor (desligado de fábrica) e após confirmação. A vista de todas as saídas liga ou desliga as 8 saídas FM e as 4 DAB, simuladas, após confirmação.

O RDS é editado com quatro perfis de editor, o horário do nível de saída como uma grelha da semana e de datas, e a receção EDI tem os seus interruptores (desligados de origem). Os medidores de nível são estéreo segmentados, alimentados pelo fluxo rápido de níveis do servidor, e o servidor pode ser encontrado na rede local ou configurado a partir do texto do seu código de emparelhamento. No telemóvel escolhem-se o codificador de cada estação e o seu idioma DAB, um administrador edita as definições do servidor, e há páginas de sincronização horária e de rede, teto de nível, canais de alarme e valores de FM. Cada alteração a partir do telemóvel que é nova aqui vem desligada de origem. Precisa de um SYNWAVE-SERVER com estas rotas.

As páginas Continuidade e Gravador mostram as propostas após um corte de energia ou como reserva e o gravador com a sua linha de tempo e as capturas da caixa negra; há ainda uma página Funções (administrador, apenas leitura) e o plano das portadoras RDS2 na página RDS. Apenas testes unitários; não experimentado contra um servidor em funcionamento.

## 📸 Capturas de ecrã

Obtidas da aplicação em execução num emulador Android com `tools/screenshots.py` (workflow `Screenshots`). O servidor é o SYNWAVE-SERVER com o seu subsistema simulado, atrás de um proxy TLS criado para a captura: nada do que se vê vem de hardware.

<p align="center">
  <img src="docs/screenshots/not-configured.png" alt="Primeiro arranque: sem servidor configurado" width="40%">
  <br>
  <sub>Primeiro arranque: sem servidor configurado</sub>
</p>

<p align="center">
  <img src="docs/screenshots/connected.png" alt="Ligada ao servidor (simulado)" width="40%">
  <br>
  <sub>Ligada ao servidor (simulado)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/mute-request.png" alt="Após um pedido para silenciar a RF (simulado)" width="40%">
  <br>
  <sub>Após um pedido para silenciar a RF (simulado)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/on-air.png" alt="A página No ar (simulada)" width="40%">
  <br>
  <sub>A página No ar (simulada)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/alarms.png" alt="Alarmes (simulados)" width="40%">
  <br>
  <sub>Alarmes (simulados)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/more.png" alt="A página Mais: as restantes páginas da aplicação" width="40%">
  <br>
  <sub>A página Mais: as restantes páginas da aplicação</sub>
</p>

<p align="center">
  <img src="docs/screenshots/checks.png" alt="Verificações: o que a aplicação verificou (simulado)" width="40%">
  <br>
  <sub>Verificações: o que a aplicação verificou (simulado)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/sync.png" alt="Sincronização: referência de tempo e alarmes de relógio (simulado)" width="40%">
  <br>
  <sub>Sincronização: referência de tempo e alarmes de relógio (simulado)</sub>
</p>

<p align="center">
  <img src="docs/screenshots/network.png" alt="Rede: descoberta, emparelhamento e saídas (simulado)" width="40%">
  <br>
  <sub>Rede: descoberta, emparelhamento e saídas (simulado)</sub>
</p>

## 📊 Estado do projeto

| Item | Estado |
|---|---|
| Estrutura, testes e CI | 🟡 |
| Funcionalidades | 🟡 |
| Validação em hardware real | 🔴 |

🟡 iniciado, 💡 previsto, 🔴 por fazer.

## 📂 Estrutura do repositório

```text
SYNWAVE-ANDROID/
├── .github/
│       # Fluxos de trabalho e modelos
├── app/
│       # Módulo da aplicação
├── docs/
│       # Documentação e fontes das figuras
├── gradle/
│       # Wrapper do Gradle
├── images/
│       # Banner, ícone e figuras
├── tools/
│       # Ferramentas e validador
├── README.md, README_deu.md, README_fra.md, README_ita.md
│   README_jpn.md, README_por.md, README_spa.md, README_zho.md
│       # Este documento em oito idiomas
├── CODE_OF_CONDUCT.md, CONTRIBUTING.md, SECURITY.md
│   SUPPORT.md
│       # Contribuição, conduta, segurança e apoio
├── .gitattributes, .gitignore
│       # Definições do Git
├── build.gradle.kts, gradle.properties, gradlew, gradlew.bat
│   settings.gradle.kts
│       # Configuração de compilação
├── build-test.bat, build-test.sh, build.bat, build.sh
│   test.bat, test.sh
│       # Lançadores para compilar, testar e executar
├── CHANGELOG.md
│       # Histórico de alterações
├── LICENSE
│       # Texto da licença
└── synwave.project.json
        # Manifesto do projeto
```

<p align="center">
  <img src="images/repository-structure.svg" alt="Estrutura do repositório" width="100%">
</p>

## 🚀 Primeiros passos

Verifique o repositório e depois compile e teste. As compilações também correm no GitHub Actions.

```bash
python tools/synwave_ci_validate.py
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

## 🛡️ Segurança

Nada emite por omissão. Armar é distinto de configurar, a inibição de RF por hardware, independente, tem a última palavra, e um valor desatualizado ou em falta é desconhecido, nunca bom. Emitir exige licença na maioria dos países.

## 🔗 Repositórios relacionados

**SYNWAVE** é composto por repositórios independentes. Cada um tem a sua versão, os seus testes e o seu README; esta é a família completa:

* **[SYNWAVE-CORE](https://github.com/JuanenRac/SYNWAVE-CORE)** - O modelo comum do SYNWAVE: os contratos e definições em que os outros repositórios assentam.
* **[SYNWAVE-DOCS](https://github.com/JuanenRac/SYNWAVE-DOCS)** - A documentação pública do SYNWAVE e as ferramentas que desenham a marca e escrevem os README de todos os repositórios.
* **[SYNWAVE-SERVER](https://github.com/JuanenRac/SYNWAVE-SERVER)** - O servidor do SYNWAVE: o ponto único com que os clientes falam para a API, o estado e a orquestração.
* **[SYNWAVE-STUDIO](https://github.com/JuanenRac/SYNWAVE-STUDIO)** - A aplicação web para configurar e operar o SYNWAVE a partir de um computador.
* **[SYNWAVE-HMI](https://github.com/JuanenRac/SYNWAVE-HMI)** - A consola local do equipamento, num ecrã tátil ESP32-P4.
* **SYNWAVE-ANDROID** (este repositório) - A aplicação Android para supervisionar e controlar o SYNWAVE a partir de um telemóvel ou tablet.
* **[SYNWAVE-IOS](https://github.com/JuanenRac/SYNWAVE-IOS)** - A aplicação para iPhone para supervisionar e controlar o SYNWAVE, uma adaptação da versão Android.
* **[SYNWAVE-WATCH-ANDROID](https://github.com/JuanenRac/SYNWAVE-WATCH-ANDROID)** - A aplicação Wear OS para alertas e um resumo breve do estado no pulso.
* **[SYNWAVE-MEDIA](https://github.com/JuanenRac/SYNWAVE-MEDIA)** - Ingestão de média: fontes, buffers, reamostragem e metadados antes da codificação.
* **[SYNWAVE-ENCODER](https://github.com/JuanenRac/SYNWAVE-ENCODER)** - Os motores de codificação do SYNWAVE, desenvolvidos pelo projeto.
* **[SYNWAVE-MUX](https://github.com/JuanenRac/SYNWAVE-MUX)** - Multiplexagem conforme a norma de difusão, para FM e DAB.
* **[SYNWAVE-BROADCAST](https://github.com/JuanenRac/SYNWAVE-BROADCAST)** - Planeamento e coordenação dos serviços no ar: perfis, continuidade e comutação em falha.
* **[SYNWAVE-CONTROL](https://github.com/JuanenRac/SYNWAVE-CONTROL)** - A fronteira entre os serviços e o hardware: abstração, controladores e supervisão.
* **[SYNWAVE-FPGA](https://github.com/JuanenRac/SYNWAVE-FPGA)** - O desenho da FPGA: a parte de tempo real do caminho do sinal e as suas proteções em hardware.
* **[SYNWAVE-RF](https://github.com/JuanenRac/SYNWAVE-RF)** - Controlo de RF: perfis, permissão para emitir, dados de calibração e telemetria.
* **[SYNWAVE-RF-ANALYZER](https://github.com/JuanenRac/SYNWAVE-RF-ANALYZER)** - Aquisição e medição sobre uma amostra acoplada do sinal de saída.
* **[SYNWAVE-HARDWARE](https://github.com/JuanenRac/SYNWAVE-HARDWARE)** - Os ficheiros de desenho da placa de suporte: conversores, relógios, RF de baixo nível e encravamento.
* **[SYNWAVE-PA](https://github.com/JuanenRac/SYNWAVE-PA)** - O desenho de andares de potência FM e DAB separados, com filtros e arrefecimento.
* **[SYNWAVE-POWER](https://github.com/JuanenRac/SYNWAVE-POWER)** - O desenho das fontes, da distribuição em corrente contínua, das proteções e da ordem de arranque.
* **[SYNWAVE-FIRMWARE](https://github.com/JuanenRac/SYNWAVE-FIRMWARE)** - O firmware dos controladores dos módulos: andares de potência, fontes e supervisor auxiliar.
* **[SYNWAVE-OS](https://github.com/JuanenRac/SYNWAVE-OS)** - A imagem Linux do módulo de computação, com serviços, atualização e recuperação.
* **[SYNWAVE-INFRA](https://github.com/JuanenRac/SYNWAVE-INFRA)** - Entrega: empacotamento, assinatura, listas de componentes, instalação e reversão.
* **[SYNWAVE-TOOLS](https://github.com/JuanenRac/SYNWAVE-TOOLS)** - Ferramentas de desenvolvimento: validadores, diagnóstico, análise de registos e apoios de laboratório.
* **[SYNWAVE-TEST](https://github.com/JuanenRac/SYNWAVE-TEST)** - Simuladores, vetores de conformidade e bancadas de ensaio para todo o ecossistema.
* **[SYNWAVE-SDK](https://github.com/JuanenRac/SYNWAVE-SDK)** - Bibliotecas cliente para programas que usam a API pública do SYNWAVE.
* **[SYNWAVE-UPDATER](https://github.com/JuanenRac/SYNWAVE-UPDATER)** - Encontra, instala e atualiza os repositórios SYNWAVE num computador, um projeto de cada vez, na linha de comandos ou numa janela em oito idiomas.

## 👤 Autor

**JuanenRac (Electro Hobby 3D)** · electrohobby3d@gmail.com

## 📄 Licença

Consulte [LICENSE](LICENSE) (GPL-3.0-or-later).
