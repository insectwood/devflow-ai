# S1 Detailed Design: Authentication

- Version: v1.1
- Status: Approved (2026-12-23, approver owner (insectwood))
- Translation: translated from the Korean version on 2026-12-28
- Covers: REQ-001, NFR-001, NFR-005 (JWT_SECRET), NFR-008
- Basis: basic design DES-SCR-001, DES-API-001~004, DES-DB-001, DES-FLW-006, section 8
- After approval, the English and Japanese content is recorded in the PR description. (Note added with the translation: this was not done; the translations were added to the repository instead.)

## 1. Scope
**Built**: sign-up, log-in, log-out, current user, log-in screen, temporary first screen after log-in.
**Not built**: projects and roles (S2), demo accounts (S8), limit on failed log-ins (phase 2), password change (not in the requirements).

## 2. API
JSON field names are snake_case throughout (application-wide setting).

| ID | Request | Success | Failure |
|---|---|---|---|
| DES-API-001 `POST /api/auth/signup` | `login_id`, `password`, `display_name` | 201 `{id, login_id, display_name}`. Does not log in automatically | 400 VALIDATION_ERROR, 409 LOGIN_ID_TAKEN |
| DES-API-002 `POST /api/auth/login` | `login_id`, `password` | 200, same body as above + JWT cookie | 400 (empty value), 401 UNAUTHENTICATED |
| DES-API-003 `POST /api/auth/logout` | none | 204, cookie deleted | 401, 403 (CSRF) |
| DES-API-004 `GET /api/me` | none | 200, same body as above | 401 |

- A failed log-in gets the same response whether the ID does not exist or the password is wrong (`message_key`: `error.login_failed`).
- signup and login accept `application/json` only. Other formats get 415 `UNSUPPORTED_MEDIA_TYPE`.
- A method that is not allowed gets 405 `METHOD_NOT_ALLOWED`; invalid JSON gets 400 `VALIDATION_ERROR`.

### Input validation
| Field | Rule |
|---|---|
| login_id | 4 to 30 characters: lowercase letters, digits, `.` `_` `-` |
| password | At least 12 characters (configurable), at most 72 bytes in UTF-8 (limit of BCrypt) |
| display_name | 1 to 50 characters after trimming |

## 3. DB: `V2__create_users.sql`
| Column | Type | Constraint |
|---|---|---|
| id | uuid | PK |
| login_id | varchar(30) | NOT NULL, UNIQUE |
| password_hash | varchar(100) | NOT NULL |
| display_name | varchar(50) | NOT NULL |
| created_at | timestamptz | NOT NULL, default now() |

When the same ID is registered at the same time, the UNIQUE violation is turned into 409 LOGIN_ID_TAKEN.

## 4. Authentication processing
- **JWT**: HS256, `sub` is the user ID, expires in 2 hours. Roles are not included.
- **Cookie**: `devflow_token`, HttpOnly, SameSite=Strict, Path=/, Max-Age 2 hours. `Secure` is on by default and off only in the local profile.
- **JWT_SECRET**: if missing or shorter than 32 bytes, startup stops with the reason shown. The value is not printed. Added to compose and `.env.example`.
- **Session**: no server session is created (STATELESS).
- **Token verification**: a filter of our own reads the cookie and verifies it with `JwtDecoder`. With no token, or an expired or forged one, processing continues as unauthenticated and protected APIs return 401. Log-in must be possible even with an expired cookie.
- **CSRF**: `CookieCsrfTokenRepository` with the handling for SPAs. Only signup and login are excepted. The screen sends the `XSRF-TOKEN` cookie in the `X-XSRF-TOKEN` header. A token mismatch is 403 FORBIDDEN.
- **When the ID does not exist**, one BCrypt comparison is still made to reduce the difference in response time.

> **Caution**: do not connect a cookie-reading resolver to the `oauth2ResourceServer()` configuration. That configuration excludes requests with a token from the CSRF check, so with cookies the CSRF protection disappears. For this reason the filter is written by ourselves and checked by TC-008.

### Access rules
| Path | Allowed |
|---|---|
| GET `/`, `/index.html`, `/assets/**`, `/login` | everyone |
| POST `/api/auth/signup`, `/api/auth/login` | everyone |
| Other `/api/**` | logged-in users |
| Everything else | denied |

- Opening or reloading `/login` directly returns `index.html`. Screen addresses are added explicitly in each slice.
- ERROR dispatch is allowed so that 404 and 500 do not turn into 403.
- Every error response has the form `{code, message_key, details?}`. An unexpected error is 500 `INTERNAL_ERROR` and contains no internal information.

## 5. Classes
| Package | Class | Role |
|---|---|---|
| auth | `User`, `UserRepository` | Entity and lookup |
| auth | `AuthService` | Sign-up, password check |
| auth | `TokenService` | Issue and verify JWT |
| auth | `AuthProperties` | Expiry, minimum password length, Secure flag, secret key check |
| web | `AuthController`, `MeController` | APIs and request/response DTOs |
| web | `JwtCookieFilter`, `SecurityConfig` | Authentication filter, access rules |
| web | `ApiExceptionHandler`, `ErrorResponse` | Error conversion |
| web | `SpaController` | Screen address → `index.html` |

DTOs that hold a password hide the value in `toString()`. Request bodies and input values are not logged.

## 6. Screen (DES-SCR-001)
- `/login`: switches between log-in and sign-up. After a successful sign-up it returns to log-in with the ID filled in.
- `/`: calls `GET /api/me` at start. On 401 it goes to `/login`; on success it shows the display name and a log-out button (replaced by the project list in S2).
- `react-router` is added. API calls are gathered in `src/api/`, where the CSRF header is also attached.
- All wording is in `messages_ja.json`; `en` has the same keys.

## 7. Tests
| ID | Content | Kind | Basis |
|---|---|---|---|
| TC-001 | Sign-up 201; only the BCrypt hash is stored in the DB | Integration | REQ-001, NFR-001 |
| TC-002 | Same ID gets 409. Only one of concurrent sign-ups succeeds | Integration | REQ-001 |
| TC-003 | 400 for input rule violations (including a 73-byte password), field name in `details` | Integration | REQ-001 |
| TC-004 | Log-in 200; the cookie has HttpOnly and SameSite=Strict, and Secure by default | Integration | REQ-001 |
| TC-005 | Unknown ID and wrong password give the same 401 response | Integration | REQ-001 |
| TC-006 | `/api/me` without a token is 401 | Integration | REQ-001 |
| TC-007 | Expired or forged tokens are 401. Log-in is possible with such a cookie | Integration | REQ-001 |
| TC-008 | **Log-out while logged in without the CSRF header is 403**; with it, 204 | Integration | NFR-001 |
| TC-009 | Non-JSON format on signup and login is 415 with `code` UNSUPPORTED_MEDIA_TYPE | Integration | NFR-001 |
| TC-010 | Startup fails if JWT_SECRET is missing or short; the message does not contain the value | Unit | NFR-005 |
| TC-011 | On validation errors and failed log-ins, passwords and tokens are not in logs or responses | Integration | NFR-001 |
| TC-012 | Direct access to `/login` is 200; an unknown API after log-in is 404 JSON | Integration | REQ-001 |
| TC-013 | The ja and en message keys are the same | Frontend | NFR-008 |

## 8. Reflection in the basic design
In this PR, the `auth` package (users, sign-up and log-in, tokens) is added to basic design 2.1, and 405 `METHOD_NOT_ALLOWED`, 415 `UNSUPPORTED_MEDIA_TYPE` and 500 `INTERNAL_ERROR` to section 8. ko is changed first, then en and ja are aligned.

## 9. Completion conditions
- TC-001~013 pass and the 3 CI jobs succeed
- After `docker compose up --build`, sign-up → log-in → reload → log-out works on screen
