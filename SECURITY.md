# Security posture

The local server binds to loopback. Spring Security permits GET health with hidden details and local OpenAPI assets. Other paths are denied. Sessions are stateless, CSRF checks remain enabled and cross-origin access is not granted. No generated login, JWT issuer or user-facing account endpoints exist yet. The production profile disables API docs and requires explicit database configuration. Do not expose this build publicly.

Use environment injection, dedicated DB credentials and synthetic test data. Never put secrets in Vite variables, source, browser logs, Git or chat. Keep real credentials outside synced folders. If exposed, revoke and rotate, invalidate related sessions, inspect access records and coordinate remediation before publishing.

M2 must add adaptive password hashing, strict token validation, refresh rotation, rate limits, ownership and account lifecycle tests. Later gates include private storage, consent, document isolation and provider review. Dependency audit results apply only to the checked versions. No production security certification is implied.

Report vulnerabilities privately to the project owner with affected version, minimal synthetic reproduction and expected impact. No public reporting channel has been configured.
