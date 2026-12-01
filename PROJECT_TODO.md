# Methodica project checklist

Updated 2026-11-10. For Kelvin and Andrei. This is the working backlog; update it in the same PR as the work. The [original review roadmap](docs/REVIEW_ROADMAP.md) is retained as a reference, not a second status tracker.

Latest release: **M1-02 and RELEASE-01 are done** in [PR #11](https://github.com/KelvinChadObejero/Methodica/pull/11), deployed and verified on production on 2026-11-10. Students explicitly share selected sessions with a named mentor, read-only and revocable; reflection content remains opt-in. The full two-block student journey also passed, including re-login, a separate browser and account isolation. **DB-03, M5-02, S4-02 and M4-02** were released in [PR #7](https://github.com/KelvinChadObejero/Methodica/pull/7), [PR #8](https://github.com/KelvinChadObejero/Methodica/pull/8) and [PR #9](https://github.com/KelvinChadObejero/Methodica/pull/9). See [production verification](docs/RELEASE_VERIFICATION.md).

Remaining: **8 of the 20 milestone-table tasks**, plus the named **AUTH-RECOVERY** dependency and **3 later enhancements** (12 open named entries; recovery overlaps M1-01). **OPS-01** is the next release priority: separate preview storage, prove backup/restore and finish operational acceptance. **AUTH-RECOVERY depends on an owned, verified sender domain**: Resend was selected, but no domain is owned yet. Vercel CLI is connected; Resend is not provisioned.

Released: **DB-01, DB-02, WEB-01, M2-02, M3-02 and S3-02** are done in [PR #5](https://github.com/KelvinChadObejero/Methodica/pull/5), squash-merged and deployed on 2026-11-09 after source review, green CI and maintainer authorization. See [the data model](docs/DATA_MODEL.md) and [the class demo/browser-test guide](docs/CLASS_DEMO.md). QA-02 automation is implemented; manual screen-reader/contrast review, physical-device and three-classmate testing remain open. Both packages pass lint/tests/build; 23 frontend tests, 14 API/database tests and 5 Chromium journeys pass, including failed saves, expiry recovery, sharing failures and 375px layouts.

The proposal v2 specifies React + TypeScript on web, React Native + Expo on mobile, and Node.js + Express + TypeScript with PostgreSQL and Prisma. Sections 7.2–7.3 and 13.2 establish the backend direction, with a caveat for instructor requirements. Keep the two Spring Boot projects as separate classroom assignments. Do not connect the website to two production APIs.

## Increment 1 classroom work — November 11

- **INC1-CRUD · Implemented / both review:** integrated all six entities in `spring-backend`, reusing Andrei's user/session work and the laboratory branch's type/block CRUD. The backend passes `mvn verify` (11 tests, including database rejection of orphan references and all-six-entity restart persistence); the live HTTP demo passes 44 checks. All ERD foreign keys, session end times, log IDs and log timestamps are implemented. Intentional `com.methodica` Maven metadata and older exercise databases are preserved. The website's user/flow tabs use the same classroom service. Frontend lint/build pass. See [the runbook](docs/INCREMENT_1_HANDOFF.md).

## How we use this

Use **To do → In progress → In review → Done**, with **Blocked** only for a named dependency. One owner implements; the other reviews. Pick two or three tasks each week and finish them before expanding the sprint. Keep one feature branch per task or coherent group. Add the task ID, test evidence, and a short demo path to each PR. A checked local implementation below still needs partner review and merge.

Established ownership: Andrei leads M1 accounts, M2 builder, and M3 StudyTypes. Kelvin leads S1 sync, S2 community, and S3 reflection. M4 timer, M5 history, and S4 dashboard were unassigned in the proposal; the lead suggestions below need a joint sprint-planning decision.

## Current implementation awaiting review

- [x] **FLOW-FIX-01 · In review / both review:** Reject flow saves below five total minutes on web, API, device storage and Android. Make saved-flow deletion visible with confirmation, allow deleting the final flow, and preserve saved session history. Android flow creation, edits and deletions now persist across app restarts; New Flow creates a separate entry. Validation: frontend lint/build and 27 tests; backend lint/build and 14 tests; eight browser journeys across the suite and corrected account-test rerun; Android debug build/lint, 11 JVM tests and five emulator tests passed.

- [x] **ADVISOR-01 · In review / both review:** Website and native Android timers have a large finish/save button, a five-minute minimum for new sessions, and theme-aware gradient backgrounds. Optional lesson notes and text/Markdown study material persist with each session; an uploaded-material recall quiz appears at the end and can be completed or skipped before saving. Website includes timer recovery, history, JSON/CSV backups, private account persistence and API validation. Android retains session history, lesson notes, uploaded text, quiz results and reflections in private device storage; it does not yet sync with web accounts.
  Validation (2026-12-01): frontend lint/build and 26 tests passed; all 14 backend tests passed across the suite and a targeted retry of a resource-related transaction timeout; all six browser journeys passed across the full run and targeted reruns. Android debug build/lint, nine JVM tests and three emulator tests passed. Light/dark quiz layouts were rendered and inspected on web and Android. Changes are prepared on `feature/advisor-session-updates`; partner review and release are pending.

These entries record the original local groundwork. Account deployment status is tracked above and in the milestone tables below.

- [x] **FIX-01 · Both review:** fix timer lint failures, the stray CSS media-query brace, and settings duration bounds.
- [x] **M2-LOCAL · Andrei reviews:** create/edit/delete named flows; add/remove/reorder blocks with keyboard-accessible buttons; validate durations and derive totals on the API.
- [x] **M3-LOCAL · Andrei reviews:** browse the initial technique toolkit. Complete the proposal's research catalog in M3-02 below.
- [x] **M4-LOCAL · Both review:** run saved flows; pause/resume; measure elapsed time by deadline; recover the active run after refresh; exclude breaks and skipped time from study totals.
- [x] **M5-LOCAL · Both review:** save actual sessions; retry saves with the same session ID; show history with subject/search/reflection filters.
- [x] **S3-LOCAL · Kelvin reviews:** choose an actual session, save/update its comprehension, fatigue, and notes, and reopen the reflection in history.
- [x] **S4-LOCAL · Both review:** derive analytics and date-range reports from saved sessions, with empty states and no fabricated progress score.
- [x] **S2-LOCAL · Kelvin reviews:** import starter templates into the saved library; publish/update a flow snapshot in the local collection. No fabricated users or ratings.
- [x] **FIX-02 · Kelvin reviews:** restore saved theme on startup; make JSON/CSV exports respect the format and contain only Methodica data; reset browser preferences without deleting unrelated site storage.
- [x] **QA-01 · Both review:** test timer timing/pause/skip/refresh, range analytics and CSV; integration-test API validation, parallel writes, restart persistence, corrupt-file preservation, and duplicate-save behavior; run tests in CI.
- [x] **DEPLOY-FIX-01 · Both review:** use a compiled JavaScript Vercel entry point and smoke-test it in native Node; serve the public catalog without database storage; replace blank hosted pages with recovery and explicit browser-only workspace access. Device mode does not fulfill account/database/sync requirements.
- [x] **DEPLOY-QA-01 · Both:** verify the exact Vercel preview and production API/pages after each deployment, using [the deployment checklist](docs/DEPLOYMENT.md). Confirm database provisioning and environment configuration with team access before starting DB-02 hosting integration.

## Account foundation in review

- [x] **IMPORT-01 · Kelvin / partner review:** Implemented; awaiting review — locally review device flows, sessions/reflections and private templates before explicitly copying them to the named account. Preserve browser data and account versions; deduplicate concurrent retries; reject malformed input and stale reviews; test two-account isolation. See [the import guide and Kelvin's test checklist](docs/DEVICE_IMPORT.md). Legacy storage and backup-file imports are completed in DB-03 ([PR #7](https://github.com/KelvinChadObejero/Methodica/pull/7)).

- [x] **AUTH-01 · Andrei owns / Kelvin reviews:** registration, login/logout, persisted cookie sessions, password confirmation, account screens and expired-session handling. Better Auth uses scrypt/database sessions; see [the proposal adjustment](docs/AUTH.md).
- [x] **AUTH-02 · Andrei owns / Kelvin reviews:** PostgreSQL/Prisma owner-scoped workspaces, row-lock mutations and tests for two-user access, revocation, expiry, CSRF origins, stale-tab scope and database throttling.
- [x] **AUTH-QA · Both:** review the PR, repeat signup → flow → timer → reflection → logout/login on its preview, and confirm production after merge. Device data must stay separate.
- [ ] **AUTH-RECOVERY · Andrei / Kelvin:** **Blocked: owned, verified sender domain.** Resend selected; Vercel CLI connected, but the maintainer confirmed no domain is owned yet. Email delivery, verification and password reset remain incomplete; M1-01 stays in progress.

## Next milestone: private student workspace

The private study workspace is deployed with normalized PostgreSQL/Prisma entities, enforced ownership and explicit selected-session sharing. The file workspace is an explicit local-only adapter. Email recovery, environment separation and broader operational/manual acceptance remain below.

| ID         | Priority | Suggested owner / reviewer | Status | Depends on    | Acceptance criteria                                                                                                                                                                                                   |
| ---------- | -------- | -------------------------- | ------ | ------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| DB-01      | P0       | Both                       | Done | —             | Finalize the six-entity PostgreSQL schema: User, StudyFlow, ordered StudyBlock, StudyType, StudySession, SessionLog. Record ownership, template metadata, session snapshots, and deletion rules.                      |
| DB-02      | P0       | Andrei / Kelvin            | Done | DB-01         | Add Prisma schema, repeatable migrations and seed. Fresh database setup works from the README. Restart and transaction tests use PostgreSQL. Replace the file adapter; do not silently fall back to it in production. |
| M1-01      | P0       | Andrei / Kelvin            | In progress  | DB-02         | Register, sign in/out, recover access; library-managed password hashes and revocable/expiring sessions (see AUTH.md for the Better Auth decision). Registration cannot grant privileged roles.                                                    |
| M1-02      | P0       | Andrei / Kelvin            | Done  | M1-01         | Every private flow/session/reflection query enforces owner access. Two-user tests prove another user's IDs cannot be read, changed, exported or deleted. Mentor access follows an explicit permission rule.           |
| WEB-01     | P0       | Kelvin / Andrei            | Done | M1-01         | Account screens, protected routes, expired-session recovery, useful loading/error states. Draft study work survives a recoverable request failure.                                                                    |
| DB-03      | P0       | Both                       | Done | DB-02         | Decide how to import existing local workspace exports and legacy `methodica-sessions` browser records without overwriting, duplicating or attributing them to the wrong account. Test malformed imports.              |
| RELEASE-01 | P0       | Both                       | Done | M1-02, WEB-01 | New student signs in, builds a two-block flow, completes it, saves a reflection, signs out/in, and finds the same session/reflection. Repeat with a second account and device.                                        |

Do not mark RELEASE-01 done based only on a screen looking complete. It requires the whole journey, persisted database records, and ownership tests.

M1-02 and RELEASE-01 evidence: [selected-session sharing](docs/MENTOR_SHARING.md) and [the exact production revision and live journey](docs/RELEASE_VERIFICATION.md). RELEASE-01 closes this private student journey; QA-02 and OPS-01 still govern broader release readiness.

## Finish the proposed MVP

| ID    | Priority | Suggested owner / reviewer | Status | Depends on   | Acceptance criteria                                                                                                                                                                                                                                       |
| ----- | -------- | -------------------------- | ------ | ------------ | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| M2-02 | P1       | Andrei / Kelvin            | Done | DB-02        | Add the proposal's visual drag-and-drop builder while retaining keyboard reordering. Reopen the exact ordered blocks after signing in on another device. Warn before losing an unsaved draft on navigation.                                               |
| M3-02 | P1       | Andrei / Kelvin            | Done | DB-02        | Complete Active Recall, Spaced Repetition, Interleaving, Feynman/self-explanation and other agreed techniques with source references, plain-language explanations, suggested durations, and quick-load blocks/templates. Persist StudyType relationships. |
| M4-02 | P1       | Kelvin (proposed) / Andrei | Done  | DB-02        | Store block-level execution, completion and skip events. Verify background throttling, refresh, clock changes, interrupted network saves, tab closure, and duplicate tabs. Confirm transition alerts on real browsers.                                    |
| M5-02 | P1       | Kelvin (proposed) / Andrei | Done  | DB-02, M1-02 | Add pagination and server-side filtering. Sessions keep historical titles/block snapshots when the source flow changes or is deleted. Legacy data migration is tested.                                                                                    |
| S3-02 | P1       | Kelvin / Andrei            | Done | M1-02        | Reflections are private, one per session, update safely and survive re-login. Failed saves retain the user's notes.                                                                                                                                       |
| S4-02 | P1       | Kelvin (proposed) / Andrei | Done  | M5-02        | Aggregate analytics in the API for large histories; agree on timezone, active-day/streak rules and partial-session treatment. Charts and exports agree for the same date range.                                                                           |

History/report implementation and acceptance evidence: [HISTORY_REPORTS.md](docs/HISTORY_REPORTS.md). Planned snapshots and [block execution events](docs/TIMER_EXECUTION.md) are released.

## Enhancements after the core journey

| ID          | Priority          | Suggested owner / reviewer | Status | Depends on       | Acceptance criteria                                                                                                                                                                                                            |
| ----------- | ----------------- | -------------------------- | ------ | ---------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| S2-02       | P1                | Kelvin / Andrei            | To do  | M1-02, M2-02     | Public browse/publish/import, one rating per user, author ownership, reporting and moderation. Imported flows remain independent copies. Publishing is explicit and private notes never leak.                                  |
| S1-01       | P1                | Kelvin / Andrei            | To do  | DB-02, M1-02     | Shared database/account on web and mobile; Socket.IO change events after successful commits; reconnect refresh and conflict tests. Document the proposal's v1 last-write-wins rule and show conflicts clearly.                 |
| MOBILE-01   | P1                | Both assign                | Done   | RELEASE-01       | Android native client built with Jetpack Compose in `android/`, reusing Focused Indigo design tokens, Material 3 mobile navigation, custom flow builder, active study timer, reflections, and unit tests. |
| SETTINGS-01 | P2                | Kelvin / Andrei            | To do  | M1-02, MOBILE-01 | Account preferences sync; browser/mobile notification permissions match actual delivery. Add scheduled reminders and weekly reports only with a working scheduler and opt-out.                                                 |
| DATA-01     | P1                | Both                       | To do  | M1-02            | Account-only JSON/CSV export, explicit account/data deletion policy, tested retention and recovery. Never clear all storage for an unrelated app on the same origin.                                                           |
| QA-02       | P1                | Both                       | In progress | RELEASE-01       | Automated browser journey plus manual mobile, keyboard, screen-reader and contrast review; no horizontal page overflow at 375px. Three classmates can build/start two blocks without help; record issues and fixes.            |
| OPS-01      | P0 before release | Both                       | In progress  | DB-02, M1-02     | Staging/production configuration, HTTPS, CORS allowlist, secret handling, rate limits, database backups with a restore test, error logging. Restrict classroom CRUD UI in real-user release. Document API/deployment rollback. |

## Later

- [ ] **N1 · Unassigned:** adaptive recommendations after enough real completion/fatigue data exists to evaluate them.
- [ ] **N2 · Unassigned:** gamification and credentials after the core journey is reliable.
- [ ] **N3 · Unassigned:** external calendar integration after privacy and synchronization rules are established.

## Definition of done

- [ ] Acceptance criteria demonstrated using saved data, including refresh/restart where applicable.
- [ ] `npm run lint`, `npm test`, and `npm run build` pass in the affected package; CI is green.
- [ ] Loading, empty, validation and API-failure states are usable; success is shown only after a successful save.
- [ ] Keyboard/mobile checks completed for changed screens; cross-account tests completed for private endpoints.
- [ ] Other teammate reviewed; docs/API contracts updated; PR merged. Add its link beside the task.
