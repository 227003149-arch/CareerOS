# Acceptance criteria

[Product specification](../REQUIREMENTS.md) lists every field, status and page. The following checks define release gates. Each workflow requires a happy path and a failure test. M1, local M2 and the M3 backend are implemented. [Core API contracts](CORE_API.md) describe the tested backend. M4 covers the corresponding user interface. Real mailbox delivery awaits provider approval.

| Scope | Observable result |
| --- | --- |
| M1 | Clean builds pass. A new PostgreSQL cluster migrates once, rejects duplicate email regardless of case and assigns pending USER. The browser shows live health, fails closed on invalid responses and recovers on retry. Private paths refuse anonymous users. |
| Identity | Visitors can read public pages. A verified user can sign in, refresh once per token, edit a profile, reset credentials, export data and delete the account. An invalid, expired or replayed token fails. A user cannot elevate privileges. |
| Applications and interviews | Two users see only their own applications, history and attached resumes. Filters and pagination agree with Kanban counts. Rescheduled interviews display correctly across time zones. |
| Skills, goals and dashboard | Changes survive reload. Milestone completion changes progress and counts. Empty users see no fabricated data. Reminders respect preferences and deduplication. |
| Files | Reject invalid signatures and PDFs above 2 MB. Enforce quota and ownership on every operation. Expired links and deleted versions cannot be reused. |
| Administration | Only ADMIN can moderate and change account status. Record actions without exposing private files, chats or hashes. |
| AI | Test consent denial, quota exhaustion, prompt injection, isolation, deletion and provider outage. Analyses cite supplied evidence. ATS estimates explain scoring. Interview feedback and roadmaps validate against schemas. |
| Discovery and community | Imported links work without a provider. Recommendations explain ranking. Public profiles are opt-in. Reports and moderation never grant access to private data. |
| Release | Verify keyboard and responsive journeys, accessibility, error recovery, dependency checks, restore drill, migration integrity, deployment gates and ₹0 terms. No paid fallback. |
