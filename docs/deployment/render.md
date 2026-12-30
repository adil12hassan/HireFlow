# Deploy the HireFlow server on Render

The website runs on Vercel. The Java server runs on Render as a Docker
web service, defined by `render.yaml` in the repository root. The
Dockerfile is multi-stage, so Render builds the jar from source.

Free plan note: the service sleeps after inactivity, so the first
request after a quiet period can take about a minute. That is a free
plan limit, not a bug.

## 1. Create the service

1. Create a Render account and connect GitHub.
2. Render dashboard -> New -> Blueprint.
3. Choose the `adil12hassan/HireFlow` repository. Render reads
   `render.yaml` and proposes the `hireflow-server` service
   (Docker, free plan, Frankfurt region, health check
   `/actuator/health`).
4. Apply the blueprint. The first build takes several minutes.

## 2. Enter secret environment values

In the service -> Environment, fill every value marked `sync: false`.
Copy them from your local `server/.env`. Enter them only in the Render
dashboard, never in chat, git, or screenshots.

- `DATABASE_URL` - session pooler JDBC URL, port 5432
- `DATABASE_USERNAME`, `DATABASE_PASSWORD`
- `REDIS_URL` - if no production Redis yet, the server still starts;
  add a Redis instance later
- `SUPABASE_URL`, `SUPABASE_ISSUER_URI`, `SUPABASE_JWKS_URI`
- `SUPABASE_SERVICE_ROLE_KEY`
- `SMTP_HOST`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `MAIL_FROM`
  (optional; notification email stays queued until set)

Production defaults are already in the blueprint: `COOKIE_SECURE=true`,
`COOKIE_SAMESITE=None`, CORS and `APP_BASE_URL` pointing at
`https://hire-flow-iota-seven.vercel.app`. Render provides `PORT`;
do not set it yourself.

Why `COOKIE_SAMESITE=None`: the website (vercel.app) and the API
(onrender.com) are different sites. Browsers only send cross-site
cookies when they are `SameSite=None` with `Secure`. Locally the
default `Lax` stays correct.

## 3. Verify the server

Open `https://hireflow-server.onrender.com/actuator/health`
(the exact URL is shown in the Render dashboard). Expect
`{"status":"UP"}`. If the deploy fails, read the Render build/runtime
logs first; the usual causes are a missing env value or a wrong
database URL.

## 4. Point the website at the server

1. Vercel project -> Settings -> Environment Variables.
2. Set `NEXT_PUBLIC_API_BASE_URL` to the Render service URL,
   for example `https://hireflow-server.onrender.com`.
3. Redeploy the frontend so the new value is baked in.

The browser does not call Render directly. It calls `/api/v1` on the
website, and `web/next.config.ts` forwards those requests to the URL
above, so the session cookies are first-party. The URL is read at build
time, so redeploy the website after changing it.

## 5. Point Supabase at the live website

Supabase dashboard -> Authentication -> URL Configuration:

- Site URL: `https://hire-flow-iota-seven.vercel.app`
- Redirect URLs: add
  `https://hire-flow-iota-seven.vercel.app/auth/confirm` and
  `https://hire-flow-iota-seven.vercel.app/auth/reset`

Email templates already use `{{ .SiteURL }}` with `token_hash`, so
they follow the Site URL automatically. Keep the localhost URLs in
the redirect list too if you still test locally.

## 6. Live test

Open the live website, sign up with a brand-new email, click the
mailbox link once, and confirm you land signed in on `/home`.
Then sign out and sign in again. If login succeeds but the session
does not stick, check in order: `COOKIE_SAMESITE=None` and
`COOKIE_SECURE=true` on Render, `CORS_ALLOWED_ORIGINS` exactly
matching the Vercel origin, and the browser Network tab status for
the `/api/v1/me` request.
