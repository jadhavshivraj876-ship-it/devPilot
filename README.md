# DevPilot

Connect GitHub, index any repository, and chat with it using RAG
(Postgres + pgvector + Google Gemini free tier).

See [README.Docker.md](README.Docker.md) for local Docker setup and
[DEPLOYMENT.md](DEPLOYMENT.md) for free deployment with Vercel, Render, and Neon.

## Quick start

1. Copy `.env.example` to `.env` and fill in `GEMINI_API_KEY`,
   `GITHUB_CLIENT_ID`, and `GITHUB_CLIENT_SECRET`.
2. Run `docker compose up --build -d`.
3. Open http://localhost:3000.
