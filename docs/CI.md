# CareerOS CI and release policy

[CareerOS CI](../.github/workflows/ci.yml) checks pull requests into main, pushes to main and manual runs. Work on a feature branch and open one pull request to avoid duplicate builds. A new run cancels superseded work for its ref or pull request. There are no scheduled runs, large runners or artifact uploads.

## Required checks

| Job | Required evidence |
| --- | --- |
| Regression and security | Full Git checkout, actionlint, release policy cases, offline Brevo safeguards, verified scanner downloads, Gitleaks, Java 21 compilation and unit tests, npm ci, lint, Vitest, Vite build, native PostgreSQL integration, pgvector Testcontainers, Playwright, JaCoCo and offline OSV |
| Compose image builds | All regression gates passed, then successful builds of the three local runtime images and inspection of user, health, capabilities, roots and ports |
| Verify release commit | Both jobs succeeded on a main push or manual main run. The tested, checked-out and current GitHub main commit IDs must match exactly. |

The standard [Ubuntu 24.04 runner](https://github.com/actions/runner-images/blob/main/images/ubuntu/Ubuntu2404-Readme.md) supplies PowerShell, Maven, PostgreSQL binaries, Chrome and Docker. Actions select Temurin 21 and Node 24. The setup actions cache Maven and npm dependencies using the POM and lockfile. They do not cache the workspace, advisory snapshots, access tokens or generated reports. The frontend always installs from its lockfile. Docker uses the digest-pinned base images from the [Compose setup](DOCKER.md).

The native tests start an isolated loopback SCRAM cluster with the runner's PostgreSQL binaries. Testcontainers exercises PostgreSQL 18 and pgvector with populated migration fixtures. The [test-only chat server](../backend/src/test/java/com/careeros/ai/ChatFixture.java) checks a one-run bearer credential and the chat request structure before returning controlled text. The browser exercises both coaching and grounded retrieval. The [Brevo policy tests](../scripts/test-brevo.ps1) replace the prompt and HTTP transport with synthetic responses and keep operator status files untouched. No live model downloads, paid APIs, real email or live Jobicy requests are needed.

## Reproduce on Windows

Use the [native prerequisites](../README.md#quick-verification-on-windows) and Docker Desktop in Linux mode. Run the commands sequentially in a fresh PowerShell 7.4+ terminal from the root. The first two download public tools anonymously into ignored project storage. If the scanner binaries and snapshots are already prepared and the snapshots are under 72 hours old, the second command can be omitted.

```powershell
pwsh -NoProfile -File scripts/test-ci.ps1
pwsh -NoProfile -File scripts/prepare-checks.ps1
pwsh -NoProfile -File scripts/regression.ps1 -Fixture
pwsh -NoProfile -File scripts/check-images.ps1
```

The local regression defaults to cached dependencies and Edge. On a new checkout use `-FetchDependencies` for the public Maven and npm downloads. GitHub passes both switches and selects Chrome. Run the [offline model regression](REGRESSION.md) separately without either switch for model quality and compatibility. See [Docker verification](DOCKER.md#verify-replacement-and-storage) for the storage replacement test. The CI build check never publishes an image.

Inspect the failing step first. Local logs are ignored under backend and backend/target. Keep them private. Fix the cause, rerun the failed scenario and run the full sequence before approval. If a scanner reports a credential, stop, revoke or rotate it privately and investigate. If an advisory matches, review the actual dependency path. Never mark a failed job successful or bypass the 80% thresholds.

## Release handoff

[The release policy](../scripts/release-gate.ps1) rejects pull requests, non-main refs, skipped or failed jobs, absent results and outdated revisions. Its only successful output is the verified commit ID. The main check resolves the current branch head using a read-only GitHub token in a separate job. The token is scoped to the API lookup step. The workflow contains no deployment credentials.

The [operator gate](../scripts/cloud/release.ps1) looks up the latest CI run for the checked-out main SHA. It requires the expected event, three successful jobs, a private repository and the current remote main SHA. Keep Render automatic deployments disabled and Vercel disconnected from Git. Recheck the live commit and published alias before accepting the release. A webhook that blindly deploys the newest branch tip is unsuitable. Use a provider-side secret manager or approved GitHub environment secrets, never a frontend variable. Keep pull requests away from deployment credentials. Verify health and authenticated user journeys after rollout.

## Access and cost controls

The workflow grants only contents read access, checks out without persisting credentials and pins external actions to full commit IDs. It avoids privileged pull request triggers. Review workflow and test changes, including pins, before merging. [GitHub security guidance](https://docs.github.com/en/actions/reference/security/secure-use) covers the trust boundary for untrusted code.

Under [GitHub Actions billing](https://docs.github.com/en/billing/concepts/product-billing/github-actions), standard hosted runners are free in public repositories. GitHub Free includes $12 of shared monthly compute usage for private runs, 500 MB of artifact storage and 10 GB of cache per repository as checked on 20 December 2026. The 30, 20 and 5 minute job timeouts bound a run. Caches consume space and the monthly compute allowance is shared. No payment method or paid overage is required. Keep paid usage blocked. If billing eligibility changes, stop remote runs until a zero-spend hard limit is confirmed. [Budget alerts alone](https://docs.github.com/en/billing/how-tos/set-up-budgets) do not enforce a spending cap.

[Protected branches](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/about-protected-branches) on private repositories are subject to plan eligibility. When available, require the first two jobs for merging. The release check intentionally runs only on main. A workflow gate does not prevent an administrator or writer from changing the workflow itself. Do not change plans or visibility to obtain protection.
