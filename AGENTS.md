# CareerOS contributor instructions

Read REQUIREMENTS.md, docs/ACCEPTANCE.md, ARCHITECTURE.md and ROADMAP.md before editing. Respect the milestone requested in the active task. Preserve unrelated local changes. Keep a Java 21 modular monolith by feature and a React JavaScript SPA. No TypeScript or new stack without approval.

- Keep controllers thin, transactions in services, owner filtering in repositories and request/response DTOs separate from entities. Use /api/v1, validation, safe errors and pagination.
- Add immutable, forward Flyway migrations. Validate with PostgreSQL, including pgvector when needed. Never drop databases or volumes or rewrite applied migrations.
- Reuse accessible components. Show loading, empty, failure and retry states. No dummy actions, invented metrics or job results.
- Deny access by default. Check ownership for every private resource. Protect cookies, redact logs, ignore secrets, use synthetic fixtures, mock external services and require consent before sending documents. Stop and report any credential exposure without printing it.
- Stay at ₹0. Verify official free terms and quotas before any integration. No billing, paid fallback or auto-renewing trials. Get explicit permission for external accounts, repositories, pushes, publication, licensing, cloud resources, credentials, providers, emails, system installs, destructive changes or financial impact. Never request plaintext secrets in chat.
- Inspect, implement small changes, compile, test, fix and rerun. Follow README verification, inspect rendered mobile and desktop pages, check security and migration behavior. Target at least 80% meaningful business logic coverage. Never skip failures or weaken thresholds.
- Record commands, results, limitations and next steps in REPORT.md. Maintain the roadmap, requirements, architecture, learning guide, security notes and changelog. Review staged files for secrets and personal data before a conventional local commit. Never rewrite Git history. No remote operations without approval.
