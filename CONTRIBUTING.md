# Contributing to HireFlow

Thanks for helping build HireFlow. Please read this first.

## Working rules

- Structure first, then code file by file in agreed sections.
- Each feature section gets its own branch, for example
  `feat/jobs-core`. Finished branches are kept for history.
- One meaningful commit per completed section, not a commit per small
  change. Every commit must pass CI on its own.
- Expand the file tree with new modules instead of growing one
  massive file. One coherent module per file.
- Honest labelling: real, mock, planned, and unverified work are
  labelled as such. No invented features, fake analytics, or preview
  data presented as real.
- Ask before changing the locked stack (Java 21 LTS + Spring Boot
  4.2 server, Next.js web, Kotlin/XML Android, Swift/SwiftUI iOS,
  Supabase PostgreSQL/Auth/Storage).
- Simple hyphens in documentation and copy, no em dashes.

## Code rules

- Ownership and authorisation come only from the verified session,
  never from client-sent user ids.
- Website tokens live in HttpOnly cookies only. No tokens in JSON,
  localStorage, or sessionStorage.
- Never commit `.env` files or real secrets. Use
  `server/.env.example` for variable names only.
- Database changes are Flyway migrations, numbered in order. Never
  hand-edit the production schema.
- Add tests for new behaviour in the existing style, and run the
  server tests before pushing:

```powershell
cd server
.\gradlew test
```

## Pull requests

Explain what changed, why, what you tested, and what remains
unverified. Link the issue if there is one. Keep the change scoped
to one section.
