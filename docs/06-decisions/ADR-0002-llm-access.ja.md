# ADR-0002: LLM 連携方式

- 状態: 承認（2026-12-22）
- 日付: 2026-12-22
- 更新: 2026-12-24 モデルと SDK のバージョンを確定（韓国語版で承認、本人）
- 決定者: 本人

## 背景（Context）
Requirement Agent と Design Agent は、Anthropic の Sonnet 系モデルを呼び出す（要件定義書 Q-001）。このプロジェクトで最も示したいのは、**検証、再試行、実行ログ、コスト上限を自分たちで制御している**点である（REQ-011、REQ-012、NFR-003）。連携方式はその制御が見える形にし、後からモデルやライブラリを差し替えられるようにする必要がある（3 次の複数 LLM プロバイダー）。

確認した事実（2026-12-22 時点）：
- Spring AI の Anthropic モジュールは、公式の Anthropic Java SDK の上に構築されている。
- Spring AI 2.x は Spring Boot 4.x を前提とする（2.0 は Boot 4.0/4.1、2.1 は Boot 4.2）。本プロジェクトは Spring Boot 4.2 を使うため（設計書 DQ-004）、Spring AI 2.1 とバージョンが合う（Spring AI 1.1 は Boot 3.4/3.5 向けのため対象外）。
- Spring AI 2.0 では、構造化出力の自己修正（self-correcting）検証機能が追加された。
- LangChain4j も Anthropic 連携モジュール（`langchain4j-anthropic`）を提供している。
- 公式の Anthropic Java SDK（`com.anthropic:anthropic-java`）は 3.x が現行バージョンである（公式ドキュメントの例は 3.26.0）。新しい API バージョンに伴う互換性のない変更を含む 3.0.0 は、2026-10-21 に公開された。
- この SDK は、接続エラー、タイムアウト、408、409、429、5xx を既定で最大 2 回自動再試行する。
- 構造化出力のスキーマ準拠が保証されるのは Claude 5.5 以前のモデルだけで、それより新しいモデルでは適合しない出力が返ることがある。5.5 以前でも、応答の拒否や `max_tokens` への到達時には適合しないことがある。

## 決定（Decision）
**`LlmClient` インターフェースを自分たちで定義し、実装は公式の Anthropic Java SDK の上に薄く作る。** スキーマ検証、再試行、実行ログ、呼び出し上限は自作のオーケストレーターが担う。Spring AI と LangChain4j は今回の MVP では使わない。

SDK の構造化出力（strict）機能には**依存しない。** 保証の有無がモデルによって異なるうえ、要件コードが実在するかはスキーマでは確認できず、いずれにしても自前の検証が必要になるためである。JSON スキーマの検証には `networknt/json-schema-validator` を使う（自作はコストが大きく、このライブラリならスキーマファイルをそのまま使える）。Boot 4.2 の Jackson と合うかどうかは S4 で確認し、合わなければこの ADR を更新する。

SDK は 3.x を使い、**3.27.0** に固定する（2026-12-24、S4 で確定）。**SDK の自動再試行は無効にする（`maxRetries(0)`）。** 有効のままだと自前の再試行と重なり、1 回の実行で最大 9 件のリクエストが発生し、呼び出し回数の集計とログが実態と合わなくなる。

## 検討した代替案
| 案 | 利点 | 欠点 |
|---|---|---|
| A. Spring AI | Spring と相性がよく、構造化出力と自己修正検証を提供し、設定が簡単。Boot 4.2 とバージョンが合う（2.1） | 便利機能が中心のため、検証と再試行を自分たちのコードとして見せるには、それらを使わずにオーケストレーターを別途作る必要がある（その分フレームワークの利点が減る）。マイナーバージョンごとに Boot のバージョンも上がる |
| A'. Spring AI クライアント + 自作オーケストレーター | クライアント設定と SDK の呼び出しはフレームワークに任せ、制御ロジックだけを実装できる | `stop_reason` や使用トークンなどの応答の詳細をフレームワークの抽象化を通して読む必要があり、アダプタ層が 1 つ増える |
| B. LangChain4j | Spring のバージョンに依存せず、機能が豊富 | このプロジェクトには機能が過剰で、制御ロジックがライブラリの中に埋もれる |
| **C. 公式 SDK + 自作アダプタ（採用）** | 応答の `stop_reason`、トークン使用量、エラーの種類を直接読み取り、失敗の分類（設計書 FLW-001）に使える。依存が少なく、説明しやすい | スキーマ検証と再試行のロジックを実装する必要がある。実装量は要件（REQ-011、REQ-012）でもともと必要な範囲とほぼ同じと判断しているが、実測ではない |

判断の根拠は技術的な優劣ではなく、このプロジェクトの目的（制御ロジックを直接示す）と実装規模のバランスである。A または A' を選んでも、動作上の問題はない。

## 結果・影響（Consequences）
- トークン使用量、再試行、失敗の分類、検証エラーの理由は、すべて自分たちのコードで記録する（REQ-011）。
- モデル名と `max_tokens` は設定で管理する。モデルは **`claude-sonnet-5-6`** とする（2026-12-24、S4 で確定、Q-001）。
- API キーはサーバーの環境変数だけで扱う（NFR-001）。
- 単体テストでは `LlmClient` を偽の実装に差し替え、LLM を呼び出さずにオーケストレーターを検証する。
- 後から Spring AI や別のプロバイダーに移る場合は、`LlmClient` の別の実装を追加する。
- Spring Boot 4.2 は設計書 DQ-004、技術スタックの根拠は ADR-0004 で扱う。

## 出典
- https://docs.spring.io/spring-ai/reference/2.0/api/chat/anthropic-chat.html （Anthropic モジュールは公式 SDK ベース）
- https://docs.spring.io/spring-ai/reference/2.0/getting-started.html （2.0.x は Boot 4.0.x/4.1.x）
- https://docs.spring.io/spring-ai/reference/upgrading/spring-ai-2-1.html （2.1 は Boot 4.2 ベース）
- https://spring.io/blog/2026/11/20/spring-ai-2-1-0-GA-available-now/
- https://platform.claude.com/docs/en/cli-sdks-libraries/sdks/java （現行バージョン、自動再試行）
- https://github.com/anthropics/anthropic-sdk-java/releases/tag/v3.0.0
- https://platform.claude.com/docs/en/build-with-claude/structured-outputs （モデルごとの保証範囲）

## 関連 ID
REQ-005、REQ-008、REQ-011、REQ-012、NFR-001、NFR-003、NFR-004
