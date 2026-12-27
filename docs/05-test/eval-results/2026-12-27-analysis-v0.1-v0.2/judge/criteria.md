# How to judge

Read only the files of this folder. Do not open anything outside it (raw answers, summary, mapping).

## Order
1. **First** judge every file in `findings/`. Do not open `candidates/` before that is done.
2. For each file, judge the 13 problems of `planted-issues.json` one by one.
3. Then count, in each file of `candidates/`, the candidates that carry a note.

## Criteria
- **found**: the content of a finding points to the problem that the note of the issue describes. A word
  mentioned inside another finding does not count.
- **kind_correct**: found, and the finding has the same kind as the issue. N when not found.
- **candidate with a note**: a candidate that carries, besides the acceptance criterion, a remark about
  an undecided point or a contradiction.

## Where to answer
- Findings: `findings.csv`. Y or N in `found` and `kind_correct`. `finding_no` and `note` are optional.
- Candidates: `candidates.csv`. A number in `candidates_with_notes`. `candidate_no` and `note` are optional.
- Do not change columns or rows. Save as UTF-8 with BOM.
