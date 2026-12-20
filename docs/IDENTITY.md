# Local identity walkthrough

Start the dedicated development database, server and Vite as described in [README](../README.md). Open [Sign in](http://127.0.0.1:5173/login) and choose Create account. Use a synthetic email ending in @example.invalid and a unique test password. No messages leave the computer.

1. Register, then open the newest verify-*.code file in the private outbox under your home directory. The suffix is the SHA-256 digest of the lowercase address. Copy its contents into the local form. Do not paste codes in chat. Resend replaces the previous code.
2. Sign in and edit [My profile](http://127.0.0.1:5173/profile). Save after adding or removing a picture. Reload to test session renewal. Export downloads the current identity, profile and workspace records as JSON. Use the signed résumé routes to retrieve files. Keep this file private.
3. From Account security request a change of address and use the email-*.code file. Sign in again after confirmation. For recovery use Forgot password and the reset-*.code file. If delivery is absent these operations return 503. An existing address cannot be claimed.
4. Deletion requires the current password and browser confirmation. It permanently removes the account and cascades to the profile, sessions and token digests. Local inbox files are separate. Use a disposable account.

The separate [Brevo sandbox check](CLOUD.md#email-sandbox) uses a fixed synthetic address. It never forwards registration requests or replaces the development outbox. Production registration, recovery and email changes fail closed until real delivery is authorized and configured.

## HTTP contract

All paths below are relative to /api/v1. Send JSON. GET /auth/csrf establishes the CSRF cookie and returns token and localDelivery. Include that token in X-XSRF-TOKEN with the same browser cookies. Protected calls add Authorization with the Bearer access token. Example registration body is `{"fullName":"Example Candidate","email":"sample@example.invalid","password":"<unique test password>"}`. An accepted registration returns 202 without a token. Login returns `{"accessToken":"<short-lived JWT>"}` and sets the refresh cookie.

| Method and path | Request or result |
| --- | --- |
| POST /auth/register | fullName, email, password. Duplicates receive the same response. |
| POST /auth/resend or /auth/forgot | email. Generic response regardless of account eligibility. |
| POST /auth/verify or /auth/confirm-email | code |
| POST /auth/reset | code, password |
| POST /auth/login | email, password |
| POST /auth/refresh or /auth/logout | Cookie plus CSRF. Refresh rotates the cookie. |
| GET /me or /me/export | id, email, role and profile for the principal only. Export also includes workspace rows. |
| PUT /me | Replace profile fields including fullName. Optional picture is base64 PNG up to 256 px per side and 180,000 encoded characters. |
| POST /me/email | email, password. Verify the new address separately. |
| POST /me/password | current, password |
| DELETE /me | current |
| GET /admin/access | ADMIN authorization probe. See [administration](DISCOVERY.md) for the dashboard. There is no role promotion API. |

Validation returns 400 with fieldErrors where applicable. Invalid authentication returns 401. Policy and CSRF failures use 403. Conflicts use 409. Oversize and throttled requests use 413 and 429. No user-provided role or owner fields are accepted. Local Swagger lists the endpoint schemas.

## Account limits and session changes

In addition to source address limits, a single process allows five failed or pending login attempts per lowercased email digest in 60 seconds. A separate five-attempt window protects current-password checks per user. A successful check clears the corresponding count. Verification requests including registration and resend share a limit of three per address per minute. Password recovery has its own three-request limit. Email changes use three requests per account. The bounded in-memory counters reset on restart. Wait a minute after a 429.

On renewal the client checks both subject and session ID before retrying. Sign-in, sign-out, password reset or change, email confirmation and account deletion signal other open workspaces to close in browsers with BroadcastChannel. The signal contains no identity or token. Sign-out ends the current session. Use credential changes to end all sessions.
