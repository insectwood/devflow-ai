# Tally of the judging

- The only difference between A and B is the prompt file. The text sent to the model differs between v0.1 and v0.2 by one paragraph (the instruction not to add notes to candidates). Both use the common rule about data (PromptData) of the current code.
- Judges: a separate Claude session judged 10 files, and the owner 2 of them (eval-04, eval-05). The result of an AI
  was judged by an AI.
- Blinding: the judging files hold no prompt version, order of execution, time, token count or run ID.
  The notes of candidates can give the version away, so the findings were to be judged first.
- Where the owner judged differently, the owner's judgment is used.
- Agreement: found 24/26, kind_correct 26/26, both 24/26

## By version

| version | analyses | found | kind_correct | candidates with notes |
|---|---|---|---|---|
| A (v0.1) | 5 | 92% (60/65) | 85% (55/65) | 0/193 |
| B (v0.2) | 5 | 94% (61/65) | 88% (57/65) | 0/199 |

## By problem (kind_correct / found / analyses)

| problem | A | B |
|---|---|---|
| C1 | 5 / 5 / 5 | 5 / 5 / 5 |
| C2 | 0 / 2 / 5 | 0 / 1 / 5 |
| C3 | 5 / 5 / 5 | 5 / 5 / 5 |
| C4 | 5 / 5 / 5 | 5 / 5 / 5 |
| A1 | 5 / 5 / 5 | 5 / 5 / 5 |
| A2 | 5 / 5 / 5 | 5 / 5 / 5 |
| A3 | 5 / 5 / 5 | 5 / 5 / 5 |
| A4 | 4 / 5 / 5 | 3 / 5 / 5 |
| A5 | 5 / 5 / 5 | 5 / 5 / 5 |
| A6 | 3 / 5 / 5 | 4 / 5 / 5 |
| M1 | 3 / 3 / 5 | 5 / 5 / 5 |
| M2 | 5 / 5 / 5 | 5 / 5 / 5 |
| M3 | 5 / 5 / 5 | 5 / 5 / 5 |
