# Core backend · v0.3.0

Use the [local identity walkthrough](IDENTITY.md) to register and authenticate. Every route below starts with `/api/v1`. Vite forwards this path to the Java API. Swagger UI is available at [local Swagger](http://127.0.0.1:8080/swagger-ui/index.html) in the local profile. These operations are available to USER and ADMIN on their own data. All IDs are UUIDs. Pass the access token in the Authorization header using the Bearer scheme. Follow the identity guide for the CSRF token on writes.

The server determines the owner from the authenticated subject. Omit owner IDs, roles and all computed response properties from writes. A missing or inaccessible item returns 404. Missing credentials return 401. Validation failures use 400, conflicting data uses 409 and limits use 413 or 429. Unknown JSON fields are rejected. Use absolute HTTPS URLs without embedded credentials. No submitted URL is fetched.

## Common operations

| Route | Request and result |
| --- | --- |
| GET /applications, /interviews, /skills, /goals | Zero-based page, size 1–100, default 20. Responses have items, page, size, totalElements, totalPages. Applications wrap this under results alongside counts. |
| POST on one collection | Send the resource input. Successful creation returns 201 and the stored object. |
| GET or PUT /{collection}/{id} | Read an item or replace its editable fields. Optional fields omitted from a PUT are cleared. |
| DELETE /{collection}/{id} | Returns 204. Ask for confirmation in the client before sending. |

## Applications and interviews

POST /applications accepts this example. Only company, jobTitle and status are required.

```json
{
  "company": "Example",
  "jobTitle": "Java Developer",
  "description": "Build REST services",
  "jobUrl": "https://example.invalid/jobs/java",
  "location": "Pune",
  "employmentType": "Full time",
  "appliedOn": null,
  "deadline": "2027-02-15",
  "salary": "INR 6–8 LPA",
  "source": "Career site",
  "status": "SAVED",
  "notes": "Review role",
  "resumeId": null
}
```

Use `GET /applications?q=java&location=Pune&employmentType=Full%20time&status=SAVED&sort=deadline&direction=ASC&page=0&size=10`. Text search matches a literal case-insensitive substring in company, job title or description. Location and employment type are exact case-insensitive filters. Sort by updatedAt, createdAt, company, jobTitle, status, deadline or appliedOn. The default is updatedAt DESC. A unique ID breaks ties. The counts object respects the text and location/type filters across all stages, so a board can page one lane without losing totals.

An empty board responds with the following structure.

```json
{
  "results":{"items":[],"page":0,"size":20,"totalElements":0,"totalPages":0},
  "counts":{"SAVED":0,"APPLIED":0,"SHORTLISTED":0,"INTERVIEW":0,"OFFERED":0,"REJECTED":0,"WITHDRAWN":0}
}
```

PATCH /applications/{id}/status takes `{"status":"APPLIED"}`. The user controls appliedOn independently. GET /applications/{id}/history pages the initial stage and subsequent changes newest first. Deleting an application also deletes its interviews and history. Its résumé remains available.

POST /interviews takes an owned applicationId, startsAt with UTC offset, IANA timeZone, round, type and status. Optional fields are meetingUrl, preparationNotes, feedback, result and reminderMinutes (1–10080, null disables). Status accepts SCHEDULED, COMPLETED, CANCELLED and NO_SHOW. Company and job title come from the current parent.

```json
{
  "applicationId":"00000000-0000-0000-0000-000000000001",
  "startsAt":"2027-02-20T10:30:00+05:30",
  "timeZone":"Asia/Kolkata",
  "round":"Technical",
  "type":"Video",
  "status":"SCHEDULED",
  "reminderMinutes":60
}
```

GET /interviews accepts applicationId, upcoming=true (future scheduled only), and from/to instants for a calendar range. Start is inclusive, end exclusive. Send UTC or URL-encode positive offsets. PostgreSQL stores an instant. Convert it to the viewer’s zone when displaying.

## Skills and goals

```json
{
  "name":"Java","category":"Backend","proficiency":"INTERMEDIATE","progress":65,
  "resources":["https://example.invalid/course"],"requiredFor":["Java Developer"],"targetDate":"2027-02-01"
}
```

POST /skills requires the first four fields. Proficiency accepts BEGINNER, INTERMEDIATE and ADVANCED. Progress from 0 to 100 determines NOT_STARTED, IN_PROGRESS or COMPLETED. Role requirements are explicitly tagged by the user. Use GET /skills?role=Java%20Developer&category=Backend&status=IN_PROGRESS to find the learning work left for a preferred role. Up to 20 links and 20 roles per skill.

```json
{
  "title":"Prepare for interviews","priority":"HIGH","category":"Career","deadline":"2027-02-20",
  "milestones":[{"title":"Study SQL","completed":true},{"title":"Practice Java","completed":false}]
}
```

POST /goals requires title, category and LOW, MEDIUM or HIGH priority. With no milestones, supply progress (0–100, default 0). Otherwise the server rounds the completed fraction down to a whole percent. Up to 50 ordered milestones. PUT replaces the list and allocates new step IDs. PATCH /goals/{id}/milestones/{milestoneId} takes `{"completed":true}` to toggle one item while preserving IDs. GET /goals?completed=false filters open goals.

## Private résumés

| Route | Behavior |
| --- | --- |
| POST /resumes | Multipart form containing file (application/pdf and .pdf filename), name, optional seriesId for another version and optional makeDefault. Cloud mode requires explicit storageConsent=true for every upload. Returns 201. |
| GET /resumes | Paginated. Optional seriesId filters a version stream in descending version order. |
| GET /resumes/usage | Returns usedBytes, quotaBytes and cloudStorage. |
| GET /resumes/{id} | Version metadata, including seriesId, version and isDefault. |
| PATCH /resumes/{id} | Rename with `{"name":"Backend role"}`. |
| PUT /resumes/{id}/default | Select exactly this version. First upload becomes default automatically. |
| POST /resumes/{id}/link | Returns a relative url and expiry in Unix seconds. Use the same bearer identity on GET of this URL within two minutes. Fetch the attachment as a blob. |
| GET /resumes/{id}/text | Extracts text locally on demand. Image-only pages may yield empty text. No OCR or AI transmission. |
| DELETE /resumes/{id} | Removes the version, detaches applications, and promotes the newest remaining upload when needed. Deleted links fail immediately. |

The local profile uses a private per-user OS folder under ~/.careeros/resumes by default. Override RESUME_DIRECTORY with an absolute path outside source control and synced folders. RESUME_QUOTA_BYTES defaults to 10485760 per CareerOS account. Individual limits are 2 MiB and 25 pages. Text extraction is capped at 100,000 characters. Storage is disabled when unconfigured. The [cloud profile](CLOUD.md) uses a private Supabase bucket. The browser receives only an owner-bound CareerOS URL. It never sees provider credentials.

## Dashboard and notifications

GET /dashboard returns timeZone, totalApplications, byStatus, current offers and rejections, upcomingInterviewCount, up to ten upcomingInterviews, skills and goals (total, completed, averageProgress), applicationActivity, recentActivity, upcomingDeadlines and unreadNotifications. The activity series counts initial stages and stage changes on active days over the most recent 30 calendar days. Recent activity includes stage changes and the latest edits to interviews, skills and goals, plus uploads. Ten upcoming dates include active application deadlines, incomplete goals and unfinished skills. Personalized guidance is available separately in [Career coach](COACH.md).

GET /notifications returns results and unread. Optional unreadOnly=true. PATCH /notifications/{id} accepts `{"read":true}` or false. POST /notifications/read-all marks the current inbox as read.

GET or PUT /notifications/preferences reads or replaces these settings.

```json
{"timeZone":"UTC","interviews":true,"applications":true,"goals":true,"learning":true,"accountEvents":true,"recommendations":true,"community":true}
```

Opening the inbox or dashboard reconciles current reminders. The window is today through seven days ahead in the selected zone and the requested lead time for interviews. Learning completions appear while the skill is complete. Unchanged reminders retain their read state. Moved dates and times create a new reminder when due. Disabling a category removes its active reminders. Account events are historical and opting out affects future events. A missed window can pass while nobody opens the app. See [discovery and community](DISCOVERY.md) for job and discussion notifications. Email is unconfigured and background delivery is not guaranteed.

GET /me/export includes a workspace object with the owner’s records keyed by SQL table name. Use the signed attachment flow separately for PDF bytes. Keep exports and URLs private.
