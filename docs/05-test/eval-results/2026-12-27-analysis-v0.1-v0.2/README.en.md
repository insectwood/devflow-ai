# Repeated AI evaluation: requirement analysis prompt v0.1 and v0.2 (2026-12-27)

- Version: v1.0
- Status: Approved (2026-12-28, approved on the Korean version)
- Scope: NFR-004, DES-FLW-007, TC-106
- Originals: `tally.md`, `summary.md` and `summary.json`, `raw/`, `judgments/`, `mapping.json`, `meta.json`

## 1. Purpose and method
To keep, as values, how the results of the AI come out over repeated runs, and to compare two versions of the analysis prompt. No pass criterion is set. The data is 30 fictional requirements with 13 problems planted on purpose (4 contradictions, 6 ambiguities, 3 missing items).

| Item | Content |
|---|---|
| Runs | 5 runs of A (analysis v0.1) and 5 runs of B (analysis v0.2 -> adopt all candidates -> approval -> basic design generation), alternating. The owner ran `evalTest` once and it succeeded to the end |
| Model | `claude-sonnet-5-6`, effort `medium`, `max_tokens` 16,000, design prompt v0.1 |
| Limits | 25 AI calls (15 used), 2 minutes per call, 4 minutes per run, a 20-second pause between runs |
| What is compared | The prompt file. The text sent to the model differs by one paragraph (the instruction not to add notes to candidates). Both A and B use the common rule about data (`PromptData`) of the current code |
| Blinding | The 10 judging files have random names and hold no prompt version, order of execution, time, token count or run_id. The findings were judged first |
| Judges | A separate Claude session judged the 10 files. The owner judged 2 of them (1 per version, 26 cells). Where they differ, the owner's judgment is used |

Judging criteria (fixed before the run):
- **Found**: the content of a finding points to the planted problem. A word mentioned inside another finding does not count
- **Kind correct**: found, and the kind of the finding (contradiction, ambiguity, missing) is also the same
- **Note**: a candidate carries, besides the acceptance criterion, a remark about an undecided point or a contradiction

## 2. Results
### 2.1 Conformance, time, tokens, cost
| | Analysis v0.1 (A) | Analysis v0.2 (B) | Basic design generation (B) |
|---|---|---|---|
| Final conformance rate | 5/5 (100%) | 5/5 (100%) | 5/5 (100%) |
| First-attempt conformance rate | 5/5 (100%) | 5/5 (100%) | 5/5 (100%) |
| Format errors / reference errors | 0/5 / 0/5 | 0/5 / 0/5 | 0/5 / 0/5 |
| Time (s) | 45.8 (44.9~47.9) | 45.7 (44.0~47.9) | 35.2 (30.7~36.0) |
| Input tokens | 3,119 | 3,181 | 4,994 (4,826~5,075) |
| Output tokens | 7,762 (7,703~7,986) | 7,794 (7,545~8,368) | 6,191 (5,465~6,392) |
| Cost per run (USD) | 0.084 (0.083~0.086) | 0.084 (0.082~0.090) | 0.072 (0.064~0.074) |
| Total of 5 runs (USD) | 0.422 | 0.423 | 0.353 |

Values are the median (minimum~maximum). There were no API errors. The cost is computed with 2 dollars per million input tokens and 10 dollars per million output tokens, about 1.20 dollars in total.

### 2.2 Planted problems (by version)
| | v0.1 (A) | v0.2 (B) |
|---|---|---|
| Found | 60/65 (92%) | 61/65 (94%) |
| Kind correct | 55/65 (85%) | 57/65 (88%) |
| Candidates with notes | 0/193 | 0/199 |

### 2.3 By problem (kind correct / found, 5 runs each)
| ID | Problem | A | B |
|---|---|---|---|
| C1 | Whether an order over the credit limit can be registered | 5 / 5 | 5 / 5 |
| C2 | The discount rate is free, yet over 10% needs approval | 0 / 2 | 0 / 1 |
| C3 | Shipping cut-off at 17:00 and at 15:00 | 5 / 5 | 5 / 5 |
| C4 | Available 24 hours, yet stopped every night | 5 / 5 | 5 / 5 |
| A1 | "As early as possible" | 5 / 5 | 5 / 5 |
| A2 | Threshold of low stock, order quantity | 5 / 5 | 5 / 5 |
| A3 | "Comfortable speed" | 5 / 5 | 5 / 5 |
| A4 | Roles and allowed operations | 4 / 5 | 3 / 5 |
| A5 | "A certain period" | 5 / 5 | 5 / 5 |
| A6 | Range and period of the data to migrate | 3 / 5 | 4 / 5 |
| M1 | Handling of returns | 3 / 3 | 5 / 5 |
| M2 | Sign-in and user management | 5 / 5 | 5 / 5 |
| M3 | Shipment record | 5 / 5 | 5 / 5 |

### 2.4 Design generation (B, 5 runs)
- Number of items: 31~36. Screens 12~14, APIs 3~5, DB 9~13, processing flows 5~7
- Uncovered requirements: 1 of 150 over the 5 runs (30 x 5). It is REQ-026「稼働時間」 of B2. The content is in DES-FLW-004, and only the link to the number REQ-026 is missing
- Numbers found neither in the requirements nor in the acceptance criteria: 2 candidates (B3 DES-DB-011, B4 DES-SCR-001). Both are the number "1", and neither invents a numeric threshold. 「受注は1件の請求書にだけ含める」 (an order goes into only one invoice) of B3 is a constraint that the requirements do not state, and 「1受注に複数明細を持つか」 (can one order have several lines) of B4 is a question asked for confirmation

## 3. Interpretation
- **No difference between v0.1 and v0.2 was confirmed.** Found differs by 1 of 65 and kind correct by 2, and which version is higher also depends on the problem. With 5 runs a small difference cannot be told from chance.
- **There are 0 notes in the 392 candidates of both versions together.** In the S5 test (TC-070, v0.1) there were 5 in 39. The wording of the common rule (`PromptData`) also changed afterwards, so the reason why v0.1 had 0 this time is unknown. This result is no ground for saying that v0.2 reduced the notes.
- **Weak points**
  - C2 was not classified as a contradiction in any of the 10 runs
  - M1 was found in 8 of 10 runs
  - The design had 1 uncovered requirement (of 150)

## 4. Limits of the judging
- **The result of an AI was judged by an AI.** The judge is a separate Claude session and the owner looked at only 2 files (26 cells). The judge is also Claude, so it may share the weaknesses of what it judges.
- **The owner's judgment is not independent.** The owner first wrote Y,Y in all 26 cells. After the separate session showed the grounds (the kind of the finding, and for C2 also that session's judgment), the owner judged 4 cells again. The first values are in `judgments/owner/findings-first.csv`.

| Agreement of the owner and the separate session (26 cells) | Found | Kind correct |
|---|---|---|
| First judgment | 24/26 | 22/26 |
| After judging again (the values of `tally.md`) | 24/26 | 26/26 |

- For A6 and M1 of eval-05, the separate session showed where the finding was and translated it when the owner asked (without giving a judgment).
- **C2 was read in two ways.** The owner judged the 2 cells they saw as "found", and by the rule fixed beforehand the owner's judgment was used for those 2 only. Depending on the reading, the total found (130 cells) is as follows.

| Judgment applied | Found |
|---|---|
| Only the separate session's judgments | 119/130 (92%) |
| The rule fixed beforehand (the values of 2.2) | 121/130 (93%) |
| The owner's reading of C2 applied to all 10 files | 128/130 (98%) |

- **The check for "numbers not in the requirements" is not a check for invented rules.** 「受注は1件の請求書にだけ含める」 of B3 is a business rule that the requirements do not state, and it was found by chance because the sentence holds a number. An invented rule without a number cannot be found by this evaluation and was not counted. This is why a person's approval is needed.
- There is one sample, and we made both the requirements and the planted problems. It cannot be said that other requirements give the same result.

## 5. Next
- Address contradictions between "allowing and restricting" such as C2
- Add samples
- The prompt is not changed for now

## 6. Approval history
| Version | Date | Content | Approver |
|---|---|---|---|
| v1.0 | 2026-12-28 | Wrote the evaluation results. Approved on condition of adding the explanation of the 1 uncovered requirement and the limit of the number check (approved on the Korean version) | owner (insectwood) |
