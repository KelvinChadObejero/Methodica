# Study API contract

The existing website uses one Express + TypeScript API. Private routes use a verified session and an owner-scoped PostgreSQL workspace; the explicit file adapter remains for local demos/tests. Shared request/result types live in `backend/src/domain.ts` and are imported as types by the frontend. The frontend requests `/api/...`; Vite proxies that prefix to `127.0.0.1:4000`.

## Accounts

Public GET `/api/auth/status` returns `{configured}`. POST `/api/auth/sign-up/email` accepts `{name,email,password}`; POST `/api/auth/sign-in/email` accepts `{email,password}`. GET `/api/auth/get-session` returns the session/user or null. POST `/api/auth/sign-out` revokes it. Authentication uses HttpOnly cookies. Registration requires 12–128 password characters; email recovery is not yet enabled.

All private reads derive ownership from the cookie. Writes require a trusted Origin. Optional X-Methodica-Account must match the verified user; a mismatch returns 401 to prevent stale-tab writes. It never grants access. Another user's IDs return 404 from the scoped workspace. Repeated auth attempts return 429. Public preview/StudyTypes contain no private records.

## Endpoints

`POST /api/workspace/import` accepts `{workspace, reviewToken}` from the explicit device import UI and returns `{summary, workspace}`. It requires a signed-in account, trusted Origin and matching account scope. A SHA-256 review token binds the normalized source, exact target snapshot and account ID. The server checks it again under the account row lock; a changed target returns 409. Matching IDs are skipped, different versions retain the account copy, and exact retries after a completed import are safe no-ops. Import validation/limits reject the whole request. This endpoint accepts at most 4 MB; the other JSON endpoints retain their 256 KB limit. See [DEVICE_IMPORT.md](DEVICE_IMPORT.md).

Public endpoints also include `GET /api/preview`, returning `{workspace, studyTypes}` with starter flows/templates and an empty session history. The frontend uses it only to initialize an explicitly selected browser-only workspace. Health, preview and StudyTypes remain available on Vercel without database storage; private routes require a session (401 otherwise), or return JSON 503 when storage is unconfigured. Browser-only saves never call those mutation routes.

| Method | Path                        | Behavior                                                                                                                                                   |
| ------ | --------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------- |
| GET    | `/health`, `/api/health`    | Service status and storage adapter. Health does not prove the data file is readable.                                                                       |
| GET    | `/api/workspace`            | `{version, flows, sessions, templates}` snapshot. New workspace has starter flows/templates and no sample session history.                                 |
| GET    | `/api/studytypes`           | Initial technique descriptions and suggested durations.                                                                                                    |
| GET    | `/api/flows`                | Saved flow library.                                                                                                                                        |
| POST   | `/api/flows`                | Create from `{title, tag, blocks}`; server generates IDs and calculates `totalMinutes`. Returns 201.                                                       |
| PUT    | `/api/flows/:id`            | Replace title, subject and ordered blocks. Existing session snapshots remain unchanged.                                                                    |
| DELETE | `/api/flows/:id`            | Remove flow; preserve history and published copies. Returns 204.                                                                                           |
| GET    | `/api/sessions`             | Saved sessions, including optional reflection. Client sorts by start timestamp.                                                                            |
| POST   | `/api/sessions`             | Save an ended run with a client-generated stable ID. Exact retries return 200 and the existing record; new runs return 201; conflicting reuse returns 409. |
| PUT    | `/api/sessions/:id/log`     | Save/update `{comprehension, fatigue, notes}`; server derives session labels and sets `hasReflection`.                                                     |
| POST   | `/api/templates/:id/import` | Copy blocks into a saved flow. Repeated import returns the existing imported flow. Deleting that copy permits re-import.                                   |
| POST   | `/api/flows/:id/publish`    | `{author}` creates/updates a template snapshot in this local collection. No public identity or rating is implied.                                          |

All errors are JSON `{message}`. Validation errors return 400; missing records 404; duplicate conflicts/library limits 409; oversized bodies 413; storage errors 500. On Vercel, workspace routes return 503 when account storage is unconfigured. Failed storage reads never reset existing data to seed data. Responses are not cached.

History and reports use the bounded endpoints in [HISTORY_REPORTS.md](HISTORY_REPORTS.md):

- `GET /api/workspace/overview`: library/templates and 25 recent sessions.
- `GET /api/sessions/page`: server filters, counts, subjects and revision-guarded pagination.
- `GET /api/sessions/:id`: one owner-scoped historical session.
- `GET /api/reports/summary`: SQL aggregates and daily/subject series for 7/30/90 local calendar days.
- `GET /api/reports/sessions`: CSV for the summary's timezone, cutoff and revision; changes return 409.

Full workspace/session and CSV responses stream after successful reads. Normal startup does not fetch the full history.

## Flow validation

Selected-session sharing uses separate owner grants and recipient read-only
routes; it never changes workspace ownership or analytics membership. See
[MENTOR_SHARING.md](MENTOR_SHARING.md) for the explicit confirmation, reflection
opt-in, revocation and account-code contracts.

Titles are trimmed, nonempty, at most 120 characters; subjects at most 60. A flow has 1–20 blocks, each with a title, one of `focus | break | review | recall`, and an integer duration of 1–120 minutes. Creating or updating a flow requires a total duration of 5–480 minutes, calculated from its blocks. Individual blocks may be shorter than five minutes. Existing short flows can still be read, imported and deleted, but must be extended before saving an edit or starting a session. At least one block must be a study block. IDs and totals sent by a client are not trusted as computed values. Array order is execution order. Deleting a flow, including the last flow, preserves saved session snapshots and reflections.

## Session semantics

`POST /api/sessions` takes `id`, `flowId`, `flowTitle`, `flowTag`, `subject`, `startedAt`, `durationMinutes`, `focusMinutes`, `status` (`completed | stopped`), optional ordered `blocks`, and optional versioned `execution`. The stable ID makes retrying an uncertain response safe. This endpoint accepts title/subject snapshots from the runner so an edit or deletion of its source flow cannot rewrite history. Account records use normalized study tables with an atomic compatibility mirror; see [DATA_MODEL.md](DATA_MODEL.md).

Durations count actual running milliseconds, rounded down to whole seconds before submission. Paused time is excluded. Study time additionally excludes break blocks; skipped block time is never credited. An early finish or any skipped block is recorded as `stopped`, even if the remaining blocks finish. A new session needs at least five running minutes and cannot exceed 480 running minutes or its elapsed wall-clock time. Older short sessions can still be read, imported and retried with their original ID. The runner retains its own flow snapshot while running. Flows under five total minutes remain editable but cannot be started; skipping is disabled when it would leave insufficient running time to reach the minimum.

The optional `study` field contains `lesson` (up to 120 characters), `notes` (up to 5,000), optional `material: {name, text}` (name up to 255, text up to 50,000 characters / 64 KB), and optional `quizAnswers: string[]`. The website accepts plain-text `.txt` and Markdown `.md` files, with at least one sentence containing six words. It deterministically builds up to three missing-word questions from the uploaded text. The timer stops before the quiz; submit answers or explicitly skip the quiz to save the session. Answer count must match the generated questions. This is a word recall exercise, not an AI assessment of comprehension. Quiz drafts and lesson notes recover in the same tab, including before the timer starts. Saved study fields are immutable alongside the session and remain private even when a mentor receives a session/reflection share. History searches include lesson titles and study notes.

The timer uses monotonic deadlines, advances over delayed callbacks, and can pause before a break when auto-start is off. Its active run is retained in session storage. Reopening recovers paused; Resume is explicit and closed-page time is not credited. A Web Lock coordinates tabs in the same browser profile. Save failures retain the completed run and offer an explicit retry with the same ID. Ordered execution events must agree with planned blocks, outcomes and measured totals. See [TIMER_EXECUTION.md](TIMER_EXECUTION.md) for timing, compatibility, alerts and limits.

Comprehension/fatigue are integers 1–5; notes are text up to 5000 characters. One reflection can be updated per session. The development adapter saves timestamps in ISO form. Dashboard date ranges and streaks use the browser's local calendar days and study time greater than zero; a streak can end today or yesterday. The chart and report CSV cover the same selected range and captured cutoff; the displayed timezone is sent explicitly to the API. See the calendar/export rules in HISTORY_REPORTS.md.

## Storage and migration

Hosted workspaces use normalized PostgreSQL study tables with composite owner-scoped keys. Transactions lock one account row while reading/mutating the study records and updating the JSON compatibility mirror, preventing lost updates across function instances. Legacy accounts migrate on first use with an exact round-trip check; failure preserves the original records. See [DATA_MODEL.md](DATA_MODEL.md) for rollback compatibility and deletion rules. The file adapter runs only when explicitly selected outside Vercel. Device workspaces never send private mutations or silently merge into accounts.

CSV appends `blocks`, `execution` and `study` JSON cells to the existing summary columns; absent older fields are empty cells. JSON backups preserve uploaded text and quiz answers. The additive `StudySession.study` JSONB migration must be applied with the existing Prisma migration command before deploying the updated API.

Prisma migrations are checked in and applied before the Vercel build. Import/deletion policies remain in PROJECT_TODO.md. See [AUTH.md](AUTH.md).
