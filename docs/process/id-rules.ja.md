# ID 規則とファイル名規則

## ID
| 接頭辞 | 対象 | 例 |
|---|---|---|
| `REQ-` | 機能要件 | REQ-001 |
| `NFR-` | 非機能要件 | NFR-001 |
| `DES-` | 設計項目（画面 `SCR`、API `API`、DB `DB`、処理 `FLW`） | DES-API-003 |
| `TC-` | テストケース | TC-001 |
| `ADR-` | 技術意思決定記録 | ADR-0001 |
| `RISK-` | リスク | RISK-001 |
| `ISS-` | 課題 | ISS-001 |

- 番号は 3 桁（ADR は 4 桁）の連番とし、削除した番号は再利用しない。
- 要件を取り下げる場合は行を削除せず、状態を `廃止` に変更する。
- ID は言語に依存しない。`en`、`ja`、`ko` のすべてで同じ ID を使う。

## トレーサビリティ規則
- DES は、満たす REQ を必ず明記する。
- TC は、検証する REQ を必ず明記する。
- コミットメッセージと PR 本文に関連 ID を記載する。例：`feat(project): add project creation API (REQ-003, DES-API-002)`
- トレーサビリティ表は `docs/05-test/traceability.ja.md`（および `.en.md`、`.ko.md`）で管理する。

## ファイル名
- ドキュメント：`{番号}-{名称}.{lang}.md`（`{lang}` は `en`、`ja`、`ko`。例：`01-requirements.en.md`、`01-requirements.ja.md`、`01-requirements.ko.md`）
- ADR：`ADR-0001-short-title.{lang}.md`
- AI ログ：`YYYY-MM-DD-topic.{lang}.md`
- プロンプト：`{role}.md`（英語のみ）。変更は末尾のバージョン履歴に記録する。
- `*.ko.md` はローカル専用で、git の管理対象外とする。
- ファイル名には英字、数字、ハイフンのみ使用する（`.{lang}.md` の接尾辞を除く）。
