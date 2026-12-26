# 旅じたく Web版（iPhone対応 PWA）

Android版「旅じたく」と同じ Firebase Firestore データベースにリアルタイム同期する、iPhone Safari 対応の Web アプリ（PWA）一式です。ビルド不要でそのまま公開できます。

## 方法A：GitHub Pages で公開する（PC・コマンド不要・おすすめ）

1. AI Studio の **GitHub 連携** からこのプロジェクトを GitHub リポジトリへ同期します。
2. GitHub のリポジトリ画面で **Settings → Pages → Build and deployment → Source** を **「GitHub Actions」** に変更します。
3. Actions タブの **Deploy Tabijitaku Web (iPhone PWA) to GitHub Pages** が完了すると、`https://<ユーザー名>.github.io/<リポジトリ名>/` で公開されます。

## 方法B：Firebase Hosting で公開する（PC / CLI 向け）

```bash
firebase deploy --only hosting --project gen-lang-client-0967786542
```

公開後、`https://gen-lang-client-0967786542.web.app` で開けます。

## 初回接続設定（コード編集不要・ブラウザ上で完結）

1. Firebase Console（プロジェクト `gen-lang-client-0967786542`）で **プロジェクトの設定 → マイアプリ → ウェブアプリを追加（`</>`）** を実行します。
2. 公開された URL をスマホ／PC のブラウザで開き、初回セットアップ画面へ Firebase の設定コードをそのまま貼り付けて **「設定を保存してログイン画面へ」** を押します。
3. Firebase Console の **Authentication → 設定 → 承認済みドメイン** に公開先ドメイン（例：`<ユーザー名>.github.io` または `gen-lang-client-0967786542.web.app`）を追加します。
4. ログイン後、画面右上の **「🔗 同行者リンク」** ボタンでリンクをコピーして LINE 等で送ると、同行者の iPhone では初期設定なしでそのまま Google ログイン → リアルタイム同期に参加できます。
