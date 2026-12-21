# ID rules and file naming

## IDs
| Prefix | Target | Example |
|---|---|---|
| `REQ-` | Functional requirement | REQ-001 |
| `NFR-` | Non-functional requirement | NFR-001 |
| `DES-` | Design item (screen `SCR`, API `API`, DB `DB`, flow `FLW`) | DES-API-003 |
| `TC-` | Test case | TC-001 |
| `ADR-` | Architecture decision record | ADR-0001 |
| `RISK-` | Risk | RISK-001 |
| `ISS-` | Issue | ISS-001 |

- Numbers are sequential, 3 digits (4 for ADR). Never reuse a deleted number.
- To remove a requirement, do not delete the row; change its status to `Withdrawn`.
- IDs are language-neutral: the same ID is used in the `en`, `ja` and `ko` versions.

## Traceability rules
- Every DES states the REQ it satisfies.
- Every TC states the REQ it verifies.
- Put related IDs in commit messages and PR bodies. Example: `feat(project): add project creation API (REQ-003, DES-API-002)`
- The traceability table is maintained in `docs/05-test/traceability.en.md` (and `.ja.md`, `.ko.md`).

## File names
- Documents: `{number}-{name}.{lang}.md`, where `{lang}` is `en`, `ja` or `ko` (e.g. `01-requirements.en.md`, `01-requirements.ja.md`, `01-requirements.ko.md`)
- ADR: `ADR-0001-short-title.{lang}.md`
- AI log: `YYYY-MM-DD-topic.{lang}.md`
- Prompts: `{role}.md` (English only). Record changes in the version history at the bottom.
- `*.ko.md` files are local only and ignored by git.
- Use only English letters, digits and hyphens in file names (plus the `.{lang}.md` suffix).
