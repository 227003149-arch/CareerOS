# CareerOS architecture

One React SPA and one Java 21 modular monolith share a PostgreSQL database. This keeps local transactions simple and infrastructure small. A single process means modules scale together. Keep feature boundaries in Java packages and avoid sharing persistence entities across APIs.

## Running slice

```mermaid
sequenceDiagram
  participant View as React Status
  participant Proxy as Vite loopback proxy
  participant API as Spring Security and Actuator
  participant DB as PostgreSQL
  View->>Proxy: GET /actuator/health
  Proxy->>API: Same path
  API->>DB: DataSource health check
  DB-->>API: Connection result
  API-->>View: Aggregate status only
```

React Router selects the status page or fallback. Components render state, services use Axios, Tailwind provides styling and Lucide supplies icons. A timeout, malformed body or failed request yields a retry action. Vite proxies the exact health path and /api/v1/. Production will need same-origin routing. Actuator is operational infrastructure outside the business API.

Spring Boot 3.5 and Springdoc 2.8 run together under Java 21 with JUnit 5. Local native PostgreSQL tests exercise the actual engine without depending on registry accounts. Testcontainers and pgvector follow when vector queries need them. Maven manages aligned versions and npm locks the frontend tree.

## Identity implementation

[API contract](docs/IDENTITY.md) · [Controls](SECURITY.md)

React Hook Form submits authentication requests through the account service. Protected profile loads renew the cookie session when needed. Web Locks serialize refresh requests across supporting browser tabs. The client checks the renewed subject before retrying an update. Authorization stays on the server.

Spring Security validates JWTs and session state before the controller. IdentityService locks the user row for token consumption, rotation and credential changes. The transaction commits replay revocation before the controller returns 401. ProfileService validates links and re-encodes a small cropped avatar. The identity repositories use parameterized Spring JdbcClient for PostgreSQL row locks, returning clauses and explicit owner filters. Spring Data JPA and Hibernate remain configured for later domain models. No ORM validation is claimed for these JDBC tables.

## Planned business request lifecycle

A route calls a feature service under /api/v1. Spring Security validates identity before controller DTO validation. A transactional service enforces ownership, invokes owner-filtered repositories and maps entities to response DTOs. Disable open-session-in-view, fetch required associations explicitly and paginate stable indexed orderings. Standard errors use ProblemDetail with code, fieldErrors and traceId. Map validation to 400, missing identity to 401, denied roles to 403, hidden or missing resources to 404 and conflicts to 409. Never return raw exceptions.

Registration creates a pending USER with an adaptive hash. Single-use verification activates it. Login returns a short-lived signed access token held in memory. Validate signature, issuer, audience and expiry. Store only digests of rotating refresh tokens with a family ID. Use an HttpOnly Secure SameSite cookie and CSRF header on cookie-backed actions. Reuse revokes the family. Logout and password reset revoke sessions. Roles come from the server. ADMIN has explicit moderation permissions only.

## Data and integrations

See [schema and ER diagram](docs/DATABASE.md). Flyway owns DDL. Hibernate validates mapped entities as they arrive. V1 introduces the identity root. Future migrations accompany the owning feature so planned tables can evolve before deployment.

For AI, a feature calls a provider-neutral service with an owner and purpose. Check consent, daily budget, size and deadline before any external call. Parse private PDFs locally, redact, chunk, embed and persist by owner, source version and model. Retrieve within that owner and permitted scope before ranking. Treat retrieved text as data. Validate structured output, attach citations and label estimates. Invalidate old vectors on changes. Bound retries and disable paid fallback. No provider is connected.

## Delivery design

Vite build → static host with SPA fallback and API forwarding → Spring service → pooled TLS PostgreSQL. Private objects use short-lived signed links. Vercel, Render and Supabase are candidates pending approval and verification of free terms. A sleeping service can delay reminders. Queue idempotent work and reconcile missed deadlines on wake. Separate production secrets, require CI before promotion and retain the prior app build with backward-compatible migrations. No remote infrastructure provisioned.
