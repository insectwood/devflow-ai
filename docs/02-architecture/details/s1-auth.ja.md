# S1 詳細設計：認証

- 版数：v1.1
- 状態：承認済み（2026-12-23、承認者 本人（insectwood））
- 翻訳：2026-12-28 に韓国語版から翻訳しました
- 対象：REQ-001、NFR-001、NFR-005（JWT_SECRET）、NFR-008
- 根拠：基本設計 DES-SCR-001、DES-API-001~004、DES-DB-001、DES-FLW-006、8 章
- 承認後、英語・日本語の内容は PR の説明に残します。（翻訳時の注記：これは実施できなかったため、翻訳版をリポジトリに追加しました。）

## 1. 範囲
**作るもの**：会員登録、ログイン、ログアウト、現在のユーザーの取得、ログイン画面、ログイン後の仮の最初の画面。
**作らないもの**：プロジェクトと役割（S2）、デモ用アカウント（S8）、ログイン失敗回数の制限（2 次）、パスワード変更（要件にありません）。

## 2. API
JSON の項目名は snake_case に統一します（アプリ全体の設定）。

| ID | リクエスト | 成功 | 失敗 |
|---|---|---|---|
| DES-API-001 `POST /api/auth/signup` | `login_id`、`password`、`display_name` | 201 `{id, login_id, display_name}`。自動ログインはしません | 400 VALIDATION_ERROR、409 LOGIN_ID_TAKEN |
| DES-API-002 `POST /api/auth/login` | `login_id`、`password` | 200、上と同じ本文 + JWT クッキー | 400（空の値）、401 UNAUTHENTICATED |
| DES-API-003 `POST /api/auth/logout` | なし | 204、クッキーを削除 | 401、403（CSRF） |
| DES-API-004 `GET /api/me` | なし | 200、上と同じ本文 | 401 |

- ログインの失敗は、ID が存在しない場合もパスワードが誤っている場合も同じ応答です（`message_key`：`error.login_failed`）。
- signup と login は `application/json` のみを受け付けます。それ以外の形式は 415 `UNSUPPORTED_MEDIA_TYPE` です。
- 許可されていないメソッドは 405 `METHOD_NOT_ALLOWED`、不正な JSON は 400 `VALIDATION_ERROR` です。

### 入力検証
| 項目 | ルール |
|---|---|
| login_id | 4～30 文字。英小文字・数字・`.` `_` `-` |
| password | 12 文字以上（設定で変更可能）、UTF-8 で 72 バイト以下（BCrypt の制限） |
| display_name | 前後の空白を除いて 1～50 文字 |

## 3. DB：`V2__create_users.sql`
| 列 | 型 | 制約 |
|---|---|---|
| id | uuid | PK |
| login_id | varchar(30) | NOT NULL、UNIQUE |
| password_hash | varchar(100) | NOT NULL |
| display_name | varchar(50) | NOT NULL |
| created_at | timestamptz | NOT NULL、既定値 now() |

同じ ID で同時に登録した場合は、UNIQUE 違反を 409 LOGIN_ID_TAKEN に変換します。

## 4. 認証処理
- **JWT**：HS256、`sub` はユーザー ID、有効期限は 2 時間。役割は含めません。
- **クッキー**：`devflow_token`、HttpOnly、SameSite=Strict、Path=/、Max-Age 2 時間。`Secure` は既定で有効とし、local プロファイルのみ無効にします。
- **JWT_SECRET**：未設定または 32 バイト未満の場合は、理由を表示して起動を中止します。値は出力しません。compose と `.env.example` に追加します。
- **セッション**：サーバーセッションを作りません（STATELESS）。
- **トークンの検証**：自作のフィルターがクッキーを読み、`JwtDecoder` で検証します。トークンがない場合や、期限切れ・偽造の場合は未認証のまま処理を続け、保護された API で 401 になります。期限切れのクッキーがあってもログインできる必要があります。
- **CSRF**：`CookieCsrfTokenRepository` と SPA 向けの処理を使います。signup と login のみ例外です。画面は `XSRF-TOKEN` クッキーを `X-XSRF-TOKEN` ヘッダーで送ります。トークンの不一致は 403 FORBIDDEN です。
- **ID が存在しない場合**も BCrypt の比較を 1 回行い、応答時間の差を小さくします。

> **注意**：`oauth2ResourceServer()` の設定に、クッキーを読む resolver を接続しません。この設定はトークンのあるリクエストを CSRF 検査の対象から外すため、クッキー方式では CSRF 保護がなくなります。そのためフィルターを自作し、TC-008 で確認します。

### アクセスルール
| パス | 許可 |
|---|---|
| GET `/`、`/index.html`、`/assets/**`、`/login` | 全員 |
| POST `/api/auth/signup`、`/api/auth/login` | 全員 |
| その他の `/api/**` | ログインしたユーザー |
| それ以外 | 拒否 |

- `/login` を直接開くか再読み込みした場合は `index.html` を返します。画面のアドレスはスライスごとに明示的に追加します。
- ERROR dispatch は許可し、404・500 が 403 に変わらないようにします。
- エラー応答はすべて `{code, message_key, details?}` の形式です。想定外のエラーは 500 `INTERNAL_ERROR` とし、内部情報を含めません。

## 5. クラス
| パッケージ | クラス | 役割 |
|---|---|---|
| auth | `User`、`UserRepository` | エンティティと検索 |
| auth | `AuthService` | 登録、パスワードの確認 |
| auth | `TokenService` | JWT の発行・検証 |
| auth | `AuthProperties` | 有効期限、パスワードの最小長、Secure の有無、秘密鍵の検査 |
| web | `AuthController`、`MeController` | API とリクエスト・レスポンス DTO |
| web | `JwtCookieFilter`、`SecurityConfig` | 認証フィルター、アクセスルール |
| web | `ApiExceptionHandler`、`ErrorResponse` | エラーの変換 |
| web | `SpaController` | 画面のアドレス → `index.html` |

パスワードを持つ DTO は、`toString()` で値を隠します。リクエスト本文と入力値はログに残しません。

## 6. 画面（DES-SCR-001）
- `/login`：ログインと会員登録を切り替えます。登録に成功するとログイン画面に戻り、ID を入力済みにします。
- `/`：開始時に `GET /api/me` を呼びます。401 の場合は `/login` に移動し、成功した場合は表示名とログアウトボタンを表示します（S2 でプロジェクト一覧に置き換えます）。
- `react-router` を追加します。API の呼び出しは `src/api/` にまとめ、CSRF ヘッダーもそこで付与します。
- 文言はすべて `messages_ja.json` に置き、`en` は同じキーを持ちます。

## 7. テスト
| ID | 内容 | 種類 | 根拠 |
|---|---|---|---|
| TC-001 | 登録は 201、DB には BCrypt ハッシュのみを保存 | 結合 | REQ-001、NFR-001 |
| TC-002 | 同じ ID は 409。同時に登録しても成功は 1 件のみ | 結合 | REQ-001 |
| TC-003 | 入力ルール違反は 400（73 バイトのパスワードを含む）、`details` に項目名 | 結合 | REQ-001 |
| TC-004 | ログインは 200。クッキーに HttpOnly・SameSite=Strict、既定の設定で Secure | 結合 | REQ-001 |
| TC-005 | 存在しない ID と誤ったパスワードの 401 応答が同じ | 結合 | REQ-001 |
| TC-006 | トークンなしの `/api/me` は 401 | 結合 | REQ-001 |
| TC-007 | 期限切れ・偽造トークンは 401。そのクッキーがあってもログイン可能 | 結合 | REQ-001 |
| TC-008 | **ログイン中に CSRF ヘッダーなしでログアウトすると 403**、ヘッダーがあれば 204 | 結合 | NFR-001 |
| TC-009 | signup・login への JSON 以外の形式は 415、`code` は UNSUPPORTED_MEDIA_TYPE | 結合 | NFR-001 |
| TC-010 | JWT_SECRET が未設定または短いと起動に失敗し、メッセージに値が含まれない | 単体 | NFR-005 |
| TC-011 | 検証エラーとログイン失敗の際、パスワード・トークンがログと応答に含まれない | 結合 | NFR-001 |
| TC-012 | `/login` への直接アクセスは 200、ログイン後の存在しない API は 404 JSON | 結合 | REQ-001 |
| TC-013 | ja と en のメッセージキーが同じ | フロント | NFR-008 |

## 8. 基本設計への反映
この PR で、基本設計 2.1 に `auth`（ユーザー、登録・ログイン、トークン）パッケージを、8 章に 405 `METHOD_NOT_ALLOWED`、415 `UNSUPPORTED_MEDIA_TYPE`、500 `INTERNAL_ERROR` を追加します。ko を先に直し、en・ja を合わせます。

## 9. 完了条件
- TC-001~013 が合格し、CI の 3 ジョブが成功する
- `docker compose up --build` の後、登録 → ログイン → 再読み込み → ログアウトが画面で動作する
