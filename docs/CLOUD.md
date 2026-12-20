# CareerOS cloud services

M12 covers configuration and synthetic checks. See [the verification record](../REPORT.md) for what has actually run. Keep native and Compose development separate from this project. Do not deploy, transfer real user data, send mail or upgrade a plan as part of this procedure.

## Cost and privacy decisions

Reviewed on 20 December 2026. Recheck the linked terms and remaining allowance in the dashboard before each new environment. Stop on any billing prompt, trial, plan mismatch or shortage of free resources. Never attach a payment method or automate a keep-alive.

| Service | Free limits and operating policy |
| --- | --- |
| [Supabase Free](https://supabase.com/pricing) | Two active Free projects, 500 MB database per project, 1 GB file storage, 5 GB egress and 5 GB cached egress. Project inactivity for a week can cause a pause. Check usage across the organization, including other services. Restore a paused project only with permission. |
| [Brevo Free](https://help.brevo.com/hc/en-us/articles/208580669-FAQs-What-are-the-limits-of-the-Free-plan) | Up to 300 daily sends on Free. Require an eligible account and verified sender. Only validation in [sandbox mode](https://developers.brevo.com/docs/using-sandbox-mode) is approved. No real recipients, live delivery, retries or paid queue. |
| [Offline AI](COACH.md) | Run the approved CPU model locally. Embeddings run in the Java process. No API key for an external model. [Gemini unpaid service terms](https://ai.google.dev/gemini-api/terms) limit submission of personal, sensitive or confidential information. No candidate documents go there. |

Storage, database size and data transfer have separate limits. Check the dashboard before tests and review usage after them. A pause or exhausted quota should surface as unavailability. Never switch to a paid fallback.

## Authorized operator procedure

Use PowerShell 7.4 or later on the trusted Windows development machine. Confirm separate authorization for each account. Use the signed-in owner session only for the intended project. Do not run interactive checks inside CI, a recorded shell, or a support session. Never share a token, key, password, credential file or console dump.

1. Complete a clean local build with `pwsh -NoProfile -File scripts/regression.ps1` as described in [regression](REGRESSION.md). Provider credentials are unnecessary. The PostgreSQL scenario runs the same SQL in an isolated pgvector container and uses a loopback Storage fixture.
2. With permission, create a temporary [Supabase personal access token](https://supabase.com/dashboard/account/tokens). It can have account-wide privileges. Run `pwsh -NoProfile -File scripts/cloud/provision.ps1` and enter it only in the masked prompt. If there are several organizations, enter the intended Free slug. The script checks the Free plan before provisioning, selects Mumbai, enforces database TLS and checks readiness. It never adopts an unrelated project by name. Do not create another project if state is lost. Reconcile the dashboard privately first.
3. The [Management API](https://supabase.com/docs/reference/api/introduction) sets up the [restricted schema](../scripts/cloud/bootstrap.sql), dedicated role and server storage key. Do not run the password SQL manually. The provisioner keeps only the project state under `%LOCALAPPDATA%/CareerOS/m12-mumbai.xml`. Windows encrypts secret fields for this user and machine. Metadata is readable. Keep the file outside source control and synced folders. The temporary access token is never saved. Revoke it through the dashboard after setup. A retry checks the saved project, organization, name and region, and reuses its named storage key.
4. Save the public Supabase [database CA](https://supabase.com/docs/guides/platform/ssl-enforcement) from Database Settings as `.local/checks/prod-ca-2021.crt` in PEM format. The verifier pins the Supabase Root 2021 CA fingerprint, rejects extra certificates and changes no system trust settings. If the provider rotates the root, review its new certificate independently before updating the pin. Run `pwsh -NoProfile -File scripts/cloud/verify.ps1` after a successful setup. The verifier uses a child process with the restricted credentials. It checks database access, schema isolation, pgvector, Flyway migration and validation, then starts Spring on an ephemeral loopback port to check health and unauthenticated restrictions. It uploads a blank generated PDF, compares the private download byte for byte, checks anonymous denial and removes that specific fixture. Investigate interrupted uploads privately. Never clear the bucket or database. Repeat to confirm migrations remain current.

## Email sandbox

The [offline policy tests](../scripts/test-brevo.ps1) run with `scripts/test-ci.ps1`. They check cancellation, rejected credentials, manual retry, paid or mixed plans, inactive senders, missing acknowledgements and the expected three requests. They require no provider access.

1. Run `pwsh -NoProfile -File scripts/check-brevo.ps1 -Simulate` for a local payload check. For the authorized provider check, complete Free onboarding and verify the sender in [Brevo](https://app.brevo.com/). Run the same command without `-Simulate`. Enter a temporary API key in the masked prompt only. Select the intended sender ID if asked. Revoke the temporary key afterward. The script checks plan and sender before making three [transactional API](https://developers.brevo.com/reference/send-transac-email) requests with `X-Sib-Sandbox: drop`, a reserved invalid recipient and synthetic text. It expects a sandbox acknowledgement for verification, password reset and address change. It keeps no credential. On HTTP 401 the prompt allows up to three manual entries in total. A blank entry cancels the check. Never paste a key into chat, a command line or a configuration file. If a key is exposed, stop and revoke it before resuming. Only a completed provider check can confirm sandbox acceptance.
2. Read the sanitized status files in `.local/checks` only alongside the process result. A waiting status can outlive a closed window. Neither a local simulation nor a sandbox response establishes inbox delivery. Production registration, password reset and changes requiring email remain unavailable until real delivery is separately approved, integrated and tested.

## Backend configuration

Use `SPRING_PROFILES_ACTIVE=prod,vector,cloud` in that order. The application takes server-side settings only. Never use a Vite variable, command-line value or committed configuration for a credential.

| Setting | Meaning |
| --- | --- |
| `SUPABASE_PROJECT_REF` | The dedicated project's reference. It selects the fixed Storage origin and pooler tenant. |
| `SUPABASE_POOLER_HOST` | The project's Mumbai shared [session pooler](https://supabase.com/docs/guides/database/connecting-to-postgres) on port 5432. This supports IPv4 and session state for Flyway. Direct connections can require IPv6. Transaction pooling on 6543 is excluded. |
| `DB_PASSWORD` | Password for the restricted careeros login only. Never use the administrative credential. |
| `SUPABASE_CA_FILE` | Absolute PEM path for the Mumbai pooler. The manual verifier supplies the checked file. Retain [TLS verification](https://supabase.com/docs/guides/platform/ssl-enforcement) with hostname checks. By default the JVM trust store is used. |
| `SUPABASE_SECRET_KEY` | Dedicated [server secret](https://supabase.com/docs/guides/getting-started/api-keys) for the backend Storage adapter. It bypasses RLS and has project-wide authority. The bucket name in code limits use by the application. Keep unrelated workloads in other projects. |

The session pool has up to three connections. The role can create objects in the private careeros schema for Flyway. Client roles must lack schema access. Keep this schema outside the public Data API. Cloud applies V1–V10 including the vector and transfer tables. Native and Compose locations stay unchanged. Keep production dev outbox, filesystem paths, local chat key and public API docs unset. The cloud profile has in-process embeddings and evidence-based features only. Running local model generation still requires the [offline profile](COACH.md).

## Document lifecycle

Use the [private bucket](https://supabase.com/docs/guides/storage/buckets/fundamentals) named `careeros-resumes`. It permits PDFs up to 2 MiB. Each version needs affirmative upload consent. Only synthetic samples are approved. The backend checks the PDF, owner, quota and file integrity. Users receive short-lived owner-bound application links. The backend retrieves opaque UUID objects over HTTPS. There are no public object URLs or service keys in the client.

The app allows 10 MiB per owner, 512 MiB of active file metadata across users, and 40 cloud object fetch attempts per UTC day across the workspace. That permits at most 80 MiB of accepted PDF bodies per day. Rejected and failed reservations can reduce availability. Other traffic, provider overhead, untracked objects and delayed deletions also consume quota. These safeguards cannot guarantee the entire organization's usage.

PostgreSQL and object storage cannot share a transaction. Failed rollback cleanup and committed deletions use the pending deletion queue. A worker retries every minute while the service is awake. A timeout, crash or database failure can still leave an orphan. Compare private object IDs with committed metadata and queued deletions before any separately authorized cleanup. Never use a bulk purge. Inspect usage before enabling any future deployment.
