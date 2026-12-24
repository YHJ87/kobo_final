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
2. テーブルを作成: スキーマのSQLファイルはこのリポジトリに含まれていません。[データベース設計書](https://yhj87.github.io/KOBO/docs/database.html?lang=ja)のテーブル定義をもとに、先に19テーブルを作成する必要があります。
3. 設定ファイル: `src/main/resources/application-example.properties` を同じフォルダに `application-local.properties` としてコピーし、DBアカウントとテスト用キーを入力します。(このファイルは `.gitignore` に入っているので Git には上がりません)
   - 環境変数でも設定できます: `DB_USERNAME`, `DB_PASSWORD`, `TOSS_CLIENT_KEY`, `TOSS_SECRET_KEY`, `STRIPE_SECRET_KEY`, `UPLOAD_DIR`
4. 起動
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
| `PayoutServiceTest` | 残高の確保、最低金額、差し戻し時の復元、二重処理の防止 |
| `PaymentGatewaysTest` | 取引キーによるPGの選択 |
| `ReportServiceTest` · `CreatorStatsServiceTest` · `ChargePolicyTest` | 通報の処理、販売統計、チャージの還元率 |

まだないもの: 注文・購入者キャンセル(`OrderService`)とポイントチャージ(`PointChargeService`)の単体テスト、コントローラー・セキュリティ設定の結合テスト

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
```

## DBスキーマ

全19テーブルです。お金が動く中心のテーブルは `member`(ポイント・精算残高)、`orders`、`order_item`、`settlement`、`payout_request`、`point_charge` です。
定義の全体は[データベース設計書](https://yhj87.github.io/KOBO/docs/database.html?lang=ja)、テーブルの関係は [ERD](https://yhj87.github.io/KOBO/docs/erd.html?lang=ja) にあります。

> `orders.imp_uid` は最初の設計時に付けた名前がそのまま残っている列です。現在は Toss の `paymentKey` と Stripe の `pi_…` を保存しています。

## 把握している課題

- 同じ Stripe 決済の完了URLがほぼ同時に二度呼ばれると、二度目が「保存失敗」と扱われ、すでに保存された注文の決済まで自動キャンセルされる恐れがあります。
- ポイントチャージに使った Stripe 決済かどうかを区別しないため、同じ金額の作品の注文に再利用される恐れがあります。決済中に作品が販売停止になると、注文も自動キャンセルも行われません。
- 管理者返金と初回ダウンロード(購入確定)が重なると、返金されたのに販売者の精算金が回収されない恐れがあります。
- 自動キャンセルまで失敗した場合は、エラーログしか残りません。
- 注文・カート・会員登録でサーバーが返す文言は、韓国語のみです。
- 決済の確定は成功URLへのリダイレクトを基準にしています。決済直後にブラウザを閉じた場合に備えて、Webhook の受信が必要です。
- 為替レートは固定値(10ウォン = 1円、最低50円)です。
- 一部のテーブルに FK 制約がなく、文字の照合順序(collation)が混在しています。

## AIの活用

開発の過程で Claude(AI)を補助ツールとして使いました。どこまでを任せ、何を自分で判断したかを書いておきます。

### AIの助けを借りた部分

- 資料: ポートフォリオサイトと設計書4種のHTML作成、コードコメントの文章の整理
- データ: DDLの整理、デモ用のダミーデータとダミー画像の作成
- コード: コードレビューで指摘された部分の修正の実装 (購入者キャンセルの順序、ポイント差し引き結果の確認、`PaymentGateways`、CSRF の有効化、テストの追加)。処理の順番とルールを決めた過程は下に書きました。

### 自分で判断した部分

- **国ごとの決済会社の分割と精算ルール**
  - 両国で同じ決済画面にそろえるより、それぞれの国のユーザーに馴染みのある手段(ウォンは Toss Payments、円は Stripe Checkout)を使うことにしました。決済会社が違っても返金・精算のコードは同じように書けるよう、`PaymentGateway` でまとめました。
  - 手数料10%、最低出金1万ウォン、「初回ダウンロード = 購入確定」は自分で決めました。デジタルファイルは受け取った後に取り戻せないため、気が変わったことによる返金や精算のトラブルが起きにくい基準を考えました。
- **お金が動く処理の順番**
  - 管理者返金を作る中で、決済会社に送ったキャンセルは取り消せないと知り、「注文のロック(`SELECT … FOR UPDATE`) → 条件付きUPDATE → 精算の回収・ポイントの復元 → 決済キャンセルは最後」という順番を決めました。
  - 購入者キャンセルには、最初この順番を適用できていませんでした。コードレビューで指摘を受けてから同じ順番にそろえ、承認後に保存が失敗したら決済を自動キャンセルするようにしました。実装はAIの助けを借り、順番が正しいかは自分で確認しました。(この部分の単体テストはまだありません)
- **AIの回答をそのまま使わなかった所**
  - Toss の `windowTarget` エラーは、ブログやAIの回答だけでは解決できなかったため、公式ドキュメントのバージョンごとの変更点と実際のリクエストを照らし合わせて原因を突き止めました。
  - 管理者返金の順番と「0件なら中断」は `RefundServiceTest` で確認しています。`imp_uid` のような初期設計の名残や、Webhook 未実装・固定レートといった制約も、隠さずに資料に残しました。
