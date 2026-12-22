# ADR-0004: 技術スタック

- 状態: 承認（2026-12-22）
- 日付: 2026-12-22
- 決定者: 本人

## 背景（Context）
本プロジェクトは日本の SI・Web 開発職への応募用ポートフォリオであり（ADR-0001）、2027-01-03 までに 1 人で MVP を作る。技術スタックは、(1) 職務経歴書の経験とつながり、(2) 日本の現場で広く使われ、(3) 1 人で 2 週間以内に実装できるものとする。

## 決定（Decision）
| 領域 | 選定 | 理由 | 検討した代替案と除外理由 |
|---|---|---|---|
| 言語 | Java 21 | 経験とつながり、すでに現場に定着した LTS のため面接で説明しやすい。Boot 4.2 の対応範囲内 | Java 25（最新 LTS）：Boot 4.2 で使えるが、今回どうしても必要な機能がない。Java 17：21 より古い LTS。Kotlin：学習コスト |
| フレームワーク | Spring Boot 4.2 | 新規開発のため、サポート期間の長い最新系列を選択。3.5 は 2026-06-30 にサポート終了 | Boot 3.5：サポート終了。Quarkus など：日本の SI での需要や経験から遠い |
| 永続化 | Spring Data JPA、Flyway | 標準的な組み合わせで、スキーマをコードで管理し `docker compose up` だけで再現できる（NFR-005）。SQL トリガーを使える（NFR-002） | MyBatis：SI では一般的だが、学習範囲を絞るため今回は JPA に統一。Liquibase：今回の規模には重い |
| DB | PostgreSQL | トランザクション DDL によりマイグレーションのミスに強い。jsonb と配列型を使用 | MySQL：日本の現場での需要は大きいが、UUID・トリガー構文の違いと DDL をロールバックできない点を考慮して除外（再検討の余地あり） |
| 認証 | Spring Security + JWT（HttpOnly Cookie） | 要件 REQ-001。Cookie 方式により、スクリプトからトークンを読めないようにする（DQ-005） | セッション方式：要件が JWT を指定。ローカルストレージ保存：XSS で漏えいする |
| フロントエンド | React + TypeScript（Vite） | UI は最小限とし、短期間で実装する。日本の Web 開発で需要が高い | Thymeleaf：サーバーレンダリングは簡単だが、SPA の経験を示しにくい。Next.js：今回の範囲には過剰 |
| テスト | JUnit 6、Mockito、Testcontainers | 実際の PostgreSQL で統合テストを行う（トリガーの検証に必須）。JUnit は Boot 4 が管理する 6 系 | H2：トリガーの動作が異なるため除外 |
| 実行環境 | Docker Compose | NFR-005 | — |
| CI | GitHub Actions | リポジトリが GitHub にある | — |

※ 日本の現場での需要に関する記述は、調査結果ではなく決定者の経験に基づく判断である。

## 結果・影響（Consequences）
- 言語とフレームワークのバージョンは `CLAUDE.md` に記録し、変更時はこの ADR を更新する。
- 2 次で AWS（ECS Fargate、RDS for PostgreSQL）へ移行する経路は、PostgreSQL の選定と整合する。
- Boot 4.2 の採用により、一部のライブラリがまだ対応していない可能性がある。問題が起きた場合は該当スライスで Issue に記録し、代替案を決める。

## 関連 ID
ADR-0001、ADR-0002、NFR-001、NFR-002、NFR-005、REQ-001

## 出典
- https://docs.spring.io/spring-boot/4.2-SNAPSHOT/system-requirements.html （Java 17 以上、26 まで対応）
- https://www.oracle.com/java/technologies/java-se-support-roadmap.html
