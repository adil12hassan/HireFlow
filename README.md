# HireFlow

HireFlow by ARQYON Tech - a professional networking and hiring
platform where one account can find work and hire. Ownership is a
relationship, not an account type. Original product, design, and code.

## What makes HireFlow different

- **Find work / Hire modes** in one account, no separate employer login.
- **True applicant status** - applicants see the real pipeline state
  and its full event timeline, not a silent void.
- **Expiring jobs with last reviewed** - postings expire after 30 days
  unless the poster reviews them, so listings stay honest.
- **Security first** - Supabase Auth email verification and password
  reset, website sessions in HttpOnly cookies only, tokens never in
  JSON or browser storage, generic auth errors, rate limits, and
  moderation with audit trails.

## Status

Server complete (27 Dec 2026): auth, profiles, companies, jobs,
applications, network, feed, messaging with WebSocket live delivery,
notifications, search, moderation, and hardening, each landed as one
meaningful commit on its own branch with green CI.

Next, in order: joint end-to-end testing of the server, then the
website frontend, then Android, then iOS. The frontends are not built
yet - the folders below hold plans, not finished apps. Email delivery
needs real SMTP configuration and push needs FCM/APNs credentials;
until then queued delivery is retried and dead-lettered honestly,
never faked as sent.

## Locked stack

- **server/** Java 21 LTS + Spring Boot 4.2 modular monolith, REST
  API versioned /v1, Spring Security verifying Supabase JWTs, Flyway
  migrations, PostgreSQL full-text/trigram search, WebSocket,
  transactional outbox worker
- **Database/Auth/Storage** Supabase PostgreSQL, Auth, and Storage,
  Row Level Security as backstop, API as the authorisation layer
- **web/** Next.js + React + TypeScript strict + Tailwind CSS v4
  (planned)
- **android/** Kotlin + XML layouts (planned, own branch)
- **ios/** Swift + SwiftUI (planned)
- **shared/** design tokens and API contracts for all clients
- **docs/** product, database, architecture, API, and testing documents
- **infra/** Docker and CI

Ask before changing the locked stack.

## Run the server locally

You need JDK 21, a Supabase project, and the environment variables in
`server/.env.example` copied to `server/.env` with your own values.
Never commit real secrets.

```powershell
cd server
# Load .env into this PowerShell session, then:
.\gradlew bootRun
```

Health check: `GET /actuator/health`. API contract:
[docs/api/openapi.yaml](docs/api/openapi.yaml), also served by the
running server at `GET /api/v1/openapi.yaml`. Step-by-step API
testing lives in
[docs/testing/thunder-client-guide.md](docs/testing/thunder-client-guide.md).

## Documents

- [Locked stack](docs/architecture/stack.md)
- [Repo and database plan](docs/architecture/repo-and-database-plan.md)
- [Database design](docs/database/database-design.md)
- [API contract](docs/api/openapi.yaml)

## Contributing and community

- [Contributing](CONTRIBUTING.md)
- [Code of Conduct](CODE_OF_CONDUCT.md)
- [Security policy](SECURITY.md)
- [Support](SUPPORT.md)
- [Contributors](CONTRIBUTORS.md)
- [Changelog](CHANGELOG.md)

## License

Apache License 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
