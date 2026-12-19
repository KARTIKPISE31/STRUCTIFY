# Structify — Local Run & Hosting Guide

## 1. Run Locally (Localhost)

Structify runs out-of-the-box on localhost with an embedded **H2 database**, local file uploads (`./uploads/`), and built-in fallbacks for AI estimation, AI chat, and password reset links.

```powershell
mvn spring-boot:run
```

Then open: `http://localhost:8080`

### Optional Local Environment Variables
- `GEMINI_API_KEY` — Enables live Gemini 2.5 Flash responses for Cost Estimator & AI Chat (otherwise uses local INR fallback model).
- `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` — Enables real SMTP emails (otherwise reset links are shown on the Forgot Password page in dev mode and logged to console).

---

## 2. Seeded Local Accounts
Created automatically on first boot by `DatabaseSeeder` (passwords are NOT overwritten on subsequent restarts):
- **Admin:** `pskartik31@gmail.com` / `Kartik@2006`
- **Client:** `psvisnu15@gmail.com` / `Visnu@2000`
- **Builders (10 approved firms):** e.g. `apex.constructions@structify.com` / `ApexBuilder#2026`

> Change these passwords immediately after deploying to production (via **Account → Change Password**).

---

## 3. Production Hosting (Render / Railway / Fly.io + Supabase)

1. **Create a PostgreSQL database** (e.g., Supabase) and run [schema.sql](schema.sql) once in the SQL Editor.
2. **(Optional) Create a Supabase Storage bucket** named `structify-uploads` (set to Public) for persistent image & license document uploads.
3. **Rotate secrets**: Make sure any previously committed Gemini API key or database password is regenerated before hosting.
4. **Deploy using `Dockerfile`**:
   - Connect your Git repo to Render, Railway, or Fly.io.
   - It will auto-detect [Dockerfile](Dockerfile) and expose port `8080`.
   - Set environment variables from [.env.example](.env.example).
   - Set health check path to `/health` (returns `{"status":"UP"}`).

---

## 4. Security Notes for Production
- `SPRING_PROFILES_ACTIVE=prod` automatically disables `/h2-console`, hides stack traces, hides dev password reset links, and enables secure cookies + Thymeleaf caching.
- `/db-check` and `/h2-console/**` are restricted to `ROLE_ADMIN`.
- Uploaded files are validated by extension and size (max 5 MB).
