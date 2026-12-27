# HireFlow server testing with Thunder Client

Short guide: set environment variables, run the server, then test each
endpoint in order. Expected status codes are given for every step.

## 1. Environment variables

Create `server/.env` from `server/.env.example`. Never commit `.env`.

| Variable | Where to get it |
| --- | --- |
| `DATABASE_URL` | Supabase dashboard -> Project Settings -> Database -> Connection string (URI). Change `postgresql://` to `jdbc:postgresql://` and remove the password part; password goes in its own variable. |
| `DATABASE_USERNAME` | Usually `postgres`. From the same connection string. |
| `DATABASE_PASSWORD` | The database password you set when creating the Supabase project. |
| `REDIS_URL` | `redis://localhost:6379` for local testing. Redis is not required for the current endpoints. |
| `SUPABASE_URL` | Supabase dashboard -> Project Settings -> API -> Project URL, like `https://abcd.supabase.co`. |
| `SUPABASE_ISSUER_URI` | `SUPABASE_URL` + `/auth/v1` |
| `SUPABASE_JWKS_URI` | `SUPABASE_URL` + `/auth/v1/.well-known/jwks.json` |
| `SUPABASE_SERVICE_ROLE_KEY` | Supabase dashboard -> Project Settings -> API -> `service_role` secret key. Server only, never share, never put in any frontend. |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:3000` for local web testing. |
| `COOKIE_SECURE` | `false` for local http testing. `true` in production. |
| `PORT` | `8080` |
| `APP_BASE_URL` | `http://localhost:3000` for local testing. Public website origin; email confirmation and password-reset links point to `APP_BASE_URL/auth/confirm` and `APP_BASE_URL/auth/reset`, so both URLs must also be in the Supabase Auth redirect allowlist. |

Example shape only, with fake values:

```text
DATABASE_URL=jdbc:postgresql://db.abcd.supabase.co:5432/postgres
DATABASE_USERNAME=postgres
DATABASE_PASSWORD=your-database-password
REDIS_URL=redis://localhost:6379
SUPABASE_URL=https://abcd.supabase.co
SUPABASE_ISSUER_URI=https://abcd.supabase.co/auth/v1
SUPABASE_JWKS_URI=https://abcd.supabase.co/auth/v1/.well-known/jwks.json
SUPABASE_SERVICE_ROLE_KEY=your-service-role-key
CORS_ALLOWED_ORIGINS=http://localhost:3000
COOKIE_SECURE=false
PORT=8080
APP_BASE_URL=http://localhost:3000
```

Load them in PowerShell before running:

```powershell
cd HireFlow\server
Get-Content .env | ForEach-Object {
  if ($_ -match '^\s*([^#=]+)=(.*)$') {
    [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), "Process")
  }
}
.\gradlew bootRun
```

## 2. Create a test user

Supabase dashboard -> Authentication -> Users -> Add user.
Use a real-looking email and a strong password, and tick
"Auto Confirm User" so email verification does not block testing.

## 3. Thunder Client steps

Base URL: `http://localhost:8080`

Thunder Client keeps cookies automatically, so login cookies carry
into the next requests. Do the steps in order.

### Step 1: Health

```text
GET /actuator/health
```

Expect `200` and `"status":"UP"`.

### Step 2: Login

```text
POST /api/v1/auth/login
Body JSON: { "email": "you@example.com", "password": "your-password" }
```

Expect `200` with `{ "status": "signed_in" }`.
Check the response Headers: `Set-Cookie` appears twice,
`hf_access` and `hf_refresh`, both `HttpOnly`.
The body must NOT contain any token.

Wrong password test: expect `401` and code `invalid_credentials`.

### Step 3: Create profile

```text
POST /api/v1/me/profile
Body JSON: { "fullName": "Syed Adil Hassan", "headline": "Founder, ARQYON Tech", "location": "Faisalabad, Pakistan" }
```

Expect `201`. Note the `slug`, for example `syed-adil-hassan`.

### Step 4: My profile

```text
GET /api/v1/me
```

Expect `200` with your profile.

### Step 5: Update profile

```text
PATCH /api/v1/me/profile
Body JSON: { "openToWork": "recruiters", "about": "Building HireFlow." }
```

Expect `200` with the changed fields.

### Step 6: Experience

```text
POST /api/v1/me/experiences
Body JSON: { "companyName": "ARQYON Tech", "title": "Founder", "employmentType": "full_time", "startDate": "2026-01-01" }
```

Expect `201`. Then `GET /api/v1/me/experiences` expects `200` with a list.

Bad dates test: `endDate` before `startDate` expects `400`,
code `invalid_dates`.

### Step 7: Education

```text
POST /api/v1/me/educations
Body JSON: { "schoolName": "Government College University Faisalabad", "degree": "BS (Hons) IT", "startYear": 2024 }
```

Expect `201`.

### Step 8: Skills

```text
PUT /api/v1/me/skills
Body JSON: { "skills": ["Java", "Spring Boot", "React", "java"] }
```

Expect `200` with 3 skills. The duplicate `java` is removed.

### Step 9: Public profile

```text
GET /api/v1/public/profiles/syed-adil-hassan
```

Expect `200`. Use your real slug from Step 3.

### Step 10: Refresh and logout

```text
POST /api/v1/auth/refresh
```

Expect `200` and fresh `Set-Cookie` headers.

```text
POST /api/v1/auth/logout
```

Expect `200` with `{ "status": "signed_out" }`.
Then `GET /api/v1/me` must answer `401`.

## 4. If something fails

- Server does not start: read the first error line. Usually a missing
  environment variable or wrong database password.
- `401` on every request after login: check `COOKIE_SECURE=false`
  locally, and that Thunder Client saved the cookies.
- `404` on `/api/v1/me`: profile not created yet. Do Step 3 first.
- Send Hassan Bro the exact status code and response body. Never send
  passwords, tokens, or the service role key.
