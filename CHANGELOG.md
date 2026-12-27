# Changelog

All notable changes to HireFlow are recorded here. Dates use
Asia/Karachi.

## 2026-12-27 - Server complete

The HireFlow server is complete, section by section, each on its own
branch with one meaningful commit and green CI, then landed on main:

- Auth complete: signup, email verification, forgot/reset password,
  resend, generic anti-enumeration responses, HttpOnly cookie
  sessions with refresh rotation and CSRF origin checks.
- Companies and jobs: company roles with last-owner guard, job
  lifecycle with 30-day expiry and last reviewed, public search,
  screening questions, applications pipeline with true status
  timeline and transition rules.
- Network: connections with 21-day re-invite cooldown and weekly
  cap, follows, blocks with side effects, reports.
- Feed: posts with public/connections audience and block-aware
  visibility, chronological feed, reactions, comments, saves.
- Messaging and notifications: direct/group conversations with
  request states, idempotent sends, WebSocket live push, grouped
  notifications, preference matrix, device tokens, job alerts.
- Search, moderation, and hardening: global search with visibility
  inside the queries, staff moderation with audit log and account
  restriction/suspension enforcement, rate limits, outbox worker
  with honest retry/dead-letter delivery, job alert runner,
  hand-written OpenAPI contract.
- Project root files: README, Apache 2.0 license and notice, code of
  conduct, security policy, contributing guide, contributors,
  support, changelog, editor config, issue and pull request
  templates.

Stack locked as Java 21 LTS + Spring Boot 4.2. Database migrations
V1-V7. Next: joint end-to-end server testing, then website frontend,
Android, and iOS.
