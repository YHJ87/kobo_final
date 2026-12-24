# Kobo — 日韓デジタル作品マーケット

[한국어](README.md) | **日本語**

キャラクター・背景・衣装などのデジタル作品を売り買いできるマーケットです。
韓国のユーザーは **Toss Payments(ウォン)**、日本のユーザーは **Stripe(円)** で決済し、売上は手数料10%を引いたうえでクリエイターに精算されます。

- 開発: ユヒョンジ (個人開発、2026.12.01〜12.18 / その後コードレビューを反映)
- デモ動画: [YouTube 再生リスト (全9本)](https://www.youtube.com/playlist?list=PLcXRn7KqmVDI)

## 主な実装

| テーマ | 内容 | コード |
|---|---|---|
| 金額の再検証 | ブラウザから送られた金額は信用せず、DBの価格で計算し直してPGの承認金額と比べる | `OrderService`, `StripePaymentGateway` |
| 二重処理の防止 | ポイントチャージは注文番号(`merchant_uid`)の UNIQUE + 処理前の照会 + `DuplicateKeyException` の処理で、同じ決済を一度だけ反映 | `PointChargeService` |
| キャンセル・返金の順序 | 注文行のロック(`SELECT … FOR UPDATE`) → 条件付きUPDATE(0件なら中断) → 精算の回収・ポイントの復元 → **PGキャンセルは最後**。PGが失敗するとDB処理はすべてロールバック | `OrderService.cancelOrder`, `RefundService` |
| 同時リクエスト | 残高の差し引きは `WHERE balance >= ?` 付きの UPDATE 1文。結果が0件なら例外 | `OrderMapper.deductMemberPoint`, `PayoutMapper.holdBalance` |
| 自動キャンセル | PG承認後に注文の保存が失敗したら、決済を自動でキャンセル | `OrderService.cancelAfterFailure` |
| PG連携 | `PaymentGateway` インターフェース + `PaymentGateways` が `getProviderCode()` でPGを選ぶ。返金のコードは決済会社を意識しなくてよい | `payment/` |

## 技術スタック

Java 21 · Spring Boot 4.0 · Spring Security · MyBatis · MySQL 8 · Thymeleaf · Gradle
決済: Toss Payments SDK v2 + 承認API、Stripe Checkout Session

## 実行方法

**必要なもの**: JDK 21、MySQL 8、Toss Payments・Stripe の**テスト用キー**

1. DBを作成
   ```sql
   CREATE DATABASE kobo_db DEFAULT CHARACTER SET utf8mb4;
   ```
2. テーブルを作成: `db/schema.sql` を実行 (19テーブル)
3. (任意) デモ用データ: `db/dummy_data.sql` を実行
   - **既存のデータをすべて削除**してから入れ直します。全アカウントのパスワードは `kobo1234!`
   - 管理者 `admin@kobo.test`、クリエイター `momo@kobo.test`、購入者 `sakura@kobo.test` など
4. 設定ファイル: `src/main/resources/application-example.properties` を同じフォルダに `application-local.properties` としてコピーし、DBアカウントとテスト用キーを入力します。(このファイルは `.gitignore` に入っているので Git には上がりません)
   - 環境変数でも設定できます: `DB_USERNAME`, `DB_PASSWORD`, `TOSS_CLIENT_KEY`, `TOSS_SECRET_KEY`, `STRIPE_SECRET_KEY`, `UPLOAD_DIR`
5. 起動
   ```bash
   ./gradlew bootRun
   ```
   http://localhost:8081 で確認

## テスト

```bash
./gradlew test
```

JUnit 5 + Mockito による単体テストです。(`KoboApplicationTests` は実際のDB接続が必要です)

| 対象 | 確認していること |
|---|---|
| `RefundServiceTest` | PGごとのキャンセル呼び出し、PGキャンセルが最後か、精算の回収、二重返金の防止 |
| `OrderServiceTest` | ポイントの差し引きが承認より先か、差し引きが0件なら中断、購入者キャンセルの順序、保存失敗時の自動キャンセル |
| `PayoutServiceTest` | 残高の確保、最低金額、差し戻し時の復元、二重処理の防止 |
| `PaymentGatewaysTest` | 取引キーによるPGの選択 |
| `ReportServiceTest` · `CreatorStatsServiceTest` · `ChargePolicyTest` | 通報の処理、販売統計、チャージの還元率 |

まだないもの: ポイントチャージ(`PointChargeService`)、コントローラー・セキュリティ設定の結合テスト

## フォルダ構成

```
src/main/java/com/kobo/kobo
├── controller/   リクエスト処理 (20)
├── service/      ビジネスロジック・トランザクション (26)
├── mapper/       MyBatis マッパーインターフェース (19)
├── dto/          データ受け渡し用オブジェクト (43)
├── payment/      PG連携 (PaymentGateway, Toss, Stripe)
├── config/ · security/   Spring Security、インターセプター
└── exception/
src/main/resources
├── mapper/       MyBatis XML (19)
└── templates/    Thymeleaf の画面
db/               schema.sql, dummy_data.sql
```

## DBスキーマ

全19テーブルです。お金が動く中心のテーブルは `member`(ポイント・精算残高)、`orders`、`order_item`、`settlement`、`payout_request`、`point_charge` です。
定義の全体は `db/schema.sql`、説明と ERD はポートフォリオの設計書にあります。

> `orders.imp_uid` は最初の設計時に付けた名前がそのまま残っている列です。現在は Toss の `paymentKey` と Stripe の `pi_…` を保存しています。

## 把握している課題

- 決済の確定は成功URLへのリダイレクトを基準にしています。決済直後にブラウザを閉じた場合に備えて、Webhook の受信が必要です。
- 為替レートは固定値(10ウォン = 1円、最低50円)です。
- 一部のテーブルに FK 制約がなく、文字の照合順序(collation)が混在しています。

## AIの活用

このプロジェクトは Claude(AI)を活用して作りました。どこまでをAIに任せ、何を自分で判断したかを書いておきます。

### AIに任せた部分

- ポートフォリオサイトと設計書4種(要件定義・システム・DB・ERD)のHTML作成
- DDLの整理、デモ用のダミーデータとダミー画像の作成
- コードコメントの文章の整理
- コードレビューで出た修正の実装補助: 購入者キャンセルの順序(PGキャンセルを最後に)、ポイント差し引き結果の確認、`PaymentGateways`、CSRF の有効化、テストの追加

### 自分で判断した部分

<!-- ✍️ ご自身で書いてください。下の質問を参考に、実際に自分で決めた・解決したことだけを残し、このコメントは消してください。
  - なぜ国ごとにPGを分けたのか (Toss / Stripe)
  - 手数料10%、最低出金1万ウォン、「初回ダウンロード = 購入確定」といったルールを、どう決めたのか
  - Toss の windowTarget エラーのように、自分で原因を突き止めた問題
  - AIが出したコードをそのまま使わずに直した部分、レビューで指摘されたことを理解して確かめた方法
-->
