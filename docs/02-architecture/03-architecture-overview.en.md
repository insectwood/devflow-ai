# System Architecture Overview

- Document ID: 03-architecture-overview
- Version: v1.0
- Status: Approved (2026-12-22, approver: owner (insectwood)). The AWS part is a draft example
- Parent documents: 02-basic-design v1.0, ADR-0004

| Configuration | Scope | Status |
|---|---|---|
| 1. Local (Docker Compose) | MVP | Design approved, not yet implemented |
| 2. AWS deployment | Phase 2 | **Draft example. Design not approved, not built** |

## 1. MVP: local execution

```mermaid
flowchart LR
  B["Browser<br/>React SPA"]
  subgraph DC["Docker Compose"]
    APP["app<br/>Spring Boot + SPA"]
    DB[("db<br/>PostgreSQL")]
  end
  LLM["Anthropic API"]
  B -->|"HTTP / JSON"| APP
  APP -->|"JDBC"| DB
  APP -->|"HTTPS"| LLM
```

Runs with a single `docker compose up` (NFR-005). Details are in section 2 of the basic design document.

## 2. Phase 2: AWS deployment (draft example)

```mermaid
flowchart LR
  B["Browser"]
  CI["GitHub Actions"]
  subgraph AWS["AWS (Terraform)"]
    ECR["ECR"]
    subgraph VPC["VPC"]
      subgraph PUB["Public subnet"]
        ALB["ALB"]
      end
      subgraph PRI["Private subnet"]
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
  ECS -->|"HTTPS (outbound)"| LLM
  CI -->|"image push"| ECR
  ECR -->|"image pull"| ECS
  SM -->|"API key, DB password"| ECS
  ECS -->|"logs"| CW
```

| Local | AWS | What changes |
|---|---|---|
| app container | ECS Fargate | The image is pushed to ECR and deployed |
| db container | RDS for PostgreSQL | AWS manages backups and the like |
| `.env` | Secrets Manager | Secrets are managed outside the code and server |
| Console logs | CloudWatch Logs | Log collection |
| HTTP | HTTPS at the ALB | A certificate is needed; the cookie uses `Secure` |

## 3. To be decided in the phase 2 design
- How to reach the outside from the private subnet (NAT gateway etc.) and its cost
- IAM permissions and security groups
- Deployment procedure (whether to automate)
- Separating DB user privileges (limitation in section 5.4 of the basic design)
- Whether to serve the frontend separately with S3 + CloudFront
- Monthly cost estimate and how to run it only for demos
