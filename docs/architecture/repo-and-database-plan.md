# HireFlow repo structure and database-first plan

Proposed 26 Dec 2026. One repo, four applications, shared design and
contracts. Adil's friend who codes on macOS/Apple platforms will help build
the iOS IPA; Android APK/AAB builds from the android app.

## Repo structure

```
hireflow/
  android/          Kotlin + XML, builds APK/AAB
  ios/              Swift + SwiftUI, builds IPA on macOS
  web/              Next.js website client
  server/           Java 21 + Spring Boot backend
  shared/
    design-tokens/  tokens.json -> CSS, Android XML, Swift constants
    contracts/      OpenAPI spec, shared API examples
  docs/
    product/        spec, research, decisions
    database/       ERD, schema notes, migration guide
    architecture/   system design, ADRs
  infra/
    docker/         local Postgres/Redis, server image
    ci/             GitHub Actions notes
  README.md
```

Folder names stay short and lowercase. "client" and "server" are clear in
conversation; in the repo, web/android/ios name the three clients exactly.

## Order of work

1. Finish LinkedIn page/structure research gaps: Adil's own-account
   screenshots (profile edit, job search filters, apply flow, settings,
   notification preferences, messaging, company page admin), blurred for
   other people's names/messages. Public sources only otherwise.
2. Database design document: entities, relationships, constraints,
   indexes, privacy/visibility rules, deletion rules.
3. Flyway migrations V1... in server, applied to the new Supabase database.
4. Backend modules in roadmap order: identity, profile, hiring core,
   network and safety, feed, messaging, notifications, search, moderation.
5. Web client against the real API, then Android, then iOS with friend's
   macOS help for signing/IPA/TestFlight.

## Database domains (from Claude spec, to be verified and made original)

- Identity: profiles (public slug /p/:slug), profile sections
  (experiences, educations, skills, projects), visibility settings,
  profile_views
- Network: connections (one row per pair), follows, blocks, reports
- Companies: companies (/company/:slug), company_members with roles
- Hiring: jobs (expiry + last_reviewed_at), job_questions, resumes
  (private storage), applications, application_answers,
  application_events (append-only status history), job_alerts, saves
- Content: posts, post_media, reactions, comments
- Messaging: conversations, conversation_members (request/declined
  states, read cursor), messages (client_id idempotency)
- Platform: notifications, notification_prefs, device_tokens,
  moderation_actions, outbox (transactional worker queue), audit log

## Database rules

- UUID primary keys, timestamptz everywhere, created_at/updated_at.
- Foreign keys with deliberate delete behaviour; soft delete only where
  recovery/audit needs it.
- Unique constraints enforce business rules (one application per job per
  person, one connection row per pair, one reaction per person per post).
- Indexes designed with the queries: feed, job search, pipeline,
  inbox, notifications. EXPLAIN before claiming performance.
- Row Level Security on every table as backstop; Spring API is the main
  authorisation layer; service-role key never reaches a client.
- Visibility and block rules enforced in queries, not only in UI.
- Migrations are versioned files in git (Flyway), never hand-edits in the
  Supabase dashboard after V1.
- Seed data is labelled demo data and never grants access.

## System design concepts, only where needed

Modular monolith first; stateless API copies behind reverse proxy/load
balancer when traffic demands; Redis cache/rate limits/presence; outbox
worker for email/push/media/alerts; PostgreSQL search first; CDN for
media; observability from day one. Service splits (Rust candidates:
feed ranking, media, realtime) only on measured triggers.
