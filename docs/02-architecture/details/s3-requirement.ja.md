# S3 詳細設計：要件の登録・更新・削除

- 版数：v1.1
- 状態：承認済み（2026-12-24、承認者 本人（insectwood））
- 翻訳：2026-12-28 に韓国語版から翻訳しました
- 対象：REQ-004
- 根拠：基本設計 v1.2（1 章の上限、2.3、4.1、DES-SCR-004、DES-API-016~019、DES-DB-007、DES-FLW-001 の実行中の拒否、DES-FLW-002 の更新ルール、DES-FLW-004 のロック表、8 章）
- 承認後、英語・日本語の内容は PR の説明に残します。（翻訳時の注記：これは実施できなかったため、翻訳版をリポジトリに追加しました。）

## 1. 範囲
**作るもの**：要件の一覧・登録・更新・削除、要件画面、ID のみを受け取る API のアクセス検査。
**作らないもの**：AI 分析、分析履歴、受入条件の採用（S5）、申請・承認（S6）。画面にもこれらの機能のボタンは作りません。

## 2. アクセス制御
API-018・019 のアドレス（`/api/requirements/{id}`）にはプロジェクト ID がないため、S2 のインターセプターが適用されません。そのままでは、他のプロジェクトの要件を更新できてしまいます。

- インターセプターは `/api/requirements/{id}` とその配下のパスも処理します。要件 ID からプロジェクト ID を検索し、**同じ `ProjectAccess` のルール**（GET はメンバー、それ以外は PM）を適用します。
- 要件が存在しない、削除済み、UUID ではない、非メンバーの場合は、すべて同じ 404 です。
- 今後 ID のみを受け取る API を追加する際に検査が漏れないよう、登録されているすべての API アドレスを確認するテストを置きます（TC-028）。

## 3. API
| ID | リクエスト | 成功 | 失敗 |
|---|---|---|---|
| 016 `GET /api/projects/{id}/requirements` | - | 200 配列、番号順、削除済みを除く | 404 |
| 017 `POST /api/projects/{id}/requirements` | `title`、`category`、`original_text` | 201 | 400、403、404、409 DELIVERABLE_LOCKED / RUN_IN_PROGRESS / REQUIREMENT_LIMIT |
| 018 `PUT /api/requirements/{id}` | 上と同じ（全体の置き換え） | 200 | 400、403、404、409 DELIVERABLE_LOCKED / RUN_IN_PROGRESS |
| 019 `DELETE /api/requirements/{id}` | - | 204 | 403、404、409 DELIVERABLE_LOCKED / RUN_IN_PROGRESS |

応答の項目：`{id, code, title, category, original_text, acceptance_conditions[], status, created_at}`

### 入力検証
| 項目 | ルール |
|---|---|
| title | 前後の空白を除いて 1～100 文字 |
| category | FUNCTIONAL、NON_FUNCTIONAL |
| original_text | 前後の空白を除いて 1～2,000 文字。途中の改行は保持します |
| すべての文字列 | NUL 文字があれば 400 |

## 4. 処理ルール
**登録・更新・削除に共通の順序**
1. アクセス権限（インターセプター、本文を読む前）
2. プロジェクトの行をロック → DB で役割を再確認（`ProjectAccess.lockForChange`）
3. 更新・削除は、対象の要件をロックの後に読みます。その間に削除されていれば 404
4. 入力値 → 400
5. 要件の成果物が DRAFT でなければ 409 DELIVERABLE_LOCKED
6. AI の実行中であれば 409 RUN_IN_PROGRESS
7. 登録のみ：上限以上であれば 409 REQUIREMENT_LIMIT、`details` は `{"limit": 30}`

**番号**：プロジェクトごとに `REQ-001` から順に付けます。削除した番号は再利用しません。行を実際には削除しないため、「削除済みを含む行数 + 1」で決め、プロジェクトのロックの中で計算します。

**上限**：削除されていない要件が 30 件（暫定、DQ-010）。S4～S5 で変わる可能性があるため、設定値にします。

**更新**：タイトル、区分、原文のいずれかが変わると、状態を DRAFT に戻し、`acceptance_conditions` を空にします。内容が同じ場合は状態と受入条件を維持します。

**削除**：`deleted_at` のみを記録します（論理削除）。

**AI 実行中の判定**：`projects.active_run_id` があり、`active_run_expires_at` が現在より後の場合です。値を設定するのは S4 ですが、検査は今作り、DB の値を変更してテストします。

**制限事項**：2 人が同じ要件を同時に更新した場合は、後から保存した内容が残ります。

## 5. DB：`V4__create_requirements.sql`
| 列 | 型 | 制約 |
|---|---|---|
| id | uuid | PK |
| project_id | uuid | NOT NULL、FK projects、ON DELETE RESTRICT |
| code | varchar(10) | NOT NULL |
| title | varchar(100) | NOT NULL |
| category | varchar(20) | NOT NULL、CHECK(FUNCTIONAL, NON_FUNCTIONAL) |
| original_text | varchar(2000) | NOT NULL |
| acceptance_conditions | jsonb | NOT NULL、既定値 `[]`。文字列の配列。S5 で採用した項目を入れます |
| status | varchar(20) | NOT NULL、CHECK(DRAFT, ANALYZED, APPROVED) |
| deleted_at | timestamptz | 削除前は NULL |
| created_at | timestamptz | NOT NULL、既定値 now() |

UNIQUE(project_id, code)。基本設計 5.3 の `requirements(project_id)` インデックスは、この UNIQUE インデックスが代わりになります。

## 6. クラスと依存の向き
| パッケージ | 内容 |
|---|---|
| requirement | `Requirement`、`RequirementRepository`、`RequirementService`、区分・状態の enum |
| project | AI が実行中かを確認するメソッドを追加 |
| web | `RequirementController`、インターセプターの拡張 |

- 依存の向きは **requirement → project** の一方向です。成果物の状態は S2 の `DeliverableStatusPort` で読み、requirement は workflow を直接参照しません。
- 要件 ID からプロジェクトを検索する処理は requirement が提供し、web のインターセプターが呼びます。`ProjectAccess` は requirement を知りません。

## 7. 画面（DES-SCR-004 の一部）
- アドレス：`/projects/{id}/requirements`。プロジェクト詳細画面から移動します。`SpaController` とアクセスルールに追加します。
- 表示：番号、タイトル、区分（機能 / 非機能）、状態（下書き / 分析済み / 承認済み）、原文、受入条件（なければ未設定）。
- 登録フォーム、項目ごとの更新と削除。削除はもう一度確認します。
- 状態が分析済みの項目を更新するときは、「分析結果の受入条件が削除されます」と案内します。
- PM ではない場合や、要件の工程が DRAFT ではない場合は、ボタンを無効にします。
- **エラー表示の修正**：現在の画面のコードは `details` を常に配列として扱っています。REQUIREMENT_LIMIT の `details` はオブジェクトのため、配列の場合のみ項目ごとの文言を使い、それ以外は `message_key` を使います。

## 8. テスト
| ID | 内容 | 根拠 |
|---|---|---|
| TC-025 | 登録すると REQ-001、DRAFT、受入条件なし。一覧に番号順で表示される | REQ-004 |
| TC-026 | 入力ルール違反（長さの境界、不正な区分、NUL）は 400 と項目名 | REQ-004 |
| TC-027 | 非メンバーは 4 つの API すべてで 404（存在しない ID と同じ応答、壊れた JSON を含む）。PM ではないメンバーは参照 200、変更 403（壊れた JSON を含む） | REQ-002, 004 |
| TC-028 | アドレスに ID がある `/api/**` は、すべてアクセス検査のインターセプターを通る | REQ-002 |
| TC-029 | ANALYZED の項目の内容を変えると DRAFT になり、受入条件が空になる。同じ内容なら維持 | REQ-004, 006 |
| TC-030 | 削除すると一覧から消え、DB の行は残る。再度の更新・削除は 404。番号は再利用しない | REQ-004 |
| TC-031 | 上限では登録が 409、1 件削除すると登録可能。29 件のときに同時登録すると成功は 1 件のみ | REQ-004 |
| TC-032 | 要件の成果物が IN_REVIEW または APPROVED の場合、登録・更新・削除は 409 | REQ-004 |
| TC-033 | AI の実行中は登録・更新・削除が 409。実行が期限切れなら可能 | REQ-004 |
| TC-034 | ロックを待つ間に PM 役割を失うと登録・更新・削除は 403、残る役割がなければ 404 | REQ-002 |

## 9. 完了条件
- TC-001~034 が合格し、CI が成功する
- 画面で確認：登録 → 更新 → 削除 → 再登録（番号が続く）、VIEWER のアカウントでは参照のみ可能
- トレーサビリティ表の REQ-004 を更新する

## 10. 変更・承認履歴
| 版数 | 日付 | 内容 | 承認者 |
|---|---|---|---|
| v1.0 | 2026-12-24 | 承認 | 本人（insectwood） |
| v1.1 | 2026-12-24 | TC-034 を修正：PM 役割を失うと 403、残る役割がなければ 404（実装前の確認で決定） | 本人（insectwood） |
