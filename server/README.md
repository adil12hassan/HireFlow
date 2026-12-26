# server

Java 21 + Spring Boot modular monolith. REST API versioned /v1,
Spring Security verifying Supabase JWTs, Flyway migrations in
src/main/resources/db/migration, Redis, WebSocket.

## Run locally

1. Copy `.env.example` to `.env` and fill real values. Never commit `.env`.
2. Set the same values as environment variables in your IDE or shell.
3. Run `gradle bootRun` (or `./gradlew bootRun` once the wrapper jar is
   generated with `gradle wrapper`).
4. Health check: `GET http://localhost:8080/actuator/health`

## Security rules

- Supabase Auth owns passwords and sessions; this server verifies JWTs.
- Secrets only from environment variables.
- Errors never leak stack traces or internal messages.
- Every module owns its tables; cross-module access through services.
