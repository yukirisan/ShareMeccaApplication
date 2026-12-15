# ShareMecca：聖地・リスト版

添付された最新版 schema(7).sql に合わせた版です。SQLは添付内容をそのまま同梱しています。

## 起動

Java 21とPostgreSQLを用意します。**元のプロジェクトと別フォルダー・別DBで確認してください。**
旧DBを消したり、旧テーブルを自動変換したりする処理はありません。

1. pgAdminなどで空のDB `ShareMeccaSql` を作成します。
2. DB接続を環境変数で設定します。
3. プロジェクト直下でMaven Wrapperを実行します。

Windows PowerShellの例：

```powershell
$env:DB_URL = 'jdbc:postgresql://localhost:5432/ShareMeccaSql'
$env:DB_USER = 'postgres'
$env:DB_PASSWORD = '自分のDBパスワード'
.\mvnw.cmd spring-boot:run
```

ブラウザで `http://localhost:8080/` を開き、新規登録してください。
DBパスワードは同梱していません。`application.properties` に書く場合も、共有時に除去してください。
`schema.sql` → `data.sql` の順で起動時に実行します。区切り文字は `@@` です。
新しい構成には必須設定行がないため、`data.sql` はデータを変更しない `SELECT 1` だけです。

## テーブル（最新版SQLの9つ）

| テーブル | 内容 |
| --- | --- |
| users | ユーザー名・BCryptパスワード |
| locations | 共有の緯度・経度。同一座標は1件 |
| sacred_places | 投稿者・名前（title）・説明（comment）・関連URL |
| sacred_place_locations | 聖地と複数の場所。場所ID順に表示 |
| sacred_place_photos | 聖地の複数写真と表示順 |
| lists | 作成者・タイトル・必須の概要（comment） |
| list_sacred_places | リストと複数の聖地、表示順 |

| homepage_featured_places | トップ掲載聖地と掲載順（最大5件） |
| admin_user_management | 管理対象ユーザーと表示順 |

1つの場所を複数の聖地で共有でき、1つの聖地を複数リストへ登録できます。
聖地には少なくとも1か所、最大50か所の場所を指定します。写真は最大5枚、1枚5MBのPNG/JPEGです。
リストのタイトル・概要は必須です。所属聖地は0件でも保存でき、最大500件の聖地を選択できます。
位置情報の保存時は小数点以下7桁に揃えます。

## 初期管理者の設定

この版は空のDBから使用を開始します。作成済みのテーブルがある場合は、空のDBを新規作成して `DB_URL` を切り替えてください。

管理者を作る場合は、起動に使うPowerShellで以下を実行します。ユーザー名は1～50文字、パスワードは半角英数字8～72文字です。

```powershell
$env:SHAREMECCA_ADMIN_NAME = Read-Host '管理者ユーザー名'
$adminPassword = Read-Host '管理者パスワード' -AsSecureString
$env:SHAREMECCA_ADMIN_PASSWORD = [System.Net.NetworkCredential]::new('', $adminPassword).Password
try {
    .\mvnw.cmd spring-boot:run
} finally {
    Remove-Item Env:SHAREMECCA_ADMIN_NAME, Env:SHAREMECCA_ADMIN_PASSWORD
    Remove-Variable adminPassword
}
```

環境変数を両方とも設定せずに起動すると、通常機能を使えます。作成済みの管理者はDBに保存されます。同じ名前を再指定してもパスワードは上書きされません。片方だけの設定や一般ユーザーとの名前の重複は起動時のエラーになります。

## 主な画面

| URL | 機能 |
| --- | --- |
| / | トップ掲載聖地（未設定時は新しい聖地）とキーワード検索 |
| /register /login /logout | 新規登録・ログイン・ログアウト |
| /account | ユーザー名・パスワード変更 |
| /mypage | 自分の聖地とリスト |
| /search?q=キーワード | 聖地の名前・説明の検索 |
| /japanMap | 全聖地の位置情報を地図で表示 |
| /sacred-places/new | マップやリストと独立した聖地の登録 |
| /sacred-places/{id} | 聖地詳細、複数写真、複数の場所 |
| /sacred-places/{id}/edit | 本人による編集・写真の追加と削除・聖地削除 |
| /lists | 自分の聖地リスト一覧 |
| /lists/new | 新規リスト作成 |
| /lists/{id} | リストと所属聖地の表示 |
| /lists/{id}/edit | 本人による概要・所属聖地の編集とリスト削除 |

JavaScriptは地図操作と座標欄の追加・除去が中心です。
DBへの登録・検索・検証・本人確認はJavaで処理します。
聖地登録はフォーム全体を一度送信するので、途中の場所登録による写真選択の消失を避けています。
エラーで画面が再表示された場合は、新しい写真を再選択してください。

## 都道府県で聖地を探す

聖地検索で都道府県を選ぶと、その都道府県内に登録地点が1つ以上ある聖地が表示されます。キーワードと併用できます。
境界データには [Natural Earth 1:10m 由来の日本地図](https://github.com/winterwang/japan-map) を使用しています。境界線や海岸の近く、一部の小さな島では判定にずれが生じる場合があります。

## 削除の動作

- 聖地を削除すると、聖地の場所関連・写真レコード・リスト内の関連行が削除されます。
- 共有の `locations` は残ります。使われている場所の直接削除は外部キーで拒否されます。
- リストを削除しても聖地や場所は残ります。
- リスト内のチェックを外したときも、その関連行だけを削除します。
- 写真の実ファイルはDBコミット成功後に削除します。ファイル削除失敗はログに記録します。

## 元の構成との違い

`pilgrimage_maps` は `lists`、`map_sacred_places` は `list_sacred_places` に役割を整理しました。
旧管理画面、承認、人気検索ワード集計、お気に入り、行きたいリスト、
独立したマップ作成スポット・説明テーブルは実行処理から外しています。
トップ掲載は homepage_featured_places の設定を反映します。掲載設定・admin_user_management の管理画面は含みません。
新規の聖地とリストは共有の内容として、未ログインでも検索・詳細表示できます。
リスト一覧はログイン本人のものです。内容変更・削除はGET/POSTとも本人だけが行えます。
公開/非公開・承認状態は今回の構成メモにないため設けていません。

元のログイン・新規登録・アカウント変更・写真の形式検証を利用し、
共通ヘッダーと各画面のリンクを新しいルートへ統一しました。
旧URLのうち主要な詳細・登録・一覧URLには転送処理を用意しています。
旧マップIDを新リストIDに自動変換する処理ではありません。

## 既存データ

これは新規DB用のプロジェクトです。旧DBのマップ、承認状態、説明、写真、聖地、
お気に入りなどを自動移行しません。旧DBは残してください。
既存データを引き継ぐ場合は、移行対象のDB構造とデータを確認したうえで、別途移行を行います。
旧schemaにこのschemaを上書きして再起動するだけでは、既存テーブルは新構成になりません。

## テスト

```powershell
.\mvnw.cmd test
```

統合テストは組み込みPostgreSQLを一時起動します。設定した既存DBは使用しません。
初回はMavenとPostgreSQLテスト用バイナリのダウンロードが必要です。
Linuxでは一般ユーザーで実行してください（PostgreSQLはroot起動できません）。
テスト結果は `VALIDATION.md` を参照してください。

## 写真の保存

新しくアップロードした写真は、既定で起動ディレクトリの `data/photos` に保存されます。配布先で保存ディレクトリを固定する場合は、起動前に環境変数 `SHAREMECCA_PHOTO_DIR` に書き込み可能な専用ディレクトリの絶対パスを設定してください。たとえば PowerShell では `$env:SHAREMECCA_PHOTO_DIR = 'C:/ShareMeccaData/photos'` と設定できます。

従来の `src/main/resources/static/images` に置かれた写真も、開発環境では既存のURLで表示できます。旧写真を別の環境に引き継ぐときは、ファイル名を変えずに新しい保存ディレクトリにコピーしてください。

写真URLは sacred_place_photos のみに保存し、表示順が先頭の写真を一覧の代表画像として取得します。
sacred_places に photo_url はありません。場所関連にも display_order はありません。
