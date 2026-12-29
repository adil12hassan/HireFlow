# HireFlow Web

Next.js (App Router) + React + TypeScript strict + Tailwind CSS v4 website
for HireFlow by ARQYON Tech. Original macOS/iOS-feel design.

Phase 1: foundation, landing page, and auth pages (login, signup, email
confirmation, forgot/reset password, resend verification) wired to the
HireFlow server API with HttpOnly cookie sessions. Tokens are never stored
in browser storage. Profile, jobs, network, feed, and messaging arrive in
later phases.

## Run locally

Prerequisite: the HireFlow server running on http://127.0.0.1:4988
(see ../server/README.md), with http://localhost:3000 in its
CORS_ALLOWED_ORIGINS.

```powershell
cd web
npm install
Copy-Item .env.example .env.local
npm run dev
```

Open http://localhost:3000.

## Checks

```powershell
npm run build
npm run lint
```

## Environment

| Variable | Purpose |
|---|---|
| `NEXT_PUBLIC_API_BASE_URL` | HireFlow server API base URL, default http://127.0.0.1:4988 |
