# DevFlow AI

[English](README.md) | 日本語

要件定義と基本設計の下書きを AI エージェントが作り、人が承認しなければ次の工程に進めない、SI の上流工程向け業務システムです。

![デモ：30 件の要件を AI が分析して矛盾を指摘する。受入条件がないと承認を申請できず、直前のステップを承認した人は次を承認できない。差戻し後に PM が要件を直して再び分析し、3 段階の承認を経て、基本設計とトレーサビリティ表が生成される](docs/assets/demo.gif)

*実際の AI の結果を録画しています（AI 分析 2 回、基本設計の生成 1 回。2 回目の分析は、差戻し後に要件を直してから実行）。AI の待ち時間と、繰り返しの操作（残りの受入条件候補の採用は API で処理）はカットしています。*

- **AI は間違える前提で作る**：形式・参照の検証、再試行、呼び出し上限、実行ログ
- **決めるのは人**：多段階承認、職務分掌（直前のステップを承認した人は次を承認できない）、差戻し
- **追跡できる**：要件 → 設計項目のトレーサビリティ
- **効果を確かめる**：プロンプトの 2 つの版を、どちらか分からないようにして 5 回ずつ評価。差は確認できず、「改善した」とは書いていません（[評価結果](docs/05-test/eval-results/2026-12-27-analysis-v0.1-v0.2/README.ja.md)）

`Java 21` `Spring Boot 4.2` `Spring Security (JWT)` `PostgreSQL` `Flyway` `React` `TypeScript` `Docker Compose` `GitHub Actions` `Testcontainers` `Anthropic Java SDK`

個人で作成したポートフォリオです。データはすべて架空のものです。

## このリポジトリで示すこと
| テーマ | 内容 |
|---|---|
| AI オーケストレーション | 役割を分けたエージェント（要件分析、基本設計）を工程の状態に応じて実行します。ゲートを通過していなければ実行しません |
| 承認と職務分掌 | PM → PMO → 顧客の承認経路（プロジェクトごとに設定）、差戻し、回次ごとの履歴、申請時点の要件の保存 |
| AI を使った開発プロセス | 要件 → 設計 → 実装 → テストを ID で対応づけ、人の承認を経て進めました。AI の活用記録も公開しています |

## 構成と処理の流れ
```mermaid
flowchart LR
  B["ブラウザ<br/>React SPA"]
  subgraph DC["Docker Compose"]
    APP["app<br/>Spring Boot + SPA"]
    DB[("PostgreSQL")]
  end
  LLM["Anthropic API"]
  B -->|HTTP / JSON| APP
  APP --> DB
  APP -->|HTTPS| LLM
```

```mermaid
flowchart LR
  R["要件の登録"] --> A["AI 分析<br/>指摘・受入条件の候補"]
  A --> S["人が候補を採用"]
  S --> G1{"要件定義の承認<br/>多段階"}
  G1 -->|差戻し| S
  G1 -->|承認| D["AI が基本設計を生成<br/>トレーサビリティ表"]
  D --> G2{"基本設計の承認<br/>多段階"}
  G2 -->|差戻し| D
```

## AI が間違えたときの備え
| 起こり得ること | 対策 |
|---|---|
| 決められた形式ではない回答 | JSON スキーマで検証し、合わなければ理由を添えて再試行します（最大 2 回） |
| 存在しない要件を指す回答 | 参照を検証し、合わなければ再試行します |
| 要件にない内容を作り出す | **検証では検出できません。** AI の結果は下書きで、人が採用して承認するまで確定しません |
| 費用と時間の膨張 | 入力の上限、プロジェクトごとの 1 日の呼び出し上限、呼び出しと実行の制限時間 |
| 何が起きたか分からない | 実行、試行、結果、トークン数をログに記録します。DB 側で更新と削除を禁止しています |
| 前の工程が終わる前の実行 | ゲートで拒否し、拒否したことも記録します |

## 評価の結果と限界
架空の要件 30 件に意図的に 13 件の問題を入れ、分析プロンプトの v0.1 と v0.2 を 5 回ずつ実行しました（`claude-sonnet-5-6`、2026-12-27）。

| | v0.1 | v0.2 |
|---|---|---|
| 形式と参照の検証を通過して成功した実行 | 5/5 | 5/5 |
| 入れた問題を指摘できた数 | 60/65 | 61/65 |
| 種類（矛盾・曖昧・漏れ）まで一致した数 | 55/65 | 57/65 |

- **2 つの版の差は確認できませんでした。**
- 「値引き率は自由」と「10% を超える値引きは承認が必要」の矛盾は、10 回のうち一度も矛盾に分類されませんでした。
- 判定も AI（別の Claude セッション）が行いました。人が確認したのは 130 件中 26 件です。
- サンプルは 1 つだけで、問題も自分で作ったものです。ほかの要件でも同じ結果になるとは言えません。

判定方法とすべての値は[評価結果](docs/05-test/eval-results/2026-12-27-analysis-v0.1-v0.2/README.ja.md)にあります。

### テスト
| | 結果 |
|---|---|
| バックエンドの自動テスト | 304 件成功 |
| フロントエンドの自動テスト | 7 件成功 |
| 主な参照 API の応答時間（p95、プロジェクト 20 件・要件 100 件、ローカル環境） | 最大 13.8 ms |

詳しくは[テスト結果報告書](docs/05-test/test-report.ja.md)を参照してください。

## 動かし方
必要なものは Docker（Compose を含む）だけです。リポジトリの取得には git を使います。**API キーがなくても、まずダミー AI で試せます。** ダミー AI の結果には、画面に「ダミー」と表示されます。

### 1. 取得する
```
git clone https://github.com/insectwood/devflow-ai.git
cd devflow-ai
```

### 2. 設定ファイルを作る（シークレットは自動生成、ダミー AI）
Windows（PowerShell）
```powershell
function New-Secret($bytes) {
  $b = New-Object byte[] $bytes
  [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b)
  -join ($b | ForEach-Object { $_.ToString('x2') })
}
(Get-Content .env.example -Raw) `
  -replace '(?m)^DB_PASSWORD=', "DB_PASSWORD=$(New-Secret 24)" `
  -replace '(?m)^JWT_SECRET=', "JWT_SECRET=$(New-Secret 32)" `
  -replace '(?m)^DEMO_PASSWORD=', "DEMO_PASSWORD=$(New-Secret 8)" `
  -replace '(?m)^LLM_MODE=', 'LLM_MODE=fake' |
  Set-Content .env -Encoding ascii
Select-String '^DEMO_PASSWORD=' .env
```
macOS / Linux
```bash
sed -e "s/^DB_PASSWORD=/&$(openssl rand -hex 24)/" \
    -e "s/^JWT_SECRET=/&$(openssl rand -hex 32)/" \
    -e "s/^DEMO_PASSWORD=/&$(openssl rand -hex 8)/" \
    -e "s/^LLM_MODE=/&fake/" .env.example > .env
grep '^DEMO_PASSWORD=' .env
```
最後の行に表示される値が、デモ用アカウントのパスワードです。このコマンドは `.env` を新しく作るため、すでにある場合は上書きします。

### 3. 起動してデモデータを入れる
```
docker compose up -d --build
docker compose --profile demo run --rm demo
```
http://localhost:8080 を開いてログインします。初回のビルドには数分かかります。

パスワードは 4 つのアカウントで共通で、手順 2 の最後に表示された DEMO_PASSWORD の値です。もう一度表示するには、PowerShell: `Select-String '^DEMO_PASSWORD=' .env` / macOS / Linux: `grep '^DEMO_PASSWORD=' .env`

| ログイン ID | 役割 |
|---|---|
| `demo-pm` | PM：要件の管理、AI の実行、申請、1 段目の承認 |
| `demo-pmo` | PMO：2 段目の承認 |
| `demo-customer` | 顧客：最後の承認 |
| `demo-viewer` | 閲覧者：参照のみ |

プロジェクト「受発注システム刷新」に要件が 30 件入っています。分析 → 受入条件の採用 → 申請 → 承認 → 基本設計の生成の順に、実際に操作できます。

### 4. 実際の AI に切り替える
`.env` に `ANTHROPIC_API_KEY` を設定し、`LLM_MODE=anthropic` に変えてから、もう一度 `docker compose up -d` を実行します。利用料がかかります（上の評価では、分析 1 回が約 0.084 ドル、基本設計の生成 1 回が約 0.072 ドルでした）。

### 終了する
```
docker compose down        # データは残ります
docker compose down -v     # データも削除します
```

## AI と人の役割分担
| 作業 | 案の作成 | 決定と確認 |
|---|---|---|
| 要件定義書、基本設計書、詳細設計の下書き | すべて設計用の Claude セッションが作成 | 人が質問に答え、選び、承認 |
| 実装と単体テスト | 実装用の Claude Code セッション。設計の抜けはコードを書く前に指摘 | 人が承認 |
| レビュー、評価の判定 | 別の Claude セッション | 人が修正の要否と結論を承認 |
| 実際の AI を呼ぶテストと評価の実行、マージ | — | 人 |

承認前の設計は実装しないといったルールは[作業ルール](CLAUDE.md)に、各作業で誰が何を見つけて決めたか、AI がどこで間違えたかは [AI 活用記録](docs/ai-log/)にまとめています。

## ドキュメント、制約、ロードマップ
- [要件定義書](docs/01-requirements/01-requirements.ja.md)、[基本設計書](docs/02-architecture/02-basic-design.ja.md)（ERD と API 仕様を含む）
- [詳細設計](docs/02-architecture/details/)
- [トレーサビリティ表](docs/05-test/traceability.ja.md)、[テスト結果報告書](docs/05-test/test-report.ja.md)
- [ADR](docs/06-decisions/)、[開発の進め方](docs/process/workflow.ja.md)

**制約**
- 画面は日本語のみ対応しています。
- 画面部品の自動テスト、長い原文、同時アクセスの負荷、Chrome 以外のブラウザは検証していません。
- ローカル環境での実行（HTTP）を前提としています。

| 段階 | 内容 | 状態 |
|---|---|---|
| MVP | 認証、プロジェクト、要件、AI 分析、AI による基本設計の生成、トレーサビリティ表、承認ゲート | 完了 |
| 第 2 段階 | テスト設計（QA エージェント）、AWS へのデプロイ（ECS / RDS / S3 / CloudFront、Terraform）、ダッシュボード | 予定 |
