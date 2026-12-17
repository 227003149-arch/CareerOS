# Milestone 1 · Planning and foundation

17 December 2026 · local Git tag `milestone-1`. Use `git show --stat milestone-1` for the exact commit and file inventory.

## Delivered

- Baseline requirements, acceptance matrix, architecture, ER diagram, learning guide, security boundaries, contributor policy and roadmap.
- backend/pom.xml and src with Spring Boot 3.5.16, security policy, actuator, local Swagger, production profile, initial users migration and MockMvc tests.
- frontend package manifest and lock, Vite, Tailwind, routing, live health page, original SVG, lint, Vitest and Playwright. scripts/smoke.ps1 and check.sql automate local integration. Git ignores local configuration, logs, dependencies and build outputs.
- Chose native isolated PostgreSQL 18.6 on a separate loopback port. The existing Windows database was not the migration target. Only users is implemented. Future schema changes follow their modules.

## Verification

| Command or check | Observed result |
| --- | --- |
| git init -b main, git diff --cached --check | Local repository, no whitespace errors. Targeted staged credential and personal path scan found no matches. |
| mvn -B -ntp clean verify in backend | Executable JAR built. Two security tests passed with zero skips. JaCoCo covered 11/14 lines overall and 10/11 security configuration lines. The separate browser run is outside JaCoCo. |
| npm ci, npm ls --all, npm run lint | Clean install, valid dependency tree and lint passed. |
| npm test | Two Vitest tests passed. Status and health modules covered 13/13 lines and 5/6 branches. |
| npm run build, npm audit | Vite production build passed. npm reported zero known vulnerabilities for this lockfile. No comprehensive backend vulnerability audit yet. |
| scripts/smoke.ps1 | Flyway V1 applied. SQL verified migration history, default role/status and email uniqueness. Health disclosed aggregate status only, OpenAPI returned a document and anonymous actuator environment access returned 401. |
| npm run e2e via smoke script | Four Edge tests passed on final run. Live health, network failure, retry and fallback navigation checked. No horizontal overflow at 375, 768 or 1440 px. Reviewed mobile and desktop screenshots. Temporary servers stopped. |

## Corrections and boundaries

Removed unused Jest DOM due to its Vitest peer mismatch and moved off deprecated ESLint 9 to 10. Split the SQL fixture out of a PowerShell quoting failure. Flyway 11.7.2 warned about PostgreSQL 18, so pinned 11.20.3 and repeated verification without the warning.

No business logic is present to measure against the 80% business coverage target yet. This is a development foundation. No persistent database provisioned, accounts connected, paid services activated, deployment or license applied. Packages came from public Maven Central and npm. The next milestone is authentication and user management, with real email delivery gated on authorization.
