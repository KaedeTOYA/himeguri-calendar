# ひめぐりカレンダー

日々のルーティンを、連続カレンダーでかんたんにチェックするための Android アプリです。

- 日曜始まりの連続カレンダー（月の切れ目なく上下にスクロール）
- 開くと今週が中央に来て、今日がハイライトされる
- 日をタップして、下のパネルからタグを付け外し
- タグごとに色・表示/非表示・並び順を設定
- 定期予定：曜日指定か「◯日ごと」で自動で付く（変更は「今日から」適用、過去はそのまま。◯日ごとは今日が1回目）
- 月ごとに季節の色が付き、12か月で色相環を一周
- ホーム画面ウィジェット（今週を1行で表示）
- データの書き出し・読み込み（スマホ内や Google ドライブなど、保存先は自由）

データは端末内にだけ保存されます。インターネット権限は持っていません。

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

## ライセンス

[MIT License](LICENSE)
