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
  <b>简体中文</b> |
  <a href="README_por.md">Português</a>
</p>

**用手机或平板监控和控制 SYNWAVE 的 Android 应用。**

<p align="center">
  <img src="https://img.shields.io/badge/License-GPL%203.0--or--later-D90429.svg" alt="GPL-3.0-or-later">
  <img src="https://img.shields.io/badge/Language-Kotlin-5E656E.svg" alt="Language: Kotlin">
  <img src="https://img.shields.io/badge/Version-0.0.5-D90429.svg" alt="Version: 0.0.5">
  <img src="https://img.shields.io/badge/Maturity-scaffolding-0B0B0D.svg" alt="Maturity: scaffolding">
</p>

---

**真实状态:** 本仓库处于初期阶段。仅实现了下列内容，也未在任何 SYNWAVE 实体硬件上运行过。

---

## 📋 概览

| | |
|---|---|
| 版本 | `0.0.5` |
| 成熟度 | 初期阶段 |
| 技术栈 | Kotlin, Jetpack Compose |
| 目标环境 | Android 手机和平板 |
| 许可证 | GPL-3.0-or-later |
| 测试 | 147 (`gradle test`) |

## 📡 项目简介

用手机或平板监控和控制 SYNWAVE 的 Android 应用。

SYNWAVE 是一个数字 FM（87-108 MHz）与 DAB（174-230 MHz）发射机/激励器项目，提供用于外部功放的低电平射频输出。以上为设计目标，并非实测数据。

## 🧩 架构

<p align="center">
  <img src="images/architecture.svg" alt="架构" width="100%">
</p>

它是 SYNWAVE-SERVER 的客户端，不访问硬件总线。无连接时绝不缓存关键指令。

## 🔧 当前内容

通过设备网络和壁挂屏 Wi-Fi 设置服务器地址；使用 HTTPS，仅对私有网络地址允许明文 HTTP，并提示内容未加密。用用户名、密码和一次性验证码（或只读访问令牌）登录，可保存多个服务器。提供状态、节目、告警、设置和服务器程序页面；可用操作由角色决定，每条命令都需确认，包括请求射频静音、清除故障、手动覆盖和配置变更。只有发射页面能进入发射：先解除保护，再开始发射，这是操作员角色的两条需确认的命令，且服务器须已启用解除保护（目前仅支持模拟监控器）；这两条命令都不会自动重发，无需确认的停止按钮始终可见。管理员可处理更新和备份，会话可移交给手表。八种语言并有单元测试。尚未在手机上或对接运行中的服务器试过。已关闭的告警会显示关闭时间；应用打开时可开启新的严重告警手机通知。DAB+ 电台页面显示服务器上每个网络流电台的来源、文字、电平表和告警，页面打开时可在手机上收听其中一个；电台在 SYNWAVE-STUDIO 中添加和修改。

它还显示读数历史（含最小值、最大值和 CSV 导出）、月度报告、开播前检查、节点列表和电平表。可选的手机锁定（出厂关闭）可保护打开应用和会改变状态的命令；它绝不阻挡停止操作。还可以在手机上设置 DAB 复用的网络和电台的外部编码器，各有独立开关（出厂关闭），并需确认。“全部输出”视图在确认后开关 8 路 FM 和 4 路 DAB 输出（模拟）。

RDS 可用四种编辑配置进行编辑，输出电平时间表以星期和日期网格编辑，EDI 接收带有开关（出厂时关闭）。电平表是分段立体声表，使用服务器的快速电平流；可在局域网中查找服务器，或用其配对码文本进行设置。可在手机上选择每个电台的编码器和 DAB 语言，管理员可编辑服务器设置，还有时间同步与网络页面、电平上限、告警通道和 FM 数值。这里从手机进行的新更改出厂时一律关闭。需要提供这些接口的 SYNWAVE-SERVER。

连续性页面和录音机页面显示停电后或作为备机时的提议，以及带时间线的录音机和黑匣子记录；另有角色页面（管理员，只读），RDS 页面上还显示 RDS2 副载波计划。仅经过单元测试，未对运行中的服务器试验。

## 📸 屏幕截图

由 `tools/screenshots.py`（工作流 `Screenshots`）截取自在 Android 模拟器中运行的应用。服务器为带模拟子系统的 SYNWAVE-SERVER，前置一个为截图创建的 TLS 代理：所示内容均非来自硬件。

<p align="center">
  <img src="docs/screenshots/not-configured.png" alt="首次启动：未配置服务器" width="40%">
  <br>
  <sub>首次启动：未配置服务器</sub>
</p>

<p align="center">
  <img src="docs/screenshots/connected.png" alt="已连接服务器（模拟）" width="40%">
  <br>
  <sub>已连接服务器（模拟）</sub>
</p>

<p align="center">
  <img src="docs/screenshots/mute-request.png" alt="请求射频静音之后（模拟）" width="40%">
  <br>
  <sub>请求射频静音之后（模拟）</sub>
</p>

<p align="center">
  <img src="docs/screenshots/on-air.png" alt="“播出”页面（模拟）" width="40%">
  <br>
  <sub>“播出”页面（模拟）</sub>
</p>

<p align="center">
  <img src="docs/screenshots/alarms.png" alt="报警（模拟）" width="40%">
  <br>
  <sub>报警（模拟）</sub>
</p>

<p align="center">
  <img src="docs/screenshots/more.png" alt="“更多”页面：应用的其他页面" width="40%">
  <br>
  <sub>“更多”页面：应用的其他页面</sub>
</p>

<p align="center">
  <img src="docs/screenshots/checks.png" alt="检查：应用核实过的内容（模拟）" width="40%">
  <br>
  <sub>检查：应用核实过的内容（模拟）</sub>
</p>

<p align="center">
  <img src="docs/screenshots/sync.png" alt="同步：时间基准和时钟报警（模拟）" width="40%">
  <br>
  <sub>同步：时间基准和时钟报警（模拟）</sub>
</p>

<p align="center">
  <img src="docs/screenshots/network.png" alt="网络：发现、配对和输出（模拟）" width="40%">
  <br>
  <sub>网络：发现、配对和输出（模拟）</sub>
</p>

## 📊 项目状态

| 项目 | 状态 |
|---|---|
| 结构、测试与 CI | 🟡 |
| 功能 | 🟡 |
| 实体硬件验证 | 🔴 |

🟡 已开始，💡 计划中，🔴 未进行。

## 📂 仓库结构

```text
SYNWAVE-ANDROID/
├── .github/
│       # 工作流与模板
├── app/
│       # 应用模块
├── docs/
│       # 文档与插图来源
├── gradle/
│       # Gradle 包装器
├── images/
│       # 横幅、图标和插图
├── tools/
│       # 仓库工具与校验器
├── README.md, README_deu.md, README_fra.md, README_ita.md
│   README_jpn.md, README_por.md, README_spa.md, README_zho.md
│       # 本文档的八种语言版本
├── CODE_OF_CONDUCT.md, CONTRIBUTING.md, SECURITY.md
│   SUPPORT.md
│       # 贡献、行为准则、安全与支持
├── .gitattributes, .gitignore
│       # Git 设置
├── build.gradle.kts, gradle.properties, gradlew, gradlew.bat
│   settings.gradle.kts
│       # 构建配置
├── build-test.bat, build-test.sh, build.bat, build.sh
│   test.bat, test.sh
│       # 构建、测试和运行脚本
├── CHANGELOG.md
│       # 变更记录
├── LICENSE
│       # 许可证全文
└── synwave.project.json
        # 项目清单
```

<p align="center">
  <img src="images/repository-structure.svg" alt="仓库结构" width="100%">
</p>

## 🚀 快速开始

先校验仓库，再构建和测试。构建也会在 GitHub Actions 中运行。

```bash
python tools/synwave_ci_validate.py
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

## 🛡️ 安全

默认不发射任何信号。解除保险与配置相互独立，独立的硬件射频禁止具有最终决定权；过期或缺失的数据视为未知，绝不视为正常。在大多数国家，发射需要许可证。

## 🔗 相关仓库

**SYNWAVE** 由相互独立的仓库组成。每个仓库有自己的版本、测试和 README，完整列表如下：

* **[SYNWAVE-CORE](https://github.com/JuanenRac/SYNWAVE-CORE)** - SYNWAVE 的共享模型：其他仓库所依赖的契约和定义。
* **[SYNWAVE-DOCS](https://github.com/JuanenRac/SYNWAVE-DOCS)** - SYNWAVE 的公开文档，以及绘制品牌图形并生成所有仓库 README 的工具。
* **[SYNWAVE-SERVER](https://github.com/JuanenRac/SYNWAVE-SERVER)** - SYNWAVE 的服务器：客户端获取 API、状态和编排功能的唯一入口。
* **[SYNWAVE-STUDIO](https://github.com/JuanenRac/SYNWAVE-STUDIO)** - 用于在电脑上配置和操作 SYNWAVE 的 Web 应用。
* **[SYNWAVE-HMI](https://github.com/JuanenRac/SYNWAVE-HMI)** - 设备的本地控制台，运行在 ESP32-P4 触摸屏上。
* **SYNWAVE-ANDROID** (本仓库) - 用手机或平板监控和控制 SYNWAVE 的 Android 应用。
* **[SYNWAVE-IOS](https://github.com/JuanenRac/SYNWAVE-IOS)** - 用于监控和控制 SYNWAVE 的 iPhone 应用，移植自 Android 版。
* **[SYNWAVE-WATCH-ANDROID](https://github.com/JuanenRac/SYNWAVE-WATCH-ANDROID)** - 在手腕上查看警报和简要状态的 Wear OS 应用。
* **[SYNWAVE-MEDIA](https://github.com/JuanenRac/SYNWAVE-MEDIA)** - 媒体接入：编码之前的信号源、缓冲、重采样和元数据。
* **[SYNWAVE-ENCODER](https://github.com/JuanenRac/SYNWAVE-ENCODER)** - SYNWAVE 项目自主开发的编码引擎。
* **[SYNWAVE-MUX](https://github.com/JuanenRac/SYNWAVE-MUX)** - 按广播标准进行复用，面向 FM 和 DAB。
* **[SYNWAVE-BROADCAST](https://github.com/JuanenRac/SYNWAVE-BROADCAST)** - 播出业务的排期与协调：配置档、连续性和故障切换。
* **[SYNWAVE-CONTROL](https://github.com/JuanenRac/SYNWAVE-CONTROL)** - 服务与硬件之间的边界：抽象层、驱动和监督。
* **[SYNWAVE-FPGA](https://github.com/JuanenRac/SYNWAVE-FPGA)** - FPGA 设计：信号通路的实时部分及其硬件保护。
* **[SYNWAVE-RF](https://github.com/JuanenRac/SYNWAVE-RF)** - 射频控制：配置档、发射许可、校准数据和遥测。
* **[SYNWAVE-RF-ANALYZER](https://github.com/JuanenRac/SYNWAVE-RF-ANALYZER)** - 对从输出信号耦合出的采样进行采集和测量。
* **[SYNWAVE-HARDWARE](https://github.com/JuanenRac/SYNWAVE-HARDWARE)** - 载板设计文件：转换器、时钟、低电平射频和联锁。
* **[SYNWAVE-PA](https://github.com/JuanenRac/SYNWAVE-PA)** - FM 与 DAB 独立功放级及其滤波和散热的设计。
* **[SYNWAVE-POWER](https://github.com/JuanenRac/SYNWAVE-POWER)** - 电源、直流配电、保护和上电时序的设计。
* **[SYNWAVE-FIRMWARE](https://github.com/JuanenRac/SYNWAVE-FIRMWARE)** - 模块内控制器的固件：功放模块、电源和辅助监督器。
* **[SYNWAVE-OS](https://github.com/JuanenRac/SYNWAVE-OS)** - 计算模块的 Linux 镜像，包含服务、更新和恢复功能。
* **[SYNWAVE-INFRA](https://github.com/JuanenRac/SYNWAVE-INFRA)** - 交付：打包、签名、组件清单、部署和回滚。
* **[SYNWAVE-TOOLS](https://github.com/JuanenRac/SYNWAVE-TOOLS)** - 开发工具：校验器、诊断、日志分析和实验室辅助工具。
* **[SYNWAVE-TEST](https://github.com/JuanenRac/SYNWAVE-TEST)** - 面向整个生态系统的模拟器、一致性向量和测试台。
* **[SYNWAVE-SDK](https://github.com/JuanenRac/SYNWAVE-SDK)** - 供调用 SYNWAVE 公共 API 的程序使用的客户端库。
* **[SYNWAVE-UPDATER](https://github.com/JuanenRac/SYNWAVE-UPDATER)** - 在计算机上逐个查找、安装和更新 SYNWAVE 仓库，可使用命令行或支持八种语言的窗口。

## 👤 作者

**JuanenRac (Electro Hobby 3D)** · electrohobby3d@gmail.com

## 📄 许可证

参见 [LICENSE](LICENSE) (GPL-3.0-or-later).
