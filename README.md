# ひめぐりカレンダー

日々のルーティンを、連続カレンダーでかんたんにチェックするための Android アプリです。

- 日曜始まりの連続カレンダー（月の切れ目なく上下にスクロール）
- 開くと今週が中央に来て、今日がハイライトされる
- 日をタップして、下のパネルからタグを付け外し
- タグごとに色・表示/非表示・並び順を設定
- 定期予定：曜日指定か「◯日ごと」で自動で付く（変更は「今日から」適用、過去はそのまま。◯日ごとは今日が1回目）
- 月ごとに季節の色が付き、12か月で色相環を一周
- ホーム画面ウィジェット（今週を1行で表示）
- Wear OS（Pixel Watch など）：今日のタグの確認と付け外し（アプリ）、今日のタグの表示と付け外し（タイル）
- データの書き出し・読み込み（スマホ内や Google ドライブなど、保存先は自由）

データは端末内にだけ保存されます。インターネット権限は持っていません。
ウォッチ版を使う場合は、ペアリングした自分のウォッチとだけ Google Play 開発者サービス経由でデータをやりとりします。

## 動作環境

Android 8.0（API 26）以上

## ビルド

必要なもの：JDK 17、Android SDK（compileSdk 35）

```sh
# 開発用ビルド
./gradlew assembleDebug
# → app/build/outputs/apk/debug/himeguri-<version>-debug.apk

# 単体テスト
./gradlew testDebugUnitTest
```

`run.sh` はエミュレータ（または USB 接続した実機）にリリース版を入れて起動します。
署名鍵がない環境では `./gradlew installDebug` を使ってください。

## リリース版の署名

リリース版は `signing/` にある鍵で署名します。このフォルダは Git に含めません。

```
signing/
├── himeguri-release.jks
└── keystore.properties
```

`keystore.properties` の形式：

```properties
storeFile=himeguri-release.jks
storePassword=...
keyAlias=himeguri
keyPassword=...
```

鍵がない場合、リリース版は署名なしでビルドされます（インストールはできません）。

## 新しい版を配るとき

1. `app/build.gradle.kts` の `versionCode` を 1 つ上げ、`versionName` も上げる
2. `./gradlew assembleRelease`
3. `app/build/outputs/apk/release/himeguri-<version>-release.apk` を配る

同じ鍵で署名していれば、上書きインストールでデータは引き継がれます。

## ウォッチ版（Wear OS）

`wear` モジュールがウォッチ用アプリです。スマホ版と同じ applicationId・同じ鍵で署名しないと同期できません。

```sh
./gradlew :wear:assembleRelease
# → wear/build/outputs/apk/release/himeguri-wear-<version>-release.apk
```

ウォッチへのインストール（Pixel Watch の例）：

1. ウォッチの「設定 → システム → 情報 → バージョン」で「ビルド番号」を7回タップして開発者向けオプションを出す
2. 「設定 → 開発者向けオプション」で「ADB デバッグ」と「ワイヤレス デバッグ」をオンにする
3. ワイヤレス デバッグの「新しいデバイスとペア設定」に出る IP・ポート・コードで `adb pair <IP>:<ポート>` → コード入力
4. ワイヤレス デバッグ画面の IP・ポートで `adb connect <IP>:<ポート>`
5. `adb -s <IP>:<ポート> install himeguri-wear-<version>-release.apk`

スマホ側でアプリを一度開くと、ウォッチにデータが届きます。
タイルは、ウォッチのタイル一覧の最後にある「＋」から「ひめぐり 今日」を追加します。

`adb` が見つからない場合は、フルパス（Homebrew なら `/opt/homebrew/share/android-commandlinetools/platform-tools/adb`）で実行するか、そのフォルダを PATH に追加してください。

インストールが終わったら：

1. `adb disconnect` で Mac 側の接続を切る
2. ウォッチの「設定 → 開発者向けオプション」で「ワイヤレス デバッグ」をオフにする（「ADB デバッグ」もオフでよい）

ワイヤレス デバッグをオンのままにすると電池を余分に使い、同じネットワークからの接続の窓口も開いたままになります。

次に入れ直すときは、ペア設定はウォッチが覚えているので手順 3 は不要です。ワイヤレス デバッグをオンにし、その画面に出る IP・ポート（オンにするたびに変わる）で手順 4・5 を行います。

## ライセンス

[MIT License](LICENSE)
