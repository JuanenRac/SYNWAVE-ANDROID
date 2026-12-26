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
  <b>日本語</b> |
  <a href="README_zho.md">简体中文</a> |
  <a href="README_por.md">Português</a>
</p>

**スマートフォンやタブレットから SYNWAVE を監視・操作する Android アプリです。**

<p align="center">
  <img src="https://img.shields.io/badge/License-GPL%203.0--or--later-D90429.svg" alt="GPL-3.0-or-later">
  <img src="https://img.shields.io/badge/Language-Kotlin-5E656E.svg" alt="Language: Kotlin">
  <img src="https://img.shields.io/badge/Version-0.0.6-D90429.svg" alt="Version: 0.0.6">
  <img src="https://img.shields.io/badge/Maturity-scaffolding-0B0B0D.svg" alt="Maturity: scaffolding">
</p>

---

**現状の正直な説明:** このリポジトリは初期段階です。実装されているのは以下に挙げる内容だけで、SYNWAVE の実機で動かしたものもありません。

---

## 📋 概要

| | |
|---|---|
| バージョン | `0.0.6` |
| 成熟度 | 初期段階 |
| 技術構成 | Kotlin, Jetpack Compose |
| 対象 | Android のスマートフォンとタブレット |
| ライセンス | GPL-3.0-or-later |
| テスト | 147 (`gradle test`) |

## 📡 これは何か

スマートフォンやタブレットから SYNWAVE を監視・操作する Android アプリです。

SYNWAVE は、外部増幅器向けの小信号 RF 出力を持つデジタル FM（87-108 MHz）と DAB（174-230 MHz）の送信機・励振器のプロジェクトです。数値は設計目標であり、実測値ではありません。

## 🧩 アーキテクチャ

<p align="center">
  <img src="images/architecture.svg" alt="アーキテクチャ" width="100%">
</p>

SYNWAVE-SERVER のクライアントで、ハードウェアのバスには触れません。接続がない間、重要な命令を溜め込むことはありません。

## 🔧 現時点の内容

機器ネットワークと壁面画面の Wi-Fi 経由のサーバーアドレス設定。HTTPS を使い、暗号化なしの HTTP はプライベートネットワークのアドレスに限り、暗号化されないことを警告します。ユーザー名、パスワード、ワンタイムコード（または読み取り専用のアクセストークン）でサインインし、複数のサーバーを保存できます。状態、番組、警報、設定、サーバープログラムのページがあり、表示される操作はロールで決まり、すべての命令は確認が必要です（RF ミュート要求、故障の解除、手動の上書き、設定の変更など）。送信につながるのは送信ページだけです。アーム、送信開始の順に、オペレーターの役割による2つの確認済み命令が必要で、サーバーでアームが有効な場合に限ります（現在は模擬監視装置のみ）。これらの命令が自動で再送されることはなく、確認不要の停止ボタンが常に表示されます。管理者は更新とバックアップを扱え、セッションを時計に渡せます。8 言語と単体テスト。実際の電話や稼働中のサーバーでは未試験です。終了した警報には終了時刻が表示され、アプリを開いている間は新しい重大な警報の通知を有効にできます。DAB+ 局の画面では、サーバーの各ストリーミング局の音源、テキスト、レベルメーター、警報を表示し、画面を開いている間は 1 局を端末で再生できます。局の追加と変更は SYNWAVE-STUDIO で行います。

読み取り値の履歴（最小値と最大値、CSV 書き出し付き）、月次レポート、送出前の確認、ノード一覧、レベルメーターも表示します。任意の端末ロック連携（出荷時はオフ）で、アプリの起動や何かを変更する命令を保護できます。停止は決して妨げません。スマートフォンからも DAB 多重のネットワークと局の外部エンコーダーを設定できます。それぞれにスイッチがあり（出荷時はオフ）、確認のうえで実行します。全出力の画面では、確認のうえで 8 つの FM 出力と 4 つの DAB 出力（シミュレーション）を切り替えます。

RDS は 4 つの編集プロファイルで、出力レベルの時刻表は週と日付の表で編集でき、EDI 受信にはスイッチがあります（出荷時はオフ）。レベルメーターはサーバーの高速レベル配信を使うセグメント式ステレオメーターで、サーバーはローカルネットワーク上で探すか、ペアリングコードの文字列から設定できます。各局のエンコーダーと DAB 言語をスマートフォンから選べ、管理者はサーバーの設定を編集できます。時刻同期とネットワークのページ、レベル上限、アラーム通知経路、FM の値もあります。スマートフォンから行うここで新しい変更は、すべて出荷時オフです。これらの経路を持つ SYNWAVE-SERVER が必要です。

継続ページと録音ページでは、停電後や予備機としての提案と、タイムライン付きの録音機、ブラックボックスの記録を表示します。役割ページ（管理者向け、読み取り専用）と、RDS ページの RDS2 搬送波計画もあります。単体テストのみで、稼働中のサーバーに対しては試していません。

## 📸 スクリーンショット

Android エミュレーターで実行中のアプリから `tools/screenshots.py`（ワークフロー `Screenshots`）で撮影したものです。サーバーはシミュレートされたサブシステムを持つ SYNWAVE-SERVER で、撮影用の TLS プロキシを介しています。表示内容はハードウェア由来ではありません。

<p align="center">
  <img src="docs/screenshots/not-configured.png" alt="初回起動：サーバー未設定" width="40%">
  <br>
  <sub>初回起動：サーバー未設定</sub>
</p>

<p align="center">
  <img src="docs/screenshots/connected.png" alt="サーバーに接続（シミュレーション）" width="40%">
  <br>
  <sub>サーバーに接続（シミュレーション）</sub>
</p>

<p align="center">
  <img src="docs/screenshots/mute-request.png" alt="RF ミュート要求後（シミュレーション）" width="40%">
  <br>
  <sub>RF ミュート要求後（シミュレーション）</sub>
</p>

<p align="center">
  <img src="docs/screenshots/on-air.png" alt="「オンエア」画面（シミュレーション）" width="40%">
  <br>
  <sub>「オンエア」画面（シミュレーション）</sub>
</p>

<p align="center">
  <img src="docs/screenshots/alarms.png" alt="アラーム（シミュレーション）" width="40%">
  <br>
  <sub>アラーム（シミュレーション）</sub>
</p>

<p align="center">
  <img src="docs/screenshots/more.png" alt="「その他」画面：アプリの残りのページ" width="40%">
  <br>
  <sub>「その他」画面：アプリの残りのページ</sub>
</p>

<p align="center">
  <img src="docs/screenshots/checks.png" alt="確認：アプリが検証した内容（シミュレーション）" width="40%">
  <br>
  <sub>確認：アプリが検証した内容（シミュレーション）</sub>
</p>

<p align="center">
  <img src="docs/screenshots/sync.png" alt="同期：時刻基準と時計の警報（シミュレーション）" width="40%">
  <br>
  <sub>同期：時刻基準と時計の警報（シミュレーション）</sub>
</p>

<p align="center">
  <img src="docs/screenshots/network.png" alt="ネットワーク：検出、ペアリング、出力（シミュレーション）" width="40%">
  <br>
  <sub>ネットワーク：検出、ペアリング、出力（シミュレーション）</sub>
</p>

## 📊 プロジェクトの状況

| 項目 | 状態 |
|---|---|
| 構成、テスト、CI | 🟡 |
| 機能 | 🟡 |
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

**SYNWAVE** は独立したリポジトリで構成されています。それぞれに固有のバージョン、テスト、README があります。全体は次のとおりです。

* **[SYNWAVE-CORE](https://github.com/JuanenRac/SYNWAVE-CORE)** - SYNWAVE の共通モデル。他のリポジトリが土台にする契約と定義です。
* **[SYNWAVE-DOCS](https://github.com/JuanenRac/SYNWAVE-DOCS)** - SYNWAVE の公開ドキュメントと、ブランド画像と全リポジトリの README を生成するツールです。
* **[SYNWAVE-SERVER](https://github.com/JuanenRac/SYNWAVE-SERVER)** - SYNWAVE のサーバー。API、状態、オーケストレーションについてクライアントが接続する唯一の窓口です。
* **[SYNWAVE-STUDIO](https://github.com/JuanenRac/SYNWAVE-STUDIO)** - コンピューターから SYNWAVE を設定・操作する Web アプリケーションです。
* **[SYNWAVE-HMI](https://github.com/JuanenRac/SYNWAVE-HMI)** - ESP32-P4 タッチディスプレイ上の、装置のローカル操作卓です。
* **SYNWAVE-ANDROID** (このリポジトリ) - スマートフォンやタブレットから SYNWAVE を監視・操作する Android アプリです。
* **[SYNWAVE-IOS](https://github.com/JuanenRac/SYNWAVE-IOS)** - SYNWAVE を監視・操作する iPhone アプリです。Android 版を移植したものです。
* **[SYNWAVE-WATCH-ANDROID](https://github.com/JuanenRac/SYNWAVE-WATCH-ANDROID)** - 手首でアラートと簡単な状態を確認する Wear OS アプリです。
* **[SYNWAVE-MEDIA](https://github.com/JuanenRac/SYNWAVE-MEDIA)** - メディアの取り込み。符号化の前段となる入力、バッファ、リサンプリング、メタデータを担当します。
* **[SYNWAVE-ENCODER](https://github.com/JuanenRac/SYNWAVE-ENCODER)** - プロジェクトで独自開発する SYNWAVE の符号化エンジンです。
* **[SYNWAVE-MUX](https://github.com/JuanenRac/SYNWAVE-MUX)** - 放送方式ごとの多重化を担当します。対象は FM と DAB です。
* **[SYNWAVE-BROADCAST](https://github.com/JuanenRac/SYNWAVE-BROADCAST)** - 放送サービスの編成と調整。プロファイル、継続性、切り替えを扱います。
* **[SYNWAVE-CONTROL](https://github.com/JuanenRac/SYNWAVE-CONTROL)** - サービスとハードウェアの境界。抽象化、ドライバー、監視を担当します。
* **[SYNWAVE-FPGA](https://github.com/JuanenRac/SYNWAVE-FPGA)** - FPGA 設計。信号経路のリアルタイム部分とハードウェア保護を担当します。
* **[SYNWAVE-RF](https://github.com/JuanenRac/SYNWAVE-RF)** - RF 制御。プロファイル、送信許可、校正データ、テレメトリを扱います。
* **[SYNWAVE-RF-ANALYZER](https://github.com/JuanenRac/SYNWAVE-RF-ANALYZER)** - 出力信号から結合して取り出したサンプルの取得と測定を担当します。
* **[SYNWAVE-HARDWARE](https://github.com/JuanenRac/SYNWAVE-HARDWARE)** - キャリア基板の設計ファイル。変換器、クロック、小信号 RF、インターロックを含みます。
* **[SYNWAVE-PA](https://github.com/JuanenRac/SYNWAVE-PA)** - FM と DAB を分けた電力増幅段と、そのフィルター・冷却の設計です。
* **[SYNWAVE-POWER](https://github.com/JuanenRac/SYNWAVE-POWER)** - 電源、直流配電、保護、電源投入順序の設計です。
* **[SYNWAVE-FIRMWARE](https://github.com/JuanenRac/SYNWAVE-FIRMWARE)** - モジュール内のコントローラー用ファームウェアです。増幅段、電源、補助監視を対象とします。
* **[SYNWAVE-OS](https://github.com/JuanenRac/SYNWAVE-OS)** - 演算モジュール用の Linux イメージ。サービス、更新、復旧を含みます。
* **[SYNWAVE-INFRA](https://github.com/JuanenRac/SYNWAVE-INFRA)** - 配布まわり。パッケージ化、署名、構成部品一覧、展開、切り戻しを担当します。
* **[SYNWAVE-TOOLS](https://github.com/JuanenRac/SYNWAVE-TOOLS)** - 開発ツール。検証、診断、ログ解析、実験室向けの補助を提供します。
* **[SYNWAVE-TEST](https://github.com/JuanenRac/SYNWAVE-TEST)** - エコシステム全体向けのシミュレーター、適合性テストベクトル、試験ベンチです。
* **[SYNWAVE-SDK](https://github.com/JuanenRac/SYNWAVE-SDK)** - SYNWAVE の公開 API を使うプログラム向けのクライアントライブラリです。
* **[SYNWAVE-UPDATER](https://github.com/JuanenRac/SYNWAVE-UPDATER)** - コンピューター上の SYNWAVE リポジトリを、コマンドラインまたは 8 言語のウィンドウから、1 プロジェクトずつ検出・インストール・更新します。

## 👤 作者

**JuanenRac (Electro Hobby 3D)** · electrohobby3d@gmail.com

## 📄 ライセンス

詳細は [LICENSE](LICENSE) (GPL-3.0-or-later).
