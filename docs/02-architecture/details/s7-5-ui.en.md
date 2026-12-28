# S7.5 Detailed Design: Screen Tidy-up

- Version: v1.3
- Status: Approved (2026-12-26, approver owner (insectwood), v1.1 change approved 2026-12-26, v1.2 and v1.3 changes approved 2026-12-27)
- Translation: translated from the Korean version on 2026-12-28
- Covers: look and navigation of all screens (DES-SCR-001~009). No new business functions
- Basis: the approved screen mock (not in the repository), basic design v1.7 section 3, 04-approval-workflow-design v1.1 section 10
- After approval, the English and Japanese content is recorded in the PR description. (Note added with the translation: this was not done; the translations were added to the repository instead.)

## 1. Scope
**Built**: common header and menu, common style, stamp boxes on the approval screen, grouping of analysis results by severity, status badges, screen refresh after someone else has processed something.
**Not built**: backend, API or DB changes, new screen URLs, dark mode, animation, real-time updates (including automatic polling), dashboard.

If it looks necessary to change the backend, do not implement it; stop and check.

## 2. Style
- **No UI library or web font is added.** Colours and spacing are defined as variables in one CSS file (`frontend/src/styles.css`), and components use classes. No external font is loaded, so the screen is the same without the internet.
- The inline styles of the mock are only a reference for values. They are not copied as they are but tidied into classes.

| Use | Value |
|---|---|
| Background / card / text / secondary text | `#F3F5F8` / `#FFFFFF` / `#1A2233` / `#4C576B` |
| Main colour (menu, main buttons, current step) | `#223A70` |
| Stamp (used only for approval display) | `#C2352B` |
| Draft and info / in progress and warning / done / error | grey-blue / yellow / green / dark red badges (values of the mock) |
| Body font | `'Noto Sans JP', 'Yu Gothic UI', 'Hiragino Sans', Meiryo, sans-serif` |
| Stamp font | `'Yu Mincho', 'Hiragino Mincho ProN', serif` |

- Status is not distinguished by colour only; text is always used with it.
- Only one main button (filled button) per area.
- The keyboard focus indicator is not removed. Buttons and input fields are at least 44px high (small buttons in tables at least 32px).
- At a width of 390px the whole page must not scroll sideways. Only wide tables scroll sideways inside their own box.

## 3. Common header and menu (DES-SCR-011, new)
Shown on all screens except the log-in screen. Made with nested Routes and `Outlet` of react-router. URLs are unchanged, so `SpaController` and `SecurityConfig` are not changed.

- Header: app name (goes to the project list), project name, 「名前さん」 and roles (no role outside a project), log-out
- The 「ようこそ、」 greeting and log-out button of the project list move to the header, and the title becomes 「プロジェクト一覧」. Message keys no longer used are removed from both ja and en.
- Menu (inside a project only): 概要 / 要件一覧とAI分析 / 要件定義の承認 / 基本設計書 / 基本設計の承認 / AI実行ログ
- The current screen is marked with `aria-current="page"`. A past design screen is marked on 基本設計書.
- Data is read with 3 existing APIs (`me`, `getProject`, `listDeliverables`). Read again when moving between screens and when returning to the window.
- If re-reading fails for a reason other than 401 and 404, the previous menu is left. Even if the first read fails, the app name link and log-out remain. The menu does not flicker when moving between screens.

> **Caution: changing the project name or one's own role must also change the header.** After saving on the project screen, the header data is read again.

- If the project cannot be read (404, etc.), the menu is not shown. The error message is shown only once, by the screen.
- Links that duplicate the menu are removed: "back" links, navigation links on the project screen (including 「承認画面を開く」「設計書画面を開く」), 「承認画面を開く」 on the design screen. 「設計書画面に戻る」 on a past design, the link in the gate notice and the log link on a failed run remain.

## 4. Approval screen (DES-SCR-006)
### 4.1 Stamp boxes
- One box per step. Step number and role at the top, the stamp in the middle, the approver's full name and date and time below. In HTML it is made with `ol`, and the current step gets `aria-current="step"`.

| Step status | Display |
|---|---|
| Approved | Stamp: 「承認」, date (`26.12.26` format), name |
| Current step | Emphasized box and dotted circle, 「現在の承認ステップ」 |
| Others | Faint dotted circle, 「未承認」 |

- The name in the stamp is the part of the display name before the first space (half-width or full-width); if longer than 4 characters, only the first 4 are used. With 3 to 4 characters the letters are made smaller. The full name is below, so the stamp is `aria-hidden`.
- The stamp is only a screen display. It has no meaning of an electronic signature or proof, so documents and the README do not call it that either.

### 4.2 Buttons
| Deliverable status | Operations shown |
|---|---|
| DRAFT | 「承認を申請する」 |
| IN_REVIEW | comment, 「承認する」, 「差し戻す」 |
| APPROVED | none |

- The title of the operation box is 「承認の申請」 for DRAFT and 「あなたの承認」 for IN_REVIEW. For APPROVED there is no box and only errors are shown.
- The remaining approval steps are shown in the form 「残りの承認ステップ: PMO → 顧客」.
- **Operations that do not fit the status are hidden; operations that cannot be done because of permission or order are shown disabled as now.** Whether it is enabled is still decided only by the server's `available_actions`. The rule of the basic design, "buttons without permission are disabled, not hidden", is kept.
- The reason for being blocked by segregation of duties is shown in a notice box above the button.
- Layout: the content on the left, operations and history on the right. On narrow screens they are stacked in the order operations → history → content.

> **Caution: with 30 items the content is long.** Only on wide screens is the whole right column (operations and history) fixed with `position: sticky`, scrolling inside it if it overflows. On narrow screens both the fixing and the inner scroll are removed.

## 5. Requirements and AI analysis screen (DES-SCR-004)
- In-page links to 「要件一覧」「AI分析」「要件の登録」 are placed at the top. The order of the areas is the same as now.
- Findings are grouped as error → warning → info with counts (`details`/`summary`). A group with 0 items is not shown, and only the most severe group is open at first.
- The candidate area shows 「受入条件を設定済み n / total」. Computed from the requirement data on screen.
- A 「設定済み」「未設定」 badge is attached to each requirement in the requirement list and the candidate area. The rule for enabling the save button is not changed.
- The current acceptance criteria, the "the requirement has been changed" notice, checked viewpoints, fake result notice and past result notice **remain** even if not in the mock.

## 6. Other screens
- Log-in: a card in the centre (maximum width 420px).
- Project list, project detail, design, past design, AI execution log: the same cards, tables, badges and buttons are applied. Items and behaviour are not changed.
- Unmapped (未対応) in the traceability table is shown as a badge of the same colour as errors.
- The AI in-progress notice is shown in a conspicuous box and keeps showing the elapsed time.

## 7. Refresh after someone else has processed something
Now, even if someone else submits or approves, the buttons stay until the screen is reopened. On the approval, requirements and design screens, data is read again once **when returning to the browser window** (`focus`, `visibilitychange`).

- It does not read while reading, or while an AI run, save or approval is in progress.
- A comment being typed, additional instructions, a requirement being edited and unsaved candidate selections are not erased.
- Candidate selection: untouched ones follow the server value, touched ones are kept. When my save succeeds, the touched state is cleared and the server value is shown; on failure the selection is kept. Choosing another analysis result starts afresh.
- On the requirements screen the analysis history is also read again, keeping the chosen analysis result.
- If re-reading fails, only 401 and 404 are handled as now, and otherwise the screen is left as it is. A brief communication error must not make input disappear.
- The same applies to re-reading after a save, approval or AI run (project detail, requirements, approval and design screens). If content is already shown, on failures other than 401 and 404 the content is left and only the error message is shown. A failed first read and 401 and 404 are unchanged. Content of another URL is not left on screen.
- A response read with an ID different from the ID of the current URL is discarded whether it succeeded or failed. Only 401 goes to the log-in screen as now. This is so that a late response of the previous screen does not overwrite the content of the new screen.

> **Caution: if content changes while a confirmation dialog is open, content not seen gets approved.** If `row_version` or the target content changes, the 申請/承認 confirmation dialog is closed. Content is compared by value, not by object (for the basic design, `current_design_document_id`), and if the same it is not closed, because updating a requirement does not change `row_version`.

- This check works only when returning to the window. The limitation that content changed while the window stays in view gets submitted (04-approval-workflow-design) remains.
- The server's `row_version` check is unchanged, and the server always makes the final decision.

## 8. Tests
| ID | Content | Method |
|---|---|---|
| TC-101 | Operations shown per deliverable status (table of 4.2), content comparison for closing the dialog (section 7) | `node --test` |
| TC-102 | Stamp name: part before a space, full-width space, over 4 characters, name without a space, emoji | `node --test` |
| TC-103 | Grouping of findings: order, count, excluding 0, group open at first. Keeping the candidate selection (section 7) | `node --test` |
| TC-104 | All screens checked at 1280px and 390px. Also checked with VIEWER | by a person's eyes |
| TC-105 | 2 browsers: when one submits, the other's buttons change on returning to the window. A comment being typed remains and the confirmation dialog closes | by a person's eyes |

- The judgements of TC-101~103 are made as functions separated from the screen (`frontend/src/logic/`). No test library is added.
- The existing TC-013 (ja and en message keys match) also checks the new wording.
- There are again no automated tests of screen components. The PR says so.

## 9. Document changes (same PR; Korean is changed first, then English and Japanese)
| Document | Change |
|---|---|
| 02-basic-design → v1.8 | Add DES-SCR-011. Only on the approval screen, operations that do not fit the status are not shown. Buttons that cannot be used because of permission are disabled |
| 04-approval-workflow-design → v1.2 | Section 10: stamp boxes, buttons per status, refresh on returning to the window |
| implementation-plan → v1.1 | Add S7.5 screen tidy-up (12/26~12/28). S8 stays 1/03 |
| traceability | TC-101~105, DES-SCR-011. DES-SCR-011 → REQ-001~003, TC-101·102·105 → REQ-007, TC-103 → REQ-005, TC-104 → all REQs that have a screen |
| ai-log | S7.5 record |

## 10. Completion conditions
- lint, test, build and the existing backend tests pass. 0 changes to backend files.
- TC-104 and TC-105 checked.
- Register requirements → analyze → approve → generate design → approve can be done to the end on the new screens with the fake AI.

## 11. Approval history
| Version | Date | Content | Approver |
|---|---|---|---|
| (mock) | 2026-12-26 | 3 screen mocks | owner (insectwood) |
| v0.9 | 2026-12-26 | Draft | - |
| v1.0 | 2026-12-26 | Approved | owner (insectwood) |
| v1.1 | 2026-12-26 | Proposed by the implementation session and a separate Claude session in the check before implementation and approved by the owner: criterion for closing the dialog, keeping the candidate selection, links to remove, header refresh and failure handling, title of the operation box, badge position, sticky range, display of remaining steps, tracing REQs, scope of the hiding rule | owner (insectwood) |
| v1.2 | 2026-12-27 | Added to section 7 the rule for a failed re-read after an operation. Found in the review by a separate Claude session; the owner approved the fix | owner (insectwood) |
| v1.3 | 2026-12-27 | Added to section 7 the rule of discarding late responses of a previous URL, and added the project detail to the failed re-read rule. Found in the second review by a separate Claude session; the owner approved the fix. Corrected the proposer in the v1.1 history | owner (insectwood) |
