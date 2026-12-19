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
  <b>日本語</b> |
  <a href="README_zho.md">简体中文</a> |
  <a href="README_por.md">Português</a>
</p>

**スマートフォンやタブレットから SYNWAVE を監視・操作する Android アプリです。**

<p align="center">
  <img src="https://img.shields.io/badge/License-GPL%203.0--or--later-D90429.svg" alt="GPL-3.0-or-later">
  <img src="https://img.shields.io/badge/Language-Kotlin-5E656E.svg" alt="Language: Kotlin">
  <img src="https://img.shields.io/badge/Version-0.0.1-D90429.svg" alt="Version: 0.0.1">
  <img src="https://img.shields.io/badge/Maturity-scaffolding-0B0B0D.svg" alt="Maturity: scaffolding">
</p>

---

**現状の正直な説明:** このリポジトリは骨組みです。以下に挙げる以上の実装はなく、SYNWAVE の実機で動かしたものもありません。

---

## 📋 概要

| | |
|---|---|
| バージョン | `0.0.1` |
| 成熟度 | 骨組み |
| 技術構成 | Kotlin, Jetpack Compose |
| 対象 | Android のスマートフォンとタブレット |
| ライセンス | GPL-3.0-or-later |

## 📡 これは何か

スマートフォンやタブレットから SYNWAVE を監視・操作する Android アプリです。

SYNWAVE は、外部増幅器向けの小信号 RF 出力を持つデジタル FM（87-108 MHz）と DAB（174-230 MHz）の送信機・励振器のプロジェクトです。数値は設計目標であり、実測値ではありません。

## 🧩 アーキテクチャ

<p align="center">
  <img src="images/architecture.svg" alt="アーキテクチャ" width="100%">
</p>

SYNWAVE-SERVER のクライアントで、ハードウェアのバスには触れません。接続がない間、重要な命令を溜め込むことはありません。

## 🔧 現時点の内容

未接続であることを 8 言語で表示する Jetpack Compose の画面と、接続状態の単体テストがあります。ビルドは GitHub Actions のみです。

## 📊 プロジェクトの状況

| 項目 | 状態 |
|---|---|
| 骨組み、テスト、CI | 🟡 |
| 機能 | 💡 |
| 実機での検証 | 🔴 |

🟡 着手済み、💡 予定、🔴 未実施。

## 📂 リポジトリ構成

```text
SYNWAVE-ANDROID/
├── .github/
│       # ワークフローとテンプレート
├── app/
│       # アプリモジュール
├── docs/
│       # ドキュメントと図の元データ
├── gradle/
│       # Gradle ラッパー
├── images/
│       # バナー、アイコン、図
├── tools/
│       # ツールと検証スクリプト
├── README.md, README_deu.md, README_fra.md, README_ita.md
│   README_jpn.md, README_por.md, README_spa.md, README_zho.md
│       # この文書の 8 言語版
├── CODE_OF_CONDUCT.md, CONTRIBUTING.md, SECURITY.md
│   SUPPORT.md
│       # 貢献、行動規範、セキュリティ、サポート
├── .gitattributes, .gitignore
│       # Git の設定
├── build.gradle.kts, gradle.properties, gradlew, gradlew.bat
│   settings.gradle.kts
│       # ビルド設定
├── build-test.bat, build-test.sh, build.bat, build.sh
│   test.bat, test.sh
│       # ビルド・テスト・実行用スクリプト
├── CHANGELOG.md
│       # 変更履歴
├── LICENSE
│       # ライセンス本文
└── synwave.project.json
        # プロジェクトマニフェスト
```

<p align="center">
  <img src="images/repository-structure.svg" alt="リポジトリ構成" width="100%">
</p>

## 🚀 はじめに

リポジトリを検査してから、ビルドとテストを行います。ビルドは GitHub Actions でも実行されます。

```bash
python tools/synwave_ci_validate.py
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

## 🛡️ 安全

既定では何も送信しません。アームは設定とは別の操作で、独立したハードウェアの RF 禁止が最終決定権を持ちます。古い値や欠けた値は不明であり、正常とは扱いません。多くの国で送信には免許が必要です。

## 🔗 関連リポジトリ

[SYNWAVE-CORE](https://github.com/JuanenRac/SYNWAVE-CORE), [SYNWAVE-DOCS](https://github.com/JuanenRac/SYNWAVE-DOCS), [SYNWAVE-SERVER](https://github.com/JuanenRac/SYNWAVE-SERVER), [SYNWAVE-STUDIO](https://github.com/JuanenRac/SYNWAVE-STUDIO), [SYNWAVE-HMI](https://github.com/JuanenRac/SYNWAVE-HMI), [SYNWAVE-WATCH-ANDROID](https://github.com/JuanenRac/SYNWAVE-WATCH-ANDROID), [SYNWAVE-MEDIA](https://github.com/JuanenRac/SYNWAVE-MEDIA), [SYNWAVE-ENCODER](https://github.com/JuanenRac/SYNWAVE-ENCODER), [SYNWAVE-MUX](https://github.com/JuanenRac/SYNWAVE-MUX), [SYNWAVE-BROADCAST](https://github.com/JuanenRac/SYNWAVE-BROADCAST), [SYNWAVE-CONTROL](https://github.com/JuanenRac/SYNWAVE-CONTROL), [SYNWAVE-FPGA](https://github.com/JuanenRac/SYNWAVE-FPGA), [SYNWAVE-RF](https://github.com/JuanenRac/SYNWAVE-RF), [SYNWAVE-RF-ANALYZER](https://github.com/JuanenRac/SYNWAVE-RF-ANALYZER), [SYNWAVE-HARDWARE](https://github.com/JuanenRac/SYNWAVE-HARDWARE), [SYNWAVE-PA](https://github.com/JuanenRac/SYNWAVE-PA), [SYNWAVE-POWER](https://github.com/JuanenRac/SYNWAVE-POWER), [SYNWAVE-FIRMWARE](https://github.com/JuanenRac/SYNWAVE-FIRMWARE), [SYNWAVE-OS](https://github.com/JuanenRac/SYNWAVE-OS), [SYNWAVE-INFRA](https://github.com/JuanenRac/SYNWAVE-INFRA), [SYNWAVE-TOOLS](https://github.com/JuanenRac/SYNWAVE-TOOLS), [SYNWAVE-TEST](https://github.com/JuanenRac/SYNWAVE-TEST), [SYNWAVE-SDK](https://github.com/JuanenRac/SYNWAVE-SDK), [SYNWAVE-UPDATER](https://github.com/JuanenRac/SYNWAVE-UPDATER)

## 📄 ライセンス

詳細は [LICENSE](LICENSE) (GPL-3.0-or-later).
