# CareerOS on Docker Desktop

For local development with synthetic data. Start Docker Desktop in Linux container mode. On Windows use PowerShell 7.4 or newer at the repository root. The interactive stack needs no host JDK, Node installation, PostgreSQL server or cloud storage.

```powershell
pwsh -NoProfile -File scripts/compose.ps1 up
```

Wait for three healthy services. Open [CareerOS](http://127.0.0.1:5173) or [the health check](http://127.0.0.1:5173/actuator/health). The launcher targets the local Desktop Linux engine, uses an empty Docker client configuration and disables Compose dotenv loading. It builds with Compose, then runs `docker compose up -d --no-build --wait --wait-timeout 240` in project `careeros`. On a cold build allow several minutes for public image, Maven Central and npm downloads. The build uses pinned image digests, the Maven verification phase and the npm lockfile.

Use the existing eligible local Desktop installation. Check [Docker Desktop license terms](https://docs.docker.com/subscription/desktop-license/) for your organization. Personal use is free. [Docker Hub's unauthenticated limit](https://docs.docker.com/docker-hub/usage/pulls/) is 100 pulls per six hours per IPv4 address or IPv6 /64. Shared networks share the quota. If throttled, wait for the window to reset. No registry login, payment or hosted storage is required by the project.

## Use a local account

Register with an address such as `candidate@example.invalid` and a unique test password. Keep clipboard history and synchronization off. On a trusted computer run the following command and enter the same synthetic address at the prompt.

```powershell
pwsh -NoProfile -File scripts/compose.ps1 code
```

Paste the copied code into the verification form, then clear the clipboard. For password resets use `code -Purpose reset`. To confirm an address change use `code -Purpose email` with the new address. Codes live in the API's temporary inbox. Request another after restart. No email is sent.

In Settings, opt in to local processing before indexing a synthetic PDF. The container includes local word-based embeddings and pgvector search. It has no generation runtime or remote model fallback. Use the [native model launcher](COACH.md) for generated suggestions and the [native setup](../README.md#run-interactively) for development with live reload or Swagger. Native and Docker storage are separate. The job feed is requested only by an explicit refresh.

## Operations and configuration

```powershell
pwsh -NoProfile -File scripts/compose.ps1 status
pwsh -NoProfile -File scripts/compose.ps1 stop
```

Use `up` again after changes. The launcher's port and quota overrides come from your shell. Leave native database variables unset for this stack.

| Setting | Default | Purpose |
| --- | --- | --- |
| CAREEROS_WEB_PORT | 5173 | Loopback Nginx port. Change it if Vite is running. |
| CAREEROS_DB_PORT | 5433 | Loopback PostgreSQL port. Native PostgreSQL commonly uses 5432. |
| RESUME_QUOTA_BYTES | 10485760 | Per-user private file budget. Each PDF is limited to 2 MiB. |
| SPRING_PROFILES_ACTIVE | local,vector | Set by Compose along with the internal JDBC URL and the local storage paths. |

For example, set `$env:CAREEROS_WEB_PORT='5174'` before `up`, then browse to [port 5174](http://127.0.0.1:5174). Use the same shell for the other commands. Containers share a web bridge for Nginx and Spring and a separate database bridge for Spring and PostgreSQL. The API has no published host port. The proxy serves SPA routes on refresh and forwards only /api/v1/ and /actuator/health.

The [health dependency order](https://docs.docker.com/compose/how-tos/startup-order/) checks the application database login and vector extension, then Spring readiness, then the static page and proxied health response. A failed check blocks startup of dependents. Check `status` first. A port conflict requires a free loopback port. A failed database check warrants checking the project name and paired volumes before making changes. Keep logs and diagnostic output private.

## Persistent data

| Project volume | Mount | Contents |
| --- | --- | --- |
| postgres-data | /var/lib/postgresql | PostgreSQL 18 cluster including metadata, sessions, application data and embeddings |
| database-key | /run/careeros-key | First-boot application password, read-only in the API |
| resume-data | /data/resumes | Private résumé version bytes, accessible to the API user |

The database image creates pgvector and the restricted application role once. Missing keys on an existing cluster block startup. A key without the matching cluster also blocks initialization. A mismatched password fails the authenticated health check. The API runs Flyway against the existing schema at startup. Access and download signing keys are deliberately temporary. A valid refresh session can obtain a new access token. Request new download links after restarting the API.

The volumes are local plaintext data. Keep Docker access private. A container recreation test is not a backup. For a consistent offline backup, stop all three services first, capture all three named volumes as a matched set with ownership intact, and protect that copy with encryption. Plan a restore into separate volumes using the same PostgreSQL major version. Never prune volumes, use a volume-removal flag, change database major versions in place or reinitialize a failing database. Obtain explicit approval before any destructive operation. See [security notes](../SECURITY.md).

## Verify replacement and storage

This optional test also needs Node 24, installed frontend dependencies (`npm ci` in frontend), Edge and free ports 15174 and 15433. Run it separately from [native regression](REGRESSION.md), which replaces the local dependency tree and test reports.

```powershell
pwsh -NoProfile -File scripts/compose.ps1 verify
```

The script prints a unique test project name. It creates three isolated volumes, registers a synthetic user, saves a linked application, uploads a generated PDF, grants local processing consent and indexes a passage. It checks the service identities, security settings, ports, database role, Flyway and proxy restrictions. It replaces all three test containers and compares their IDs, file bytes, application and search result. Edge signs in and checks the saved passage at 1360 and 375 pixels. Screenshots stay under ignored `backend/target/compose-playwright`.

On success the test deletes its synthetic account. The launcher removes only the test project's containers and networks. Volumes remain even after a failure and may contain synthetic fixtures. To reuse them, pass `-TestProject` followed by the previous test project name to `verify`. Only use the generated test name for this purpose. Never point verification at an interactive workspace.
