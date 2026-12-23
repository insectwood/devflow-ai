# DevFlow AI（仮称）

[English](README.md)

> 開発中。目標：2027-01-03 までに MVP を完成。

日本の SI 工程（要件定義 → 基本設計 → テスト設計）を AI エージェントが進め、各工程ゲートで人間が承認する業務システムです。

## このリポジトリが示すこと
- AI オーケストレーション：役割を分けたエージェント、状態遷移ベースのワークフロー、承認ゲート
- 開発プロセス自体での AI 活用：要件 → 設計 → 実装 → テストを、役割別プロンプトと承認手順で進行
- ドキュメントとトレーサビリティ：要件、設計、テスト、ADR、PR 履歴

## ドキュメント
- [プロジェクト定義書](docs/00-project/project-definition.ja.md)
- [作業ルール](CLAUDE.md)（英語）/ [ワークフロー](docs/process/workflow.ja.md)
- [ADR](docs/06-decisions/)
- [AI 利用ログ](docs/ai-log/)

成果物ドキュメントはすべて英語（`*.en.md`）と日本語（`*.ja.md`）で提供します。

## ロードマップ
| 段階 | 内容 | 状態 |
|---|---|---|
| MVP | 認証、プロジェクト、要件登録、AI 要件分析、AI 設計書生成、承認ゲート | 進行中 |
| 2 次 | AWS 配備（ECS / RDS / S3 / CloudFront、Terraform）、QA エージェント、ダッシュボード | 予定 |

<!-- 概要、アーキテクチャ、デモ GIF は作業が溜まってから記載 -->

## ローカル実行
Docker が必要です。
1. `.env.example` を `.env` にコピーし、`DB_PASSWORD` と `JWT_SECRET`（32バイト以上）を設定します。
2. `docker compose up --build` を実行します。
3. http://localhost:8080 を開きます。

AI の設定（任意。未設定でも起動します）：
- `ANTHROPIC_API_KEY`：AI の実行に必要です
- `LLM_MODE`：`anthropic`（既定）または `fake`（キーなしで偽の回答を返します）

`JWT_SECRET` の値は次のコマンドで生成できます。
```powershell
# Windows (PowerShell)
$b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```
```bash
# macOS / Linux
openssl rand -base64 48
```
