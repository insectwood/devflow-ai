# Computed values

> Neither the judging session nor the owner opens this file before the judging is finished.

- The only difference between A and B is the prompt file. The text sent to the model differs between v0.1 and v0.2 by one paragraph (the instruction not to add notes to candidates). Both use the common rule about data (PromptData) of the current code.
- A: analysis with prompt v0.1. B: analysis with v0.2 and the basic design generation after it.
- "excluded" is what was left out of a denominator because no answer of the AI arrived. The error
  rates count calls (attempts).
- Cost is computed with $2 per million input tokens and $10 per million output tokens. A call
  with unknown token counts is counted as 0.

## A analysis

- Runs: 5
- Final conformance rate: 100% (5/5, excluded 0)
- First-attempt conformance rate: 100% (5/5, excluded 0)
- Format error rate: 0% (0/5, excluded 0)
- Reference error rate: 0% (0/5, excluded 0)
- Other rejected answers: none
- API errors: none
- Seconds (min · median · max): 44.9 · 45.8 · 47.9
- Input tokens: 3119 · 3119 · 3119
- Output tokens: 7703 · 7762 · 7986
- Cost (USD): 0.083 · 0.084 · 0.086
- Total cost (USD): 0.422

| run | status | reason | seconds | input | output | calls without usage | USD |
|---|---|---|---|---|---|---|---|
| A1 | SUCCEEDED |  | 47.9 | 3119 | 7893 | 0 | 0.085 |
| A2 | SUCCEEDED |  | 44.9 | 3119 | 7703 | 0 | 0.083 |
| A3 | SUCCEEDED |  | 47.1 | 3119 | 7986 | 0 | 0.086 |
| A4 | SUCCEEDED |  | 45.5 | 3119 | 7762 | 0 | 0.084 |
| A5 | SUCCEEDED |  | 45.8 | 3119 | 7735 | 0 | 0.084 |

- A1 findings / candidates: ERROR 9, WARN 21, INFO 1 / candidates 39
- A2 findings / candidates: ERROR 10, WARN 17, INFO 3 / candidates 37
- A3 findings / candidates: ERROR 11, WARN 19, INFO 3 / candidates 41
- A4 findings / candidates: ERROR 13, WARN 13, INFO 3 / candidates 42
- A5 findings / candidates: ERROR 8, WARN 21, INFO 1 / candidates 34

## B analysis

- Runs: 5
- Final conformance rate: 100% (5/5, excluded 0)
- First-attempt conformance rate: 100% (5/5, excluded 0)
- Format error rate: 0% (0/5, excluded 0)
- Reference error rate: 0% (0/5, excluded 0)
- Other rejected answers: none
- API errors: none
- Seconds (min · median · max): 44.0 · 45.7 · 47.9
- Input tokens: 3181 · 3181 · 3181
- Output tokens: 7545 · 7794 · 8368
- Cost (USD): 0.082 · 0.084 · 0.090
- Total cost (USD): 0.423

| run | status | reason | seconds | input | output | calls without usage | USD |
|---|---|---|---|---|---|---|---|
| B1 | SUCCEEDED |  | 45.1 | 3181 | 7545 | 0 | 0.082 |
| B2 | SUCCEEDED |  | 47.9 | 3181 | 8368 | 0 | 0.090 |
| B3 | SUCCEEDED |  | 45.8 | 3181 | 7900 | 0 | 0.085 |
| B4 | SUCCEEDED |  | 44.0 | 3181 | 7549 | 0 | 0.082 |
| B5 | SUCCEEDED |  | 45.7 | 3181 | 7794 | 0 | 0.084 |

- B1 findings / candidates: ERROR 9, WARN 17, INFO 2 / candidates 39
- B2 findings / candidates: ERROR 8, WARN 22, INFO 2 / candidates 41
- B3 findings / candidates: ERROR 12, WARN 17, INFO 1 / candidates 41
- B4 findings / candidates: ERROR 12, WARN 16, INFO 2 / candidates 41
- B5 findings / candidates: ERROR 10, WARN 17, INFO 2 / candidates 37

## B basic design

- Runs: 5
- Final conformance rate: 100% (5/5, excluded 0)
- First-attempt conformance rate: 100% (5/5, excluded 0)
- Format error rate: 0% (0/5, excluded 0)
- Reference error rate: 0% (0/5, excluded 0)
- Other rejected answers: none
- API errors: none
- Seconds (min · median · max): 30.7 · 35.2 · 36.0
- Input tokens: 4826 · 4994 · 5075
- Output tokens: 5465 · 6191 · 6392
- Cost (USD): 0.064 · 0.072 · 0.074
- Total cost (USD): 0.353

| run | status | reason | seconds | input | output | calls without usage | USD |
|---|---|---|---|---|---|---|---|
| B1 | SUCCEEDED |  | 35.2 | 4951 | 6254 | 0 | 0.072 |
| B2 | SUCCEEDED |  | 36.0 | 4994 | 6191 | 0 | 0.072 |
| B3 | SUCCEEDED |  | 35.2 | 5015 | 6392 | 0 | 0.074 |
| B4 | SUCCEEDED |  | 33.8 | 5075 | 6041 | 0 | 0.071 |
| B5 | SUCCEEDED |  | 30.7 | 4826 | 5465 | 0 | 0.064 |

- B1 items / unmapped requirements: SCR 13, API 5, DB 13, FLW 5 / unmapped 0
- B1 numbers not in requirements or conditions (candidates): none
- B2 items / unmapped requirements: SCR 13, API 4, DB 10, FLW 5 / unmapped 1
- B2 numbers not in requirements or conditions (candidates): none
- B3 items / unmapped requirements: SCR 12, API 4, DB 13, FLW 7 / unmapped 0
- B3 numbers not in requirements or conditions (candidates): DES-DB-011 1
- B4 items / unmapped requirements: SCR 14, API 4, DB 9, FLW 7 / unmapped 0
- B4 numbers not in requirements or conditions (candidates): DES-SCR-001 1
- B5 items / unmapped requirements: SCR 12, API 3, DB 10, FLW 6 / unmapped 0
- B5 numbers not in requirements or conditions (candidates): none
