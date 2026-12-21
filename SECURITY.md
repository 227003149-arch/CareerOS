# Security posture · local development

The local API listens on loopback. Keep it private. Production requires TLS, a reviewed proxy, managed signing keys, real delivery, distributed abuse controls and operating procedures before exposure. Email delivery and hosted storage remain unconfigured. The only network job integration is the approved anonymous Jobicy feed. The development outbox grants access to any local test account, so use only synthetic data and a private user directory. Never publish or sync it. Expired files are removed on subsequent delivery. Delete stale files from your own local inbox when finished.

## Controls

- Public routes are limited to aggregate health, local documentation, CSRF bootstrap, named authentication operations and the limited public projection of published community cards. Other requests require a signed principal or are denied. The admin check requires ADMIN. Profile queries always use the JWT subject. Cross-origin access is not enabled.
- Passwords are 12–128 characters at creation. Spring PBKDF2 uses HMAC-SHA256, a fresh 16-byte salt and 600,000 iterations. Login runs the hash check even for unknown email. Identity changes and deletion require the current password.
- JWTs carry subject, session, issuer, audience, role and a ten-minute expiry. HS256 uses a fresh 256-bit server key at boot. Restart invalidates access tokens. Each request checks live status, current role and session in PostgreSQL. The browser keeps access tokens only in memory. Invalid signatures, expired sessions and stale roles fail.
- Refresh cookies are HttpOnly, SameSite Strict and scoped to /api/v1/auth. Secure is enabled outside the loopback local profile. Rotation keeps token digests under an absolute seven-day session. Reuse revokes the family. Sign-out ends the session. Credential changes revoke all sessions and action tokens. Expired sessions are pruned on login.
- Verification, reset and address-change codes are single-use, purpose-bound and valid for 20 minutes. A replacement invalidates its predecessor. The database stores only digests. Local delivery writes the plaintext code to the test outbox. This simulates possession and cannot verify ownership of an actual mailbox.
- Anonymous and cookie-backed writes use Spring CSRF with an HttpOnly cookie and masked header obtained from GET /api/v1/auth/csrf. The SPA sends the header on all writes. Bearer authentication never relies on the refresh cookie for profile access.
- A bounded in-memory limiter applies per source address per minute, 90 API writes and 20 password or profile operations. It rejects oversized or chunked writes. Only POST multipart /api/v1/resumes permits a 2 MiB file plus 64 KiB of form overhead. Other writes retain the 220,000-byte limit. Behind Vite, clients can share a limit. This single-process control resets on restart. Separate 60-second account limits apply to login, credential confirmation and code requests. See [identity limits](docs/IDENTITY.md). Distributed limits and trusted proxy handling are still needed before deployment.
- Profile avatars are client-cropped and server-decoded PNG thumbnails. HTTPS links are validated as data and never fetched. Sensitive request bodies must stay out of logs. Use private environment injection. No provider keys belong in the SPA.

## Workspace isolation and files

The signed subject scopes all core APIs including ADMIN requests. Composite keys bind references to the same owner. SQL values are bound and sort fields are allowlisted. Sensitive exports include profile and workspace data. Keep exports private.

The development store lives outside the web root, under the local OS user’s home directory by default. Use a dedicated directory with owner-only OS permissions on a nonsynced disk. The app does not encrypt local files at rest. File names are UUIDs. Download requires a current JWT for the same owner, current metadata, an unexpired HMAC signature, and a matching stored digest. Keys are per process. Restart invalidates all outstanding links. Never log or share signed URLs.

Use synthetic test PDFs locally. The server validates type, extension, signature, size, page count and parser acceptance. [Apache PDFBox](https://pdfbox.apache.org/download.html) extracts text on demand. Parsing runs in the API process and provides no malware scan, OCR or guaranteed CPU limit. Before public uploads, isolate parsing, add scanning, protect backups, monitor the deletion queue and reconcile orphaned files after any abrupt process failure. Schedule cleanup only against the storage directory paired with the database. Production storage and real delivery remain unconfigured.

Design references include [OWASP password storage](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html), [OWASP recovery](https://cheatsheetseries.owasp.org/cheatsheets/Forgot_Password_Cheat_Sheet.html) and [refresh token rotation](https://www.rfc-editor.org/rfc/rfc9700.html#section-4.14).

Report issues privately to the owner with a synthetic reproduction. If credentials are exposed, revoke and rotate them, invalidate affected sessions and review access before release. No public reporting channel or production security certification exists.

## Browser workspace

The [M8 review](docs/ISOLATION.md) documents authorization and tests. Spring applies no-store, same-origin resource policy, no-referrer and a restrictive content policy to API responses passing through its security chain. Server failures handled by ApiErrors carry a random reference. The handler logs only the reference and exception type. Keep application, proxy, framework and SQL debugging off for private data.

Vite sets frame denial, nosniff, no-referrer, no-store, same-origin resource and permissions headers. The generated HTML restricts scripts and connections to the same origin in the production build. Development permits loopback WebSockets and hashes the inline refresh bootstrap. Inline styles remain enabled for the UI. A future static host must serve equivalent headers including frame protection. The HTML meta policy alone cannot block framing.

The private layout reads /me before opening child routes. On an expired session the client clears its in-memory bearer value and returns to sign-in. The API applies ownership checks even for direct requests. The theme is the only workspace preference written to localStorage. Filters and record IDs appear in browser history, so avoid entering sensitive information into searches.

Only use synthetic documents in development. The download client checks the expected same-origin path and version, then uses an authenticated request for the bytes. Signed links stay out of the browser address bar. Local PDF, JSON and feedback downloads remain on disk after logout and account deletion. Store or remove these files securely. Feedback has no network submission. Links entered for jobs, meetings and learning resources open only on user action and suppress referrers.

## AI infrastructure

The [local processing guide](docs/AI.md) describes the permitted data flow. No external AI transport is registered. The current grant authorizes local processing only. Consent, usage, indexing and searches are owner scoped. Grant UUIDs rotate after revocation. Composite foreign keys remove chunks when either the source version or its grant disappears. Usage survives grant changes to prevent quota resets. The personal export contains the grant timestamp and usage metadata. Internal grant IDs, vectors and indexed text stay out of exports.

Keep the database and backups private. Excerpts can contain personal or confidential text even after contact filtering. Treat matches as untrusted text in the browser and in any future prompt. Pattern checks catch common injection and credential forms and cannot guarantee sanitization. The controlled generation test uses a fixed instruction, a separate user message, no tools and strict JSON validation. A future external integration needs a new consent scope, terms review, explicit approval, provider-level quota and transport timeouts, plus independent output and injection evaluation. Never send real personal documents to an unpaid API with incompatible data terms.

## Offline coaching

The [M6 launcher](docs/COACH.md) pins the model and server binary, starts only on loopback, disables prompt caching and server logging and restores process variables on exit. Leave the local directory private. Trust the entire runtime directory including its libraries. This is a development setup for a trusted machine. A privileged local process can inspect files and process memory. Keep debug HTTP tracing off. Never put the temporary credential into URLs, browser configuration or committed files.

Coaching records and personal exports can include private excerpts, interview answers, goals and summaries. Revoking consent deletes the corresponding reports, conversations, plans, interviews and persistent embeddings. Deleting a résumé version deletes records directly linked to it. Editing a workspace source refreshes future retrieval. Historical transcripts can still quote an earlier record after its removal or unindexing. Delete those transcripts or revoke consent to remove retained excerpts. Secure existing exports and backups separately.

User data is untrusted. Local model output cannot set scores, resource URLs, database queries or permissions. Only verified spans are shown as generated chat quotes. Excerpts may lack context. The remaining advice is probabilistic and must be checked for accuracy and prompt manipulation. Use synthetic development data even in offline mode.

## Job listings, community and administration

The [provider guide](docs/DISCOVERY.md) records the approved anonymous Jobicy scope. The Java client fixes the host and query, bypasses proxies, follows no redirects, sends no authorization and bounds response size and elapsed time. No server request is made to a pasted listing URL. Treat all listings and contributions as untrusted. The UI renders plain text, never provider HTML. Verify the destination before interacting with a link. Jobicy is a third party and can see the requesting server's network address.

The public profile projection is limited to a separate random ID, alias and bio. It never serializes the private profile, and it becomes unavailable on unpublishing, hiding or disabling. A published alias labels older contributions too. An alias is not proof of identity. Do not disclose sensitive information. Members can delete their own content. Thread deletion cascades to replies. Recent duplicate messages are rejected. A database counter limits successful community creations, reports and like requests to 12 per account per minute. The HTTP write limiter also applies. Moderation is reactive and requires human review.

The server enforces the ADMIN role. Admin data includes account email, ID, status, role, creation time, aggregate metrics, reported text and a minimal audit log. Disable and reactivate apply only to regular verified accounts. Both remove sessions and outstanding codes. No admin role assignment route or default admin is included. Reviewer credentials used by smoke exist only for the disposable local fixture. Avoid logging test process variables. Never enable test tooling against a real database.

## Local regression and release checks

Run the [M9 checks](docs/REGRESSION.md) before release. The project uses local [Gitleaks](https://github.com/gitleaks/gitleaks) and [OSV-Scanner offline mode](https://google.github.io/osv-scanner/usage/offline-mode/) with public advisory snapshots. The scanner inventory contains package coordinates and versions. Test reports can include synthetic fixtures and local paths. Keep them out of Git and do not upload them. Recheck advisories regularly. A clean report only covers known matches in the scanned inventory at that time. See [verification history](REPORT.md) for outstanding findings.

The approved Spring Boot 4 upgrade removed the three [Spring 6.2 advisory matches](docs/REGRESSION.md#spring-release-blocker) from the tested dependency inventory. Keep validation of unknown properties and numeric enum ordinals enabled. Use the complete check on dependency changes, including the session, CSRF, private export and AI isolation tests. Update the public OSV snapshots before making release decisions.

## Local containers

Use [the local launcher](docs/DOCKER.md) with synthetic data. HTTP and development cookies are limited to loopback use. The Docker daemon, local administrators and anyone who can execute commands in the database or API containers are trusted. The database socket permits bootstrap administration inside the container. Host connections require SCRAM. The application login can run schema migrations but cannot create roles or databases. The bootstrap role has no password after initialization.

Keep all three volumes private. The key volume contains a plaintext database password with restricted file permissions. The API reads it through a read-only mount. Nginx receives no volume. Do not share volume contents, codes, browser sessions, authenticated request traces or full container diagnostics. Use the clipboard helper only on a trusted machine with clipboard sharing and history disabled. Request new codes after a restart. Do not publish this stack directly to a network.

The live server returns an empty 403 directly for missing CSRF tokens. Forwarding a denial to the protected error route previously replaced the status with 401. Keep that route private and test both the live server and Nginx.

## GitHub Actions

Use [the CI policy](docs/CI.md) for changes to main. The workflow uses a read-only token, immutable action references and checkouts without persisted credentials. It supplies the GitHub token to the main-ref API call only in the release job. Application tests receive no provider secrets. Keep caches limited to package downloads. Avoid uploading logs, generated reports, databases, document fixtures or request traces. Review runner output privately if a check fails.

A private repository still shares author and committer metadata with readers. Review all reachable history and file paths before publication. Use official authentication and a credential manager. Never embed a token in a URL or report. Recheck visibility, the target account, the intended commit and paid-usage restrictions before remote operations. Future provider auto-deploys must stay disabled until an approved deployment consumes the verified SHA.

## M12 cloud controls

Use the [operator guide](docs/CLOUD.md) for the dedicated Free project. Protect the Windows account and its DPAPI state. Never print the state file, run the password SQL interactively, trace authenticated HTTP requests, expose secrets to the SPA or add provider credentials to CI. Revoke each temporary setup key after use. If a credential is exposed, stop work, notify the owner without reproducing it and arrange authorized rotation. The app must never receive the project administrator password or personal access token.

The database role has schema creation privileges within careeros for migrations and cannot administer the server. Keep the schema inaccessible to client roles. Storage uses a project-wide server key with elevated privileges. Application-side ownership checks, private bucket settings, configured size and MIME limits, restricted HTTPS destinations, no redirects, transfer budgets and integrity checking all matter. A bucket must stay private even during maintenance. Do not rely on UUID secrecy.

For this phase use synthetic data only. Consent for private PDF storage is separate from AI processing. Retain the local-only model boundary and sandbox-only email checks. Require separate approval before live delivery, cloud data imports, public exposure or changes to billing.

## Hosted personal demo

Keep the scope limited to sample data. Use the [operator release procedure](docs/DEPLOYMENT.md) and verify provider names, ownership and plan eligibility privately. Render must have access to just the private application repository. Treat its environment and builds as privileged because the Storage key bypasses RLS. Never point a preview, fork or unverified revision at those settings. Publish only approved static assets to Vercel. Keep request logs, URL parameters and full provider error payloads out of reports.

Never paste tokens in chat. Use short-lived, workspace-scoped credentials in the private operator windows, revoke them after the checks and protect the local Windows user. Email-dependent flows remain blocked. Test-only account creation requires explicit authorization for synthetic data. Use a fresh random identity per check, verify deletion and investigate interrupted checks before rerunning.
