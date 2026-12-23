# トレーサビリティ表（DevFlow AI）

- 文書 ID：traceability
- 版数：v1.4
- 状態：承認済み（2026-12-24、韓国語版で承認）
- 根拠文書：01-requirements v1.0、02-basic-design v1.3
- 未実行の TC：S4-1 の TC-035~040 のうち、未実行は TC-040（live）のみ

## 1. 機能要件
| REQ | 状態 | DES | 実装 | TC |
|---|---|---|---|---|
| REQ-001 | 実装済み（S1） | DES-SCR-001, DES-API-001~004, DES-DB-001, DES-FLW-006 | `auth` パッケージ、`AuthController`、`MeController`、`JwtCookieFilter`、`LoginPage`、`ProjectListPage` | TC-001~007, TC-012, TC-024 |
| REQ-002 | 一部（S2、S3）：役割の付与・削除とアクセス制御（ID のみを受け取る API を含む）。閲覧者の承認拒否と承認権限は S6 | DES-SCR-003, DES-API-010~012, DES-DB-003, DES-FLW-004 | `project` パッケージ（`MemberService`、`ProjectAccess`）、`MemberController`、`ProjectAccessInterceptor`、`MemberSection` | TC-016~019, TC-021, TC-027, TC-028, TC-034 |
| REQ-003 | 実装済み（S2） | DES-SCR-002~003, DES-API-006~009, DES-DB-002, DES-DB-010 | `ProjectService`、`ProjectController`、`DeliverableService`、`ProjectListPage`、`ProjectPage` | TC-014~017, TC-023, TC-024 |
| REQ-004 | 実装済み（S3）。レビュー中・承認後のロックと AI 実行中の拒否は DB の値を変更して確認しました。申請処理との接続は S6、AI 実行との接続は S4 | DES-SCR-004（要件の部分）, DES-API-016~019, DES-DB-007, DES-FLW-001, DES-FLW-002, DES-FLW-004 | `requirement` パッケージ、`RequirementController`、`ProjectAccessInterceptor`、`RequirementPage`、`RequirementItem`、`RequirementForm` | TC-025~027, TC-029~033 |
| REQ-005 | 未実装 | | | |
| REQ-006 | 一部（S3）：内容を修正すると DRAFT に戻し、受入条件を削除します。履歴と候補の採用は S5 | DES-FLW-002, DES-DB-007 | `Requirement` | TC-029 |
| REQ-007 | 未実装 | | | |
| REQ-008 | 未実装 | | | |
| REQ-009 | 未実装 | | | |
| REQ-010 | 未実装 | | | |
| REQ-011 | 一部（S4-1）：1 回の呼び出しのトークン使用量を返します。実行ログの記録・照会は S4-2 | DES-FLW-001 | `llm` パッケージ | TC-036, TC-040（live、未実行） |
| REQ-012 | 一部（S4-1）：呼び出し失敗の分類、SDK と HTTP 層の自動再送の遮断。再試行と出力の検証は S4-2 | DES-FLW-001 | `llm` パッケージ（`AnthropicLlmClient`、`SingleSendHttpClient`、`LlmException`） | TC-035, TC-036 |
| REQ-013 | 未実装 | | | |
| REQ-014 | 実装済み（S2）。レビュー中のロックは DB の値を変更して確認しました。申請処理との接続は S6 | DES-SCR-003, DES-API-007, DES-API-013~014, DES-DB-004~006, DES-FLW-004 | `ApprovalRouteService`、`ApprovalRouteController`、`RouteSection` | TC-014, TC-020~022 |

## 2. 非機能要件
| NFR | 状態 | DES | 実装 | TC | 残り |
|---|---|---|---|---|---|
| NFR-001 | 一部（S1、S4-1） | DES-FLW-006, DES-DB-001 | BCrypt、環境変数で管理する鍵、入力値をログに出さない、CSRF、CI の gitleaks、ログのマスキング（`logging` パッケージ） | TC-001, TC-008, TC-009, TC-011, TC-039 | ビルド成果物の grep |
| NFR-002 | 一部（S2） | DES-DB-006 | 承認ルート変更履歴の追記専用トリガー、登録のみを行うリポジトリ | TC-022 | 残りの追記専用テーブル 5 件（S4、S6） |
| NFR-003 | 一部（S4-1） | DES-FLW-001 | 1 回の呼び出し = HTTP リクエスト 1 件、モデル・`max_tokens`・上限は設定値 | TC-035, TC-037 | 呼び出し前の上限チェック（S4-2） |
| NFR-004 | 未実装 | | | | |
| NFR-005 | 一部（S0、S1、S4-1） | DES-FLW-001 | Docker Compose、`DB_PASSWORD`・`JWT_SECRET` が必須、API キーなしでの起動、偽 LLM モード | TC-010, TC-038 | Agent ごとの偽の応答（S5、S7）、デモ用データ、新しい環境での確認 |
| NFR-006 | 一部（S2、S3） | DES-DB-003, DES-DB-007 | `project_members(user_id)` のインデックス、`requirements(project_id, code)` の UNIQUE インデックス | | 残りのインデックス、応答時間の測定 |
| NFR-007 | 未実装 | | | | |
| NFR-008 | 一部（S1~S3） | DES-SCR-001~004 | `messages_ja`、`messages_en` | TC-013 | 日付・数値の書式 |

## 3. 承認履歴
| 版数 | 日付 | 内容 | 承認者 |
|---|---|---|---|
| v1.0 | 2026-12-23 | S1 までの対応関係を作成（韓国語版で承認） | 本人（insectwood） |
| v1.1 | 2026-12-24 | S2 を反映：REQ-002、003、014 と NFR-002、006、008 を更新（韓国語版で承認） | 本人（insectwood） |
| v1.2 | 2026-12-24 | REQ-001 の行を修正：実装の `HomePage` を `ProjectListPage` に置き換え、TC-024 を追加（韓国語版で承認） | 本人（insectwood） |
| v1.3 | 2026-12-24 | S3 を反映：REQ-002、004、006 と NFR-006、008 を更新（韓国語版で承認） | 本人（insectwood） |
| v1.4 | 2026-12-24 | S4-1 を反映：REQ-011、012 と NFR-001、003、005 を更新（韓国語版で承認） | 本人（insectwood） |
