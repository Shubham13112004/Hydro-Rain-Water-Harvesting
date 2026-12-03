# 💧 HYDRO RAIN GUARD AI

**AI-Powered Smart Rainwater Harvesting & Intelligent Water Management Platform**

A production-oriented platform that helps households, institutions and buildings understand their
rooftop rainwater harvesting potential: deterministic hydrology and economics in **Java Spring Boot**,
rainfall analytics, Generative AI, RAG and an agentic planning workflow in **Python FastAPI**.

> **Engineering rule:** the LLM never invents numbers. Every litre, rupee and suitability score is
> computed by unit-tested Java code. The AI layer explains, retrieves and orchestrates — it calls
> back into Spring Boot for authoritative data.

---

## 🚧 Implementation status (honest, updated each phase)

| Phase | Scope | Status |
|---|---|---|
| 1 | Reference inspection, architecture, project scaffold, MySQL schema + Flyway, DevOps skeleton | ✅ **Complete** |
| 2 | Spring Boot auth, assessments, deterministic calculation engine, JUnit tests | 🔄 **In progress** — calculation engine done (57 tests green); auth + persistence + UI next |
| 3 | FastAPI rainfall analytics (Pandas/NumPy, CMAP grid, CSV ingestion) | 🔜 Planned |
| 4 | LLM provider abstraction (Gemini/OpenAI), prompt framework, AI chat | 🔜 Planned |
| 5 | RAG: LangChain + ChromaDB, ingestion, citations | 🔜 Planned |
| 6 | LangGraph planning agent with real Spring Boot tools | 🔜 Planned |
| 7 | Evaluation framework, security hardening, monitoring | 🔜 Planned |
| 8 | Full UI polish, documentation, GitHub repo, Render deployment | 🔜 Planned |

Nothing is claimed as implemented until it is built **and** verified (tests/CI). See
[docs/INSPECTION_REPORT.md](docs/INSPECTION_REPORT.md) for the reference-project analysis.

## 🏗️ Architecture

```
Browser ──> Spring Boot (Thymeleaf UI, Security, calculations, PDF, MySQL)
                 │  internal REST (X-Internal-Key + X-User-Id)
                 ▼
            FastAPI (rainfall analytics, LLM gateway, RAG, LangGraph agent, evaluation)
                 │                         │
            ChromaDB (persistent)     Gemini / OpenAI
```

Full diagrams and decisions: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## 📁 Repository layout

```
backend-java/    Spring Boot 3.5 (Java 17, Maven) — system of record
ai-service/      FastAPI (Python 3.11) — AI layer
docs/            Architecture, schema, API, AI/RAG/agent, evaluation, deployment, interview prep
docker-compose.yml   MySQL + both services, one command
render.yaml          Render blueprint (2 web services + persistent Chroma disk)
.github/workflows/   CI: Java build+tests on real MySQL, Python tests
```

## 🚀 Quick start (local)

### Option A — Docker Compose (full stack)
```bash
cp .env.example .env          # then edit secrets
docker compose up --build
# UI:  http://localhost:8080   AI service: http://localhost:8000/docs
```

### Option B — services individually
```bash
# 1. MySQL (or use Docker just for the DB)
docker run -d --name hydro-mysql -e MYSQL_DATABASE=hydro_rain_guard \
  -e MYSQL_USER=hydro -e MYSQL_PASSWORD=change-me-local-only \
  -e MYSQL_ROOT_PASSWORD=root-local-only -p 3306:3306 mysql:8.0

# 2. Java backend
cd backend-java && mvn spring-boot:run

# 3. Python AI service
cd ai-service && python -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt
uvicorn app.main:app --reload --port 8000
```

### Zero-dependency preview (no MySQL, no Docker)
```bash
cd backend-java && mvn spring-boot:run -Dspring-boot.run.profiles=demo
```
Uses an in-memory H2 database (MySQL mode) — data resets on restart. For preview only.

## 🔑 Configuration

All secrets are environment variables — see [.env.example](.env.example). AI features require a
Gemini **or** OpenAI API key (`LLM_PROVIDER`, `GEMINI_API_KEY` / `OPENAI_API_KEY`). Without a key the
app still runs: calculations, rainfall analytics and reports work; AI endpoints return an honest
"provider not configured" response. **No API key is ever committed.**

## 🧪 Testing

```bash
cd backend-java && mvn verify        # JUnit 5 + Mockito (CI runs against real MySQL 8)
cd ai-service  && pytest             # Python service tests
```

## 📚 Documentation

- [Architecture](docs/ARCHITECTURE.md) · [Database schema](docs/DATABASE_SCHEMA.md)
- [Calculation formula reference](docs/CALCULATIONS.md)
- [Reference inspection report](docs/INSPECTION_REPORT.md)
- API, AI workflow, RAG, agent design, evaluation, deployment and interview-prep docs are added
  in their respective phases (see status table).

## 🌧️ Rainfall data

The bundled climatology is **NOAA PSL CMAP** (CPC Merged Analysis of Precipitation), long-term
monthly means 1991–2020, 2.5° global grid — a **public-domain US Government product**. Provenance
and the reproducible builder are in `ai-service/data/` and `ai-service/scripts/`. Its coarse
resolution is documented honestly; users can override the annual total with a local station value
while keeping the monthly distribution.

## 📝 License & attribution

Application code: MIT (see LICENSE). Bundled rainfall data: public domain (NOAA PSL CMAP).
Domain formulas follow CGWB (2007) rooftop harvesting practice and USDA-NRCS TR-55; the AHP
decision method follows Saaty (1980). Inspired by the reference project
[HydroRainGuard](https://github.com/Shubham13112004/HydroRainGuard) (ICICIS 2026, Paper ID 195).
