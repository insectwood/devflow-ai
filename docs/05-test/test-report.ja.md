# テスト結果報告書（DevFlow AI）

- 文書 ID：test-report
- 版数：v1.1
- 状態：承認済み（2026-12-28、韓国語版で承認）
- 根拠文書：01-requirements v1.0、02-basic-design v1.10、traceability v1.15

## 1. 対象と環境
- 対象コード：`66442bb075c28f23721172de21a984820dac3233`。これより後のコミットは文書の変更のみです。
- 実施日：2026-12-28（別の日付を記した項目を除きます）
- 環境：Windows 11、JDK 21.0.10、Docker 29.10.2、Docker Compose 5.8.1、PostgreSQL 18.7。フロントエンドは `node:24.24-alpine` のコンテナで実行しました

## 2. 結果の概要
| 項目 | 結果 |
|---|---|
| バックエンドの自動テスト | 304 件成功、失敗 0、エラー 0、スキップ 0 |
| フロントエンドの自動テスト | 7 件成功、失敗 0 |
| フロントエンドの lint（oxlint） | 警告 0、エラー 0 |
| フロントエンドのビルド | 成功 |
| ビルド成果物のキー検査（TC-111） | ファイル 65,982 件、入れ子の jar 117 件、ブラウザ向けファイル 3 件。検出 0 件 |
| 応答時間（TC-109） | 15 の API すべてで p95 が 1 秒未満 |

- バックエンドの 304 件には、実際の AI を呼ぶテスト（`live`、`eval`）と評価の集計タスク（`eval-report`）は含まれません。
- 実際の AI を使う TC-040、TC-070、TC-100 は、本人が 2026-12-26 に実行して成功しました。今回は再実行しておらず、それ以降のコードでは確認していません。

### 応答時間（TC-109）
条件：プロジェクト 20 件、要件 100 件、API ごとに 20 回、ローカルの Docker、ダミー AI で作成したデータ。

| API | p95（ms） | 最大（ms） |
|---|---|---|
| GET /api/me | 2.3 | 2.9 |
| GET /api/projects | 6.1 | 6.8 |
| GET /api/projects/{id} | 5.8 | 9.3 |
| GET /api/projects/{id}/members | 5.7 | 6.6 |
| GET /api/projects/{id}/approval-routes | 5.3 | 5.5 |
| GET /api/projects/{id}/requirements | 4.7 | 5.0 |
| GET /api/projects/{id}/analysis-runs | 7.6 | 8.8 |
| GET /api/analysis-runs/{runId} | 13.8 | 14.8 |
| GET /api/projects/{id}/deliverables | 3.8 | 4.9 |
| GET /api/deliverables/{id} | 6.8 | 8.1 |
| GET /api/deliverables/{id}/approval-records | 7.8 | 8.0 |
| GET /api/designs/{designId} | 9.5 | 14.1 |
| GET /api/designs/{designId}/traceability | 7.2 | 9.3 |
| GET /api/projects/{id}/agent-runs | 5.9 | 6.9 |
| GET /api/agent-runs/{runId} | 6.7 | 10.8 |

ダミー AI の設計書は実際より小さいため、設計書の参照の値は実データより小さく出ている可能性があります。

## 3. テストケース
確認方法：**自動** = 2 章の自動テスト、**本人** = 本人が実施、**実行確認** = 実装セッションがコマンドを実行して確認。

| TC | 内容 | 要件 | 方法 | テストクラス | 結果 |
|---|---|---|---|---|---|
| 001 | アカウント登録、BCrypt ハッシュを保存 | REQ-001, NFR-001 | 自動 | AuthApiTests | 成功 |
| 002 | ID の重複、同時登録 | REQ-001 | 自動 | AuthApiTests | 成功 |
| 003 | 登録の入力規則 | REQ-001 | 自動 | AuthApiTests | 成功 |
| 004 | ログインと Cookie の属性 | REQ-001 | 自動 | AuthApiTests | 成功 |
| 005 | ログイン失敗の応答が同じ | REQ-001 | 自動 | AuthApiTests | 成功 |
| 006 | トークンなしのアクセスを拒否 | REQ-001 | 自動 | AuthApiTests | 成功 |
| 007 | 期限切れ・偽造トークンを拒否 | REQ-001 | 自動 | AuthApiTests | 成功 |
| 008 | CSRF ヘッダーのないリクエストを拒否 | NFR-001 | 自動 | AuthApiTests | 成功 |
| 009 | JSON 以外の登録・ログインを拒否 | NFR-001 | 自動 | AuthApiTests | 成功 |
| 010 | JWT_SECRET がないか短いと起動に失敗 | NFR-005 | 自動 | AuthPropertiesTests | 成功 |
| 011 | パスワードとトークンがログと応答にない | NFR-001 | 自動 | AuthApiTests | 成功 |
| 012 | 画面のパスと存在しない API の区別 | REQ-001 | 自動 | AuthApiTests | 成功 |
| 013 | ja と en のメッセージキーが一致 | NFR-008 | 自動 | messages.test | 成功 |
| 014 | プロジェクトの作成と初期値 | REQ-003, 014 | 自動 | ProjectApiTests | 成功 |
| 015 | 自分のプロジェクトだけが一覧に表示 | REQ-003 | 自動 | ProjectApiTests | 成功 |
| 016 | 非メンバーは 404 | REQ-002 | 自動 | ProjectApiTests | 成功 |
| 017 | PM 以外の変更は 403 | REQ-002, 003 | 自動 | ProjectApiTests | 成功 |
| 018 | 役割の追加、重複・存在しない ID | REQ-002 | 自動 | ProjectApiTests | 成功 |
| 019 | 最後の PM の削除を拒否 | REQ-002 | 自動 | ProjectConcurrencyTests | 成功 |
| 020 | 承認経路の規則と履歴 | REQ-014 | 自動 | ProjectApiTests | 成功 |
| 021 | レビュー中の経路変更を拒否 | REQ-014 | 自動 | ProjectApiTests | 成功 |
| 022 | 経路履歴の更新・削除を拒否 | NFR-002 | 自動 | ProjectPersistenceTests | 成功 |
| 023 | 作成に失敗した場合は何も残らない | REQ-003 | 自動 | ProjectPersistenceTests | 成功 |
| 024 | NUL 文字の入力を拒否 | REQ-001, 003 | 自動 | ProjectApiTests | 成功 |
| 025 | 要件の登録と採番 | REQ-004 | 自動 | RequirementApiTests | 成功 |
| 026 | 要件の入力規則 | REQ-004 | 自動 | RequirementApiTests | 成功 |
| 027 | 要件 API のアクセス制御 | REQ-002, 004 | 自動 | RequirementApiTests | 成功 |
| 028 | ID を受け取る API のアクセス確認 | REQ-002 | 自動 | AccessCoverageTests | 成功 |
| 029 | 修正すると DRAFT に戻り、受入条件を削除 | REQ-004, 006 | 自動 | RequirementApiTests | 成功 |
| 030 | 削除と番号の再利用禁止 | REQ-004 | 自動 | RequirementApiTests | 成功 |
| 031 | 要件数の上限と同時登録 | REQ-004 | 自動 | RequirementApiTests, RequirementConcurrencyTests | 成功 |
| 032 | レビュー中・承認後の変更を拒否 | REQ-004 | 自動 | RequirementApiTests | 成功 |
| 033 | AI 実行中の変更を拒否 | REQ-004 | 自動 | RequirementApiTests | 成功 |
| 034 | ロック待ちの間に権限を失う場合 | REQ-002 | 自動 | RequirementConcurrencyTests | 成功 |
| 035 | エラーの分類、リクエストは 1 回 | REQ-012, NFR-003 | 自動 | AnthropicLlmClientTests | 成功 |
| 036 | 応答内容と終了理由の分類 | REQ-012 | 自動 | AnthropicLlmClientTests | 成功 |
| 037 | LLM リクエストの設定値 | NFR-003 | 自動 | AnthropicLlmClientTests | 成功 |
| 038 | キーなしの起動、fake モード | NFR-005 | 自動 | LlmConfigTests | 成功 |
| 039 | ログのシークレットをマスク | NFR-001 | 自動 | LogMaskingTests | 成功 |
| 040 | 実際の呼び出し 1 回 | REQ-011 | 本人（live） | LlmLiveTests | 成功（2026-12-26） |
| 041 | 実行・試行・結果の記録 | REQ-011 | 自動 | AgentRunTests | 成功 |
| 042 | 形式違反の後の再試行が成功 | REQ-012 | 自動 | AgentRunTests | 成功 |
| 043 | すべて違反なら失敗し、保存しない | REQ-012 | 自動 | AgentRunTests | 成功 |
| 044 | 失敗分類ごとの再試行 | REQ-012 | 自動 | AgentRunTests | 成功 |
| 045 | 入力上限と 1 日の上限 | NFR-003 | 自動 | AgentRunTests | 成功 |
| 046 | 再試行の待ち時間と全体の制限時間 | REQ-012 | 自動 | AgentRunTests | 成功 |
| 047 | 同時の実行は 1 件だけ | REQ-012 | 自動 | AgentRunConcurrencyTests | 成功 |
| 048 | ゲート違反の拒否と記録 | REQ-009, 011 | 自動 | AgentRunTests | 成功 |
| 049 | 期限切れの実行結果を破棄 | REQ-012 | 自動 | AgentRunTests | 成功 |
| 050 | 呼び出し中は DB ロックを持たない | REQ-012 | 自動 | AgentRunTests | 成功 |
| 051 | 保存失敗時の処理 | REQ-012 | 自動 | AgentRunTests | 成功 |
| 052 | 実行ログの更新・削除を拒否 | NFR-002 | 自動 | AgentRunPersistenceTests | 成功 |
| 053 | ログの参照と権限 | REQ-011 | 自動 | AgentRunApiTests | 成功 |
| 054 | キーがなければ AI の実行は 503 | NFR-005 | 自動 | AgentRunTests | 成功 |
| 055 | 入力内の指示文はデータ領域にとどまる | REQ-012 | 自動 | AgentRunTests | 成功 |
| 056 | JSON 形式の確認 | REQ-012 | 自動 | AgentRunTests | 成功 |
| 057 | 分析結果の保存と ANALYZED | REQ-005 | 自動 | AnalysisTests | 成功 |
| 058 | 参照エラーは再試行 | REQ-005, 012 | 自動 | AnalysisTests | 成功 |
| 059 | スキーマ違反は再試行 | REQ-012 | 自動 | AnalysisTests | 成功 |
| 060 | 分析できない状態では拒否 | REQ-005 | 自動 | AnalysisTests | 成功 |
| 061 | 指摘のない分析 | REQ-005 | 自動 | AnalysisTests | 成功 |
| 062 | 再分析と履歴 | REQ-006 | 自動 | AnalysisTests | 成功 |
| 063 | 候補の採用 | REQ-006 | 自動 | AnalysisAdoptionTests | 成功 |
| 064 | 最新でない分析からの採用を拒否 | REQ-006 | 自動 | AnalysisAdoptionTests | 成功 |
| 065 | 修正した要件への採用を拒否 | REQ-006 | 自動 | AnalysisAdoptionTests | 成功 |
| 066 | 採用のロックと入力確認 | REQ-006 | 自動 | AnalysisAdoptionTests | 成功 |
| 067 | 分析 API のアクセス制御 | REQ-002, 005 | 自動 | AnalysisApiTests | 成功 |
| 068 | プロンプトの対象と入力上限 | REQ-005, NFR-003 | 自動 | AnalysisApiTests | 成功 |
| 069 | fake の分析応答の検証 | NFR-005 | 自動 | AnalysisApiTests | 成功 |
| 070 | 実際の分析（10 件、30 件） | REQ-005, NFR-003 | 本人（live） | AnalysisLiveTests | 成功（2026-12-26） |
| 071 | 申請とスナップショット | REQ-007 | 自動 | ApprovalApiTests | 成功 |
| 072 | 申請条件の違反を拒否 | REQ-007 | 自動 | ApprovalApiTests | 成功 |
| 073 | 状態遷移表 | REQ-007 | 自動 | DeliverableTests | 成功 |
| 074 | 多段階承認 | REQ-007 | 自動 | ApprovalApiTests | 成功 |
| 075 | 差戻しと再申請 | REQ-007, 010 | 自動 | ApprovalApiTests | 成功 |
| 076 | 差戻しコメントの規則 | REQ-007 | 自動 | ApprovalApiTests | 成功 |
| 077 | 職務分掌 | REQ-007 | 自動 | ApprovalRuleTests | 成功 |
| 078 | 承認の権限 | REQ-002, 007 | 自動 | ApprovalRuleTests | 成功 |
| 079 | 承認状態ごとのロック | REQ-004, 007, 014 | 自動 | ApprovalRuleTests | 成功 |
| 080 | 承認の同時実行 | REQ-007 | 自動 | ApprovalConcurrencyTests | 成功 |
| 081 | AI 実行中の申請を拒否 | REQ-007 | 自動 | ApprovalConcurrencyTests | 成功 |
| 082 | 承認記録の更新・削除を拒否 | NFR-002 | 自動 | ApprovalPersistenceTests | 成功 |
| 083 | 承認履歴の参照 | REQ-010 | 自動 | ApprovalApiTests | 成功 |
| 084 | 残りのステップと可能な操作 | REQ-009, 014 | 自動 | ApprovalApiTests | 成功 |
| 085 | 基本設計書の承認 | REQ-007, 010 | 自動 | ApprovalGateTests | 成功 |
| 086 | ゲートの判定 | REQ-009 | 自動 | ApprovalGateTests | 成功 |
| 087 | 設計書の生成と保存 | REQ-008 | 自動 | DesignApiTests | 成功 |
| 088 | 承認前の生成を拒否して記録 | REQ-009, 011 | 自動 | DesignRuleTests | 成功 |
| 089 | レビュー中・承認後の生成を拒否 | REQ-008 | 自動 | DesignRuleTests | 成功 |
| 090 | 設計の応答の検証と再試行 | REQ-008, 012 | 自動 | DesignRuleTests | 成功 |
| 091 | 未対応の要件を表示 | REQ-013 | 自動 | DesignApiTests | 成功 |
| 092 | 再生成の入力 | REQ-008 | 自動 | DesignInputTests | 成功 |
| 093 | 差戻しコメントを含める範囲 | REQ-008 | 自動 | DesignInputTests | 成功 |
| 094 | 承認されたスナップショットから生成 | REQ-008 | 自動 | DesignInputTests | 成功 |
| 095 | 追加指示の規則 | REQ-008 | 自動 | DesignInputTests | 成功 |
| 096 | 設計 API のアクセス制御 | REQ-002, 008 | 自動 | DesignApiTests | 成功 |
| 097 | 設計の申請から再承認まで | REQ-007, 008, 010 | 自動 | DesignFlowTests | 成功 |
| 098 | 生成に失敗しても既存の設計を維持 | REQ-008, 012 | 自動 | DesignRuleTests | 成功 |
| 099 | fake の設計応答の検証 | NFR-005 | 自動 | FakeDesignTests | 成功 |
| 100 | 実際の AI で全体の流れ | REQ-005, 007, 008, 013 | 本人（live） | DesignLiveTests | 成功（2026-12-26） |
| 101 | 状態ごとの画面操作の表示 | REQ-007 | 自動 | logic.test | 成功 |
| 102 | 印影の名前表示 | REQ-007 | 自動 | logic.test | 成功 |
| 103 | 指摘のグループと候補選択の保持 | REQ-005 | 自動 | logic.test | 成功 |
| 104 | 全画面を 2 つの幅で確認 | REQ-001~010, 013 | 本人 | - | 成功（2026-12-27） |
| 105 | 2 つのブラウザでの更新 | REQ-007 | 本人 | - | 成功（2026-12-27） |
| 106 | 繰り返し評価 | NFR-004 | 本人（eval） | EvaluationTests | 実施済み（2026-12-27）。合格基準なし |
| 107 | 評価の集計 | NFR-004 | 自動 | EvaluationMetricsTests, ResultFolderTests, EvaluationRunTests | 成功 |
| 108 | デモデータ | NFR-005 | 実行確認 | - | 成功 |
| 109 | 参照 API が 1 秒以内 | NFR-006 | 実行確認（スクリプト） | - | 成功 |
| 110 | 新しいフォルダーで README だけを見て実行 | NFR-005 | 本人 | - | 合格（2026-12-28） |
| 111 | ビルド成果物にキーがない | NFR-001 | 実行確認（スクリプト） | - | 成功 |
| 112 | 実在の会社・個人の情報がない | NFR-007 | 実行確認（検索） | - | 成功 |

- TC-001～103 と 107 の番号は、すべてテストコードに記載されています（範囲での記載を含みます）。見つからない番号はありません。人が確認する TC-104・105 にはテストコードがなく、TC-108～112 は自動テストではありません。突き合わせはテストコードに記載した番号で行い、各テストの内容が TC をすべて網羅するかは再レビューしていません。
- TC-101～105 の要件欄は、画面（DES-SCR-011）が扱う要件です。
- TC-112：管理対象の 413 ファイルを、メールアドレス、電話番号、郵便番号、会社形態の表記、PC のパスで検索し、0 件でした。作成者本人のコミット情報は除きます。
- TC-110：2026-12-28 に本人が新しいフォルダーに clone し、README だけを見て実行しました。4 つのアカウントのログイン、要件 30 件、ダミー AI の分析を確認しました。ただし、ログインのパスワードが何かを README ですぐに見つけられませんでした。README のログイン表の上にパスワードの説明と再表示のコマンドを追加しました。修正後の README での再実行はしていません。

## 4. AI 評価の概要
分析プロンプトの v0.1 と v0.2 を 5 回ずつ実行しました（2026-12-27）。入れた問題を指摘できた数は 60/65 と 61/65、種類まで一致した数は 55/65 と 57/65 で、2 つの版の差は確認できませんでした。判定は AI が行い、人が確認したのは 130 件中 26 件です。サンプルは 1 つです。詳細：[評価結果](eval-results/2026-12-27-analysis-v0.1-v0.2/README.ja.md)

## 5. 画面キャプチャ
2026-12-28 に実際の AI で実行したときの画面です。

### 5.1 AI が要件間の矛盾（REQ-009 と REQ-024 の締め時刻）を指摘する（REQ-005）
![AI が要件間の矛盾（REQ-009 と REQ-024 の締め時刻）を指摘する（REQ-005）](../assets/01-analysis.png)

### 5.2 受入条件がないと承認の申請が拒否される（REQ-007）
![受入条件がないと承認の申請が拒否される（REQ-007）](../assets/02-submit-refused.png)

### 5.3 直前のステップを承認した人は次を承認できない。ボタンは無効で、理由が表示される（REQ-007）
![直前のステップを承認した人は次を承認できない。ボタンは無効で、理由が表示される（REQ-007）](../assets/03-segregation.png)

### 5.4 差戻しとそのコメントが承認履歴に残る（REQ-007、010）
![差戻しとそのコメントが承認履歴に残る（REQ-007、010）](../assets/04-rejected.png)

### 5.5 3 段階の承認を経て承認済みになり、印影に承認者と日時が残る（REQ-007、010）
![3 段階の承認を経て承認済みになり、印影に承認者と日時が残る（REQ-007、010）](../assets/05-stamps.png)

### 5.6 承認された要件と設計項目の対応がトレーサビリティ表に表示される（REQ-013）
![承認された要件と設計項目の対応がトレーサビリティ表に表示される（REQ-013）](../assets/06-traceability.png)

## 6. 不具合
不具合管理表は設けていません。以下は AI 活用記録に記載したもののうち、コードの不具合と、誤った動作につながり得た設計の不具合を、レビュー・確認・自動テストで見つけて修正したものです。テストコードの誤り、確認手順の誤り、設計の単なる不明点や抜けは含めていません。

| 時点 | 内容 | 発見 | 対応 |
|---|---|---|---|
| S2 | 詳細設計のロック対象から役割の追加が漏れていた（設計） | 別の Claude セッションの設計レビュー | 修正 |
| S3 | エラーの `details` を配列としてのみ扱うコード（`LoginPage`）が変更一覧から漏れていた | 画面のビルド失敗 | 修正 |
| S4-1 | AI へのリクエストが 1 回ではなく 2 回送られる（`503` + `Retry-After: 0` で OkHttp が再送） | 自動テスト TC-035 | 修正 |
| S4-1 | 環境変数 `ANTHROPIC_LOG` により、SDK がリクエスト本文をマスクせず出力できる | 実装セッション | SDK のログを `OFF` に固定 |
| S4-2 | 期限切れの実行の古い結果が保存され得る（設計） | 実装セッションが状況を指摘し、別の Claude セッションが破棄を提案 | 実装に反映 |
| S7 | 共通のデータ規則により、追加指示や差戻しコメントが無視され得る（設計） | 実装セッション | 実装前に修正 |
| S7.5 | 設計のままでは、要件の修正後に申請の確認ダイアログが閉じず、未保存の候補選択が消え得る（設計） | 実装セッション | 実装前に修正 |
| S7.5 | 390px の画面での折り返し、狭い入力欄、接したボタン | 実装セッションの画面確認 | 修正 |
| S7.5 | 通信が切れた状態で保存すると画面が消え、未保存の入力が失われる | 別の Claude セッションのレビュー | 修正 |
| S7.5 | 上の修正で生じた不具合：遅れて届いた応答が上書きし、読み込み中で止まる | 別の Claude セッションの 2 回目のレビュー | 修正 |
| S8-1 | 評価ツール：ファイル置き換えの失敗、破棄された実行で中断、実行間の待ち時間なし、コード内の韓国語 | 別の Claude セッションのレビュー | 評価の実行前に修正 |

## 7. 確認していない範囲
- 画面部品の自動テスト
- 長い原文で実際の AI を実行する場合
- 同時アクセスの負荷。応答時間は 1 人の利用者が順に呼び出した値です
- Chrome 以外のブラウザ
- HTTPS 構成と AWS へのデプロイ
- 実際の AI を使うテスト（TC-040、070、100）の現在のコードでの再実行

## 8. 承認履歴
| 版数 | 日付 | 内容 | 承認者 |
|---|---|---|---|
| v1.0 | 2026-12-28 | テスト結果報告書。TC とテストクラスの突き合わせ、不具合の追加、画面キャプチャを条件に承認（韓国語版で承認） | 本人（insectwood） |
| v1.1 | 2026-12-28 | TC-110 の実行結果と README の修正を反映、トレーサビリティ表 v1.15（韓国語版で承認） | 本人（insectwood） |
