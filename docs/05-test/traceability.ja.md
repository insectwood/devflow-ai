# トレーサビリティ表（DevFlow AI）

- 文書 ID：traceability
- 版数：v1.15
- 状態：承認済み（2026-12-28、韓国語版で承認）
- 根拠文書：01-requirements v1.0、02-basic-design v1.10
- TC-110：2026-12-28 に本人が新しいフォルダに clone し、README だけを見て実行して合格。4 つのアカウントのログイン、要件 30 件、ダミー AI の分析を確認
- TC-106：2026-12-27 に本人が `evalTest` を 1 回実行し、成功しました。数値と限界は評価結果の文書（`05-test/eval-results/2026-12-27-analysis-v0.1-v0.2/`）を参照してください
- TC-104、TC-105：2026-12-27 に本人が目視で確認し、成功しました。確認用の環境（疑似 AI）、Chrome、1280px と 390px、PM・PMO・顧客・VIEWER。通信が切れた状態での保存も確認しました
- TC-100（live）：2026-12-26 に本人が実行し、成功しました。数値は S7 の AI 利用ログを参照してください
- TC-040、TC-070（live）：2026-12-26 に本人が実行し、成功しました。TC-040 の出力の数値は保管していません。TC-070 の数値は S5 の AI 利用ログを参照してください

## 1. 機能要件
| REQ | 状態 | DES | 実装 | TC |
|---|---|---|---|---|
| REQ-001 | 実装済み（S1） | DES-SCR-001, DES-API-001~004, DES-DB-001, DES-FLW-006, DES-SCR-011 | `auth` パッケージ、`AuthController`、`MeController`、`JwtCookieFilter`、`LoginPage`、`ProjectListPage`, `Layout` | TC-001~007, TC-012, TC-024, TC-104 |
| REQ-002 | 実装済み（S2、S3、S6）：役割の付与・削除、アクセス制御（ID のみを受け取る API を含む）、現在のステップの役割による承認権限と閲覧者の承認拒否 | DES-SCR-003, DES-API-010~012, DES-DB-003, DES-API-027~028, DES-FLW-004, DES-SCR-011 | `project` パッケージ（`MemberService`、`ProjectAccess`）、`MemberController`、`ProjectAccessInterceptor`、`MemberSection`、`DeliverableController`, `Layout` | TC-016~019, TC-021, TC-027, TC-028, TC-034, TC-078, TC-096, TC-104 |
| REQ-003 | 実装済み（S2） | DES-SCR-002~003, DES-API-006~009, DES-DB-002, DES-DB-010, DES-SCR-011 | `ProjectService`、`ProjectController`、`DeliverableService`、`ProjectListPage`、`ProjectPage`, `Layout` | TC-014~017, TC-023, TC-024, TC-104 |
| REQ-004 | 実装済み（S3、S4-2、S5：分析後は ANALYZED）。AI 実行中の拒否は実際の実行中の印で確認しました。レビュー中・承認後のロックは DB の値を変更して確認しており、実際の申請と承認でも確認しました（S6）。最終承認で APPROVED になります（S6） | DES-SCR-004（要件の部分）, DES-API-016~019, DES-DB-007, DES-FLW-001, DES-FLW-002, DES-FLW-004 | `requirement` パッケージ、`RequirementController`、`ProjectAccessInterceptor`、`RequirementPage`、`RequirementItem`、`RequirementForm` | TC-025~027, TC-029~033, TC-053, TC-057, TC-060, TC-066, TC-074, TC-079, TC-104 |
| REQ-005 | 実装済み（S5）。ダミー応答とテスト用の応答で確認しました。実際の AI では TC-070（2026-12-26 に本人が実行、成功、プロンプト v0.1）で確認しました。v0.2（S7）は TC-100（2026-12-26 に本人が実行、成功）で確認しました | DES-SCR-004, DES-API-020, DES-API-022, DES-DB-008, DES-FLW-001, DES-FLW-002 | `agent.analysis` パッケージ、分析プロンプト v0.2 と JSON スキーマ、`V6__create_analysis.sql`、`AnalysisController`、`AnalysisSection`、`AnalysisResult` | TC-057~062, TC-067~069, TC-070（live、成功）, TC-100（live、成功）, TC-103, TC-104 |
| REQ-006 | 実装済み（S3、S5）：分析の履歴、候補の採用、内容を修正すると DRAFT に戻して受入条件を削除します。レビュー中・承認後の拒否は DB の値を変更して確認しており、実際の申請と承認でも確認しました（S6） | DES-SCR-004, DES-API-021, DES-API-023, DES-DB-007, DES-DB-009, DES-FLW-002 | `agent.analysis` パッケージ、`Requirement`、`RequirementService`、`AnalysisController`、`AnalysisSection`、`CandidateGroup` | TC-029, TC-062~067, TC-079, TC-104 |
| REQ-007 | 実装済み（S6）：申請、ステップごとの承認、差戻し、職務分掌、ロック、スナップショット。基本設計書も、生成した設計書で同じ流れを確認しました（S7） | DES-SCR-006, DES-API-024, DES-API-026~028, DES-DB-010~012, DES-FLW-003~004 | `workflow` パッケージ（`Deliverable`、`ApprovalService`、`SubmissionCheck`）、`DeliverableController`、`ProjectAccess`、`V7__create_approval.sql`、`DeliverablePage`、`ApprovalActions` | TC-071~082, TC-085, TC-097, TC-101~102, TC-104~105 |
| REQ-008 | 実装済み（S7）：AI による生成と再生成（直前の設計、未対応の番号、差戻しコメント、追加指示を反映）、設計書の参照。実際の AI では TC-100（2026-12-26 に本人が実行、成功）で 1 回確認しました | DES-SCR-007, DES-API-030, DES-API-032, DES-DB-016~017, DES-FLW-005 | `agent.design` パッケージ、設計プロンプト v0.1 と JSON スキーマ、`DesignWorkflowService`、`DesignController`、`V8__create_designs.sql`、`DesignPage`、`PastDesignPage`、`DesignView` | TC-087, TC-089~090, TC-092~098, TC-100（live、成功）, TC-104 |
| REQ-009 | 実装済み（S4-2、S6、S7）：要件定義が承認されていない場合は設計生成を拒否して記録し、残りの承認ステップを API と画面に表示します | DES-SCR-003, DES-SCR-006, DES-SCR-007, DES-API-024~025, DES-API-030, DES-FLW-001, DES-FLW-004 | `agent` パッケージ（`GateViolation`、`AgentOrchestrator`）、`ApprovalQueryService`、`RouteSection`、`ApprovalProgress`、`BasicDesignAgent`、`DesignPage` | TC-048, TC-084, TC-086, TC-088, TC-104 |
| REQ-010 | 実装済み（S6）：回次ごとの申請・承認・差戻しの履歴の記録と照会 | DES-SCR-006, DES-API-029, DES-DB-012 | `ApprovalRecord`、`ApprovalQueryService`、`DeliverableController`、`ApprovalHistory` | TC-075, TC-083, TC-085, TC-097, TC-104 |
| REQ-011 | 実装済み（S4-1、S4-2、S5）：実行・試行・結果とトークン使用量の記録と照会。分析 Agent（S5）と設計 Agent（S7）の接続が完了しました | DES-SCR-009, DES-API-034~035, DES-DB-013~015, DES-FLW-001 | `llm`、`audit`、`agent` パッケージ、`AgentRunController`、`ProjectAccessInterceptor`、`AgentRunPage`、`AgentRunItem` | TC-036, TC-040（live、成功）, TC-041, TC-048, TC-053, TC-057, TC-088, TC-104 |
| REQ-012 | 実装済み（S4-1、S4-2、S5）：失敗の分類、再試行、形式と参照の検証、時間制限、実行中の印と破棄。分析 Agent（S5）と設計 Agent（S7）のスキーマと参照ルールを実装済み | DES-FLW-001, DES-DB-014~015 | `llm` パッケージ、`agent` パッケージ（`AgentOrchestrator`、`OutputValidator`、`PromptData`）、`ProjectService`（実行中の印） | TC-035~036, TC-042~044, TC-046~047, TC-049~051, TC-055~056, TC-058~059, TC-090, TC-098, TC-104 |
| REQ-013 | 実装済み（S7）：要件ごとに対応する設計項目を示すトレーサビリティ表、未対応の表示 | DES-SCR-007, DES-API-033, DES-DB-018, DES-FLW-005 | `DesignService`、`DesignController`、`DesignView` | TC-091~092, TC-099, TC-100（live、成功）, TC-104 |
| REQ-014 | 実装済み（S2）。レビュー中のロックは DB の値を変更して確認しました。実際の申請と承認でも確認しました（S6） | DES-SCR-003, DES-API-007, DES-API-013~014, DES-DB-004~006, DES-FLW-004 | `ApprovalRouteService`、`ApprovalRouteController`、`RouteSection` | TC-014, TC-020~022, TC-079, TC-084, TC-104 |

## 2. 非機能要件
| NFR | 状態 | DES | 実装 | TC | 残り |
|---|---|---|---|---|---|
| NFR-001 | 実装済み（S1、S4-1、S4-2、S5、S8-2） | DES-FLW-006, DES-DB-001 | BCrypt、環境変数で管理する鍵、入力値をログに出さない、CSRF、CI の gitleaks、ログのマスキング（`logging` パッケージ）、実行ログに原文を保存しない（入力の概要、検証メッセージ）、閲覧者には本文を表示しない、ビルド成果物のキー検査（`scripts/check-build-secrets.sh`） | TC-001, TC-008, TC-009, TC-011, TC-039, TC-053, TC-056, TC-067, TC-111 | なし |
| NFR-002 | 実装済み（S2、S4-2、S6） | DES-DB-006, DES-DB-011~015 | 承認ルート変更履歴と実行ログ 3 テーブルの追記専用トリガー、登録と参照のみを行うリポジトリ、承認記録とスナップショットのトリガーと一意制約 | TC-022, TC-052, TC-082 | DB ユーザーの分離（フェーズ 2、基本設計 5.4） |
| NFR-003 | 実装済み（S4-1、S4-2、S7） | DES-FLW-001 | 1 回の呼び出し = HTTP リクエスト 1 件、モデル・`max_tokens`・上限は設定値、毎回の呼び出し直前に入力上限と 1 日の上限を確認、測定で確定した上限（入力 200,000 文字） | TC-035, TC-037, TC-045, TC-068, TC-070（live、成功）, TC-094 | 長い原文での時間と費用の測定（TC-070 のサンプルは原文が短い） |
| NFR-004 | 実装済み（S8-1）：繰り返し評価を実行して判定し、結果を記録しました。合格基準は設けていません（DQ-011） | DES-FLW-007 | `evalTest`、`evalReport`、評価の集計と判定用ファイルの生成、プロンプト v0.1（テストリソース） | TC-106（成功）、TC-107 | なし（サンプル 1 件の結果であるという限界は結果の文書に記載） |
| NFR-005 | 実装（S0、S1、S4-1、S4-2、S5、S7、S8-2） | DES-FLW-001 | Docker Compose、`DB_PASSWORD`・`JWT_SECRET` が必須、API キーなしでの起動、ダミー LLM モード（分析と設計のダミー応答）、キーがない場合の AI 実行は 503、デモデータ（`scripts/demo`）、README の動かし方 | TC-010, TC-038, TC-054, TC-069, TC-099, TC-108, TC-110（合格） | なし |
| NFR-006 | 実装済み（S2、S3、S4-2、S7、S8-2） | DES-DB-003, DES-DB-007, DES-DB-011~012, DES-DB-013~014, DES-DB-017~018 | `project_members(user_id)`、`requirements(project_id, code)`、`agent_runs(project_id, started_at)`、`agent_run_attempts(agent_run_id, attempt_no)`、`design_items(design_document_id)`、`design_item_requirements(requirement_id)` のインデックス、承認記録とスナップショットの一意制約、応答時間の測定（`scripts/measure-response-time.mjs`） | TC-109 | なし（同時アクセスの負荷は未検証） |
| NFR-007 | 実装済み（S8-2） |  | リポジトリのデータと文書が架空であることを検索で確認（作成者本人のコミット情報は除く） | TC-112 | なし |
| NFR-008 | 一部（S1~S7） | DES-SCR-001~004, DES-SCR-006~007, DES-SCR-009 | `messages_ja`、`messages_en`、日付・数値の書式（`messages/format.ts`） | TC-013 | 言語の切り替えはフェーズ 3 |

## 3. 承認履歴
| 版数 | 日付 | 内容 | 承認者 |
|---|---|---|---|
| v1.0 | 2026-12-23 | S1 までの対応関係を作成（韓国語版で承認） | 本人（insectwood） |
| v1.1 | 2026-12-24 | S2 を反映：REQ-002、003、014 と NFR-002、006、008 を更新（韓国語版で承認） | 本人（insectwood） |
| v1.2 | 2026-12-24 | REQ-001 の行を修正：実装の `HomePage` を `ProjectListPage` に置き換え、TC-024 を追加（韓国語版で承認） | 本人（insectwood） |
| v1.3 | 2026-12-24 | S3 を反映：REQ-002、004、006 と NFR-006、008 を更新（韓国語版で承認） | 本人（insectwood） |
| v1.4 | 2026-12-24 | S4-1 を反映：REQ-011、012 と NFR-001、003、005 を更新（韓国語版で承認） | 本人（insectwood） |
| v1.5 | 2026-12-25 | S4-2 を反映：REQ-004、009、011、012 と NFR-001~003、005、006、008 を更新（韓国語版で承認） | 本人（insectwood） |
| v1.6 | 2026-12-25 | S5 を反映：REQ-004~006、011、012 と NFR-001、003、005、008 を更新（韓国語版で承認） | 本人（insectwood） |
| v1.7 | 2026-12-26 | S6 を反映：REQ-002、004、006、007、009、010、014 と NFR-002、006、008 を更新（韓国語版で承認） | 本人（insectwood） |
| v1.8 | 2026-12-26 | S7 を反映：REQ-002、005、007~013 と NFR-003、005、006、008、TC-040・070 の実行結果を更新（韓国語版で承認） | 本人（insectwood） |
| v1.9 | 2026-12-26 | TC-100 の実行結果を反映：REQ-005、008、013 を更新（韓国語版で承認） | 本人（insectwood） |
| v1.10 | 2026-12-26 | S7.5 を反映：DES-SCR-011、TC-101~105（韓国語版で承認） | 本人（insectwood） |
| v1.11 | 2026-12-27 | TC-104、TC-105 の確認結果を反映（韓国語版で承認） | 本人（insectwood） |
| v1.12 | 2026-12-27 | S8-1 を反映：NFR-004、TC-106・107（韓国語版で承認） | 本人（insectwood） |
| v1.13 | 2026-12-28 | TC-106 の実行結果を反映：NFR-004 を更新（韓国語版で承認） | 本人（insectwood） |
| v1.14 | 2026-12-28 | S8-2 を反映：NFR-001、005～007、TC-108~112（韓国語版で承認） | 本人（insectwood） |
| v1.15 | 2026-12-28 | TC-110 の実行結果を反映：NFR-005 を更新（韓国語版で承認） | 本人（insectwood） |
