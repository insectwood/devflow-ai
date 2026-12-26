# 詳細設計書：承認ワークフロー

- 文書 ID：04-approval-workflow-design
- 版数：v1.2
- 状態：承認済み（2026-12-25、承認者：本人（insectwood）。v1.1、v1.2 の変更は 2026-12-26 に承認。韓国語版で承認）
- 対象要件：REQ-007, REQ-009, REQ-010, REQ-014, REQ-002, NFR-002
- 根拠文書：02-basic-design v1.6（DES-SCR-003・006、DES-API-024~029、DES-DB-010~012、DES-FLW-003・004）、ADR-0003

## 1. 目的と範囲
成果物（要件全体、基本設計書）を承認ルートに沿って提出し、ステップごとに承認または差戻しする機能の詳細を定める。

| 区分 | 内容 |
|---|---|
| 対象 | 提出、ステップごとの承認、差戻し、職務分掌、ロック、スナップショット、承認履歴、ゲート判定、承認画面 |
| 対象外 | 基本設計書の生成と表示、AI 実行とゲートの接続（次のスライス）、承認後の変更（DQ-009）、並列・条件付き承認（3 次）、通知 |

基本設計書の承認も同じコードで処理する。設計書を作成する機能ができるまで、基本設計書の提出は条件未充足として拒否される。

## 2. 状態遷移
```mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> IN_REVIEW: 提出（ステップ 1 から）
    IN_REVIEW --> IN_REVIEW: 承認（次のステップへ）
    IN_REVIEW --> APPROVED: 最終ステップの承認
    IN_REVIEW --> DRAFT: 差戻し（回次 +1）
    APPROVED --> [*]
```

| 現在 | 操作 | 条件 | 結果 |
|---|---|---|---|
| DRAFT | 提出 | PM、4 章の提出条件 | IN_REVIEW、ステップ 1。スナップショットと SUBMIT の記録 |
| IN_REVIEW(n) | 承認 | ステップ n の役割、職務分掌を満たす | 最終でなければステップ n+1、最終なら APPROVED |
| IN_REVIEW(n) | 差戻し | ステップ n の役割、コメント必須 | DRAFT、回次 +1、ステップを初期化 |
| DRAFT, APPROVED | 承認、差戻し | - | 409 NOT_IN_REVIEW |
| IN_REVIEW, APPROVED | 提出 | - | 409 DELIVERABLE_LOCKED |

- 要件の成果物が APPROVED になると、削除されていないすべての要件も APPROVED にする。
- 差戻しでは要件の状態（ANALYZED）と受入条件を変更しない。修正せずに再提出することもできる。

## 3. 処理順序
すべての操作は、1 つのトランザクションで次の順に処理する。1 つでも拒否されれば何も変更しない。

```mermaid
sequenceDiagram
    actor U as 承認者
    participant W as web
    participant S as workflow
    participant D as DB
    U->>W: 承認（row_version を含む）
    W->>D: 成果物 ID からプロジェクトとメンバーを確認
    W->>S: 承認を依頼
    S->>D: プロジェクト行をロック
    S->>D: 役割、成果物、ルート、直前の承認者を取得
    S->>S: 版、状態、役割、職務分掌を確認
    S->>D: 状態を変更し、承認記録を追加
    S-->>U: 変更後の成果物
```

| 順序 | 確認 | 失敗時 |
|---|---|---|
| 1 | 成果物が存在し、メンバーであるか（本文を読む前） | 404 |
| 2 | 提出は PM、承認・差戻しは VIEWER 以外の役割があるか（本文を読む前） | 403 |
| 3 | プロジェクト行をロックした後、1 と 2 を再確認 | 404, 403 |
| 4 | 入力値 | 400 VALIDATION_ERROR |
| 5 | `row_version` が現在の値と同じか | 409 CONCURRENT_UPDATE |
| 6 | 状態が操作に合うか（2 章） | 409 DELIVERABLE_LOCKED / NOT_IN_REVIEW |
| 7 | 提出：AI 実行中でないか | 409 RUN_IN_PROGRESS |
| 8 | 提出：提出条件 | 409 SUBMIT_PRECONDITION_FAILED |
| 9 | 承認・差戻し：現在のステップの役割があるか | 403 FORBIDDEN |
| 10 | 承認：職務分掌（5 章） | 409 SEGREGATION_OF_DUTIES |

> **注意 1：ロックの前に成果物のエンティティを読まない。** JPA は同じトランザクションで読んだエンティティを再利用するため、ロックの前に読むと、待っている間に他の人が行った変更が見えない。ID からプロジェクトを探すときは `project_id` だけを取得し、成果物はロックの後に初めて読む。

> **注意 2：アクセス規則の例外は承認と差戻しの 2 つだけとする。** これまでの基本規則は「参照以外は PM のみ」である。PMO と顧客も承認する必要があるため、この 2 つの URL だけを例外とし、ほかの規則は変えない。

## 4. 提出条件
満たしていない条件を**すべて一度に**返す。`details` は `{"missing": [{"condition": "...", "targets": [...]}]}` の形式とする。

| condition | 対象 | 内容 | targets |
|---|---|---|---|
| ROLE_WITHOUT_MEMBER | 共通 | 承認ルートの役割にメンバーがいない | 役割 |
| NO_REQUIREMENTS | 要件 | 要件が 0 件 | - |
| NOT_ANALYZED | 要件 | ANALYZED でない要件がある | 要件番号 |
| NO_ACCEPTANCE_CONDITIONS | 要件 | 受入条件が空 | 要件番号 |
| NO_DESIGN_DOCUMENT | 基本設計書 | 現在の設計書がない | - |

対象がない条件の `targets` は空の配列とする。

提出時に要件の内容をスナップショットとして保存する。提出後は編集がロックされるため、承認者が見る内容とスナップショットは一致する。

## 5. 職務分掌
同じ回次で直前のステップ（n-1）を承認した人は、ステップ n を承認できない。役割が異なっていても同じ人であれば拒否する。

| ケース | 結果 |
|---|---|
| 1. A（PM）がステップ 1 を承認 → A（PMO 兼任）がステップ 2 を承認 | 409 |
| 2. A がステップ 1 → B（PMO）がステップ 2 を承認 | 通過 |
| 3. A がステップ 1、B がステップ 2 → A（CUSTOMER 兼任）がステップ 3 を承認 | 通過（連続していない） |
| 4. A がステップ 1 を承認、B がステップ 2 で差戻し → 新しい回次で A がステップ 1 を承認した後、ステップ 2 を承認 | 409（新しい回次の中で判断） |
| 5. ルートが PM → PM のとき、同じ人が連続して承認 | 409 |
| 6. 1 回次で A がステップ 1 を承認した後に差戻し、2 回次で C（PM）がステップ 1 を承認し、A（PMO 兼任）がステップ 2 を承認 | 通過（直前の承認者は同じ回次の中だけで探す） |

- **差戻しには適用しない。** 問題を見つけた人が止められる必要があり、承認できる人がいないときに戻す手段にもなる。
- 提出した PM がステップ 1 を承認することは認める（DQ-008）。ステップ 1 は自己確認であり、実質的な相互牽制はステップ 2 から始まる。
- 承認できる人がいない場合、PM は承認中でもメンバーを追加できる。

## 6. ロック
| 操作 | IN_REVIEW | APPROVED |
|---|---|---|
| 要件の追加・修正・削除、AI 分析、候補の採用 | 409 DELIVERABLE_LOCKED | 409 DELIVERABLE_LOCKED |
| 該当工程の承認ルートの変更 | 409 ROUTE_LOCKED | 可能（履歴に記録） |
| 役割の削除（いずれかの成果物が承認中のとき） | 409 DELIVERABLE_LOCKED | 可能（最後の PM を除く） |
| 役割の追加 | 可能 | 可能 |

これらの規則は実装済みで、DB の値を変更して試験している。今回、実際の提出と接続して改めて確認する。

## 7. API
| ID | リクエスト | 成功 | 権限 |
|---|---|---|---|
| DES-API-024 `GET /api/projects/{id}/deliverables` | - | 200 `[{id, type, status, round_no, current_step}]` | Member |
| DES-API-025 `GET /api/deliverables/{id}` | - | 200 詳細 | Member |
| DES-API-026 `POST /api/deliverables/{id}/submit` | `row_version` | 200 詳細 | PM |
| DES-API-027 `POST /api/deliverables/{id}/approve` | `row_version`、`comment`（任意） | 200 詳細 | 現在のステップの役割 |
| DES-API-028 `POST /api/deliverables/{id}/reject` | `row_version`、`comment`（必須） | 200 詳細 | 現在のステップの役割 |
| DES-API-029 `GET /api/deliverables/{id}/approval-records` | - | 200 `[{round_no, action, step_no, role, actor_name, comment, design_document_id, created_at}]` 時系列順 | Member |

`comment` は前後の空白を除いて 1〜1,000 文字とする。NUL 文字は拒否する。承認時に空であれば保存しない。

### 詳細の項目
| 項目 | 内容 |
|---|---|
| `id`, `project_id`, `type`, `status`, `round_no`, `current_step`, `row_version`, `current_design_document_id` | 現在の値。`current_step` は IN_REVIEW のときだけある。`current_design_document_id` は基本設計書に現在の設計書があるときだけある |
| `steps[]` | `{step_no, required_role, approved_by, approved_at}`。現在の回次の進み具合。`approved_by` は承認者の表示名 |
| `remaining_steps[]` | まだ承認されていないステップの役割 |
| `available_actions[]` | リクエストした人が今できる操作：SUBMIT, APPROVE, REJECT |
| `approve_blocked_by` | 役割はあるが職務分掌により承認できない場合、SEGREGATION_OF_DUTIES |

- `available_actions` はサーバーが計算する。職務分掌の規則を画面側に重複して実装しないためである。提出条件はここでは確認せず、提出時に不足している条件を返す。
- **承認完了後の `steps` は、現在のルートではなく承認記録から作る。** 承認後はルートを変更できるため、現在のルートで表示すると、実際とは異なる承認ステップが見えてしまう。

## 8. テーブル
| ID | テーブル | 列 |
|---|---|---|
| DES-DB-011 | deliverable_snapshot_items | id, deliverable_id, round_no, requirement_id, title, category, original_text, acceptance_conditions(jsonb), created_at |
| DES-DB-012 | approval_records | id, deliverable_id, round_no, design_document_id, step_no, role, actor_id, action, comment, created_at |

- どちらのテーブルも追記専用とする。UPDATE・DELETE・TRUNCATE はトリガーで拒否する。
- スナップショット：UNIQUE(deliverable_id, round_no, requirement_id)
- 承認記録：**UNIQUE NULLS NOT DISTINCT (deliverable_id, round_no, step_no)**。1 つの回次で提出は 1 回、各ステップの判断も 1 回だけなので、二重承認を DB でも防ぐ。履歴の順序もこの値で決める（回次 → 提出 → ステップ）。
- CHECK：SUBMIT では `step_no` と `role` が NULL、それ以外では NOT NULL。REJECT では `comment` が NOT NULL。
- `role` には、その人のすべての役割ではなく、**そのステップで行使した役割**を記録する。
- 基本設計書の記録には、対象の設計書の ID を必ず入れる。外部キーは設計書のテーブルと一緒に追加する。

## 9. クラスと依存方向
| パッケージ | クラス | 役割 |
|---|---|---|
| workflow | `Deliverable` | 状態遷移。許可されない遷移は例外とする（ADR-0003） |
| workflow | `ApprovalService` | 提出、承認、差戻し。3 章の順序 |
| workflow | `SubmissionCheck` | 提出条件 |
| workflow | `ApprovalQueryService` | 詳細、履歴、ゲート判定 |
| workflow | `SnapshotItem`、`ApprovalRecord` と各 Repository | 追加と参照のみ |
| project | `ProjectAccess` | 承認用のアクセス確認とロックを追加 |
| requirement | `RequirementService` | すべての要件を APPROVED に変更 |
| web | `DeliverableController` | API |

依存方向：workflow → requirement → project。requirement と project は workflow を参照しない。

**ゲート判定（REQ-009）**：要件の成果物が APPROVED かどうか、そうでなければ理由（未提出または承認中）と残りのステップを返すメソッドを作る。AI 設計生成が次のスライスで使用する。

## 10. 画面
**承認画面（DES-SCR-006）** `/projects/{id}/deliverables/{deliverableId}`
- ルートの進み具合：ステップごとに 1 つの押印欄を設け、ステップ番号、役割、印、承認者の氏名、日時を表示する。現在のステップを強調する。印は画面上の表示にすぎず、電子署名や証明の意味を持たない。
- 対象の内容：要件の成果物は、番号、タイトル、区分、原文、受入条件を読み取り専用で表示する。
- ボタン：成果物の状態に合う操作だけを表示する（DRAFT は提出、IN_REVIEW はコメント・承認・差戻し、APPROVED はなし）。表示したボタンは `available_actions` にあるものだけを有効にする。提出と承認はもう一度確認する。差戻しはコメントがなければ押せない。
- ブラウザのウィンドウに戻ったときに一度読み直す。読み込み中や処理中は読み直さず、入力中のコメントは消さない。`row_version` や対象の内容が変わった場合は確認欄を閉じる。読み直しに失敗した場合は、401 と 404 を除き画面をそのままにする。
- 職務分掌により承認できない場合は、理由を表示する。
- 提出条件が不足している場合は、条件と対象番号を一覧で表示する。
- CONCURRENT_UPDATE の場合は最新の内容を読み直し、他の人が先に処理したことを伝える。
- 履歴：回次ごとに提出、承認、差戻しとコメントを表示する。

**プロジェクト詳細（DES-SCR-003）**：工程ごとに状態、現在のステップと残りのステップ、承認画面へのリンクを追加する。

## 11. テスト
| ID | 内容 | 根拠 |
|---|---|---|
| TC-071 | 提出すると IN_REVIEW のステップ 1、SUBMIT の記録、要件と同じ内容のスナップショット | REQ-007 |
| TC-072 | 提出条件をそれぞれ満たさないと 409。複数あればすべて返す。状態と記録は変わらない | REQ-007 |
| TC-073 | 2 章の遷移表全体（単体テスト） | REQ-007 |
| TC-074 | PM → PMO → 顧客の承認で APPROVED になり、すべての要件も APPROVED になる。1 ステップと 2 ステップのルートも確認 | REQ-007 |
| TC-075 | 各ステップで差戻すと DRAFT、回次 +1。修正して再提出するとステップ 1 から始まり、以前のスナップショットと記録が残る | REQ-007, 010 |
| TC-076 | 差戻しのコメントがない、空白のみ、1,001 文字、NUL を含む場合は 400 | REQ-007 |
| TC-077 | 5 章の 6 つのケース。職務分掌により承認できない人も差戻しはできる | REQ-007 |
| TC-078 | 現在のステップの役割がなければ 403。VIEWER は壊れた本文でも 403、非メンバーは 404。基本規則の例外は承認・差戻しのみ | REQ-002, 007 |
| TC-079 | 6 章の表を実際の提出と承認で確認 | REQ-004, 007, 014 |
| TC-080 | 古い `row_version` は 409。同じステップの同時承認、承認と差戻しの同時リクエストは 1 つだけ成功。ロック待ちの間に PM の役割を失うと提出は 403 | REQ-007 |
| TC-081 | AI 実行中の提出は 409。期限切れの実行であれば可能 | REQ-007 |
| TC-082 | 両テーブルの UPDATE・DELETE・TRUNCATE を拒否。同じステップの 2 件目の記録を DB が拒否 | NFR-002 |
| TC-083 | 履歴が順番どおりに並び、ステップ、行使した役割、名前、コメントが正しい | REQ-010 |
| TC-084 | 詳細の残りステップ、可能な操作、職務分掌の表示。承認後にルートを変更しても `steps` は変わらない | REQ-009, 014 |
| TC-085 | 基本設計書：設計書がなければ提出は 409。あれば記録に設計書 ID が残り、承認・差戻しをしても要件の状態は変わらない | REQ-007, 010 |
| TC-086 | ゲート判定：未提出、一部承認、承認完了の理由と残りステップ | REQ-009 |

## 12. 制約
- PM が 2 人いるとき、1 人が画面を見ている間にもう 1 人が要件を修正すると、修正後の内容が提出される。`row_version` は成果物の状態だけを表すためである。承認者は提出された内容を見て判断するので、承認結果には影響しない。
- 以前の回次のスナップショットは保存するが、見る画面はない。
- 承認者に通知を送らない。
- 承認済みの成果物は元に戻せない（DQ-009）。

## 13. 変更履歴
| 版数 | 日付 | 内容 | 承認 |
|---|---|---|---|
| v0.1 | 2026-12-25 | 草案 | - |
| v1.0 | 2026-12-25 | 承認 | 本人（insectwood） |
| v1.1 | 2026-12-26 | 実装前の確認を反映：詳細に `current_design_document_id`、履歴に `design_document_id` を追加し、5 章にケース 6 を追加した（TC-077 は 6 ケース）。`steps[].approved_by` が表示名であること、対象がない条件の `targets` が空の配列であることを明記し、根拠文書を基本設計 v1.6 に更新した | 本人（insectwood） |
| v1.2 | 2026-12-26 | S7.5 詳細設計を反映：10 章の押印欄、状態ごとのボタン、ウィンドウに戻ったときの更新（韓国語版で承認） | 本人（insectwood） |
