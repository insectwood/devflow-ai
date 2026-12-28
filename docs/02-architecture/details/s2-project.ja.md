# S2 詳細設計：プロジェクト、メンバー・役割、承認経路

- 版数：v1.0
- 状態：承認済み（2026-12-24、承認者 本人（insectwood））
- 翻訳：2026-12-28 に韓国語版から翻訳しました
- 対象：REQ-002、REQ-003、REQ-014、NFR-002（経路の変更履歴）
- 根拠：基本設計 v1.1（DES-SCR-002·003、DES-API-006~014、DES-DB-002~006·010、DES-FLW-004 のロック表、8 章）
- 承認後、英語・日本語の内容は PR の説明に残します。（翻訳時の注記：これは実施できなかったため、翻訳版をリポジトリに追加しました。）

## 1. 範囲
**作るもの**：プロジェクトの一覧・作成・詳細・更新、メンバーの役割の追加・削除、工程ごとの承認経路の参照・変更、アクセス制御の共通サービス。
**作らないもの**：要件（S3）、申請・承認とゲート表示（S6）、プロジェクトの削除（要件にありません）、経路の変更履歴の参照画面（設計に API がありません。保存のみ行います）。

## 2. アクセス制御（`ProjectAccess`）
| 状況 | 応答 |
|---|---|
| プロジェクトが存在しない、またはメンバーではない | 404 NOT_FOUND（どちらの場合も同じ応答） |
| メンバーだが必要な役割がない | 403 FORBIDDEN |

検査の順序は**アクセス権限 → 入力値**です。非メンバーは、不正な本文を送っても 404 を受け取ります。役割は毎回 DB から読みます。

- `web` の `ProjectAccessInterceptor` が、`/api/projects/{id}` とその配下のすべてのパスで、本文を読む前に `ProjectAccess` を呼びます。
- 既定のルールは、GET（HEAD、OPTIONS を含む）はメンバー、それ以外のメソッドは PM です。新しい API を追加しても検査が漏れません。判定ロジックは `ProjectAccess` にのみ置きます。
- UUID ではない ID、不正な `{type}`・`{role}` は 404 です。非メンバーには常に同じ 404 を返します。

## 3. API
| ID | リクエスト | 成功 | 失敗 |
|---|---|---|---|
| 006 `GET /api/projects` | - | 200 `[{id, name, description, my_roles[], created_at}]` 新しい順、自分のプロジェクトのみ | |
| 007 `POST /api/projects` | `name`、`description` | 201 `{id, ...}` | 400 |
| 008 `GET /api/projects/{id}` | - | 200 `{id, name, description, my_roles[], phases[{type, status, current_step, steps[]}]}` | 404 |
| 009 `PUT /api/projects/{id}` | `name`、`description` | 200 | 400、403、404 |
| 010 `GET .../members` | - | 200 `[{user_id, login_id, display_name, roles[]}]` | 404 |
| 011 `POST .../members` | `login_id`、`role` | 201 | 400（存在しない ID は `details` の `login_id`）、403、409 ROLE_ALREADY_ASSIGNED |
| 012 `DELETE .../members/{userId}/{role}` | - | 204 | 403、404（その役割がない）、409 LAST_PM、409 DELIVERABLE_LOCKED |
| 013 `GET .../approval-routes` | - | 200 `[{deliverable_type, steps[{step_no, required_role}]}]` | 404 |
| 014 `PUT .../approval-routes/{type}` | `steps`：役割の配列（順番どおり） | 200 | 400、403、409 ROUTE_LOCKED |

### 応答の形式
- 008 の `steps` は 013 と同じ `[{step_no, required_role}]` です。DRAFT の `current_step` は `null` です。
- 007・009 は 006 の項目と同じ形、011 はメンバーのオブジェクト、014 は `{deliverable_type, steps}` を返します。

### 拒否の順序
- 役割の削除：404 → LAST_PM → DELIVERABLE_LOCKED
- 経路の変更：400 → ROUTE_LOCKED。レビュー中は同じ内容への変更も 409 です。

### 入力検証
| 項目 | ルール |
|---|---|
| name | 前後の空白を除いて 1～100 文字 |
| description | 0～1,000 文字 |
| role | PM、PMO、CUSTOMER、VIEWER |
| steps | 1～3 個、PM・PMO・CUSTOMER のみ。同じ役割の繰り返しは可。VIEWER は不可 |
| すべての文字列（S1 の項目を含む） | NUL 文字（U+0000）があれば 400。S1 のレビューで見つかった 500 エラーを直します |

## 4. 処理ルール
- **作成**：1 つのトランザクションで、プロジェクト、作成者の PM 役割、2 工程の既定の経路（PM → PMO → CUSTOMER）、成果物 2 つ（DRAFT、round_no 1）を作ります。1 つでも失敗した場合はすべて取り消します。
- **ロック**：メンバーの追加・削除、経路の変更、プロジェクトの更新は、プロジェクトの行を `SELECT ... FOR UPDATE` でロックしてから検査・変更します（基本設計 2.3、DES-FLW-004）。PM 2 人が同時に互いを削除しても、PM が 0 人になりません。
- **ロック後の権限の再確認**：ロックを取得した後、要求者の役割を DB から読み直します。同時削除で後になった側は、LAST_PM ではなく 404（PM 役割しかなかった場合）または 403 を受け取ります。
- **最後の PM**：PM 役割が 1 つしかない場合は削除を拒否します。他の PM がいれば、自分の PM 役割も削除できます。
- **レビュー中のロック**：いずれかの成果物が IN_REVIEW の場合は役割の削除を拒否します。役割の追加は常に可能です。該当の工程が IN_REVIEW の場合は、その経路の変更を拒否します。
- **経路の履歴**：経路を変えると、変更前・後を `approval_route_changes` に残します。内容が同じ場合は残しません。
- **メンバーのいない役割**：経路に入れることができます。申請時（S6）に検査し、画面には警告を表示します。

## 5. DB：`V3__create_projects.sql`
| テーブル | 列 | 制約 |
|---|---|---|
| projects | id, name, description, created_by, active_run_id, active_run_expires_at, created_at | created_by → users。実行の列は S4 で使用 |
| project_members | project_id, user_id, role, created_at | PK(project_id, user_id, role)、role CHECK、インデックス(user_id) |
| approval_routes | id, project_id, deliverable_type, created_at | UNIQUE(project_id, deliverable_type) |
| approval_route_steps | route_id, step_no, required_role, created_at | PK(route_id, step_no)、step_no 1~3、role CHECK |
| approval_route_changes | id, route_id, changed_by, before_steps jsonb, after_steps jsonb, created_at | **追記のみ** |
| deliverables | id, project_id, type, status, round_no, current_step, current_design_document_id, row_version, created_at | UNIQUE(project_id, type)。設計文書の FK は S7 で追加 |

- FK はすべて `ON DELETE RESTRICT` です。
- `approval_route_changes` には、UPDATE・DELETE・TRUNCATE を拒否する**トリガー**を作ります。トリガー関数は S4・S6 の追記専用テーブルでも使います。

## 6. クラスと依存の向き
| パッケージ | クラス |
|---|---|
| project | `Project`、`ProjectMember`、`ApprovalRoute`、`ApprovalRouteStep`、`ApprovalRouteChange`、各 Repository、`ProjectService`、`MemberService`、`ApprovalRouteService`、`ProjectAccess`、`DeliverableStatusPort`（インターフェース） |
| workflow | `Deliverable`、`DeliverableRepository`、`DeliverableService`（`DeliverableStatusPort` の実装） |
| web | `ProjectController`、`MemberController`、`ApprovalRouteController`、`ProjectAccessInterceptor`、`WebConfig` |
| common | `TextRules`（NUL の検査・長さ）、`InvalidFieldsException` |

S6 で workflow がメンバーと経路を読むため、依存の向きは **workflow → project** の一方向にします。project に必要な成果物の作成・状態確認は、project のインターフェースを workflow が実装します。

`auth` には、他のパッケージがログイン ID でユーザーを検索するためのメソッドを追加します。

## 7. 画面
| アドレス | 内容 |
|---|---|
| `/`（DES-SCR-002） | 自分のプロジェクトの一覧、自分の役割、作成フォーム。仮の最初の画面を置き換えます |
| `/projects/{id}`（DES-SCR-003） | 工程の状態、プロジェクトの更新、メンバーの一覧・追加・削除、工程ごとの経路の編集 |

- 権限のないボタンは隠さず、無効にします。最終判断はサーバーが行います。
- 画面の役割の表示：PM、PMO、顧客、閲覧者。
- `SpaController` とアクセスルールに `/projects/*` を追加します。
- API クライアントに PUT、DELETE を追加します（CSRF ヘッダーを含む）。

## 8. テスト
| ID | 内容 | 根拠 |
|---|---|---|
| TC-014 | 作成すると作成者が PM、2 工程に既定の経路、成果物 2 つが DRAFT | REQ-003, 014 |
| TC-015 | 一覧には自分のプロジェクトのみ表示される | REQ-003 |
| TC-016 | 非メンバーはすべてのプロジェクト API で 404（存在しない ID と同じ応答）。非メンバーが壊れた JSON を送っても 404 | REQ-002 |
| TC-017 | PM ではないメンバーの変更要求は 403、参照は 200。PM ではないメンバーが壊れた JSON を送っても 403 | REQ-002, 003 |
| TC-018 | 複数の役割の付与、重複は 409、存在しない ID は 400 | REQ-002 |
| TC-019 | 最後の PM の削除は 409。PM 2 人が同時に互いを削除しても 1 人残る | REQ-002 |
| TC-020 | 経路が 0 個・4 個・VIEWER は 400、正しい変更は履歴を保存 | REQ-014 |
| TC-021 | IN_REVIEW（テストで DB の値を変更）の場合、経路の変更・役割の削除は 409、役割の追加は 201 | REQ-014 |
| TC-022 | 経路の履歴の UPDATE・DELETE・TRUNCATE が拒否される | NFR-002 |
| TC-023 | 作成の途中で失敗すると何も残らない | REQ-003 |
| TC-024 | NUL 文字を含む入力（登録を含む）は 400 | REQ-001, 003 |

## 9. 完了条件
- TC-001~024 が合格し、CI が成功する
- 画面で 2 つのアカウントを使って確認：作成 → メンバー追加 → 相手のアカウントで表示される → 経路の変更
- トレーサビリティ表の REQ-002、003、014 を更新する

## 10. 変更・承認履歴
| 版数 | 日付 | 内容 | 承認者 |
|---|---|---|---|
| v0.1 | 2026-12-23 | 草案 | — |
| v1.0 | 2026-12-24 | 承認。実装前の確認結果を反映：インターセプターによるアクセス検査（2 章）、ロック後の権限の再確認と、ロック対象へのメンバー追加・プロジェクト更新の追加（4 章）、応答の形式と拒否の順序（3 章）、クラスの追加（6 章）、TC-016・017 の補強（8 章） | 本人（insectwood） |
