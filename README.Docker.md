# Run DevPilot with Docker

Postgres (with pgvector) and the Spring Boot API.

## 1. Create a Gemini key

1. Open [Google AI Studio](https://aistudio.google.com/apikey).
2. Create an API key. The free tier is enough for local use. It has a daily request quota, and it is not unlimited.
3. Copy `.env.example` to `.env` and set `GEMINI_API_KEY`.

Chat uses `gemini-2.5-flash`. Embeddings use `gemini-embedding-001` at 768 dimensions so they fit a pgvector HNSW index.

## 2. GitHub OAuth

Create an OAuth app at https://github.com/settings/developers.

- Homepage URL: `http://localhost:3000`
- Authorization callback URL: `http://localhost:8080/login/oauth2/code/github`

Put the client id and secret in `.env`.

## 3. Start

From the repository root:

```bash
docker compose up --build
```

- API: http://localhost:8080
- Postgres on the host: `localhost:5433` (user `postgres`, password `postgres`, database `devpilot`)

Postgres-only, while you run the API from the IDE:

```bash
docker compose up postgres
```

Then, in `backend`:

```bash
./mvnw spring-boot:run
```

The same `.env` values must be exported for a local run (`GEMINI_API_KEY`, `GITHUB_CLIENT_ID`, `GITHUB_CLIENT_SECRET`). The app defaults to `jdbc:postgresql://localhost:5433/devpilot`.

## Notes

- The first Postgres start runs `docker/postgres/init-extensions.sql`. If the `devpilot_pg_data` volume already exists, that script does not run again. Recreate the volume if `vector` is missing: `docker compose down -v` (this deletes indexed data).
- Changing embedding dimensions later requires dropping the `vector_store` table so Spring AI can recreate it at 768 dimensions.
