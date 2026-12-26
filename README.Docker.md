# Run DevPilot with Docker

DevPilot runs as three containers:

| Container | Image / build | Port on your PC | What it does |
| --- | --- | --- | --- |
| `devpilot-postgres` | `pgvector/pgvector:pg16` (Docker Hub) | `5433` → `5432` | PostgreSQL database with the `pgvector` extension for code embeddings |
| `devpilot-backend` | built from `backend/Dockerfile` | `8080` | Spring Boot API (GitHub OAuth, indexing, RAG chat) |
| `devpilot-client` | built from `client/Dockerfile` | `3000` | Next.js web UI |

You only need **Docker Desktop** installed and running. `docker compose` creates the
containers, network, and database volume for you.

## 1. Create a Gemini key (free)

1. Open [Google AI Studio](https://aistudio.google.com/apikey).
2. Create an API key. The free tier is enough for local use. It has a daily request quota and is not unlimited.
3. Copy `.env.example` to `.env` and set `GEMINI_API_KEY`.

All three values below are required. The backend refuses to start if
`GEMINI_API_KEY`, `GITHUB_CLIENT_ID`, or `GITHUB_CLIENT_SECRET` is empty.

Chat uses `gemini-3.5-flash-lite`. Embeddings use `gemini-embedding-001` at 768 dimensions so they fit a pgvector HNSW index.
Free-tier Gemini rate-limit (429) responses are retried automatically with backoff; indexing and chat show the real error if retries are exhausted. If the backend restarts during indexing, interrupted jobs are marked failed so you can click **Retry indexing**.

## 2. GitHub OAuth

Create an OAuth app at https://github.com/settings/developers.

- Homepage URL: `http://localhost:3000`
- Authorization callback URL: `http://localhost:8080/login/oauth2/code/github`

Put the client id and secret in `.env` (`GITHUB_CLIENT_ID`, `GITHUB_CLIENT_SECRET`).

## 3. Start everything

From the repository root:

```bash
docker compose up --build -d
```

The first build takes several minutes (Maven and npm download dependencies
inside the containers). Later starts are much faster.

- App: http://localhost:3000
- API: http://localhost:8080
- Postgres on the host: `localhost:5433` (user `postgres`, password `postgres`, database `devpilot`)

Useful beginner commands:

```bash
docker compose ps                 # see container status and health
docker compose logs -f backend    # follow backend logs
docker compose logs -f client     # follow frontend logs
docker compose down               # stop containers (keeps indexed data)
docker compose down -v            # stop and DELETE the database volume
```

## Develop locally with only Postgres in Docker

If you want hot reload while editing code, run only the database container:

```bash
docker compose up -d postgres
```

Then start the backend and frontend in separate terminals:

```bash
# terminal 1
cd backend
./mvnw spring-boot:run

# terminal 2
cd client
npm install
npm run dev
```

The backend defaults to `jdbc:postgresql://localhost:5433/devpilot`. The
backend needs `GEMINI_API_KEY`, `GITHUB_CLIENT_ID`, and `GITHUB_CLIENT_SECRET`
set in the environment of the terminal/IDE that launches it.

On Windows PowerShell:

```powershell
$env:GEMINI_API_KEY="your_gemini_key"
$env:GITHUB_CLIENT_ID="your_github_client_id"
$env:GITHUB_CLIENT_SECRET="your_github_client_secret"

cd backend
.\mvnw.cmd spring-boot:run
```

In a second terminal:

```powershell
cd client
npm install
npm run dev
```

> On macOS/Linux, use `./mvnw spring-boot:run` instead of `.\mvnw.cmd`.

## Notes

- The first Postgres start runs `docker/postgres/init-extensions.sql`. If the
  `devpilot_pg_data` volume already exists, that script does not run again.
  Recreate the volume if `vector` is missing: `docker compose down -v`
  (this deletes indexed data).
- Changing embedding dimensions later requires dropping the `vector_store`
  table so Spring AI can recreate it at 768 dimensions.
- `NEXT_PUBLIC_API_BASE_URL` is a browser-facing URL baked into the frontend
  at build time. Keep it `http://localhost:8080` for local Docker. If you
  change it, rebuild the client: `docker compose build client`.
- Your API key is only in `.env` and passed to the backend container; it is
  never sent to the browser.
