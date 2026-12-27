# HireFlow locked stack

Locked by Adil on 26 Dec 2026. HireFlow will be rebuilt from scratch, as
with Velora, after Velora v1.0.0/v1.5.0. The existing HireFlow database,
hosting, and code will be deleted by Adil; archive/export before deleting.
Ask before changing this stack.

## Backend (one system, modular monolith)

- Java 21 LTS + Spring Boot 4.2, Spring Modulith module boundaries: identity,
  profile, network, content, messaging, jobs, company, notifications,
  search, moderation
- REST API, versioned /v1, OpenAPI documented, cursor pagination
- Spring Security verifying Supabase Auth JWTs via JWKS
- Supabase PostgreSQL, Flyway SQL migrations, Row Level Security as
  backstop, API as the main authorisation layer
- Spring Data JPA for ordinary CRUD, plain SQL (JdbcTemplate/jOOQ) for
  feed/search/reporting queries
- Supabase Auth: email verification and password reset done properly and
  tested on a real inbox. Website HTTP-only cookies through the API;
  Android/iOS short-lived access tokens, rotating refresh tokens in
  Keystore/Keychain
- Supabase Storage: public bucket avatars/post images, private bucket
  resumes with short-lived signed URLs
- Redis for cache, rate limits, presence; worker process for email, push,
  image processing, job alerts, expiry, with transactional outbox
- WebSocket realtime for messaging and notifications
- PostgreSQL full-text search + pg_trgm first; dedicated search engine
  only on measured need
- Email via Resend or equivalent SMTP with SPF/DKIM/DMARC
- Pino-equivalent structured logging (Logback JSON), Sentry,
  Micrometer/OpenTelemetry, health checks
- Tests: JUnit 5, Testcontainers, Playwright for web end-to-end
- Build: Gradle, Docker images, GitHub Actions CI
- Rust reserved for later measured hot services (feed ranking, media,
  realtime gateway), not the main backend. Decision: Adil chose Java over
  Rust and over TypeScript/Node/NestJS on 26 Dec 2026, because HireFlow's
  bottleneck will be database/caching/network, and Spring's mature
  enterprise ecosystem gives faster feature development for a solo builder.

## Website frontend

- Next.js (App Router) + React + TypeScript strict
- Tailwind CSS v4, original macOS/iOS-feel design system and tokens
- TanStack Query, React Hook Form + Zod
- Server rendering for public profiles, companies, and jobs (SEO/sharing)

## Android frontend

- Kotlin + XML layouts, single Activity, Navigation Component
- MVVM, ViewModel, Coroutines/Flow, Retrofit + OkHttp,
  kotlinx.serialization, Room, Paging 3, Hilt, Coil, WorkManager, FCM

## iOS frontend

- Swift + SwiftUI, NavigationStack, Observation
- async/await URLSession, Keychain, SwiftData/SQLite cache, APNs,
  Universal Links

## Shared and infrastructure

- One repo: backend, web, Android, iOS, shared design tokens
  (tokens.json generates CSS variables, Android colors/dimens, Swift
  constants). OpenAPI is the contract for all three clients.
- Start: Vercel (web), Render/Railway/Fly.io (API + worker, Docker),
  Supabase (Postgres/Auth/Storage), Upstash Redis, Cloudflare in front.
- Scale path: stateless API copies behind reverse proxy/load balancer,
  connection pooling, read replica, service splits only on measured
  triggers. No Kubernetes, no microservices at the start.

## Before deleting the old HireFlow

1. Archive the old repo (tag or zip) and export the database schema.
2. List every hosted piece before removing any of it.
3. Rotate any secret that was ever shared or committed.
4. Delete only when the new repo structure exists, after Velora v1.
