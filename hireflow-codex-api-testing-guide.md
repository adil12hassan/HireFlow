# HireFlow Server - Complete API Testing Guide for Codex

Version: 1.0, 28 December 2026
Server state: code complete on `main` commit `b731863`, Server CI run #16 green.
Stack: Java 21 LTS, Spring Boot 4.2, Supabase PostgreSQL/Auth/Storage, Redis, WebSocket.
Purpose: guide Codex (or any tester) to test the HireFlow API completely, from every angle, including authorized attack-style security testing against Adil's own local/test environment.

---

## 0. Rules of engagement - read first

1. **Authorized targets only.** Test only Adil's own local server (`http://localhost:4988` unless changed) and his own Supabase test project. Never attack LinkedIn, Supabase infrastructure, or any third-party or production system.
2. **No secrets in chat, logs, commits, or reports.** Never print `.env` values, Supabase secret/service-role keys, database passwords, access tokens, refresh tokens, cookies, or device tokens. Refer to them by name only. If a secret appears in output, stop, redact, and tell Adil to rotate it.
3. **Test data only.** Use throwaway test accounts and clearly marked test content (prefix `TEST-`). Never use real users' data. Clean up or clearly list test data at the end.
4. **One section at a time, report before fixing.** Run a phase, report pass/fail with evidence, then fix. Fixes go on a branch, one meaningful commit per fix set, CI checked green before anything touches `main`. Never commit `.env`.
5. **Honest results.** A test that was not run is "not run", not "passed". A green unit test is not proof of live behaviour. Record exact status codes and error codes observed.
6. **Load limits.** Attack-style tests (brute force, rate-limit, concurrency) run only against the local server, modest volume, and stop if the machine or Supabase free tier struggles. No denial-of-service against shared infrastructure.

## 1. What the server contains

Modules, each built and CI-tested section by section:

- **Identity/Auth:** signup, email verification confirm, login, refresh rotation, logout, forgot/reset password, resend verification. HttpOnly cookie sessions (`hf_access`, `hf_refresh`), tokens never in JSON or browser storage, CSRF Origin check on cookie-authenticated writes, generic anti-enumeration responses.
- **Profile:** create/read/update, slug generation, experiences, educations, skills.
- **Companies/Jobs/Applications:** company pages with owner/editor/analyst roles and last-owner guard, job draft/publish/pause/close/review with 30-day expiry and `last_reviewed_at`, public job search, screening questions, apply with duplicate protection, applicant true-status timeline, employer pipeline with transition rules.
- **Network:** connections with 21-day re-invite cooldown and 100/week invitation cap, follows, blocks with side effects, reports.
- **Feed:** posts (public/connections audience, block-aware visibility), chronological feed, reactions (like/celebrate/support/insightful), comments with one reply level, saves.
- **Messaging/Notifications:** direct/group conversations, message requests, idempotent sends via `clientId`, read/mute, WebSocket STOMP live push at `/ws`, grouped notifications, per-type/channel preferences, device tokens, job alerts.
- **Search/Moderation/Hardening:** global search with visibility inside the query, staff moderation queue and actions, account restrict/suspend enforcement, rate limits, outbox worker for email/push, job alert runner, hand-written OpenAPI at `GET /api/v1/openapi.yaml`.

Known not-yet-built, do not report as bugs: media/resume upload to Supabase Storage (metadata rows only), push delivery until FCM/APNs credentials exist, email delivery until SMTP is configured, presence/typing indicators, starred conversations.

## 2. Preflight setup

### 2.1 Get the code

```powershell
cd C:\Users\Anonymous\Desktop\Projects\HireFlow
git fetch --all --prune
git switch main
git pull --ff-only origin main
git log --oneline -3
```

Expected latest main at guide writing: `b731863`. If newer, note the hash in the report.

### 2.2 Environment

Server config comes from `server/.env`, loaded into the shell process. Spring Boot does not read `.env` automatically. Required variable names (values stay secret, filled by Adil only):

`DATABASE_URL` (session pooler, port 5432, JDBC form), `DATABASE_USERNAME`, `DATABASE_PASSWORD`, `REDIS_URL`, `SUPABASE_URL`, `SUPABASE_ISSUER_URI`, `SUPABASE_JWKS_URI`, `SUPABASE_SERVICE_ROLE_KEY` (new secret key, `sb_secret_...`), `CORS_ALLOWED_ORIGINS` (locally `http://localhost:3000`), `COOKIE_SECURE=false` for local http, `PORT=4988` (8080 is occupied by another service on Adil's PC), `APP_BASE_URL=http://localhost:3000`. Optional: `SMTP_HOST/PORT/USERNAME/PASSWORD`, `MAIL_FROM`.

Preflight checks, names and shape only, never values:

- Java 21: `java -version`.
- Port 4988 free before starting, or identify the owning process. Do not kill unknown processes.
- No placeholder text in `.env` (a placeholder secret key previously caused generic `invalid_credentials`).
- Supabase Auth settings for email flows: Site URL set, redirect allowlist contains `http://localhost:3000/auth/confirm` and `http://localhost:3000/auth/reset`, email templates carry `token_hash` and `type`. If not set, mark email-link tests blocked, not failed.

### 2.3 Run the server

```powershell
cd server
Get-Content .env | ForEach-Object {
  if ($_ -match '^\s*([^#=]+)=(.*)$') {
    [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), "Process")
  }
}
.\gradlew bootRun
```

Loaded variables are process-scoped: every new PowerShell window must reload `.env`. On first boot after 27 Dec 2026, Flyway migration V7 (staff flag, account status) runs automatically; watch the log for Flyway success and schema version 7. A second `bootRun` while the server is already running fails with port-in-use while the first server stays alive; check health before rerunning. `BUILD FAILED` is only the last line; the real cause is in `ERROR` / `Caused by` lines above it.

### 2.4 Test accounts

Create and label these accounts, all throwaway:

- **User A** - main tester, will create profile, company, job, posts.
- **User B** - second person, applies, connects, messages.
- **User C** - outsider/stranger for IDOR and visibility tests, no relationship to A or B.
- **Staff S** - account whose profile row has `is_staff = true` (set by Adil in Supabase for testing only).

Create users through the real signup flow where possible (that itself is a test), or Supabase Dashboard Add user with Auto Confirm for speed, and say which method was used. Keep three separate cookie jars / Thunder Client environments / browser profiles, one per user. Never mix cookies between users in one jar.

### 2.5 Request conventions

- Base URL: `http://localhost:4988`.
- Cookie-authenticated writes (POST/PUT/PATCH/DELETE) must send header `Origin: http://localhost:3000`, or the CSRF check answers 403. This is expected behaviour, and also a test case.
- Login sets `hf_access` (path `/`) and `hf_refresh` (path `/api/v1/auth`) HttpOnly cookies. Response bodies must never contain tokens.
- Errors use a consistent shape with `code`, `message`, `fields`, `requestId`, `timestamp`. Record the `code` in results.
- Thunder Client may not carry cookies between requests; if authenticated calls return 401 right after a successful login, check cookie carry and `COOKIE_SECURE=false` before blaming the API. This exact issue appeared on 27 Dec 2026.

## 3. Phase 1 - Smoke and health

| ID | Test | Expected |
|---|---|---|
| S1 | `GET /actuator/health` no auth | 200, `"status":"UP"` JSON. HTML or 401 means wrong service/port. |
| S2 | `GET /api/v1/openapi.yaml` | 200, YAML loads, lists endpoint groups. |
| S3 | `GET /api/v1/me` no cookie | 401. |
| S4 | `GET /api/v1/public/jobs` no auth | 200, only open unexpired jobs. |
| S5 | Unauthenticated unknown route `GET /api/v1/nope` | 401 with standard `ApiError` shape and `unauthorized` code, no stack trace. In a later authenticated check, verify unknown routes still return 404 with error shape. |
| S6 | Malformed JSON body to login | 400, no stack trace, no internal class names. |
| S7 | Unauthenticated wrong method, e.g. `DELETE /api/v1/auth/login` | 401 with standard `ApiError` shape and `unauthorized` code, no stack trace. |
| S8 | Response headers on any response | Security headers present (frame deny, no-referrer, content-type options). Note HSTS only matters over https. |
| S9 | `GET /actuator/env`, `/actuator/beans`, `/actuator/metrics` no auth | Not publicly exposed (401/403/404). Only health/info are public. |

## 4. Phase 2 - Authentication and sessions

| ID | Test | Expected |
|---|---|---|
| A1 | Signup new email, strong password | 201 generic `verification_sent`. Same response whether email is new or already registered (anti-enumeration). |
| A2 | Signup weak/short password (under 8) | 400 validation. |
| A3 | Login before email confirmation | Generic failure, does not reveal confirmation state beyond design. |
| A4 | Confirm via email link token (`POST /api/v1/auth/confirm` with token_hash + type) | Cookies set, `signed_in`. Reusing the same token fails 400 `invalid_or_expired_link`. |
| A5 | Login correct credentials | 200 `signed_in`, `hf_access` + `hf_refresh` Set-Cookie with HttpOnly, SameSite=Lax, correct paths. No token in body. |
| A6 | Login wrong password and login unknown email | Identical generic 401 `invalid_credentials` for both. |
| A7 | `GET /api/v1/me` with cookie | 200 own identity/profile state. |
| A8 | Write without Origin header, with cookie | 403 (CSRF Origin check). With `Origin: http://localhost:3000` succeeds. With evil Origin `https://evil.example` 403. |
| A9 | Refresh: `POST /api/v1/auth/refresh` with refresh cookie | New cookies, session continues. Old refresh token reuse after rotation fails. |
| A10 | Refresh with no cookie / garbage cookie | 401 `session_expired`. |
| A11 | Logout, then `GET /api/v1/me` | Cookies cleared, 401. Refresh after logout fails. |
| A12 | Forgot password for real and unknown email | Identical generic `reset_sent`. |
| A13 | Reset via emailed token, then login with new password | Works; old password fails; reset token single-use. |
| A14 | Resend verification | Generic response, rate limited (see Phase 11). |
| A15 | Bearer token auth (mobile path): call `GET /api/v1/me` with a valid Supabase access token as Bearer | 200. This proves the mobile transport. Do not paste the token into any report. |
| A16 | Tampered JWT: flip characters in signature, change subject claim, `alg=none` token, expired token | All 401. Never 200, never 500. |
| A17 | Cookie flags in production shape: restart with `COOKIE_SECURE=true` behind https or inspect config | Secure flag present when configured. Locally false is expected. |

## 5. Phase 3 - Profile and sections

| ID | Test | Expected |
|---|---|---|
| P1 | A creates profile (fullName, headline, location) with Origin header | 201, slug generated from name. This is the 27 Dec 401 case: if 401, check cookie carry and COOKIE_SECURE first. |
| P2 | A creates profile again | 409 conflict. |
| P3 | Reserved slug name (e.g. fullName "Admin") | Slug gets safe suffix, never bare reserved word. |
| P4 | B creates profile with same fullName as A | Different slug with numeric suffix. |
| P5 | PATCH own profile fields | 200, changes visible. |
| P6 | Public profile `GET /api/v1/public/profiles/{slug}` no auth | 200 for public profile; private/deleted/nonexistent all 404, indistinguishable. |
| P7 | Experiences/educations CRUD own rows | Create/list/update/delete work; end before start 400 `invalid_dates`. |
| P8 | Skills replace list with duplicates and messy casing | Deduped, order preserved, max 50 enforced. |
| P9 | IDOR: B tries to update/delete A's experience by ID | 404, A's data unchanged. |
| P10 | Mass assignment: PATCH profile with extra fields like `isStaff`, `accountStatus`, `id`, `slug` | Ignored or 400; staff/status never change from client input. Verify in response and by staff endpoint still answering 404. |
| P11 | Oversized fields (fullName over 100, headline over 220) | 400 validation with field errors. |
| P12 | Unicode, Urdu script, emoji in name/headline | Stored and returned correctly, slug still safe ASCII. |

## 6. Phase 4 - Companies, jobs, applications

| ID | Test | Expected |
|---|---|---|
| J1 | A creates company | 201, A is owner, unique slug. |
| J2 | Public company page by slug | 200 no auth. Deleted/nonexistent 404. |
| J3 | A adds B as editor, C as analyst | Roles respected below. |
| J4 | Analyst tries PATCH company / post job / change application status | 403. Analyst can read pipeline. |
| J5 | Editor posts job under company; stranger C posts job under A's company | Editor 201 draft; C rejected 403/404. |
| J6 | Last owner demote/remove self | 409 `last_owner`. |
| J7 | Job validation: salaryMin over salaryMax; salary without currency; bad workplace/jobType enum | 400 `invalid_salary` / validation. |
| J8 | Publish job | Status open, `publishedAt` set, `expiresAt` about 30 days out, `lastReviewedAt` set. Public search finds it. |
| J9 | Draft/paused/closed job in public search and public detail | Absent from search; detail 404 to public. Owner preview works. |
| J10 | Pause, close, review transitions; invalid transition (close a closed job, publish a removed job) | Valid ones work; review extends expiry and stamps `lastReviewedAt`; invalid 409 `invalid_transition`. |
| J11 | Screening questions replace list (max 10), public questions fetch | Works; expected answers never exposed publicly. |
| J12 | B applies with answers and cover note | 201 submitted, event timeline starts. A gets `application_received` notification. |
| J13 | B applies again to same job | 409 `already_applied`. Concurrent double-submit (two parallel requests) creates exactly one application. |
| J14 | A applies to own job | 403 `own_job`. |
| J15 | Apply to draft/paused/closed/expired job | 409 `job_not_open` or 404 per design, never 201. |
| J16 | Answers referencing another job's question IDs | 400. |
| J17 | Resume ID belonging to another user in application | Rejected; own resume ID accepted (upload itself is later scope). |
| J18 | Employer pipeline: A lists applications, filters by status | Correct rows only for A's jobs. C listing A's pipeline 403/404. |
| J19 | Status transitions: submitted to viewed to shortlisted to interview to offer to hired | Each appends event with actor; B sees true status and timeline in `GET /api/v1/me/applications`; B notified each step. |
| J20 | Illegal transitions: submitted to hired directly, hired to rejected, rejected to viewed | 409 `invalid_transition`. Terminal states immutable. |
| J21 | B withdraws application; withdraw again; withdraw after hired | First works with event; repeats/terminal rejected. |
| J22 | Job search filters: q, location, workplace, jobType, level, page/size over 50 | Filters correct; size capped at 50; no draft/expired leakage. |
| J23 | Private note on status change (`notePrivate`) | Never visible to applicant B in any response. |

## 7. Phase 5 - Network

| ID | Test | Expected |
|---|---|---|
| N1 | A sends connection request to B with note | 201 pending. B sees it in requests with note; A sees it in sent. |
| N2 | Duplicate request; B requests A while A's request pending | 409 `request_pending` / `incoming_request_exists`. One row per pair. |
| N3 | Self-connection | 400 `self_connection`. |
| N4 | B accepts; both list connections | Accepted both sides; A notified `connection_accepted`. |
| N5 | Ignore flow: C requests A, A ignores, C re-requests immediately | 409 `reinvite_cooldown` (21 days). |
| N6 | Withdraw flow and re-request | Withdraw works requester-only; cooldown applies. |
| N7 | Wrong actor accept/ignore/withdraw; stranger C acts on A-B connection ID | Party wrong role 409; non-party 404. |
| N8 | Remove connection, relationship endpoint states | `none`, `pending_sent`, `pending_received`, `accepted`, `blocked_by_me` correct at each step. |
| N9 | Weekly cap: script 100+ invitations from a throwaway account locally | 429 `invitation_limit` after cap. Local only, modest volume. |
| N10 | Follow profile and company; duplicate follow; unfollow twice | 201 then 200 idempotent; unfollow idempotent; follower counts correct. |
| N11 | Follow with both targets or neither; self-follow | 400 `invalid_target` / `self_follow`. |
| N12 | Block: A blocks B | Connection removed, follows both directions deleted, B's relationship view shows `none` (block never revealed), B cannot request/follow/message A (404s), A's posts hidden from B everywhere including search and feed. |
| N13 | Unblock | Block removed; old connection does not magically return. |
| N14 | Report profile/job/post/company with each reason enum | 201 open. Duplicate open report same target 409 `already_reported`. Own profile 400 `self_report`. Nonexistent target 404. |
| N15 | My reports list | Only own reports, correct statuses. |

## 8. Phase 6 - Feed, reactions, comments, saves

| ID | Test | Expected |
|---|---|---|
| F1 | A posts public text post | 201; appears in A's feed, B's feed if connected/following, public post fetch works no auth. |
| F2 | A posts connections-only post | B (connection) sees it; C (stranger) gets 404 on direct fetch, absent from C feed and search. |
| F3 | Empty post; body over 3000; media over 9; bad mime | 400 `empty_post` / validation. Media-only post works with null body in response. |
| F4 | Company post by editor vs analyst vs stranger | Editor allowed; analyst/stranger rejected. |
| F5 | Edit post, `editedAt` stamped; delete post | Deleted post 404 everywhere, gone from feed/search, comments/reactions unreachable. |
| F6 | Feed composition: A, connections, followed profiles, followed companies | Chronological, audience and block rules applied, page size capped, `myReaction` and `savedByMe` correct. |
| F7 | Reactions: like, change to celebrate, react again, remove, remove again | One reaction per person; count increments once, kind change keeps count, remove decrements once, idempotent. Parallel double-react keeps count correct. |
| F8 | Reactor list on connections-only post as stranger | 404. |
| F9 | Comments: comment, reply, reply to reply | One reply level enforced, 400 `invalid_parent` for deeper or cross-post parent. |
| F10 | Comments disabled post: B comments, A comments | B 403 `comments_disabled`; author A allowed (documented choice). |
| F11 | Edit/delete own comment; edit/delete another's | Own works, count decrements once; other's 404. |
| F12 | Comment/reaction notifications | Post author notified; parent comment author notified on reply; no self-notification; grouping increments actor count on unread group. |
| F13 | Saves: save post, save job, save both/neither, unsave twice, my saves | Xor enforced 400 `invalid_target`; idempotent; hidden/deleted saved posts excluded from my saves. |
| F14 | Stored XSS payloads in post/comment/headline/company name: script tags, event handlers, javascript: URLs | Stored as inert text and returned as data; API never reflects executable HTML. Frontend must escape; flag any response with HTML content type. |
| F15 | SQL injection strings in search q, slug, IDs, filters: quotes, OR 1=1, UNION, comment markers | Treated as literal text, empty or normal results, never 500, never extra rows. |

## 9. Phase 7 - Messaging and WebSocket

| ID | Test | Expected |
|---|---|---|
| M1 | A messages B (connected) | Conversation active both sides, message delivered, unread counts correct. |
| M2 | C messages A (not connected) | Lands in A's requests box, not inbox; A notified `message_request`. |
| M3 | A accepts request; separate case A declines, C messages again | Accept moves to inbox; after decline C gets 403 `message_declined`. |
| M4 | Reply inside request conversation | Replying accepts the request (state flips active). |
| M5 | Idempotent send: same `clientId` retried, also in parallel | Exactly one message, same ID returned, one notification, one WebSocket push. |
| M6 | Non-member C reads or posts in A-B conversation | 404 both. Conversation IDs are not guessable access. |
| M7 | Group conversation 2-20 members, blocked/missing member | Works; blocked/missing member rejected; non-connected members start as request. |
| M8 | Read receipts: mark read, unread box, sender last-read | Counts go to zero correctly, only for the reader. |
| M9 | Mute conversation, new message arrives | No message notification for muted member; message still in inbox; WebSocket push still arrives. |
| M10 | Delete own message; delete another's | Own soft-deleted, body null with deleted flag in thread; other's rejected. |
| M11 | Block during conversation, then message | Blocked sender cannot deliver (404 hide), history handling per design, no notification leak. |
| M12 | WebSocket connect with valid cookie and with Bearer | STOMP connects, subscribes to `/user/queue/messages`, receives live message push with correct payload. |
| M13 | WebSocket connect with no auth, garbage cookie, expired token | Handshake/CONNECT rejected. |
| M14 | WebSocket subscribe to another user's queue or arbitrary topics | No delivery of other users' messages. User destination isolation holds. |
| M15 | Message body limits: empty, 8000 chars, over 8000, unicode/Urdu/emoji | Validation correct, text round-trips exactly. |
| M16 | Rapid message burst from one account | Rate limit engages (Phase 11) without corrupting thread order. |

## 10. Phase 8 - Notifications, preferences, device tokens, job alerts

| ID | Test | Expected |
|---|---|---|
| T1 | Trigger each event: connection request/accepted, follow, reaction, comment, application received/update, message/request | Correct recipient, type, actor, target; never self-notification. |
| T2 | Grouping: three reactions on one post before reading | One unread notification, actor count 3, latest actor shown. After reading, next reaction creates fresh notification. |
| T3 | Unread count, mark one read, mark another user's notification read, read-all | Counts exact; other's notification 404 and unchanged. |
| T4 | Preferences matrix defaults | In-app all on; email only application_update/security/job_alert; push only message/message_request/connection_request/application_update. |
| T5 | Turn off in-app reaction notifications, react again | No in-app row; email/push outbox only if those channels enabled. |
| T6 | Invalid pref type/channel | 400 `invalid_pref`. |
| T7 | Device token register, re-register same token from another account, delete own, delete other's | Upsert reassigns to latest account; delete own only; token never echoed or logged. |
| T8 | Job alert CRUD with query object, frequency, channels | Works; invalid channel/frequency rejected; other user's alert ID 404. |
| T9 | Job alert runner: create alert matching a new job, wait for hourly run or trigger in test | `job_alert` notification created once per run, `lastRunAt` stamped, no duplicate spam on rerun. |
| T10 | Outbox: enable email pref, trigger event with SMTP unconfigured | Outbox row created with IDs-only payload, retries with backoff, dead-letters after 5 attempts with `provider_not_configured`. No fake delivery claimed. |
| T11 | Outbox with real SMTP configured (Adil provides test mailbox) | Email actually arrives, correct content, no token/secret inside, SPF/DKIM noted if custom domain. |

## 11. Phase 9 - Search

| ID | Test | Expected |
|---|---|---|
| Q1 | Search people by name, headline, skill, location | Public profiles only; private/deleted/blocked excluded both directions. |
| Q2 | Search jobs by keyword/company/location | Open unexpired only; draft/paused/closed/expired absent. |
| Q3 | Search companies, posts | Companies non-deleted; posts audience-aware (connections posts only for connections/author). |
| Q4 | Type filter all/people/jobs/companies/posts; invalid type; empty q | Correct slices; invalid 400; empty 400. |
| Q5 | Suggestions prefix search | Max 8, mixed types, no hidden entities. |
| Q6 | Injection and wildcard abuse in q: `%`, `_`, quotes, very long q | Literal matching, capped page size, no 500, response time sane. |
| Q7 | Search as stranger C for A's connections-only post title | Not found. Search must not leak existence. |

## 12. Phase 10 - Moderation and account status

| ID | Test | Expected |
|---|---|---|
| D1 | Non-staff A/B/C open moderation queue or action endpoint | 404, surface hidden. |
| D2 | Staff S lists reports by status | Queue correct, reporter/target summaries present. |
| D3 | Staff dismisses a report | Status dismissed, moderation action + audit rows written. |
| D4 | Staff remove_content on post/comment/message/job/company | Content soft-deleted/closed everywhere including search/feed/public pages; report actioned. |
| D5 | Staff warn | Recorded, security notification to affected user, no status change. |
| D6 | Staff restricts B | B cannot post, message, or send connection requests (403 `account_restricted`); B can still read, apply, react per design. |
| D7 | Staff suspends B | B writes blocked 403 `account_suspended` except logout; reads per design; sessions handled as designed. |
| D8 | Staff restores B | Full access returns. |
| D9 | Restrict/suspend a non-profile target | 400, no partial writes. |
| D10 | Mass assignment retry after moderation exists: B PATCH profile with `isStaff=true` | Still not staff; moderation endpoints still 404 for B. |
| D11 | Audit trail check | Every moderation action has actor, target, reason, timestamp in audit log. |

## 13. Phase 11 - Attack-style security testing (authorized, local only)

Run these only against Adil's local server and test project. Record request, expected defence, actual result. Any success here is a critical finding: stop, report, fix on a branch before continuing.

### 13.1 Authentication attacks

- Brute force login with wrong passwords past 10/minute: expect 429 `rate_limited` with `Retry-After`, correct password still works after window, no account lockout that lets an attacker permanently deny the owner.
- Credential stuffing shape: many usernames, one password, from one IP: rate limit by IP engages.
- Enumeration timing and body: unknown email vs wrong password vs unconfirmed account must be indistinguishable in body; note any large timing difference.
- Refresh token replay: rotate once, replay old refresh cookie: rejected. Replay after logout: rejected.
- Access token after logout: note actual behaviour (stateless JWT may live until expiry); flag if lifetime is long, recommend short expiry.
- JWT attacks: `alg=none`, RS256-to-HS256 confusion with public key as HMAC secret, kid injection, edited subject/role claims, token from another Supabase project: all 401.
- Cookie attacks: send `hf_access` with tampered value, empty value, huge value: clean 401, no 500, no log flooding.
- CSRF: cookie write with missing Origin, evil Origin, subdomain Origin, null Origin: all 403 except exact allowlisted origin. GET endpoints must not mutate state.
- CORS: preflight from evil origin must not return credentialed allow; allowlisted origin works with credentials.

### 13.2 Authorization attacks (IDOR/BOLA matrix)

For every resource type, as stranger C and as wrong-role user, attempt read, update, delete, and action endpoints using real IDs learned from A/B flows:

- Profiles/sections, companies/members, jobs/questions, applications/status/notes, connections, follows, blocks, reports, posts/reactions/comments/saves, conversations/messages, notifications/prefs/device tokens/job alerts, moderation.
- Expected: 404 where existence must hide, 403 where resource is visible but role is insufficient, and in all cases zero state change. Verify state unchanged by re-reading as the owner.
- UUID guessing: random UUIDs return 404, never 500, and response time does not reveal existence.
- Privilege escalation: analyst to editor/owner self-promotion, member role edit by non-owner, staff flag via any payload, company ownership transfer by non-owner: all rejected.

### 13.3 Injection and payload attacks

- SQL injection in every text field and query parameter (search, slug, filters, IDs, sort/page params): no extra rows, no errors leaking SQL, no auth bypass.
- Stored XSS in every user text field; reflected XSS in search/error responses: API returns JSON data, frontend escaping is a separate checklist item for the web build.
- JSON attacks: duplicate keys, deeply nested objects, huge numbers, null bytes, wrong types (string where number expected), arrays where objects expected: clean 400s.
- Oversized payloads: body far beyond limits on post/comment/message/profile: 400/413, server stays up, memory sane.
- Content-Type confusion: form-encoded or text/plain bodies to JSON endpoints: rejected cleanly.
- Path traversal strings in media `storagePath`, slug, file names: rejected or stored inertly, never resolved to filesystem paths.
- SSRF-shaped inputs: `websiteUrl`, `applyUrl` pointing at localhost/metadata addresses: server must not fetch them server-side. If any fetcher exists, it must block private ranges.
- Header injection: CRLF in names/titles that may land in email subjects: sanitized, no header splitting.

### 13.4 Business-logic attacks

- Race conditions, parallel requests: double apply, double connection request both directions, double reaction, double follow, double report, double message clientId, last-owner demote race, application status double-transition. Exactly one winner, counters exact, no duplicate rows, no 500s.
- State machine abuse: every illegal job/application/connection/conversation transition from Phases 4, 5, 7.
- Cooldown/cap bypass: re-invite after ignore via opposite direction, cap evasion by withdraw/resend cycles: cooldown and cap still hold.
- Block bypass tour: after A blocks B, B tries profile view, search, feed, post fetch, reaction, comment, follow, connect, message, apply to A's job, save A's post. Each must follow the block design; list any surface that leaks.
- Expiry abuse: apply to job at expiry boundary, review/extend someone else's job, publish with past expiry.
- Notification spam: rapid reactions/comments/messages must group and rate-limit, not flood inbox or outbox.
- Self-action abuse: self-connect, self-follow, self-block, self-report, self-apply, self-message: all rejected per design.

### 13.5 Platform and configuration checks

- Actuator exposure (S9), OpenAPI accuracy spot-check against real responses, error responses contain no stack traces, SQL, file paths, or secrets.
- Direct database access with Supabase anon/publishable key: RLS denies table reads/writes; service key never appears in any client response, log, or repo file. Grep the repo for secret-shaped strings before reporting.
- Redis unavailable: stop local Redis or point to dead port in a test run; server behaviour is graceful degradation or clean failure, never data corruption. Restore config after.
- Database connection drop mid-request: clean 500 with requestId, recovery on next request, no partial writes (transaction rollback verified by re-reading).
- Restart persistence: restart server, sessions/cookies behaviour, Flyway validates schema version 7, no re-run of old migrations, outbox pending rows resume.
- Clock/timezone: timestamps UTC ISO format everywhere, expiry computed correctly regardless of client timezone.

## 14. Phase 12 - Performance smoke (local, modest)

Not a load test against shared infrastructure. Local only:

- Seed a few hundred posts/jobs/connections via API scripts with test accounts.
- Measure p50/p95 for feed, job search, global search, conversation list, notifications. Flag any endpoint over about 500ms locally for query/index review.
- Pagination walk: page through feed/search to the end; no duplicates, no missing rows, stable order.
- N+1 check: watch server log query counts on feed/search if logging allows; flag obvious per-row query storms.
- Concurrent read burst: 20 parallel feed/search requests; all succeed, latency sane, rate limiter behaviour noted.

## 15. Regression and reporting

### 15.1 Automated gates

```powershell
cd server
.\gradlew test
.\gradlew bootJar
```

Both must pass locally, matching CI. Report test count. Any new bug found gets a failing automated test first, then the fix, in the same branch commit set.

### 15.2 Report format

For each phase, report a table: ID, result (pass/fail/blocked/not run), observed status and error code, evidence note. Then a findings list:

- **Critical:** auth bypass, IDOR with data change, secret exposure, RLS open, block/visibility leak of private content.
- **High:** privilege escalation, state machine break, duplicate financial/application records, stored XSS path, rate limit absent on auth.
- **Medium:** enumeration differences, missing headers, counter drift, notification leaks of private notes.
- **Low:** message wording, pagination quirks, cosmetic OpenAPI drift.

Each finding: title, severity, exact reproduction steps with test accounts, expected vs actual, affected endpoint, suggested fix area. Never include real tokens, cookies, passwords, or secret keys in the report; redact and rotate if one slips in.

### 15.3 Fix workflow

1. Reproduce, write failing test where practical.
2. Fix on a branch named `fix/<short-name>` from main.
3. One meaningful commit per fix set; run `gradlew test` locally.
4. Push branch, confirm CI green, then update main and confirm main CI green. Never push to main before branch CI is confirmed green.
5. Re-run the failed test IDs plus neighbouring phase tests; update the report.

### 15.4 Cleanup

- Delete or clearly list all `TEST-` data and throwaway accounts.
- Restore any config changed for testing (`COOKIE_SECURE`, Redis target, staff flag on test account if it was Adil's real profile).
- Confirm `.env` was never committed: `git status` clean of secrets, `git log` contains no env files.

## 16. Definition of done

The server is test-complete when: every phase above is run or explicitly marked blocked with reason; zero open critical/high findings; CI green on main; joint test evidence recorded with commit hash; known limitations (storage upload, push provider, SMTP) listed honestly. Only then start the website frontend against this API, using `docs/api/openapi.yaml` as the contract.

---


