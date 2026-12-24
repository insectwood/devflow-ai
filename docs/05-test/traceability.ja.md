# トレーサビリティ表（DevFlow AI）

- 文書 ID：traceability
- 版数：v1.6
- 状態：承認済み（2026-12-25、韓国語版で承認）
- 根拠文書：01-requirements v1.0、02-basic-design v1.5
- 未実行の TC：TC-040、TC-070（どちらも live。API キーがないため未実行）

## 1. 機能要件
| REQ | 状態 | DES | 実装 | TC |
|---|---|---|---|---|
| REQ-001 | 実装済み（S1） | DES-SCR-001, DES-API-001~004, DES-DB-001, DES-FLW-006 | `auth` パッケージ、`AuthController`、`MeController`、`JwtCookieFilter`、`LoginPage`、`ProjectListPage` | TC-001~007, TC-012, TC-024 |
| REQ-002 | 一部（S2、S3）：役割の付与・削除とアクセス制御（ID のみを受け取る API を含む）。閲覧者の承認拒否と承認権限は S6 | DES-SCR-003, DES-API-010~012, DES-DB-003, DES-FLW-004 | `project` パッケージ（`MemberService`、`ProjectAccess`）、`MemberController`、`ProjectAccessInterceptor`、`MemberSection` | TC-016~019, TC-021, TC-027, TC-028, TC-034 |
| REQ-003 | 実装済み（S2） | DES-SCR-002~003, DES-API-006~009, DES-DB-002, DES-DB-010 | `ProjectService`、`ProjectController`、`DeliverableService`、`ProjectListPage`、`ProjectPage` | TC-014~017, TC-023, TC-024 |
| REQ-004 | 実装済み（S3、S4-2、S5：分析後は ANALYZED）。AI 実行中の拒否は実際の実行中の印で確認しました。レビュー中・承認後のロックは DB の値を変更して確認しており、申請処理との接続は S6 | DES-SCR-004（要件の部分）, DES-API-016~019, DES-DB-007, DES-FLW-001, DES-FLW-002, DES-FLW-004 | `requirement` パッケージ、`RequirementController`、`ProjectAccessInterceptor`、`RequirementPage`、`RequirementItem`、`RequirementForm` | TC-025~027, TC-029~033, TC-053, TC-057, TC-060, TC-066 |
| REQ-005 | 実装済み（S5）。偽の応答とテスト用の応答で確認しました。実際の AI での確認は TC-070（未実行） | DES-SCR-004, DES-API-020, DES-API-022, DES-DB-008, DES-FLW-001, DES-FLW-002 | `agent.analysis` パッケージ、分析プロンプト v0.1 と JSON スキーマ、`V6__create_analysis.sql`、`AnalysisController`、`AnalysisSection`、`AnalysisResult` | TC-057~062, TC-067~069, TC-070（live、未実行） |
| REQ-006 | 実装済み（S3、S5）：分析の履歴、候補の採用、内容を修正すると DRAFT に戻して受入条件を削除します。レビュー中・承認後の拒否は DB の値を変更して確認しており、申請処理との接続は S6 | DES-SCR-004, DES-API-021, DES-API-023, DES-DB-007, DES-DB-009, DES-FLW-002 | `agent.analysis` パッケージ、`Requirement`、`RequirementService`、`AnalysisController`、`AnalysisSection`、`CandidateGroup` | TC-029, TC-062~067 |
| REQ-007 | 未実装 | | | |
| REQ-008 | 未実装 | | | |
| REQ-009 | 一部（S4-2）：AI 実行のゲート違反を拒否して記録する流れ。ゲート判定そのものと残りの承認ステップの算出は S6、S7 | DES-FLW-001 | `agent` パッケージ（`GateViolation`、`AgentOrchestrator`） | TC-048 |
| REQ-010 | 未実装 | | | |
| REQ-011 | 実装済み（S4-1、S4-2、S5）：実行・試行・結果とトークン使用量の記録と照会。分析 Agent との接続は完了し、設計 Agent は S7 | DES-SCR-009, DES-API-034~035, DES-DB-013~015, DES-FLW-001 | `llm`、`audit`、`agent` パッケージ、`AgentRunController`、`ProjectAccessInterceptor`、`AgentRunPage`、`AgentRunItem` | TC-036, TC-040（live、未実行）, TC-041, TC-048, TC-053, TC-057 |
| REQ-012 | 実装済み（S4-1、S4-2、S5）：失敗の分類、再試行、形式と参照の検証、時間制限、実行中の印と破棄。分析 Agent のスキーマと参照ルールは実装済みで、設計 Agent は S7 | DES-FLW-001, DES-DB-014~015 | `llm` パッケージ、`agent` パッケージ（`AgentOrchestrator`、`OutputValidator`、`PromptData`）、`ProjectService`（実行中の印） | TC-035~036, TC-042~044, TC-046~047, TC-049~051, TC-055~056, TC-058~059 |
| REQ-013 | 未実装 | | | |
| REQ-014 | 実装済み（S2）。レビュー中のロックは DB の値を変更して確認しました。申請処理との接続は S6 | DES-SCR-003, DES-API-007, DES-API-013~014, DES-DB-004~006, DES-FLW-004 | `ApprovalRouteService`、`ApprovalRouteController`、`RouteSection` | TC-014, TC-020~022 |

## 2. 非機能要件
| NFR | 状態 | DES | 実装 | TC | 残り |
|---|---|---|---|---|---|
| NFR-001 | 一部（S1、S4-1、S4-2、S5） | DES-FLW-006, DES-DB-001 | BCrypt、環境変数で管理する鍵、入力値をログに出さない、CSRF、CI の gitleaks、ログのマスキング（`logging` パッケージ）、実行ログに原文を保存しない（入力の概要、検証メッセージ）、閲覧者には本文を表示しない | TC-001, TC-008, TC-009, TC-011, TC-039, TC-053, TC-056, TC-067 | ビルド成果物の grep |
| NFR-002 | 一部（S2、S4-2） | DES-DB-006, DES-DB-013~015 | 承認ルート変更履歴と実行ログ 3 テーブルの追記専用トリガー、登録と参照のみを行うリポジトリ | TC-022, TC-052 | 残りの追記専用テーブル 2 件（S6） |
| NFR-003 | 実装済み（S4-1、S4-2） | DES-FLW-001 | 1 回の呼び出し = HTTP リクエスト 1 件、モデル・`max_tokens`・上限は設定値、毎回の呼び出し直前に入力上限と 1 日の上限を確認 | TC-035, TC-037, TC-045, TC-068 | 入力上限と `max_tokens` の値の確定（現在の値は暫定。要件 30 件（DQ-010）も暫定。TC-070 の測定後） |
| NFR-004 | 未実装 | | | | |
| NFR-005 | 一部（S0、S1、S4-1、S4-2、S5） | DES-FLW-001 | Docker Compose、`DB_PASSWORD`・`JWT_SECRET` が必須、API キーなしでの起動、偽 LLM モード、キーがない場合の AI 実行は 503 | TC-010, TC-038, TC-054, TC-069 | 設計 Agent の偽の応答（S7）、デモ用データ、README のみによる新しい環境での確認 |
| NFR-006 | 一部（S2、S3、S4-2） | DES-DB-003, DES-DB-007, DES-DB-013~014 | `project_members(user_id)`、`requirements(project_id, code)`、`agent_runs(project_id, started_at)`、`agent_run_attempts(agent_run_id, attempt_no)` のインデックス | | 残りのインデックス、応答時間の測定 |
| NFR-007 | 未実装 | | | | |
| NFR-008 | 一部（S1~S5） | DES-SCR-001~004, DES-SCR-009 | `messages_ja`、`messages_en`、日付・数値の書式（`messages/format.ts`） | TC-013 | 言語の切り替えはフェーズ 3 |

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
