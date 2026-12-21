# CareerOS architecture

One React SPA and one Java 21 modular monolith share a PostgreSQL database. This keeps local transactions simple and infrastructure small. A single process means modules scale together. Keep feature boundaries in Java packages and avoid sharing persistence entities across APIs.

## Core web workspace

The React JavaScript SPA routes public content and identity forms separately from the private layout. Shell reads /me before rendering its child routes. It holds profile updates, transient notices and a refresh counter in memory. useData ignores stale results after a route or filter change. useAction refreshes mounted queries on successful writes. The server enforces ownership on every operation.

- The application list uses URL query parameters and server pagination. Seven independently paged stage queries populate the board. A native select supports stage changes using keyboard, pointer or touch. Details and edit screens have separate URLs.
- Shared forms send editable fields only. A missing linked-record lookup blocks saving until it succeeds. The monthly calendar requests the browser-local half-open interval converted to UTC. Calendar events and linked record pickers follow API pagination in batches of 100. Very large collections may need searchable, incremental pickers.
- Dashboard metrics come from /dashboard. Recharts loads with the dashboard route. A text equivalent exposes activity counts. Settings updates reminder preferences. The browser stores the selected theme separately from account data.
- The existing authenticated Axios client obtains short-lived résumé links, validates the expected local version path, fetches a blob and revokes the browser URL after initiating a download. Feedback uses a local text blob.

## Running slice

```mermaid
sequenceDiagram
  participant View as React Status
  participant Proxy as Vite or local Nginx
  participant API as Spring Security and Actuator
  participant DB as PostgreSQL
  View->>Proxy: GET /actuator/health
  Proxy->>API: Same path
  API->>DB: DataSource health check
  DB-->>API: Connection result
  API-->>View: Aggregate status only
```

React Router maps / to the landing page, /status to live health and unknown locations to a public recovery page. Components render state, services use Axios, Tailwind provides styling and Lucide supplies icons. A timeout, malformed body or failed request yields a retry action. Both Vite and local Nginx proxy the exact health path and /api/v1/. Production will need same-origin routing. Actuator is operational infrastructure outside the business API.

Java 21 runs Spring Boot 4.2 with Spring Framework 7.1, Spring Security 7.2, Spring AI 2.1 and Springdoc 3.3. Tests use JUnit Jupiter 6.1. The Boot dependency management BOM aligns the libraries, including Jackson 3, Flyway and Testcontainers. Local native PostgreSQL tests exercise the actual engine without depending on registry accounts. A separate Testcontainers suite starts PostgreSQL 18 with pgvector for the vector profile. Maven manages aligned versions and npm locks the frontend tree.

## Identity implementation

[API contract](docs/IDENTITY.md) · [Controls](SECURITY.md)

React Hook Form submits authentication requests through the account service. Protected profile loads renew the cookie session when needed. Web Locks serialize refresh requests across supporting browser tabs. The client requires both the original subject and session ID before retrying an update. Authorization stays on the server.

Spring Security validates JWTs and session state before the controller. IdentityService locks the user row for token consumption, rotation and credential changes. The transaction commits replay revocation before the controller returns 401. ProfileService validates links and re-encodes a small cropped avatar. The identity repositories use parameterized Spring JdbcClient for PostgreSQL row locks, returning clauses and explicit owner filters. Spring Data JPA and Hibernate remain configured for later domain models. No ORM validation is claimed for these JDBC tables.

## Core backend

Read the [core API](docs/CORE_API.md) alongside [V3](backend/src/main/resources/db/migration/V3__career_workspace.sql) and [V4](backend/src/main/resources/db/migration/V4__workspace_views.sql). Each feature owns a controller and transactional service. Only request and response records cross the API boundary. The security filter chain verifies the token. Controllers derive the owner from the authenticated principal. Owner-scoped reads and writes return 404 on an inaccessible resource. PostgreSQL composite keys also prevent attaching another owner’s objects.

- Applications use a Hibernate-mapped aggregate and Spring Data JPA for filtered pagination and grouped board counts. Pessimistic row locks serialize concurrent stage moves. JPA flushes the parent before the JDBC history insert in the same transaction.
- Interview queries join the application for current company and title. Calendar queries compare absolute instants with a half-open range. The client chooses how to display a time in the viewer’s zone.
- Skills and goals use parameterized JdbcClient queries, bounded pages and batched child reads. Replace operations update the parent and children atomically. Milestone toggles lock the goal before calculating progress. Role tags come from the owner.
- Résumé metadata, user quota checks, version numbers and one default share an owner lock. Local files use server-generated UUIDs. Write rollback removes the newly created object. A PostgreSQL trigger queues deletions in the same transaction as the row removal, including account cascades. A single-process worker retries pending objects every minute. The PDF is inaccessible through the API after commit.
- The dashboard uses owner-filtered aggregates and two SQL views. Notifications reconcile on demand against deadlines, skill completion and scheduled reminders. A user lock and unique event key prevent duplicate reminders. The identity module publishes account events synchronously inside its transactions.
- Personal export reads the profile and allowlisted owner tables in a repeatable-read transaction. It excludes password material, token tables, file hashes and PDF bytes. This local export materializes the full account in memory. Stream large exports before scaling.

## Business request lifecycle and remaining conventions

A route calls a feature service under /api/v1. Spring Security validates identity before controller DTO validation. A transactional service enforces ownership, invokes owner-filtered repositories and maps entities to response DTOs. Disable open-session-in-view, fetch required associations explicitly and paginate stable indexed orderings. Validation uses ProblemDetail with fieldErrors. Uniform codes and trace IDs remain planned. Map validation to 400, missing identity to 401, denied roles to 403, hidden or missing resources to 404 and conflicts to 409. Never return raw exceptions.

Registration creates a pending USER with an adaptive hash. Single-use verification activates it. Login returns a short-lived signed access token held in memory. Validate signature, issuer, audience and expiry. Store only digests of rotating refresh tokens with a family ID. Use an HttpOnly Secure SameSite cookie and CSRF header on cookie-backed actions. Reuse revokes the family. Logout and password reset revoke sessions. Roles come from the server. ADMIN has explicit moderation permissions only.

## Data and integrations

See [schema and ER diagram](docs/DATABASE.md). Flyway owns DDL. Hibernate validates mapped entities as they arrive. V1 introduces the identity root. Future migrations accompany the owning feature so planned tables can evolve before deployment.

### AI processing

The [M5 API](docs/AI.md) uses separate consent, model and persistence boundaries. A grant identifies one period of local consent. New grants get a new UUID. The service verifies consent before extracting an owner-checked PDF and again before storing or returning model work. The V6 foreign keys bind each passage to both the owner’s grant and the immutable résumé version. The local model implements Spring AI EmbeddingModel using deterministic word counts. A parameterized pgvector query restricts the owner, version, grant and model before ordering by cosine distance. Exact scans suit one small version. No shared approximate index is required.

AiPolicy uses a short transaction and owner lock to count and reserve attempts. AiGateway runs the model outside that lock on a bounded executor and records the outcome independently. Only explicitly transient failures can retry within the original deadline. The SpringModels adapter provides a fixed system instruction and separate untrusted message for controlled ChatModel tests. The application has no tool execution, paid fallback or public prompt endpoint. A future external model requires new provider-specific authorization and consent.

## Delivery design

The [personal demo](docs/DEPLOYMENT.md) uses a Vite build on Vercel Hobby with SPA fallback and same-origin forwarding to Spring on Render Free. A demo build omits registration and email-dependent forms. The backend independently enforces the mail restriction. A sleeping service can delay reminders. Queue idempotent work and reconcile missed deadlines on wake. Separate production secrets, require CI before promotion and retain the prior app build with backward-compatible migrations.

## M12 service boundaries

The [cloud profile](docs/CLOUD.md) uses a dedicated Supabase Free project in Mumbai. PostgreSQL connects through a TLS-verified shared session pooler with three application connections. The restricted login owns application objects in the careeros schema. pgvector resides in extensions. The cloud-only Flyway V10 row serializes storage reservations and tracks transfers across restarts.

Spring checks ownership and issues two-minute signed application links. The Storage adapter alone holds the server key. It accepts only the configured private PDF bucket, opaque object names and bounded downloads. The UI requests separate consent for each upload. Deletes follow the committed database queue. Rollback attempts compensation and queues failed deletions. Reconciliation is required after ambiguous network failures.

Embeddings run within Java. The approved chat model runs only in local mode. Cloud mode stores consented search data in the private PostgreSQL schema and keeps external generation disabled. Brevo validation is a separate operator action using synthetic sandbox payloads. The application has no live mail transport.

## M6 · Career coach

The [coaching API](docs/COACH.md) uses CoachController for authenticated DTOs, CoachService for orchestration, CoachStore for owner-filtered queries and Evidence, Practice and LearningPlan for deterministic scoring and planning. Managed transactions never hold the account lock while waiting for inference. A short final transaction checks the current grant and saves a new record or compares its revision. Stale edits return 409. The React tools share navigation, forms and paginated history. The browser cannot set a provider endpoint.

LocalChatModel implements Spring AI ChatModel against a fixed loopback server. The reviewed launcher supplies a one-run credential. AiGateway validates plain-text structured output and controls admission. CareerRetrieval ranks short workspace snapshots in a transaction-local pgvector table alongside separately indexed document passages. CoachService validates a generated quote against citations before saving it. A client can always inspect the source excerpts.

## M7 · Job discovery and community

[Discovery contracts and ranking](docs/DISCOVERY.md) cover the Jobicy refresh, imports, recommendations and the public profile boundary. A database reservation commits before the single anonymous provider request. A successful batch replaces the active shared slice in one short transaction. Owner-specific imports and bookmarks join the shared listings inside JobRepository. The current bounded set (50 shared, 100 private and at most 100 bookmarks per owner) is filtered and ranked in Java, then paged. Revisit this approach before raising the limits. A user lock serializes conversion through ApplicationService so the application and its initial stage are saved together with the bookmark link. No outbound application action exists.

PublicCardController returns an explicit projection from opt-in community data. Signed-in discussions use a single self-referencing table for public cards, posts and immediate replies. The service checks the parent kind and visibility. Moderation locks the subject and records the decision and audit entry together. The admin overview uses aggregate queries. Notification reconciliation includes recommendations and member activity without contacting Jobicy or the model. The dashboard shows up to three ranked jobs. AI explanations are a separate, user-initiated action.

## M8 · Security boundaries

Spring Security authorizes routes and checks the administrator role again at the service boundary. Requests derive the owner from the authenticated principal. Repository predicates and composite foreign keys protect private links. V9 binds bookmarks to the listing audience and discussion interactions to posts. WorkspaceExport selects a fixed set of columns per table. A schema addition requires an explicit decision before it can appear in exports.

The SPA rejects nonlocal API paths and keeps a generation counter for in-flight work. Session changes invalidate old responses. Supporting tabs exchange a single change signal over BroadcastChannel. The browser checks session continuity for retries while the API validates each signed request and current session. See [the review](docs/ISOLATION.md) for the test matrix and deployment limits.

## M9 · Local verification

The Boot 4 web MVC, Flyway and security starters explicitly enable each module. Jackson 3 rejects unknown request fields and numeric enum ordinals. A missing goal milestone flag defaults to false. A new roadmap or chat starts at revision zero. The request records supply those defaults locally. Existing revision checks, consent checks and private response projections remain in place.

The [regression runner](docs/REGRESSION.md) separates tooling from the application. Neither the SPA nor the Java process contacts a vulnerability service. A clean unit build starts JaCoCo collection. Isolated PostgreSQL suites add execution data in separate processes. The final check consumes the combined report plus Vitest and Playwright results. The dependency inventory uses resolved JARs and the npm lockfile. Gitleaks examines local Git state without a remote. All generated evidence remains ignored.

## M10 · Single-origin local containers

The [Compose configuration](docker-compose.yml) runs three non-root Linux services. Nginx serves the compiled React app and forwards versioned requests and the health probe to Spring on the web bridge. A second bridge connects only Spring and PostgreSQL. The Windows host can reach the web and database ports on loopback. Nginx resolves the backend through Docker DNS and discards forwarded client addresses. The API rate limiter sees one proxy address in this local setup.

On first initialization PostgreSQL creates the vector extension and a login for Flyway and application queries. A separate volume carries that login's password to Spring's config tree. The database probe authenticates with the same role and checks the extension. The API starts after that probe, runs Flyway and validates the schema. Nginx starts after the API is healthy. Its probe checks the SPA and proxied health route. [Storage and verification](docs/DOCKER.md) describe which state survives replacement.

## M11 · Continuous integration and release gate

[CareerOS CI](.github/workflows/ci.yml) uses disposable standard Linux runners. A full checkout supports the history scan. Maven and npm caches are keyed by the corresponding dependency manifests. The same PowerShell entry points drive local and hosted tests. The test source tree supplies an authenticated loopback chat fixture. The deployed API does not include that class. Vector retrieval still uses a real PostgreSQL container.

A successful regression permits the image build job. A separate main-only job checks the live ref against the revision tested and checked out for this run. The [manual deployment gate](docs/CI.md#release-handoff) verifies all three hosted jobs and the private main SHA again before publishing. Provider credentials remain outside Actions. Pull requests receive no release output.
