# HireFlow database design v1

Designed 26 Dec 2026. PostgreSQL on Supabase, Flyway migrations from the
Java Spring Boot server. One account can find work and hire. Original
design informed by public LinkedIn research; no copied schema.

## Principles

- UUID primary keys (`gen_random_uuid()`), `timestamptz` everywhere.
- `profiles.id` equals Supabase `auth.users.id`. No password data in our
  tables; Supabase Auth owns credentials.
- Public URLs: profile `/p/:slug`, company `/company/:slug`.
- Business rules live in constraints where possible: one application per
  job per person, one connection row per pair, one reaction per person
  per post, at least one company owner (enforced in service + trigger
  review), job expiry with `last_reviewed_at`.
- Visibility and blocks are enforced in queries. Hidden or blocked
  resources return 404 from the API.
- Soft delete only where recovery or audit needs it (profiles, posts,
  comments, resumes). Application events and moderation actions are
  append-only.
- Row Level Security enabled on every table as a backstop. The Spring
  API is the main authorisation layer and connects with a server-only
  role. Clients never receive service keys and never query tables
  directly.
- Search starts in PostgreSQL: `tsvector` on jobs/posts/profiles plus
  `pg_trgm` for names/titles.
- Outbox table for reliable email/push/media/alert work.

## Entity map

```
auth.users (Supabase)
  1-1 profiles
        |- experiences, educations, profile_skills >- skills
        |- projects, certifications
        |- connections (pair), follows, blocks
        |- posts >- post_media, reactions, comments, saves
        |- companies via company_members (owner/editor/analyst)
        |- jobs (posted_by) >- job_questions
        |- resumes, applications >- answers, events
        |- conversations via conversation_members >- messages
        |- notifications, notification_prefs, device_tokens
        |- job_alerts, profile_views, reports
platform: outbox, moderation_actions, audit_log
```

## Tables by domain

### Identity and profile
- `profiles`: id, slug (unique, citext), full_name, headline, about,
  location, industry, avatar_path, banner_path, website_url,
  is_public, open_to_work (off/recruiters/everyone),
  profile_view_mode (named/partial/private), onboarding_step,
  created_at, updated_at, deleted_at
- `experiences`: id, profile_id, company_id nullable, company_name,
  title, employment_type, location, start_date, end_date (null =
  current), description, position
- `educations`: id, profile_id, school_name, degree, field_of_study,
  start_year, end_year, description, position
- `skills`: id, name (citext unique), created_at
- `profile_skills`: profile_id, skill_id, position; PK pair
- `experience_skills`: experience_id, skill_id; PK pair
- `projects`: id, profile_id, title, description, url, start_date,
  end_date, position
- `certifications`: id, profile_id, name, issuer, issue_date,
  expiry_date, credential_url, position
- `profile_views`: viewer_id, viewed_id, view_mode, viewed_day;
  unique viewer/viewed/day
- `section_visibility`: profile_id, section, visibility
  (public/connections/only_me); PK pair

### Network and safety
- `connections`: id, requester_id, addressee_id, status
  (pending/accepted/ignored/withdrawn/removed), note,
  responded_at, created_at; unique unordered pair; no self-connect
- `follows`: follower_id, target_profile_id nullable,
  target_company_id nullable, created_at; exactly one target
- `blocks`: blocker_id, blocked_id, created_at; PK pair, no self-block
- `reports`: id, reporter_id, target_type, target_id, reason, details,
  status (open/reviewing/actioned/dismissed), created_at, resolved_at

### Companies
- `companies`: id, slug unique, name, tagline, about, website_url,
  logo_path, banner_path, industry, size_range, headquarters,
  domain_verified_at, created_at, updated_at, deleted_at
- `company_members`: company_id, profile_id, role
  (owner/editor/analyst), created_at; PK pair

### Hiring
- `jobs`: id, posted_by, company_id nullable, title, description,
  location, workplace (onsite/hybrid/remote), job_type, level,
  salary_min, salary_max, currency, apply_url nullable,
  status (draft/open/paused/closed/expired/removed),
  published_at, expires_at, last_reviewed_at, search tsvector,
  created_at, updated_at
- `job_questions`: id, job_id, prompt, kind
  (yes_no/text/number/single_choice), options jsonb, must_have,
  expected jsonb, position
- `resumes`: id, owner_id, storage_path, file_name, mime, size_bytes
  (max 5 MB), is_default, created_at, deleted_at
- `applications`: id, job_id, applicant_id, resume_id nullable,
  cover_note, status (submitted/viewed/shortlisted/interview/offer/
  hired/rejected/withdrawn), created_at, updated_at;
  unique job+applicant
- `application_answers`: application_id, question_id, value jsonb;
  PK pair
- `application_events`: id, application_id, from_status, to_status,
  actor_id, note_private, created_at; append-only
- `job_alerts`: id, profile_id, query jsonb, frequency
  (daily/weekly), channels, last_run_at, created_at; max 20 enforced
  in service
- `saves`: profile_id, post_id nullable, job_id nullable, created_at;
  exactly one target

### Content
- `posts`: id, author_id, company_id nullable, body (max 3000),
  audience (public/connections), comments_enabled,
  reaction_count, comment_count, search tsvector,
  created_at, edited_at, deleted_at
- `post_media`: id, post_id, storage_path, mime, width, height,
  alt_text, position; unique post+position
- `reactions`: post_id, profile_id, kind
  (like/celebrate/support/insightful), created_at; PK pair
- `comments`: id, post_id, author_id, parent_id nullable (one reply
  level, service-enforced), body, created_at, edited_at, deleted_at

### Messaging
- `conversations`: id, is_group, direct_key unique nullable,
  last_message_at, created_at
- `conversation_members`: conversation_id, profile_id, state
  (active/request/declined), last_read_at, muted, joined_at; PK pair
- `messages`: id, conversation_id, sender_id, body, client_id,
  created_at, deleted_at; unique sender+client_id for safe retries

### Notifications and platform
- `notifications`: id, recipient_id, type, actor_id nullable,
  target_type, target_id, group_key, actor_count, read_at,
  created_at; unique recipient+group_key while unread
- `notification_prefs`: profile_id, type, channel
  (in_app/email/push), enabled; PK triple
- `device_tokens`: id, profile_id, platform (android/ios/web), token
  unique, last_seen_at, created_at
- `moderation_actions`: id, staff_id, report_id nullable, action,
  target_type, target_id, reason, created_at; append-only
- `outbox`: id, topic, payload jsonb, available_at, processed_at,
  attempts, last_error, created_at; partial index on unprocessed
- `audit_log`: id, actor_id nullable, action, target_type, target_id,
  metadata jsonb, created_at

## Key indexes

- Feed: posts(created_at desc, id desc) where deleted_at is null;
  posts(author_id, created_at desc)
- Jobs: GIN on search; jobs(published_at desc) where status='open';
  jobs(company_id, status); jobs(posted_by, status)
- Pipeline: applications(job_id, status, created_at);
  applications(applicant_id, created_at desc)
- Network: connections(addressee_id, status, created_at desc);
  connections(requester_id, status)
- Inbox: conversation_members(profile_id, state);
  messages(conversation_id, created_at desc, id desc)
- Notifications: notifications(recipient_id, read_at, created_at desc)
- People search: pg_trgm GIN on profiles(full_name), skills(name)

## Migration order

- V1: extensions, profiles and profile sections, skills, visibility
- V2: companies, members, jobs, questions, resumes, applications,
  answers, events
- V3: connections, follows, blocks, reports
- V4: posts, media, reactions, comments, saves
- V5: conversations, members, messages
- V6: notifications, prefs, device tokens, job alerts, outbox,
  moderation, audit
- Each migration ships with RLS enablement and its indexes. No hand
  edits in the Supabase dashboard after V1; every change is a file.

## Open decisions for Adil

1. Minimum age and first audience (students/interns in Pakistan
   recommended).
2. Salary display: optional range with currency, recommended.
3. Reactions set: like/celebrate/support/insightful, or simple like
   only at launch.
4. Groups/events/newsletters tables are deliberately absent until
   those phases are scheduled.
