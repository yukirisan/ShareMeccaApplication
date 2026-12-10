# 確認結果

実施日：2026-12-09（日本時間）

## 自動確認

Java 21でアプリ本体とテストをコンパイルしました。
Mavenテスト結果：**8件実行、失敗0、エラー0、スキップ0（BUILD SUCCESS）**。
テストは一時PostgreSQLと実際に起動したSpring Bootサーバーを使っています。

| テスト | 内容 |
| --- | --- |
| suppliedSchemaTablesAndRepeatableSchema | 作成テーブルが添付SQLの9個のみであること、schemaの再実行 |
| sharedCoordinatesAndOwnership | 同じ座標の再利用、キーワード検索、本人の編集、他人の編集・削除拒否 |
| listAssociationAndDeleteRules | 重複選択の排除、リスト所属の追加・除去、他人のリスト操作拒否、削除後の聖地・場所の保持 |
| validationAndPhotoScope | 不正座標・不正URLの拒否、登録失敗時のロールバック、写真IDの検証と写真削除 |
| httpFormsAndTemplates | 新規登録、ログイン、CSRF、主要13画面の200応答、編集POST、未ログインの編集画面へのアクセス拒否、地図JSON API |
| httpMultipartPhotosAndListSave | HTTP経由のPNGアップロード、写真表示、リスト作成・編集・削除、聖地削除後の写真ファイル削除、共有座標の保持 |

| suppliedSchemaFeaturesAndRequiredListComment | トップ掲載順・削除連動、管理対象ユーザー行、リスト概要必須、使用中の場所の削除拒否 |
| photoCoverComesFromOrderedPhotoRows | 写真テーブルの表示順から代表画像を取得、先頭写真削除後の切替、updated_at、data.sql再実行 |

使用する4つのJavaScriptファイルもNodeの構文チェックを通過しています。

## 確認の限界

- ユーザーのWindows・PostgreSQL実環境では実行していません。
- ブラウザによる見た目の検証、Leaflet外部CDN・地図タイルへの通信、端末別の地図操作は自動確認に含みません。
- テストはHTTP応答とサーバーでのHTML生成を検証しており、実ブラウザのクリック操作テストではありません。
- 旧DBからのデータ移行は実施していません。

## 手動で確認する流れ

1. READMEの手順で新しいDBを指定し、起動する。
2. 新規登録・ログインする。
3. 聖地登録で名前・説明を入力し、地図クリックまたは座標入力で場所を追加する。
4. 写真を選択して保存し、詳細の本文・写真・複数地点を確認する。
5. 編集で本文・場所・写真を変更する。
6. リストを作成し、複数の聖地を選んで保存する。
7. リストの編集で聖地を除去し、聖地本体が残ることを確認する。
8. リストを削除し、聖地本体が残ることを確認する。
9. 聖地を削除し、リストからその聖地が外れることを確認する。
10. 別ユーザーで他人の編集URLにアクセスし、403になることを確認する。
