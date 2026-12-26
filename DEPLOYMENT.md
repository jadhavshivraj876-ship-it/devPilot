# Free deployment (Vercel + Render + Neon)

DevPilot runs for free with public HTTPS URLs and no custom domain:

| Part | Host | Free URL | Notes |
| --- | --- | --- | --- |
| Web UI | Vercel Hobby | `https://<project>.vercel.app` | Builds the Next.js app from `client/` |
| API | Render Free web service | `https://<service>.onrender.com` | Docker image from `backend/` |
| PostgreSQL + pgvector | Neon Free | internal database URL | Persistent database |

The browser only talks to the Vercel URL. Next.js rewrites `/api/*`, `/oauth2/*`, and
`/login/oauth2/*` to Render, so session cookies stay same-origin and login works without
cross-site cookies.

## 1. Create the Neon database

1. Sign in at https://console.neon.tech and create a project (for example `devpilot`),
   preferably in Singapore (`ap-southeast-1`) to match the Render region.
2. Open **Connection Details** and copy the pooled or direct PostgreSQL connection string.
3. Convert it to JDBC format for Render:
   - `postgresql://USER:PASSWORD@HOST/DB?sslmode=require&channel_binding=require`
   - becomes `jdbc:postgresql://HOST/DB?sslmode=require`
4. In the Neon SQL editor, enable pgvector:

   ```sql
   CREATE EXTENSION IF NOT EXISTS vector;
   ```

Keep the host, database, username, and password for Render.

## 2. Deploy the backend on Render

The repository includes [`render.yaml`](render.yaml). In Render:

1. Sign in at https://dashboard.render.com.
2. Choose **New +** -> **Blueprint**, connect `jadhavshivraj876-ship-it/devPilot`,
   and apply `render.yaml`.
3. Fill in the environment variables:

   | Variable | Value |
   | --- | --- |
   | `DB_URL` | `jdbc:postgresql://<neon-host>/<database>?sslmode=require` |
   | `DB_USERNAME` | Neon username |
   | `DB_PASSWORD` | Neon password |
   | `GEMINI_API_KEY` | Google AI Studio key |
   | `GITHUB_CLIENT_ID` | Production GitHub OAuth App client ID |
   | `GITHUB_CLIENT_SECRET` | Production GitHub OAuth App client secret |
   | `GITHUB_REDIRECT_URI` | `https://<vercel-project>.vercel.app/login/oauth2/code/github` |
   | `FRONTEND_URL` | `https://<vercel-project>.vercel.app` |
   | `CORS_ALLOWED_ORIGINS` | `https://<vercel-project>.vercel.app` |
   | `TOKEN_ENCRYPTOR_PASSWORD` | New random production secret, at least 32 characters |
   | `TOKEN_ENCRYPTOR_SALT` | New random **hex** value, 32 hex characters |

   The following are already set in `render.yaml`:
   `DB_POOL_SIZE=3`, `SESSION_COOKIE_SAME_SITE=lax`, `SESSION_COOKIE_SECURE=true`,
   and memory-safe `JAVA_TOOL_OPTIONS` for the 512 MB free instance.

4. Wait for the deploy and verify:

   ```text
   https://<render-service>.onrender.com/api/health
   ```

   It should return `{"status":"ok",...}`.

Render Free sleeps after 15 minutes without traffic. The first request after sleep can
take roughly 30-60 seconds while the backend starts again.

## 3. Deploy the frontend on Vercel

1. Sign in at https://vercel.com and choose **Add New** -> **Project**.
2. Import `jadhavshivraj876-ship-it/devPilot`.
3. Set **Root Directory** to `client` and leave the framework preset as **Next.js**.
4. Add this environment variable for Production (and Preview if desired):

   | Variable | Value |
   | --- | --- |
   | `BACKEND_URL` | `https://<render-service>.onrender.com` |

   Do **not** set `NEXT_PUBLIC_API_BASE_URL` for Vercel. Leaving it unset makes the browser
   use same-origin `/api` and `/oauth2` requests, which Vercel proxies to Render.

5. Deploy. The frontend URL will be `https://<project>.vercel.app`.

After Vercel gives you the final URL, go back to Render and update `FRONTEND_URL`,
`CORS_ALLOWED_ORIGINS`, and `GITHUB_REDIRECT_URI` with that exact URL (if you used a
placeholder), then let Render redeploy.

## 4. Create the production GitHub OAuth App

Create a separate OAuth App at https://github.com/settings/developers (keeping your local
OAuth App for `localhost`):

- **Application name**: `DevPilot`
- **Homepage URL**: `https://<project>.vercel.app`
- **Authorization callback URL**: `https://<project>.vercel.app/login/oauth2/code/github`

Put its client ID and secret into the Render environment variables and redeploy and
backfill `GITHUB_REDIRECT_URI` if needed.

> Note: an OAuth App has a single callback URL. If you want local login and production
> login at the same time, use two GitHub OAuth Apps with different client IDs/secrets.

## 5. Verify end-to-end

1. Open `https://<project>.vercel.app`.
2. Click **Continue with GitHub** and authorize.
3. Confirm you reach the dashboard and your repositories load.
4. Index a small repository, then open chat and send a message.
5. Confirm `/api/health` works through the Vercel URL:
   `https://<project>.vercel.app/api/health`.

If login redirects to GitHub with `redirect_uri_mismatch`, confirm the GitHub OAuth App
callback URL, `GITHUB_REDIRECT_URI`, and `FRONTEND_URL` all use the exact final Vercel URL
with `https://` and no trailing slash.
