# Local AI infrastructure · 0.5.0

## Try the workflow

The default local profile provides consent and usage controls on native PostgreSQL. It requires no extension. To index and search PDFs, use a dedicated local pgvector-capable PostgreSQL database. The automated check below provisions one temporarily. No API key, paid fallback, account login or trained model is required.

1. For interactive use, follow [the local setup](../README.md) with a dedicated database that supports pgvector. Use a database where the extension already exists or the owner can create it. Set `$env:SPRING_PROFILES_ACTIVE='local,vector'` before starting the backend. Keep the vector profile enabled for databases migrated to V6 so Flyway can validate all applied versions. Never edit migration history to change profiles.
2. Sign in with a synthetic test account. In **Settings → AI & local search**, allow local processing. This preference starts off. It does not authorize any external transmission.
3. Upload a synthetic PDF containing the words “Java developer”. Open **Résumés → Local search → Index this version**. A successful index replaces this version’s prior passages atomically. Other uploads and versions remain independent.
4. Search for “Java”. Results are matching text excerpts with passage numbers. Searching for “software engineer” may miss this example. The local Spring AI implementation counts words in 512 hash buckets and uses cosine similarity. It has no learned synonyms. Hash collisions can influence ranking. A final word-overlap check rejects matches due solely to collisions.
5. Remove a single index, delete a version or revoke consent. Revoking deletes all of the account’s stored excerpts and vectors without removing PDFs. Granting again does not restore old indexes or reset usage.

## Verification

Run the [README checks](../README.md) first. On Windows with Docker Desktop’s local Linux engine running and the frontend installed, run the following in PowerShell 7.

```powershell
pwsh -NoProfile -File scripts/verify-vector.ps1
```

The script uses an empty Docker configuration for this process and restores the previous environment on exit. Testcontainers uses the public pgvector/pgvector:0.8.2-pg18 image and its cleanup helper. A first run needs anonymous public image access. The test uses isolated database credentials, synthetic records, a random local API port and Vite on port 15173. Run sequentially with scripts/smoke.ps1. No application volumes are required. The browser log and screenshots are under backend/target/vector-browser.log and backend/target/vector-playwright. A later clean build clears generated evidence.

## API

Authenticated requests use the existing [identity contract](IDENTITY.md) and the prefix `/api/v1/ai`. Only the authenticated owner can act on a version. The client supplies no owner, model, URL or prompt. Query data goes in a POST body.

| Method and path | Contract |
| --- | --- |
| GET /settings | Returns localConsent, vectorAvailable, generationAvailable, requestsToday, dailyLimit, reservedTokens, tokenLimit and perMinute. |
| PUT /settings | Accepts `{"localConsent":true}` or false. Returns settings. False deletes the active grant. |
| POST /resumes/{version}/index | Uses the immutable résumé UUID, checks ownership and file integrity, and returns version, chunks and model. No text input. |
| POST /resumes/{version}/search | Accepts `{"query":"Java"}`. Returns up to five rows with ordinal, excerpt and similarity. An empty array means no matching passage. |
| DELETE /resumes/{version}/index | Removes only the selected version’s index and returns 204. |

Typical results use 400 for malformed or unsafe content, 401 for missing identity, 403 for missing consent, 404 for missing or inaccessible data, 413 for oversized input, 429 for rate or budget limits, 502 for invalid model output, 503 for unavailable storage or model capacity and 504 for timeout. Errors omit document contents and upstream exceptions.

## Local budgets and failure handling

| Spring property | Default | Meaning |
| --- | --- | --- |
| careeros.ai.daily-limit | 20 | Per-account model attempts per UTC day |
| careeros.ai.daily-tokens | 65536 | Conservative daily reservation units |
| careeros.ai.per-minute | 5 | Attempts in the trailing 60 seconds |
| careeros.ai.timeout-ms | 4000 | Shared model deadline across at most two attempts |

One UTF-8 byte reserves one unit for model input. Structured generation also reserves its fixed instructions and 512 output units. These are local guardrails, independent of any vendor tokenizer or billing quota. Indexing accepts at most 32 KiB of extracted text, search at most 512 bytes and the internal generation contract at most 8 KiB of evidence. One index batch is one model attempt. Four worker slots and no queue bound simultaneous work. Only an explicitly retryable error can trigger one more attempt. Timeouts request interruption. Every admitted attempt stays charged, including a retry, failure or interrupted process. The ledger stores operation, time, outcome, reservation and IDs. A process crash can leave PENDING rows. There is no implicit retry or scheduled model execution.

## Boundaries

Generation is off by default. M7 reuses the opt-in runtime for user-requested explanations of [deterministic job matches](DISCOVERY.md). The [M6 guide](COACH.md) describes the opt-in offline runtime and coaching API. A mocked Spring AI ChatModel tests the internal JSON response contract. The application ships no external model starter, provider credentials, tool calls or generic prompt endpoint. Review free terms, quotas, privacy, tokenizer and transport controls before any provider work. External processing requires separate explicit authorization and a new purpose-specific user consent flow.

Use synthetic data only. Filtering common contacts, credential patterns and instructions is incomplete. Private text can remain in the local index. PDF extraction and database processing are outside the model deadline. See [security notes](../SECURITY.md).

Technical references include [Spring AI](https://docs.spring.io/spring-ai/reference/get-started/quickstart.html), [pgvector](https://github.com/pgvector/pgvector) and [Testcontainers Java](https://github.com/testcontainers/testcontainers-java/releases/tag/1.21.4).

## External provider review

Gemini remains unconfigured. Google’s [pricing page](https://ai.google.dev/gemini-api/docs/pricing) lists free access for selected offerings. Its [unpaid-service terms](https://ai.google.dev/gemini-api/terms) describe product improvement and possible human review and instruct users to keep personal, sensitive and confidential information out of unpaid requests. Real résumés are unsuitable for this path. Keep personal processing local. Any future evaluation with synthetic data needs explicit authorization and a new terms review.

[Published rate limits](https://ai.google.dev/gemini-api/docs/rate-limits) vary by model and project. No provider account was accessed to check a specific allowance. CareerOS limits do not establish an external quota.
