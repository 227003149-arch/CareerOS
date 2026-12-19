# Milestone 8 · Security and data isolation

This review covers the local Spring API, React workspace, PostgreSQL, private PDF directory and optional offline AI. The test accounts, private text, administrator and documents are synthetic. The [verification report](../REPORT.md) records the runs. See [security notes](../SECURITY.md) for operating precautions.

## Who can see what?

| Resource | Access | Regression check |
| --- | --- | --- |
| Health, authentication, published card | Anyone can check aggregate health, start authentication or read a visible public card by its separate ID. The card exposes alias and bio. API documentation is local only. | SecurityTests, NetworkIT and browser API checks |
| Profile, export and workspace | The signed subject owns the private profile, applications, interview schedule, skills, goals, reminders and dashboard. Administrators have the same ownership limit. | IsolationIT reads lists, looks up foreign IDs, attempts changes and checks the original owner's export. |
| Résumés | Owners can issue short-lived version links. Download also requires authentication, current metadata and matching stored bytes. | CoreIT checks foreign access, quota, invalid input and changed bytes. DownloadLinksTests checks link validation. |
| Coaching and search | Processing requires a live grant. Searches and coaching records are scoped to the member and grant. | PgvectorCheck rejects a foreign thread and verifies that a deleted conversation remains unavailable after consent returns. AiGatewayTests covers provider failures, admission and revocation. |
| Discovery | Members can read the shared feed and their own imports. Bookmarks and tracked applications are private. | NetworkIT exercises discovery. The SQL checks reject mismatched bookmark ownership. The upgrade fixture preserves both kinds of bookmark. |
| Discussion | Signed-in members can see visible posts and replies, like posts and report content. Moderators can see reported text. | NetworkIT and Edge exercise reporting and hiding. PostgreSQL rejects likes and replies to a profile. |
| Administration | ADMIN can review account metadata, aggregates, reports and the audit log, and change eligible account states. No general access to private workspaces is granted. | IsolationIT checks both roles and verifies that reactivation cannot revive a prior bearer or refresh session. |

## How to reproduce the review

Use the [Windows verification sequence](../README.md#quick-verification-on-windows). Run the native test cluster before the vector check. The two browser runs use the same local Vite port. Unit tests cover malformed input, throttling, safe errors and production configuration. The native tests use a separate PostgreSQL instance. The vector suite starts with V8 data in an isolated container and exercises V9 followed by optional V6. The external job feed is simulated.

- **Requests and identity.** Unknown routes are denied. The API validates DTOs and rejects unrecognized fields. The browser includes a CSRF header on writes. Cookie-backed refresh and logout without CSRF fail. Signed sessions are checked against current account state. Authorization and authentication checks follow the principles in the [OWASP authorization guide](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html) and [authentication guide](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html).
- **Browser changes.** The account service checks the subject and session ID before accepting renewal of a known session. Tests cover another user, the same user in another session, missing IDs and a delayed response after sign-out. Edge opens two tabs and verifies removal of the private dashboard on sign-out. A browser without BroadcastChannel may show previously rendered content until navigation or another API request. Account changes cannot recall downloads or cancel work the server has already committed.
- **Exports and errors.** The export uses explicit column lists. Password hashes, session tokens, internal grant IDs, embeddings, document digests, provider caches and admin audits stay out. Personal information and coaching history remain sensitive. A synthetic exception verifies that the handler emits a reference without disclosing the message.
- **Files and models.** A synthetic stored PDF is changed after link issuance. Download, extraction and coaching must all reject it. No analysis or model usage is recorded. AI tests check untrusted input and response validation. Model output remains advisory. Review the [offline coach limitations](COACH.md).
- **Browser policies.** Check the generated HTML after a build and run the candidate journey with policy errors treated as failures. See the [OWASP headers guide](https://cheatsheetseries.owasp.org/cheatsheets/HTTP_Headers_Cheat_Sheet.html) and [content security policy guide](https://cheatsheetseries.owasp.org/cheatsheets/Content_Security_Policy_Cheat_Sheet.html).

## Remaining risks

This is a local code and regression review. It does not certify a deployment. The database role, local filesystem and inference runtime are trusted. Database constraints protect selected relationships. The application remains responsible for read isolation. Use private, unsynced storage and synthetic data. Local counters reset with the process and can temporarily delay legitimate sign-ins. PDF parsing still needs process isolation and malware scanning for untrusted public uploads. Prompt filtering cannot guarantee model accuracy or prevent every injection.

Production profile startup rejects mixed local settings, insecure cookies, enabled development docs, development storage, the test outbox and the local model key. Exposure still requires TLS, reviewed host headers, operational key management, distributed throttling, protected storage, delivery approval and deployment checks. The next milestone covers full regression, dependency and secret checks and coverage gates.
