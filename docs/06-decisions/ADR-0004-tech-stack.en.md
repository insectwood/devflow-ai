# ADR-0004: Tech stack

- Status: Accepted (2026-12-22)
- Date: 2026-12-22
- Decision maker: owner

## Context
This project is a portfolio for Japanese SI and web development positions (ADR-0001), and one person builds the MVP by 2027-01-03. The stack should (1) connect to the experience in the résumé, (2) be common in Japanese workplaces, and (3) be implementable alone within two weeks.

## Decision
| Area | Choice | Reason | Alternatives and why not |
|---|---|---|---|
| Language | Java 21 | Connects to past experience, and is an LTS already established in the field, so easy to explain in an interview. Within the range Boot 4.2 supports | Java 25 (latest LTS): usable with Boot 4.2, but no feature is essential here. Java 17: an older LTS than 21. Kotlin: learning cost |
| Framework | Spring Boot 4.2 | A new project, so the latest line with a long support period. 3.5 reached end of support on 2026-06-30 | Boot 3.5: out of support. Quarkus and others: far from Japanese SI demand and past experience |
| Persistence | Spring Data JPA, Flyway | A standard combination; managing the schema as code makes it reproducible with `docker compose up` alone (NFR-005). SQL triggers are available (NFR-002) | MyBatis: common in SI, but unified on JPA here to limit the learning scope. Liquibase: heavy for this size |
| DB | PostgreSQL | Transactional DDL is safer against migration mistakes; jsonb and array types are used | MySQL: demand in Japan is high, but excluded because of differences in UUID and trigger syntax and DDL that cannot be rolled back (may be reconsidered) |
| Authentication | Spring Security + JWT (HttpOnly cookie) | Required by REQ-001. The cookie keeps the token unreadable by scripts (DQ-005) | Session-based: the requirement specifies JWT. Local storage: exposed to XSS |
| Frontend | React + TypeScript (Vite) | Only a minimal UI, implemented quickly. In demand in Japanese web development | Thymeleaf: server rendering is simple but does not show SPA experience. Next.js: too much for this scope |
| Testing | JUnit 6, Mockito, Testcontainers | Integration tests on real PostgreSQL (essential for verifying triggers). JUnit is the 6 line managed by Boot 4 | H2: excluded because triggers behave differently |
| Execution | Docker Compose | NFR-005 | — |
| CI | GitHub Actions | The repository is on GitHub | — |

Note: statements about demand in Japan are the decision maker's judgement from experience, not survey results.

## Consequences
- Language and framework versions are recorded in `CLAUDE.md`; a change requires updating this ADR.
- The phase 2 path to AWS (ECS Fargate, RDS for PostgreSQL) is consistent with choosing PostgreSQL.
- With Boot 4.2, some libraries may not be compatible yet. Problems are recorded as an Issue in the slice concerned, and an alternative is decided there.

## Related IDs
ADR-0001, ADR-0002, NFR-001, NFR-002, NFR-005, REQ-001

## Sources
- https://docs.spring.io/spring-boot/4.2-SNAPSHOT/system-requirements.html (Java 17 or later, compatible up to 26)
- https://www.oracle.com/java/technologies/java-se-support-roadmap.html
