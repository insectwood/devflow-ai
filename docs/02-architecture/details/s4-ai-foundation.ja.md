# S4 詳細設計：AI 基盤

- 版数：v1.2
- 状態：承認済み（2026-12-24、承認者 本人（insectwood））
- 翻訳：2026-12-28 に韓国語版から翻訳しました
- 対象：REQ-011、REQ-012、NFR-001（ログのマスキング、API キー）、NFR-002（実行ログ）、NFR-003、NFR-005（ダミー LLM、キーなしでの起動）
- 根拠：基本設計 v1.4（2.3、DES-SCR-009、DES-API-034·035、DES-DB-013~015、5.4、DES-FLW-001、7～9 章）、ADR-0002
- 承認後、英語・日本語の内容は PR の説明に残します。（翻訳時の注記：これは実施できなかったため、翻訳版をリポジトリに追加しました。）

## 1. 範囲
**作るもの**：LLM の呼び出し、実行管理（オーケストレーター）、検証・再試行、実行ログと画面、呼び出し上限、ダミー LLM、ログのマスキング。
**作らないもの**：要件分析 Agent とプロンプト・スキーマ（S5）、設計生成 Agent（S7）。S4 では**テスト用の Agent** で動作を確認し、画面に実行ボタンはありません。

量が多いため、PR を 2 つに分けます。

| PR | 内容 | テスト |
|---|---|---|
| **S4-1** LLM 呼び出し | `llm` パッケージ、ダミー LLM、設定、ログのマスキング、実際の呼び出しの確認 | TC-035~040 |
| **S4-2** 実行管理 | `agent`・`audit` パッケージ、テーブル、上限、API、画面 | TC-041~056 |

## 2. 全体の流れ
```
[開始] 短いトランザクション：プロジェクトをロック → 実行中の確認 → 実行を記録 → ゲートを確認 →「実行中」を表示
   ↓ コミット（ロックと DB 接続を解放する）
[呼び出し] トランザクションなし、最大 3 回
   プロンプト作成 → 上限の確認 → LLM 呼び出し → 形式の検証 → 参照の検証 → 試行を記録
         ↑________ 失敗した場合はエラー内容を付けて再試行 ________|
   ↓
[終了] 短いトランザクション：プロジェクトをロック → 自分の実行かを確認 → 結果を保存 →「実行中」を解除
```

## 3. S4-1：LLM 呼び出し（`llm` パッケージ）

### 3.1 インターフェース
| 名前 | 内容 |
|---|---|
| `LlmClient` | `LlmResponse complete(LlmRequest)`、`String model()`、`boolean isConfigured()`（キーがなければ false。S4-2 の 503 の判定に使用）。1 回の呼び出しは HTTP リクエストも 1 回 |
| `LlmRequest` | agentType、system、user、maxTokens、timeout |
| `LlmResponse` | text、stopReason、inputTokens、outputTokens |
| `LlmException` | 失敗の分類、retry-after、inputTokens、outputTokens（応答に使用量がなければ null） |

Anthropic SDK の型は `llm` パッケージの外に出しません。`llm` を参照するのは `agent` のみです。

### 3.2 Anthropic の実装
- SDK `anthropic-java` は **3.27.0** に固定し、`maxRetries(0)` とします。API キーとアドレスはアプリの設定から直接指定し、`fromEnv()` は使いません。
- モデルは **`claude-sonnet-5-6`** です。このモデルは thinking（回答前の思考）を無効にできないため、次を守ります。
  - 応答が thinking ブロックで始まる場合があるため、最初のブロックを回答と見なさず、**text ブロックのみ**を集めます。thinking の内容は保存しません。
  - thinking も `max_tokens` を使うため、余裕を持たせます。
  - effort は `medium` を明示します（設定値）。temperature などのサンプリング項目は送りません。
- 応答を解釈する前に `stop_reason` を確認します。

| 状況 | 分類 | 再試行 |
|---|---|---|
| 正常終了（`end_turn`） | 成功 | - |
| `max_tokens` | TRUNCATED | する（簡潔に書く指示を追加） |
| `refusal` | REFUSAL | しない |
| その他の stop_reason | CLIENT_ERROR | しない |
| 429 | API_RATE_LIMIT | する |
| 5xx（529 を含む） | API_5XX | する |
| 接続の失敗 | NETWORK | する |
| タイムアウト | TIMEOUT | する |
| その他の 4xx | CLIENT_ERROR | しない |
| 読み取れない 2xx 応答 | INVALID_RESPONSE | する |

### 3.3 ダミー LLM
- `LLM_MODE=fake` の場合は API キーなしで動作し、ログのモデル名は `fake` です。
- 分析結果にはそのプロジェクトの要件番号が入る必要があるため、完全に固定した回答は使えません。`llm` に `FakeResponder` インターフェースを置き、各 Agent が入力に合った回答を作ります（S5、S7）。
- 画面とログで、ダミーであることが分かるようにします。

### 3.4 設定
| 項目 | 既定値 | 環境変数 |
|---|---|---|
| モード | `anthropic`（`anthropic` / `fake`。それ以外の値は起動を中止） | `LLM_MODE` |
| API キー | なし（なくても起動する） | `ANTHROPIC_API_KEY` |
| モデル / effort | `claude-sonnet-5-6` / `medium` | - |
| 出力の上限 `max_tokens` | 16,000（暫定） | - |
| 入力の上限 | 80,000 文字（暫定） | - |
| 1 日の呼び出し上限（プロジェクトごと） | 30 回 | - |
| 1 回 / 実行全体の時間制限 | 120 秒 / 240 秒 | - |

- 入力の上限の根拠：要件 30 件 × 原文 2,000 文字 = 60,000 文字に、タイトル、受入条件、指示文を加えた値です。
- 出力の上限と effort は、S5 で実際の分析の時間と長さを測って確定します（DQ-010 と合わせて）。

### 3.5 ログのマスキング（NFR-001）
ログの**メッセージと例外の内容**の両方で、次の値を `***` に置き換えます：Anthropic の API キー（`sk-ant-` で始まるもの）、`Authorization` と `x-api-key` の値、`devflow_token` と `XSRF-TOKEN` クッキーの値、`Cookie`・`Set-Cookie` ヘッダーの値、JWT 形式の文字列、`password` 項目の値。プロンプトと LLM の回答の本文はログファイルに残しません。マスキングのコードは `logging` パッケージに置きます。

### 3.6 実際の呼び出しの確認
`@Tag("live")` のテスト 1 つで確認します。通常のビルドと CI からは除外し、本人がキーを設定してから直接実行します。架空の日本語の要件文を送り、**文字数に対するトークン数**と所要時間を出力します。結果は AI 活用記録に残します。

## 4. S4-2：実行管理（`agent` パッケージ）

### 4.1 Agent が決めること
`Agent<I, O>`：種類、実行前の確認と入力の読み込み、入力の要約、プロンプト、JSON スキーマ、参照の検証、結果の保存。順序・再試行・記録・上限はすべてオーケストレーターが担当します。

### 4.2 開始（A）
1. API キーがなければ（`anthropic` モード）503 LLM_NOT_CONFIGURED。実行は記録しません。
2. `ProjectAccess.lockForChange` でロックし、PM 役割を再確認します。
3. 有効な実行があれば 409 RUN_IN_PROGRESS。記録しません。
4. 事前条件のエラー（成果物のロックなど）は Agent が例外で通知します。記録しません。
5. `agent_runs` に記録し、ゲートを確認します。違反の場合は `REJECTED_GATE` を記録して 409 GATE_NOT_PASSED（`details` に `reason`、`remaining_steps[]`、基本設計 8 章）。
6. `active_run_id` と期限（現在 + 300 秒）を保存してコミットします。

> **注意**：ゲート違反をトランザクションの中で例外として送出すると、記録も取り消されます。結果を**コミットした後で**例外を送出します（TC-048）。

### 4.3 呼び出し（B）
- トランザクションの外で実行します。呼び出し中はロックも DB 接続も保持しません。トランザクションの中でオーケストレーターを呼ぶと、エラーで防ぎます。
- **上限の確認**は毎回呼び出しの直前に、完成したプロンプトで行います。
  - 入力の上限超過：400 INPUT_TOO_LARGE
  - 1 日の上限超過：429 LIMIT_EXCEEDED。`agent_run_attempts` を `Asia/Tokyo` の日付で数えます。ダミー LLM も数えます
  - 最初の試行の前であれば `REJECTED_LIMIT` で終了し、400/429 を返します。再試行の前であれば `FAILED` で終了し、502 AGENT_FAILED を返します。どの上限かは `reason_code` に残します
  - 入力の上限は、system と user を合わせた文字数で数えます
- **時間**：1 回の制限は、120 秒と残り時間の短い方です。再試行の待ち時間は `retry-after`（最大 30 秒）、なければ 2 秒、4 秒です。待った後の残り時間が 30 秒より短い場合は再試行しません。
- **形式の検証**：回答全体を囲むコードブロックの記号があれば 1 回外して JSON として読みます。スキーマにない項目は拒否します。読み取れない回答も SCHEMA_INVALID です。
- **再試行のプロンプト**：最初のプロンプトに検証エラー（最大 10 件）を付けます。前の回答の本文は入れません。
- 試行ごとにすぐ記録します。記録に失敗した場合は実行を停止します。

### 4.4 終了（C）
1. プロジェクトをロックし、ロックを取得した後で、`active_run_id` がこの実行であることと、期限が過ぎていないことを、開始時と同じ `Clock` で確認します。どちらかでも満たさない場合（期限切れだが新しい実行がない場合を含む）は、`DISCARDED` を記録して 409 RUN_DISCARDED（`details` に `run_id`）を返します。業務データと他の実行の表示には触れず、表示がまだこの実行のものであれば解除します。期限が切れると要件の更新と申請が可能になり、古い結果が保存されたり、レビュー中の文書が変わったりする可能性があるためです。
   - `DISCARDED` もトークンの合計は記録し、`reason_code` と `output_json` のみを空にします。トークンの合計は分かる値だけを足し、1 つもなければ NULL です。
   - 終了時には PM 役割を再確認しません。実行中に役割を失っても結果は保存します。
2. 成功の場合は、Agent の結果の保存と `SUCCEEDED` の記録を 1 つのトランザクションで処理します。
3. 失敗の場合は `FAILED` または `REJECTED_LIMIT` を記録します。応答は 502 AGENT_FAILED、`details` は `{"run_id": "..."}` です。
4. 結果の保存中のエラーや想定外のエラーが発生した場合は、そのトランザクションを取り消し、**新しいトランザクション**で `FAILED` を記録して実行の表示を解除します。解除しないと、期限まで プロジェクトを更新できません。

### 4.5 プロンプトに入れるユーザー入力
ユーザーが書いた文章は JSON に変換して区切りタグの中に**データとして**入れ、その中の指示には従わないことを明記します。`<` と `>` は `\u003c`、`\u003e` に置き換え、ユーザーが閉じタグを偽装できないようにします。これでプロンプトインジェクションを完全には防げないため、形式・参照の検証と人間の承認を併用します。

## 5. DB：`V5__create_agent_runs.sql`
| テーブル | 列 |
|---|---|
| agent_runs | id, project_id, agent_type(REQUIREMENT/DESIGN), purpose, requested_by, model, input_summary, started_at, created_at |
| agent_run_attempts | id, agent_run_id, attempt_no(1~3), failure_class（成功の場合は NULL）, validation_message, input_tokens, output_tokens, started_at, finished_at, created_at |
| agent_run_results | id, agent_run_id(UNIQUE), status, **reason_code**, output_json, total_input_tokens, total_output_tokens, finished_at, created_at |

- 3 つのテーブルはすべて**追記のみ**です。S2 で作ったトリガー関数を使います。
- `input_summary` は件数と番号、文字数のみを保持し、原文は入れません。最大 500 文字です。
- `validation_message` は位置と違反したルールのみを保持します。最大 1,000 文字です。呼び出しが失敗してトークン数が分からない場合は NULL です。
- **`reason_code`**（基本設計 v1.3 に反映）：これがないと、上限超過が入力によるものか 1 日の回数によるものか、時間が足りなかったのかが記録に残りません（REQ-012 は失敗理由の記録を求めています）。値：GATE_NOT_PASSED、INPUT_TOO_LARGE、LIMIT_EXCEEDED、TIME_LIMIT、INTERNAL_ERROR、または最後の試行の失敗の分類。
- `purpose` は Agent が決める短いコードです（例：`REQUIREMENT_ANALYSIS`、50 文字以内）。画面は、知っているコードであれば日本語に置き換えて表示します。
- インデックス：`agent_runs(project_id, started_at)`。試行は UNIQUE(agent_run_id, attempt_no) がインデックスの代わりになります。

## 6. API と画面
| ID | 応答 |
|---|---|
| 034 `GET /api/projects/{id}/agent-runs` | 新しい順 `[{id, agent_type, purpose, requested_by_name, model, status, reason_code, attempt_count, total_input_tokens, total_output_tokens, started_at, finished_at}]` |
| 035 `GET /api/agent-runs/{id}` | 上の項目 + `input_summary`、`attempts[]`、`output`、`output_hidden` |

- `status`：結果があればその値です。なければ、有効な `active_run_id` と同じ場合は RUNNING、それ以外は INTERRUPTED です。
- 役割が **VIEWER のみ**のメンバーには、`output` と各試行の `validation_message` を渡さず、`output_hidden: true` で知らせます。
- `/api/agent-runs/{id}` は S3 と同じ方式でアクセス検査を通ります。TC-028 が自動で確認します。
- 画面（DES-SCR-009）：`/projects/{id}/agent-runs` に一覧を表示し、項目を開くと試行ごとの結果を表示します。プロジェクト詳細から移動します。日付と数値はロケールの形式で表示します（NFR-008）。

## 7. クラスと依存の向き
| パッケージ | 内容 | 参照するパッケージ |
|---|---|---|
| llm | `LlmClient`、Anthropic の実装、ダミーの実装、`LlmException`、設定 | なし |
| logging | ログのマスキング | なし（業務パッケージを参照しません） |
| audit | 実行・試行・結果の記録、1 日の回数の計算、参照 | project、auth |
| agent | `Agent`、`AgentOrchestrator`、スキーマ検証、プロンプトの部品 | llm、audit、project |
| project | 実行中表示の保存・確認・解除を追加 | （変更なし） |
| web | `AgentRunController`、インターセプターの拡張、エラーの変換 | |

時間と待機は `Clock` と待機のインターフェースに分離し、テストが実際に待たないようにします。

## 8. テスト
### S4-1
| ID | 内容 | 根拠 |
|---|---|---|
| TC-035 | 模擬 HTTP サーバーが 429、500、529、400、タイムアウト、接続の切断、読み取れない 2xx 応答を返すとき、**リクエストはそれぞれちょうど 1 回**で、分類が正しい | REQ-012, NFR-003 |
| TC-036 | thinking ブロックで始まる応答から text のみを読む。`max_tokens`、`refusal`、未知の stop_reason の分類 | REQ-012 |
| TC-037 | リクエストにモデル、max_tokens、effort があり、サンプリング項目がない | NFR-003 |
| TC-038 | キーがなくても起動する。fake モードはキーなしで応答し、モデル名が `fake`。不正なモードは起動に失敗 | NFR-005 |
| TC-039 | 3.5 の値がログのメッセージと例外の内容でマスクされる | NFR-001 |
| TC-040 | （live、直接実行）実際の呼び出しが 1 回成功し、トークンの比率を出力 | REQ-011 |

### S4-2
| ID | 内容 | 根拠 |
|---|---|---|
| TC-041 | 成功すると実行・試行・結果が記録され、トークンの合計が正しく、実行の表示が解除される | REQ-011 |
| TC-042 | 最初の回答が形式違反の場合、エラーを付けて再試行し成功する。試行 2 件を記録 | REQ-012 |
| TC-043 | 3 回とも違反の場合は FAILED、502、業務データは保存されない | REQ-012 |
| TC-044 | 失敗の分類ごとの再試行の有無と呼び出し回数が表のとおり | REQ-012 |
| TC-045 | 入力の上限と 1 日の上限を超えた場合は**呼び出さない**。再試行の前の超過は FAILED。東京の日付の境界 | NFR-003 |
| TC-046 | 待ち時間（retry-after、2 秒・4 秒）と全体の時間制限 | REQ-012 |
| TC-047 | 同時に開始すると 1 つだけが実行され、もう一方は 409 で記録なし。ロック待ちの間に PM 役割を失うと 403 | REQ-012 |
| TC-048 | ゲート違反は 409 で、**REJECTED_GATE の記録が残る**。呼び出しなし | REQ-009, 011 |
| TC-049 | 期限切れの後に新しい実行が始まると、前の実行は DISCARDED、新しい実行の表示は維持。期限切れで新しい実行がなくても DISCARDED とし、業務データは保存されず表示を解除 | REQ-012 |
| TC-050 | LLM の呼び出し中に DB 接続とロックを保持しない | REQ-012 |
| TC-051 | 結果の保存中にエラーが発生すると保存が取り消され、FAILED を記録し、実行の表示を解除 | REQ-012 |
| TC-052 | 3 つのテーブルの UPDATE・DELETE・TRUNCATE を拒否 | NFR-002 |
| TC-053 | ログの参照：RUNNING・INTERRUPTED の区別、非メンバーは 404、VIEWER には本文を表示しない | REQ-011 |
| TC-054 | キーがなければ 503 で記録なし | NFR-005 |
| TC-055 | ユーザー入力に閉じタグや指示文があっても、データの領域から出ない | REQ-012 |
| TC-056 | コードブロックで囲んだ JSON は合格、前後に他の文章があると SCHEMA_INVALID、スキーマにない項目は拒否 | REQ-012 |

API がまだないため、HTTP の応答はテスト専用のコントローラーで確認します。

## 9. 文書への反映
- 基本設計 v1.3：`logging` パッケージを追加（2.1、2.3）、DES-FLW-001 の分類表に INVALID_RESPONSE を追加、DES-DB-015 に `reason_code` を追加、5.3 の試行のインデックスを UNIQUE で代替、7 章のスキーマ確定の時期を S4 から S5（分析）・S7（設計）に変更、9 章の NFR-005 の「固定された応答」を「入力に合わせた定型の応答」に変更
- ADR-0002：モデル `claude-sonnet-5-6` と SDK 3.27.0 を確定として記録
- `.env.example`、compose、README：`LLM_MODE`、`ANTHROPIC_API_KEY`

## 10. 完了条件
- TC-001~056 が合格し（TC-040 は直接実行）、CI が成功する
- キーなしで `docker compose up` により起動し、既存の機能が動作する
- トレーサビリティ表の REQ-011、012 と関連する NFR を更新する

## 変更履歴
| 版数 | 日付 | 内容 | 承認 |
|---|---|---|---|
| v1.0 | 2026-12-24 | 最初の承認 | 本人（insectwood） |
| v1.1 | 2026-12-24 | S4-1 の実装前の確認事項を反映：マスキングのコードは `logging` パッケージ（3.5、7 章）、`LlmClient.isConfigured()`（3.1）、`LlmException` のトークン数（3.1）、失敗の分類 INVALID_RESPONSE と TC-035 の補強（3.2、8 章）、`Cookie`・`Set-Cookie` のマスキング（3.5） | 本人（insectwood） |
| v1.2 | 2026-12-24 | S4-2 の実装前の確認を反映：期限切れの実行は新しい実行がなくても破棄（4.4、TC-049）、再試行前の上限超過の応答（4.3）、`purpose` の値（5 章）、DISCARDED のトークン合計と終了時に役割を確認しないこと（4.4）、ゲートの 409 の `details`（4.2） | 本人（insectwood） |
