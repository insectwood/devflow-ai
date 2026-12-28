# Test Report (DevFlow AI)

- Document ID: test-report
- Version: v1.1
- Status: Approved (2026-12-28, approved on the Korean version)
- Parent documents: 01-requirements v1.0, 02-basic-design v1.10, traceability v1.15

## 1. Target and environment
- Code under test: `66442bb075c28f23721172de21a984820dac3233`. Commits after it change documents only.
- Date of execution: 2026-12-28 (except items with another date)
- Environment: Windows 11, JDK 21.0.10, Docker 29.10.2, Docker Compose 5.8.1, PostgreSQL 18.7. The frontend ran in a `node:24.24-alpine` container

## 2. Summary
| Item | Result |
|---|---|
| Backend automated tests | 304 passed, 0 failures, 0 errors, 0 skipped |
| Frontend automated tests | 7 passed, 0 failures |
| Frontend lint (oxlint) | 0 warnings, 0 errors |
| Frontend build | Succeeded |
| Key check of the build output (TC-111) | 65,982 files, 117 nested jars, 3 browser files. 0 findings |
| Response time (TC-109) | p95 below 1 second for all 15 APIs |

- The 304 backend tests do not include the tests that call the real AI (`live`, `eval`) or the evaluation aggregation task (`eval-report`).
- The real AI tests TC-040, TC-070 and TC-100 were run by the owner on 2026-12-26 and passed. They were not run again, and were not checked against later code.

### Response time (TC-109)
Conditions: 20 projects, 100 requirements, 20 calls per API, local Docker, data made with the fake AI.

| API | p95 (ms) | max (ms) |
|---|---|---|
| GET /api/me | 2.3 | 2.9 |
| GET /api/projects | 6.1 | 6.8 |
| GET /api/projects/{id} | 5.8 | 9.3 |
| GET /api/projects/{id}/members | 5.7 | 6.6 |
| GET /api/projects/{id}/approval-routes | 5.3 | 5.5 |
| GET /api/projects/{id}/requirements | 4.7 | 5.0 |
| GET /api/projects/{id}/analysis-runs | 7.6 | 8.8 |
| GET /api/analysis-runs/{runId} | 13.8 | 14.8 |
| GET /api/projects/{id}/deliverables | 3.8 | 4.9 |
| GET /api/deliverables/{id} | 6.8 | 8.1 |
| GET /api/deliverables/{id}/approval-records | 7.8 | 8.0 |
| GET /api/designs/{designId} | 9.5 | 14.1 |
| GET /api/designs/{designId}/traceability | 7.2 | 9.3 |
| GET /api/projects/{id}/agent-runs | 5.9 | 6.9 |
| GET /api/agent-runs/{runId} | 6.7 | 10.8 |

The design document of the fake AI is smaller than a real one, so the values for reading designs may be lower than with real data.

## 3. Test cases
Method: **Automated** = the automated tests of section 2, **Owner** = by the owner, **Command run** = the implementation session ran a command and checked.

| TC | Content | Requirements | Method | Test class | Result |
|---|---|---|---|---|---|
| 001 | Sign-up, BCrypt hash stored | REQ-001, NFR-001 | Automated | AuthApiTests | Passed |
| 002 | Duplicate ID, concurrent sign-up | REQ-001 | Automated | AuthApiTests | Passed |
| 003 | Sign-up input rules | REQ-001 | Automated | AuthApiTests | Passed |
| 004 | Login and cookie attributes | REQ-001 | Automated | AuthApiTests | Passed |
| 005 | Same response for failed logins | REQ-001 | Automated | AuthApiTests | Passed |
| 006 | Access without a token refused | REQ-001 | Automated | AuthApiTests | Passed |
| 007 | Expired or forged token refused | REQ-001 | Automated | AuthApiTests | Passed |
| 008 | Request without CSRF header refused | NFR-001 | Automated | AuthApiTests | Passed |
| 009 | Non-JSON sign-up and login refused | NFR-001 | Automated | AuthApiTests | Passed |
| 010 | Startup fails with a missing or short JWT_SECRET | NFR-005 | Automated | AuthPropertiesTests | Passed |
| 011 | No password or token in logs and responses | NFR-001 | Automated | AuthApiTests | Passed |
| 012 | Screen paths distinguished from unknown APIs | REQ-001 | Automated | AuthApiTests | Passed |
| 013 | ja and en message keys match | NFR-008 | Automated | messages.test | Passed |
| 014 | Project creation and defaults | REQ-003, 014 | Automated | ProjectApiTests | Passed |
| 015 | Only my projects are listed | REQ-003 | Automated | ProjectApiTests | Passed |
| 016 | 404 for non-members | REQ-002 | Automated | ProjectApiTests | Passed |
| 017 | 403 for changes by non-PM | REQ-002, 003 | Automated | ProjectApiTests | Passed |
| 018 | Adding roles, duplicate and unknown ID | REQ-002 | Automated | ProjectApiTests | Passed |
| 019 | Removing the last PM refused | REQ-002 | Automated | ProjectConcurrencyTests | Passed |
| 020 | Approval route rules and history | REQ-014 | Automated | ProjectApiTests | Passed |
| 021 | Route change refused during review | REQ-014 | Automated | ProjectApiTests | Passed |
| 022 | Route history cannot be updated or deleted | NFR-002 | Automated | ProjectPersistenceTests | Passed |
| 023 | Nothing left after a failed creation | REQ-003 | Automated | ProjectPersistenceTests | Passed |
| 024 | NUL characters refused | REQ-001, 003 | Automated | ProjectApiTests | Passed |
| 025 | Requirement registration and numbering | REQ-004 | Automated | RequirementApiTests | Passed |
| 026 | Requirement input rules | REQ-004 | Automated | RequirementApiTests | Passed |
| 027 | Access control of requirement APIs | REQ-002, 004 | Automated | RequirementApiTests | Passed |
| 028 | Access check of APIs that take an ID | REQ-002 | Automated | AccessCoverageTests | Passed |
| 029 | An edit returns to DRAFT and clears criteria | REQ-004, 006 | Automated | RequirementApiTests | Passed |
| 030 | Deletion, numbers never reused | REQ-004 | Automated | RequirementApiTests | Passed |
| 031 | Requirement limit and concurrent registration | REQ-004 | Automated | RequirementApiTests, RequirementConcurrencyTests | Passed |
| 032 | Changes refused in review and after approval | REQ-004 | Automated | RequirementApiTests | Passed |
| 033 | Changes refused during an AI run | REQ-004 | Automated | RequirementApiTests | Passed |
| 034 | Permission lost while waiting for the lock | REQ-002 | Automated | RequirementConcurrencyTests | Passed |
| 035 | Error classification, one request | REQ-012, NFR-003 | Automated | AnthropicLlmClientTests | Passed |
| 036 | Classification of content and stop reason | REQ-012 | Automated | AnthropicLlmClientTests | Passed |
| 037 | Settings of the LLM request | NFR-003 | Automated | AnthropicLlmClientTests | Passed |
| 038 | Startup without a key, fake mode | NFR-005 | Automated | LlmConfigTests | Passed |
| 039 | Secrets masked in logs | NFR-001 | Automated | LogMaskingTests | Passed |
| 040 | One real call | REQ-011 | Owner (live) | LlmLiveTests | Passed (2026-12-26) |
| 041 | Run, attempt and result recorded | REQ-011 | Automated | AgentRunTests | Passed |
| 042 | Retry succeeds after a format violation | REQ-012 | Automated | AgentRunTests | Passed |
| 043 | Fails when all answers are invalid, nothing saved | REQ-012 | Automated | AgentRunTests | Passed |
| 044 | Retry by failure class | REQ-012 | Automated | AgentRunTests | Passed |
| 045 | Input cap and daily cap | NFR-003 | Automated | AgentRunTests | Passed |
| 046 | Retry wait and overall time limit | REQ-012 | Automated | AgentRunTests | Passed |
| 047 | Only one of concurrent runs | REQ-012 | Automated | AgentRunConcurrencyTests | Passed |
| 048 | Gate violation refused and recorded | REQ-009, 011 | Automated | AgentRunTests | Passed |
| 049 | Result of an expired run discarded | REQ-012 | Automated | AgentRunTests | Passed |
| 050 | No DB lock held during a call | REQ-012 | Automated | AgentRunTests | Passed |
| 051 | Handling of a failed save | REQ-012 | Automated | AgentRunTests | Passed |
| 052 | Run logs cannot be updated or deleted | NFR-002 | Automated | AgentRunPersistenceTests | Passed |
| 053 | Log viewing and permissions | REQ-011 | Automated | AgentRunApiTests | Passed |
| 054 | 503 for AI runs without a key | NFR-005 | Automated | AgentRunTests | Passed |
| 055 | Instructions in input stay in the data block | REQ-012 | Automated | AgentRunTests | Passed |
| 056 | JSON format checks | REQ-012 | Automated | AgentRunTests | Passed |
| 057 | Analysis result saved, ANALYZED | REQ-005 | Automated | AnalysisTests | Passed |
| 058 | Reference errors retried | REQ-005, 012 | Automated | AnalysisTests | Passed |
| 059 | Schema violations retried | REQ-012 | Automated | AnalysisTests | Passed |
| 060 | Refused in states that cannot be analysed | REQ-005 | Automated | AnalysisTests | Passed |
| 061 | Analysis without findings | REQ-005 | Automated | AnalysisTests | Passed |
| 062 | Re-analysis and history | REQ-006 | Automated | AnalysisTests | Passed |
| 063 | Adopting candidates | REQ-006 | Automated | AnalysisAdoptionTests | Passed |
| 064 | Adoption from an older analysis refused | REQ-006 | Automated | AnalysisAdoptionTests | Passed |
| 065 | Adoption for an edited requirement refused | REQ-006 | Automated | AnalysisAdoptionTests | Passed |
| 066 | Locks and input checks of adoption | REQ-006 | Automated | AnalysisAdoptionTests | Passed |
| 067 | Access control of analysis APIs | REQ-002, 005 | Automated | AnalysisApiTests | Passed |
| 068 | Prompt content and input cap | REQ-005, NFR-003 | Automated | AnalysisApiTests | Passed |
| 069 | Validation of the fake analysis answer | NFR-005 | Automated | AnalysisApiTests | Passed |
| 070 | Real analysis (10 and 30) | REQ-005, NFR-003 | Owner (live) | AnalysisLiveTests | Passed (2026-12-26) |
| 071 | Submission and snapshot | REQ-007 | Automated | ApprovalApiTests | Passed |
| 072 | Submission refused when conditions fail | REQ-007 | Automated | ApprovalApiTests | Passed |
| 073 | State transition table | REQ-007 | Automated | DeliverableTests | Passed |
| 074 | Multi-step approval | REQ-007 | Automated | ApprovalApiTests | Passed |
| 075 | Rejection and resubmission | REQ-007, 010 | Automated | ApprovalApiTests | Passed |
| 076 | Rejection comment rules | REQ-007 | Automated | ApprovalApiTests | Passed |
| 077 | Segregation of duties | REQ-007 | Automated | ApprovalRuleTests | Passed |
| 078 | Approval permission | REQ-002, 007 | Automated | ApprovalRuleTests | Passed |
| 079 | Locks by approval state | REQ-004, 007, 014 | Automated | ApprovalRuleTests | Passed |
| 080 | Concurrent approval actions | REQ-007 | Automated | ApprovalConcurrencyTests | Passed |
| 081 | Submission refused during an AI run | REQ-007 | Automated | ApprovalConcurrencyTests | Passed |
| 082 | Approval records cannot be updated or deleted | NFR-002 | Automated | ApprovalPersistenceTests | Passed |
| 083 | Approval history | REQ-010 | Automated | ApprovalApiTests | Passed |
| 084 | Remaining steps and possible actions | REQ-009, 014 | Automated | ApprovalApiTests | Passed |
| 085 | Approval of the basic design | REQ-007, 010 | Automated | ApprovalGateTests | Passed |
| 086 | Gate decision | REQ-009 | Automated | ApprovalGateTests | Passed |
| 087 | Design generation and saving | REQ-008 | Automated | DesignApiTests | Passed |
| 088 | Generation before approval refused and recorded | REQ-009, 011 | Automated | DesignRuleTests | Passed |
| 089 | Generation refused in review and after approval | REQ-008 | Automated | DesignRuleTests | Passed |
| 090 | Validation and retry of design answers | REQ-008, 012 | Automated | DesignRuleTests | Passed |
| 091 | Uncovered requirements shown | REQ-013 | Automated | DesignApiTests | Passed |
| 092 | Input of regeneration | REQ-008 | Automated | DesignInputTests | Passed |
| 093 | Which rejection comments are included | REQ-008 | Automated | DesignInputTests | Passed |
| 094 | Generated from the approved snapshot | REQ-008 | Automated | DesignInputTests | Passed |
| 095 | Rules of additional instructions | REQ-008 | Automated | DesignInputTests | Passed |
| 096 | Access control of design APIs | REQ-002, 008 | Automated | DesignApiTests | Passed |
| 097 | Design from submission to re-approval | REQ-007, 008, 010 | Automated | DesignFlowTests | Passed |
| 098 | Existing design kept when generation fails | REQ-008, 012 | Automated | DesignRuleTests | Passed |
| 099 | Validation of the fake design answer | NFR-005 | Automated | FakeDesignTests | Passed |
| 100 | Whole flow with the real AI | REQ-005, 007, 008, 013 | Owner (live) | DesignLiveTests | Passed (2026-12-26) |
| 101 | Screen actions by state | REQ-007 | Automated | logic.test | Passed |
| 102 | Name on the approval stamp | REQ-007 | Automated | logic.test | Passed |
| 103 | Finding groups, candidate selection kept | REQ-005 | Automated | logic.test | Passed |
| 104 | All screens at two widths | REQ-001~010, 013 | Owner | - | Passed (2026-12-27) |
| 105 | Refresh with two browsers | REQ-007 | Owner | - | Passed (2026-12-27) |
| 106 | Repeated evaluation | NFR-004 | Owner (eval) | EvaluationTests | Run (2026-12-27). No pass criterion |
| 107 | Aggregation of the evaluation | NFR-004 | Automated | EvaluationMetricsTests, ResultFolderTests, EvaluationRunTests | Passed |
| 108 | Demo data | NFR-005 | Command run | - | Passed |
| 109 | Read APIs within 1 second | NFR-006 | Command run (script) | - | Passed |
| 110 | Run from a new folder using only the README | NFR-005 | Owner | - | Passed (2026-12-28) |
| 111 | No key in the build output | NFR-001 | Command run (script) | - | Passed |
| 112 | No real company or personal information | NFR-007 | Command run (search) | - | Passed |

- The numbers of TC-001 to 103 and 107 all appear in the test code (ranges included). None is missing. TC-104 and 105 are checked by a person and have no test code; TC-108 to 112 are not automated tests. The matching used the numbers written in the test code; whether each test covers the whole of its TC was not reviewed again.
- The requirements of TC-101 to 105 are those handled by the screens (DES-SCR-011).
- TC-112: searched 413 tracked files for mail addresses, telephone numbers, postal codes, company forms and PC paths; 0 findings. The author's own commit information is excluded.
- TC-110: on 2026-12-28 the owner cloned into a new folder and ran it following only the README. Login with the four accounts, the 30 requirements and the analysis by the fake AI were checked. However, the owner could not readily find in the README what the login password was. A description of the password and the command to show it again were added above the login table in the README; it was not run again with the corrected README.

## 4. Summary of the AI evaluation
Analysis prompts v0.1 and v0.2 were each run 5 times (2026-12-27). Planted problems found: 60/65 and 61/65; kind also correct: 55/65 and 57/65. No difference between the two versions was confirmed. An AI judged the results and a person checked 26 of the 130 cells. There is one sample. Details: [evaluation results](eval-results/2026-12-27-analysis-v0.1-v0.2/README.en.md)

## 5. Screenshots
Screens from the run with the real AI on 2026-12-28.

### 5.1 The AI points out a contradiction between requirements (the cut-off time of REQ-009 and REQ-024) (REQ-005)
![The AI points out a contradiction between requirements (the cut-off time of REQ-009 and REQ-024) (REQ-005)](../assets/01-analysis.png)

### 5.2 Approval cannot be requested without acceptance criteria (REQ-007)
![Approval cannot be requested without acceptance criteria (REQ-007)](../assets/02-submit-refused.png)

### 5.3 Whoever approved the previous step cannot approve the next; the button is disabled and the reason is shown (REQ-007)
![Whoever approved the previous step cannot approve the next; the button is disabled and the reason is shown (REQ-007)](../assets/03-segregation.png)

### 5.4 The rejection (差戻し) and its comment stay in the approval history (REQ-007, 010)
![The rejection (差戻し) and its comment stay in the approval history (REQ-007, 010)](../assets/04-rejected.png)

### 5.5 Approved after three steps, with approver and time on each stamp (REQ-007, 010)
![Approved after three steps, with approver and time on each stamp (REQ-007, 010)](../assets/05-stamps.png)

### 5.6 The traceability table shows which design items cover the approved requirements (REQ-013)
![The traceability table shows which design items cover the approved requirements (REQ-013)](../assets/06-traceability.png)

## 6. Defects
No defect tracker was kept. Listed below, from the AI usage log, are defects in code, and design defects that could have led to wrong behaviour, found by review, checks or automated tests and fixed. Mistakes in test code or in verification steps, and mere gaps or unclear points in designs, are not included.

| When | Content | Found by | Handling |
|---|---|---|---|
| S2 | Adding a role was missing from the operations to be locked in the detailed design (design) | Design review by a separate Claude session | Fixed |
| S3 | Code that treats the error `details` only as an array (`LoginPage`) was missing from the list of changes | Frontend build failure | Fixed |
| S4-1 | An AI request was sent twice instead of once (OkHttp resends on `503` + `Retry-After: 0`) | Automated test TC-035 | Fixed |
| S4-1 | The `ANTHROPIC_LOG` environment variable could make the SDK print request bodies unmasked | Implementation session | SDK logging fixed to `OFF` |
| S4-2 | The stale result of an expired run could be saved (design) | The implementation session raised the case; a separate Claude session proposed discarding | Reflected in the implementation |
| S7 | The common data rule could make the model ignore additional instructions and rejection comments (design) | Implementation session | Fixed before implementation |
| S7.5 | As designed, the submission confirmation would not close after a requirement edit, and unsaved candidate selections could be lost (design) | Implementation session | Fixed before implementation |
| S7.5 | Line breaks, narrow inputs and touching buttons at 390px | Screen check by the implementation session | Fixed |
| S7.5 | Saving while offline made the screen disappear and lost unsaved input | Review by a separate Claude session | Fixed |
| S7.5 | A bug from the fix above: a late response overwrote the screen and it stayed loading | Second review by a separate Claude session | Fixed |
| S8-1 | Evaluation tool: file replacement failure, stop on a discarded run, no pause between runs, Korean in code | Review by a separate Claude session | Fixed before the evaluation |

## 7. Not verified
- Automated tests of screen components
- Real AI runs with long source texts
- Concurrent load. The response times are of one user calling in turn
- Browsers other than Chrome
- HTTPS configuration and AWS deployment
- The real AI tests (TC-040, 070, 100) on the current code

## 8. Approval history
| Version | Date | Content | Approver |
|---|---|---|---|
| v1.0 | 2026-12-28 | Test report. Approved on condition that TCs are matched with test classes, defects added and screenshots included (approved on the Korean version) | owner (insectwood) |
| v1.1 | 2026-12-28 | Reflected the result of TC-110 and the README fix; traceability v1.15 (approved on the Korean version) | owner (insectwood) |
