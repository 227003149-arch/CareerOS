# Acceptance criteria

[Product specification](../REQUIREMENTS.md) lists every field, status and page. The following checks define release gates. Each workflow requires a happy path and a failure test. The local build includes M1 through M7. [Core API contracts](CORE_API.md) describe the tested backend. M4 covers the corresponding user interface. Real mailbox delivery awaits provider approval.

| Scope | Observable result |
| --- | --- |
| M1 | Clean builds pass. A new PostgreSQL cluster migrates once, rejects duplicate email regardless of case and assigns pending USER. The browser shows live health, fails closed on invalid responses and recovers on retry. Private paths refuse anonymous users. |
| Identity | Visitors can read public pages. A verified user can sign in, refresh once per token, edit a profile, reset credentials, export data and delete the account. An invalid, expired or replayed token fails. A user cannot elevate privileges. |
| Applications and interviews | Two users see only their own applications, history and attached resumes. Filters and pagination agree with Kanban counts. Rescheduled interviews display correctly across time zones. |
| Skills, goals and dashboard | Changes survive reload. Milestone completion changes progress and counts. Empty users see no fabricated data. Reminders respect preferences and deduplication. |
| Files | Reject invalid signatures and PDFs above 2 MB. Enforce quota and ownership on every operation. Expired links and deleted versions cannot be reused. |
| M4 workspace | Verify that private URLs redirect signed-out visitors. After sign-in, upload a sample PDF, link a role, edit it, change the board stage, schedule an interview, open the calendar, update learning and complete a goal. Verify saved state after reload, inbox read state, preferences, dashboard data, mobile navigation, deletion cancellation and logout. |
| Public UI | Landing, terms, privacy and feedback work locally. Test narrow, tablet and desktop widths, theme persistence, keyboard access, failure handling and a recovery path from unknown URLs. |
| Administration | Only ADMIN can moderate and change account status. Record actions without exposing private files, chats or hashes. |
| M5 infrastructure | Deny unconsented work. Bound input, output, time, concurrent work and daily use. Confirm admission under concurrent requests, UTC rollover, consent invalidation, cross-user isolation, deletion, malformed model output and transient failure handling. Verify the native mode plus real PDF indexing and retrieval with Testcontainers and Edge. |
| M6 AI features | Test consent denial, quota exhaustion, prompt injection, isolation, deletion and provider outage. Analyses cite supplied evidence. ATS estimates explain scoring. Interview feedback and roadmaps validate against schemas. Exercise all six screens with the offline model, verify cited replies, reject unverified quotes and stale edits, and test native V7 followed by optional V6. |
| Discovery and community | Import a private HTTPS link with a pasted description. Verify anonymous feed caching, filters, attribution, unavailable bookmarks, matching reasons and idempotent conversion. Test community opt-in, unpublishing, duplicate rejection, replies, likes, alert preferences, abuse limits and reports. Verify private data and actions stay isolated, including for administrators. |
| Release | Verify keyboard and responsive journeys, accessibility, error recovery, dependency checks, restore drill, migration integrity, deployment gates and ₹0 terms. No paid fallback. |
