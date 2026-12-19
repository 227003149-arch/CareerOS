# Milestone 9 · Local release checks

Run these checks from the repository root on Windows x64 with PowerShell 7.4 or newer. The [README](../README.md) lists the Java, PostgreSQL and frontend tools. Also prepare the [approved local model](COACH.md), Edge and the Docker Desktop Linux engine with the pgvector and Testcontainers images available. Use only synthetic test data. Keep the interactive app and unrelated services off the test ports.

## Run the suite

```powershell
pwsh -NoProfile -File scripts/prepare-checks.ps1
pwsh -NoProfile -File scripts/regression.ps1
```

The first command anonymously downloads checksum-pinned Windows binaries and public Maven and npm advisory snapshots under the ignored .local/checks directory. It needs no account. Refresh the snapshots when their upstream timestamps are over 72 hours old. See the [Gitleaks CLI](https://github.com/gitleaks/gitleaks) and [OSV-Scanner offline guide](https://google.github.io/osv-scanner/usage/offline-mode/). No software is installed system-wide. These command-line tools run locally. There is no ongoing hosted scanning service.

The second command starts a clean run. Cache the public Maven and npm dependencies using the README build commands first on a new machine. The runner uses the offline caches for the clean build and locked npm install. Maven clean replaces generated backend reports. npm ci replaces the generated node_modules tree. Avoid concurrent checks on the same checkout.

| Stage | What blocks a pass | Evidence |
| --- | --- | --- |
| Git and working files | Shallow history, incomplete scan, private file patterns or a Gitleaks match | Redacted status only |
| Java | Compilation, packaging or unit failure | backend/verify.log and backend/target/surefire-reports |
| React | Locked install, dependency tree, lint, Vitest or production build failure | backend/ui-test.log, frontend/coverage/index.html |
| Native PostgreSQL and Edge | Integration, migration, health, OpenAPI or browser failure | backend/target/check-*/integration.log and frontend/test-results |
| pgvector and local model | Upgrade, generation, data isolation or nested browser failure | backend/live.log and backend/target/vector-browser.log |
| Coverage and completeness | Missing expected suite, skipped check, flaky browser result, missing report or low coverage | backend/target/site/jacoco/index.html and frontend/coverage/coverage-summary.json |
| Dependency advisories | Missing or stale data, incomplete inventory, unexpected package source or integrity, scanner error or any matching advisory | backend/target/bom.cdx.json and backend/target/advisories.json |

## Reading the gates

JaCoCo starts with clean execution data. The native and vector suites append to that same run. The named Maven check runs at the end because unit tests alone cannot measure repository and cross-module behavior. It requires 80% or better overall for lines and branches, plus 80% line coverage in each feature package. The launcher is included in the overall calculation. The XML check uses unrounded counts. A source line shared by nested classes may be counted more than once when summing CSV class rows, so use the XML report totals.

Vitest includes all JavaScript and JSX under src. It requires at least 80% for lines, statements, functions and branches separately. Playwright exercises the compiled workflow dependencies through Vite, Spring and PostgreSQL. The second candidate run uses live local generation. It is part of PgvectorCheck and counts once. The standalone JobicyCheck public network probe is deliberately separate from regression. Provider behavior uses controlled fixtures.

The dependency check constructs a CycloneDX inventory from resolved runtime and test JARs on the Maven test classpath. It compares the packaged libraries against that list and adds the Spring Boot launcher and packaging tools introduced during repackaging. Any unrecognized packaged dependency blocks the check. It checks that OSV returned every distinct package and version in this inventory and in package-lock.json, including optional and bundled dependencies. The lockfile check requires the public npm registry and SHA-512 integrity on downloaded packages. Bundled children use the parent archive's integrity. The scans do not cover the JDK, host software, container layers, inference binaries, Maven build plugins or undisclosed vulnerabilities. No advisory is automatically suppressed.

The secret check examines reachable Git history, staged changes and tracked and nonignored working files. It rejects private file patterns and uses the scanner's default rules with inline allow comments disabled. Local ignored credentials are outside the scan. Pattern matching can miss secrets and cannot certify the absence of personal data. Review staged paths and changes privately before committing. On a real exposure stop, revoke or rotate the credential and investigate privately. Never paste values into a report.

## Diagnose a failure

Run `pwsh -NoProfile -File scripts/check-secrets.ps1` independently. After a clean run, use `scripts/check-coverage.ps1` or `scripts/check-dependencies.ps1` to inspect the existing reports. These commands help diagnosis. Run the full sequence after code or dependency changes. Never combine old results with new code to approve a release. Generated test artifacts can contain local paths and temporary synthetic data. Keep them private. Refer to [the report](../REPORT.md) for observed results and release blockers.

## Spring release blocker

**Resolved in the approved Boot 4 upgrade.** The regression suite and scanner retain their original thresholds and rules.

The initial offline dependency scan matched 26 advisories across nine Java artifacts. Updating compatible versions cleared 23 matches. The remaining three matched Spring Framework 6.2.19. OSV reported two critical and one moderate match. Version matches alone do not establish that a vulnerable feature is reachable.

| Spring advisory | Conditions reviewed in CareerOS |
| --- | --- |
| [CVE-2026-47884](https://spring.io/security/cve-2026-47884/) | No XSLT view or wildcard MVC view rendering is configured. |
| [CVE-2026-47890](https://spring.io/security/cve-2026-47890/) | No server-sent event stream of view fragments is used. |
| [CVE-2026-59281](https://spring.io/security/cve-2026-59281/) | The API returns validation details as JSON. The SPA renders messages as text. It does not use Spring's HTML-escaped binding error view. |

IsolationIT checks the registered CareerOS controller types, rejects view and event return types in those handlers and verifies that validation does not echo submitted markup. Spring identifies 6.2.20 as enterprise-only and 7.0.9 as the first open-source fix in the 7.0 line. The approved migration uses Spring Boot 4.2.1 with Spring Framework 7.1.1 and [JUnit 6](https://docs.spring.io/spring-framework/docs/7.0.2/javadoc-api/org/springframework/test/context/junit/jupiter/SpringExtension.html). It removed the affected 6.2 artifacts from the resolved inventory. The scanner checks all packages again on every run.

For upgrade reviews, compare the resolved library versions in the generated inventory with backend/pom.xml. Check that Spring Boot's managed versions apply and remove temporary overrides after an upstream update. Follow the [Spring Boot migration guide](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide) when changing web, security, Flyway or test starters. Keep this review alongside the current [verification report](../REPORT.md).
