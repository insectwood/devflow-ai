# トレーサビリティ表（DevFlow AI）

- 文書 ID：traceability
- 版数：v1.0
- 状態：承認済み（2026-12-23、韓国語版で承認）
- 根拠文書：01-requirements v1.0、02-basic-design v1.1

## 1. 機能要件
| REQ | 状態 | DES | 実装 | TC |
|---|---|---|---|---|
| REQ-001 | 実装済み（S1） | DES-SCR-001, DES-API-001~004, DES-DB-001, DES-FLW-006 | `auth` パッケージ、`AuthController`、`MeController`、`JwtCookieFilter`、`LoginPage`、`HomePage` | TC-001~007, TC-012 |
| REQ-002 | 未実装 | | | |
| REQ-003 | 未実装 | | | |
| REQ-004 | 未実装 | | | |
| REQ-005 | 未実装 | | | |
| REQ-006 | 未実装 | | | |
| REQ-007 | 未実装 | | | |
| REQ-008 | 未実装 | | | |
| REQ-009 | 未実装 | | | |
| REQ-010 | 未実装 | | | |
| REQ-011 | 未実装 | | | |
| REQ-012 | 未実装 | | | |
| REQ-013 | 未実装 | | | |
| REQ-014 | 未実装 | | | |

## 2. 非機能要件
| NFR | 状態 | DES | 実装 | TC | 残り |
|---|---|---|---|---|---|
| NFR-001 | 一部（S1） | DES-FLW-006, DES-DB-001 | BCrypt、環境変数で管理する鍵、入力値をログに出さない、CSRF、CI の gitleaks | TC-001, TC-008, TC-009, TC-011 | ログのマスキングフィルターと単体テスト（S4）、ビルド成果物の grep |
| NFR-002 | 未実装 | | | | |
| NFR-003 | 未実装 | | | | |
| NFR-004 | 未実装 | | | | |
| NFR-005 | 一部（S0、S1） | | Docker Compose、`DB_PASSWORD`・`JWT_SECRET` が必須 | TC-010 | 偽 LLM モード、API キーなしでの起動、デモ用データ、新しい環境での確認 |
| NFR-006 | 未実装 | | | | |
| NFR-007 | 未実装 | | | | |
| NFR-008 | 一部（S1） | DES-SCR-001 | `messages_ja`、`messages_en` | TC-013 | 日付・数値の書式 |

## 3. 承認履歴
| 版数 | 日付 | 内容 | 承認者 |
|---|---|---|---|
| v1.0 | 2026-12-23 | S1 までの対応関係を作成（韓国語版で承認） | 本人（insectwood） |
