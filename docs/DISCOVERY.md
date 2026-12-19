# CareerOS jobs and community · 0.7.0

## Find and track an opportunity

1. Sign in and open [Job discovery](http://127.0.0.1:5173/jobs). For a private listing choose **Import job**, enter an official HTTPS link, title and company, paste the description and add any known details. CareerOS stores the fields you supply and never fetches your link. The URL is user-supplied and its ownership is unverified.
2. **Refresh Jobicy** makes a shared anonymous request for up to 50 recent remote roles. Use the filters to search this batch and your own imports. Check geographic restrictions at the source. The Jobicy link opens its listing. Direct employer URLs from the commercial API are excluded.
3. Choose **Job details**, verify the description and open the source yourself. **Save job** adds a private bookmark. **Track application** copies an available bookmarked job to the tracker at SAVED and records the first stage. Repeated tracking returns the same linked application. Nothing is submitted to an employer. Deleting the import removes the bookmark and keeps any tracked copy.
4. [Recommended](http://127.0.0.1:5173/recommendations) shows available, untracked jobs with at least one matching group. Enter comma-separated values in your profile and add tracked skills. Use the settings page to opt out of recommendation or community alerts.

### Ranking

Each group earns its full weight once if any complete term matches, ignoring case. The score is the sum, with no redistribution for missing profile data. Results show up to five matching terms per group. Ties use the latest listing update and stable ID. The estimate measures text overlap only. It can miss synonyms and cannot validate eligibility or predict a hiring decision.

| Profile information | Listing text | Points |
| --- | --- | ---: |
| Technical skills and up to 100 tracked skill names | Title or description | 35 |
| Preferred roles | Title | 25 |
| Interests | Title or description | 15 |
| Experience | Level or title | 15 |
| Location | Location or the term Remote for remote roles | 10 |

**Explain with local AI** appears for matches when the [offline model](COACH.md) is configured and consent is active. Only the title and deterministic reasons go to the existing local gateway. No résumé is needed. Check advice against the listing. Model output cannot change rankings.

### Provider and budget

Reviewed [Jobicy’s public API and fair use terms](https://jobicy.com/jobs-rss-feed) for this milestone. Public requests require no account or key. Jobicy permits attributed listings, caching and derived analysis. Its public feed covers seven days with a three-hour publication delay. The shared provider limit is 30 requests per second per IP. Original application URLs via Jobicy’s commercial service cost money and are outside this implementation. There is no key, wallet, trial or billing configuration. [Remotive’s display restrictions](https://remotive.com/remote-jobs/api) make it a poor fit for this signed-in workspace.

CareerOS contacts only `https://jobicy.com/api/jobs?count=50` after a signed-in user explicitly refreshes. No redirects, personal filters, credentials, cookies or profile data. All users share one database-backed reservation per hour, including failed requests. A later Retry-After extends it. No automatic retry or background traffic. Cache entries expire after one day or an earlier supplied expiry. A refresh removes missing jobs from active discovery. Saved snapshots remain marked unavailable. Early closures can occur between refreshes. Verify at Jobicy. Limits are 100 imports and 100 bookmarks per account. The normal suite mocks the provider. The optional `mvn -f backend/pom.xml "-Dtest=JobicyCheck" test` makes a single real public request outside the application cache.

## Community and privacy

Members can search posts and public aliases, write posts or replies, like posts, remove their own content and submit reports. The **Mine** tab includes hidden contributions. Deleting a thread also removes its replies, likes and associated reports. Follow the guidelines in Community. No harassment, impersonation, spam, confidential documents, private contact information or misleading job claims.

Public profiles start off. Publishing requires a separate alias, bio and explicit confirmation. A public link exposes only its random card ID, alias and bio to visitors. That alias also labels the author's earlier contributions within the signed-in community. Delete the profile to withdraw public access and remove the attribution. For changes, delete and republish. Posts remain visible under the generic member label unless deleted or hidden. A removed profile link returns 404. Do not include anything sensitive in member posts or public cards.

**Administration** is available only to existing ADMIN accounts. Review reported content, dismiss a report or hide its subject. Inspect aggregate usage, database response time stamp, account email, role and status. Only verified regular accounts can be disabled or reactivated. Changes revoke sessions and action codes. No promotion, account creation, private document browser or private chat access is provided. Actions record actor, target, decision and time. The isolated smoke test creates a temporary synthetic reviewer. It grants no rights in a development database.

## API quick reference

Paths below use /api/v1. Bearer authentication and the project's CSRF protections apply. Only GET /public/profiles/{id} allows anonymous reading here. Lists use zero-based page and ten rows. Consult local Swagger UI for the DTOs.

| Method | Path | Purpose |
| --- | --- | --- |
| GET | /jobs | view ALL, MATCHES or SAVED with optional q, role, experience, location and remote |
| POST | /jobs/feed | Attempt a shared refresh |
| POST, DELETE | /jobs, /jobs/{id} | Create or remove a private import |
| PUT, DELETE | /jobs/{id}/saved | Save or unsave |
| POST | /jobs/{id}/track, /jobs/{id}/explain | Return a tracker ID or request local advice |
| GET, POST | /community/profile | Read own card or explicitly publish |
| GET | /community/people | Search public cards with q |
| GET, POST | /community/posts | Read or share a post. GET supports q and mine |
| GET, POST | /community/posts/{id}/comments | Read or submit a reply |
| PUT, DELETE | /community/posts/{id}/like | Add or remove one like |
| POST, DELETE | /community/{id}/reports, /community/{id} | Report content or delete owned content |
| GET | /admin/overview, /admin/users, /admin/reports, /admin/audit | Administrative screens. Users support q and status |
| PATCH | /admin/users/{id}, /admin/reports/{id} | Set status ACTIVE or DISABLED, or decision HIDE or DISMISS |

For example, POST /community/posts with `{"body":"How do you practice interviews?"}` returns 201 and an object such as `{"id":"00000000-0000-4000-8000-000000000001"}`. A like uses PUT on the post's like path and returns 204. Missing private records return 404. Duplicate reports and conflicting state changes return 409. Throttling returns 429. Provider failures return a safe 503.

Alerts reconcile when the dashboard or inbox loads. Up to three untracked job matches scoring at least 35 appear, along with a notice per reply and one like notice per post from other active accounts. Counts and read state are stored per account. Disabling a category removes its current notices. Re-enabling it can surface still-relevant items again. Email delivery remains unconfigured.
