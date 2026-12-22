# システム構成図

- 文書 ID： 03-architecture-overview
- 版数： v1.0
- 状態：承認済み（2026-12-22、承認者：本人（insectwood））。AWS 部分は草案の例
- 根拠文書： 02-basic-design v1.0, ADR-0004

| 構成 | 範囲 | 状態 |
|---|---|---|
| 1. ローカル（Docker Compose） | MVP | 設計承認済み、実装前 |
| 2. AWS 配備 | 2 次 | **草案の例。設計は未承認で、構築していない** |

## 1. MVP：ローカル実行

```mermaid
flowchart LR
  B["ブラウザ<br/>React SPA"]
  subgraph DC["Docker Compose"]
    APP["app<br/>Spring Boot + SPA"]
    DB[("db<br/>PostgreSQL")]
  end
  LLM["Anthropic API"]
  B -->|"HTTP / JSON"| APP
  APP -->|"JDBC"| DB
  APP -->|"HTTPS"| LLM
```

`docker compose up` 1 回で実行する（NFR-005）。詳細は基本設計書の 2 章を参照。

## 2. 2 次：AWS 配備（草案の例）

```mermaid
flowchart LR
  B["ブラウザ"]
  CI["GitHub Actions"]
  subgraph AWS["AWS (Terraform)"]
    ECR["ECR"]
    subgraph VPC["VPC"]
      subgraph PUB["パブリックサブネット"]
        ALB["ALB"]
      end
      subgraph PRI["プライベートサブネット"]
        ECS["ECS Fargate<br/>Spring Boot + SPA"]
        RDS[("RDS<br/>PostgreSQL")]
      end
    end
    SM["Secrets Manager"]
    CW["CloudWatch Logs"]
  end
  LLM["Anthropic API"]
  B -->|"HTTPS"| ALB
  ALB --> ECS
  ECS --> RDS
  ECS -->|"HTTPS（アウトバウンド）"| LLM
  CI -->|"イメージ push"| ECR
  ECR -->|"イメージ pull"| ECS
  SM -->|"API キー、DB パスワード"| ECS
  ECS -->|"ログ"| CW
```

| ローカル | AWS | 変わる点 |
|---|---|---|
| app コンテナ | ECS Fargate | イメージを ECR に登録して配備 |
| db コンテナ | RDS for PostgreSQL | バックアップなどを AWS が管理 |
| `.env` | Secrets Manager | 秘密情報をコードとサーバーの外で管理 |
| コンソールログ | CloudWatch Logs | ログの収集 |
| HTTP | ALB で HTTPS | 証明書が必要。Cookie は `Secure` を使用 |

## 3. 2 次の設計で決めること
- プライベートサブネットから外部へ出る方法（NAT ゲートウェイなど）とその費用
- IAM 権限とセキュリティグループ
- 配備の手順（自動化の有無）
- DB ユーザー権限の分離（基本設計書 5.4 の制約）
- 画面を S3 + CloudFront に分離するかどうか
- 月額費用の見積もりと、デモのときだけ起動する方法
