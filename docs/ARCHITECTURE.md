# HYDRO RAIN GUARD AI — Architecture

## 1. System overview

Two services, one database, one vector store. **Java is the system of record; Python is the AI layer.**

```mermaid
flowchart LR
    subgraph Browser
        UI[Thymeleaf + Bootstrap 5 + Chart.js<br/>server-rendered pages]
    end

    subgraph Spring Boot :8080
        SEC[Spring Security<br/>USER / ADMIN]
        MVC[Spring MVC controllers]
        CALC[Deterministic calculation engine<br/>runoff · demand · recharge · cost · AHP]
        JPA[Spring Data JPA / Hibernate]
        PDF[PDF report service]
        AIG[AiGatewayService<br/>REST client to Python]
    end

    subgraph FastAPI :8000
        RAIN[Rainfall analytics<br/>Pandas / NumPy / CMAP grid]
        LLM[LLM provider abstraction<br/>Gemini / OpenAI]
        RAG[RAG pipeline<br/>LangChain + ChromaDB]
        AGENT[LangGraph planning agent<br/>validated tools]
        EVAL[Evaluation runner]
    end

    DB[(MySQL 8<br/>Flyway migrations)]
    CHROMA[(ChromaDB<br/>persistent disk)]
    PROVIDER[Gemini / OpenAI API]

    UI -->|HTTPS, session cookie| SEC --> MVC
    MVC --> CALC --> JPA --> DB
    MVC --> PDF
    MVC --> AIG -->|X-Internal-Key + X-User-Id| RAIN & LLM & RAG & AGENT & EVAL
    AGENT -->|authoritative numbers only| MVC
    RAG --> CHROMA
    LLM --> PROVIDER
    RAG --> PROVIDER
```

### The one rule that matters

> **The LLM never produces authoritative numbers.** Every litre, rupee and score is computed by
> deterministic, unit-tested Java code. Python tools call back into Spring Boot's internal API to
> fetch those numbers. The LLM only *explains*, *retrieves* and *orchestrates*.

## 2. Why two services (and why this split)

| Concern | Owner | Reason |
|---|---|---|
| Auth, users, ownership | Java | Spring Security is mature; one session boundary |
| All hydrology/economics math | Java | Deterministic, auditable, JUnit-tested; the user's strongest skill area |
| Persistence, migrations | Java + MySQL + Flyway | Relational integrity, reviewable schema evolution |
| PDF reports | Java | Numbers come straight from the calculation engine, no cross-service drift |
| Rainfall analytics | Python | Pandas/NumPy are the right tools for CSV ingestion, cleaning, statistics |
| LLM calls, prompts, tokens/cost | Python | Provider SDKs, LangChain ecosystem, structured JSON output |
| RAG | Python | LangChain + ChromaDB + embeddings |
| Agent orchestration | Python | LangGraph state machines, tool calling, human approval |
| AI evaluation | Python | Dataset-driven metrics next to the AI code |

Java ↔ Python communication is server-to-server REST with a shared internal key
(`X-Internal-Key`) and an end-user context header (`X-User-Id`). Java re-checks ownership on every
internal call, so a compromised or buggy Python tool can never read another user's data.

## 3. Repository layout

```
hydro-rain-guard-ai/
├── backend-java/                 # Spring Boot 3.3.x, Java 17, Maven
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/hydrorainguard/
│       │   ├── config/           # security, OpenAPI, rate limits, clients
│       │   ├── controller/       # MVC pages + REST endpoints
│       │   ├── service/          # business orchestration, ownership checks
│       │   ├── repository/       # Spring Data JPA
│       │   ├── entity/           # JPA entities (never exposed directly)
│       │   ├── dto/              # request/response records + validation
│       │   ├── security/         # UserDetails, ownership guards
│       │   ├── calculation/      # PURE deterministic engines (no Spring, no DB)
│       │   ├── integration/      # AiServiceClient (REST → FastAPI)
│       │   └── exception/        # typed exceptions + @ControllerAdvice
│       ├── main/resources/
│       │   ├── application.yml   # env-driven config, no secrets
│       │   ├── db/migration/mysql/  # Flyway V1__… V2__…
│       │   ├── templates/        # Thymeleaf pages
│       │   └── static/           # CSS, JS (Chart.js wiring)
│       └── test/java/            # JUnit 5 + Mockito + SpringBootTest
├── ai-service/                   # Python 3.11, FastAPI
│   ├── app/
│   │   ├── main.py, config.py
│   │   ├── routes/               # health, rainfall, chat, rag, agent, evaluation
│   │   ├── schemas/              # Pydantic models
│   │   ├── services/             # rainfall analytics, usage tracking
│   │   ├── llm/                  # provider abstraction (base/gemini/openai/factory)
│   │   ├── prompts/              # versioned templates (v1, v2, …)
│   │   ├── rag/                  # ingest, chunk, embed, store, retrieve
│   │   ├── agents/               # LangGraph state, nodes, graph
│   │   ├── tools/                # permission-checked tools → Java internal API
│   │   └── evaluation/           # dataset, metrics, runner
│   ├── data/                     # CMAP climatology (public domain) + provenance
│   ├── scripts/                  # reproducible rainfall grid builder
│   ├── tests/                    # pytest
│   └── requirements.txt          # pinned
├── docs/                         # all documentation
├── docker-compose.yml            # MySQL + Java + Python, one command
├── render.yaml                   # Render blueprint (2 services + disk)
├── .github/workflows/ci.yml      # build + test both services on every push
└── .env.example                  # every variable documented, no secrets
```

## 4. Request flows

### 4.1 Assessment creation (authoritative path)

```mermaid
sequenceDiagram
    participant U as User (browser)
    participant J as Spring Boot
    participant P as FastAPI
    participant D as MySQL

    U->>J: POST /assessments (validated form)
    alt rainfall source = external
        J->>P: GET /internal/rainfall/lookup?lat&lon
        P-->>J: monthly climatology + annual + provenance
    end
    J->>J: CalculationEngine (runoff, demand, recharge, AHP, cost)
    J->>D: persist assessment + results + recommendations + costs
    J-->>U: redirect to results page (charts from stored numbers)
```

### 4.2 AI chat / agent (non-authoritative path)

```mermaid
sequenceDiagram
    participant U as User (browser)
    participant J as Spring Boot
    participant P as FastAPI
    participant L as LLM provider
    participant C as ChromaDB

    U->>J: POST /api/chat (message, conversationId)
    J->>J: authenticate, rate-limit, load owned assessment context
    J->>P: POST /internal/chat (context + history, X-User-Id)
    P->>C: retrieve relevant chunks (when knowledge question)
    P->>L: structured prompt (versioned template)
    L-->>P: JSON answer + usage
    P-->>J: answer + citations + tokens/cost
    J->>D: persist message + usage log
    J-->>U: rendered answer with sources
```

The LangGraph agent follows the same boundary: its `calculate_runoff`, `get_assessment`,
`compare_recharge_options` tools are HTTP calls to Java's internal API — never local re-implementations.

## 5. Security model

- **Browser → Java:** session cookie, CSRF protection, BCrypt passwords, role-based route rules.
- **Java → Python:** `X-Internal-Key` shared secret (env var), never exposed to the browser.
- **Python → Java:** same key + `X-User-Id`; Java authorises every object access against that user.
- **LLM keys:** only in Python's environment; never logged, never sent to the browser.
- **Agent tools:** fixed allow-list, Pydantic-validated arguments, no SQL/shell execution,
  human approval gate for sensitive actions (e.g. deleting documents).
- **Rate limiting:** per-user token bucket on AI endpoints; generic API limits.
- **Documents:** private docs visible only to owner; public/approved docs readable by all;
  Chroma queries always filtered by document visibility.

## 6. Data architecture (summary)

Normalised MySQL schema with foreign keys and indexes; full detail in
[DATABASE_SCHEMA.md](DATABASE_SCHEMA.md). Highlights:

- `users` → `assessments` → `assessment_results`, `recharge_recommendations`, `cost_analyses`, `reports`
- `ai_conversations` → `ai_messages`; `ai_usage_logs` for token/cost monitoring
- `knowledge_documents` → `document_chunks` (metadata mirror; vectors live in ChromaDB)
- `agent_runs` (state + step log + approval status)
- `evaluation_runs` → `evaluation_results` (measured metrics only)

ChromaDB persists to a dedicated directory (`CHROMA_PERSIST_DIR`) mounted on a persistent disk in
production — never ephemeral container storage.

## 7. Configuration & environments

| Profile | Database | Purpose |
|---|---|---|
| default | MySQL via `DB_*` env vars | local dev with Docker Compose |
| `demo` | H2 in MySQL mode (in-memory) | zero-dependency preview; Flyway H2-compatible migrations |
| `prod` | Managed MySQL via `DATABASE_URL`/`DB_*` | Render deployment |

Every secret is an environment variable (`.env.example` documents all of them). Nothing is hardcoded.

## 8. Build & verification strategy

- **Java:** Maven build + JUnit 5 + Mockito; integration tests against a real MySQL 8 service
  container in GitHub Actions CI (the sandbox has no local JDK/Maven/Docker, so CI is the
  authoritative build verification — results are checked via `gh run view`, never assumed).
- **Python:** pinned requirements, pytest run locally and in CI.
- **AI evaluation:** deterministic metrics (Recall@K, citation correctness, tool success) computed
  by scripts; LLM-judged metrics only when a provider key is configured; all reported numbers are
  measured, never invented.

## 9. Deployment topology (Render)

```mermaid
flowchart TB
    subgraph Render
        J[hydro-rain-guard-web<br/>Spring Boot Docker service]
        P[hydro-rain-guard-ai<br/>FastAPI Docker service<br/>+ persistent disk for Chroma]
    end
    M[(Managed MySQL<br/>e.g. Aiven / Clever Cloud)]
    L[Gemini / OpenAI API]
    J --> M
    J <-->|internal key| P
    P --> L
```

Render has no native MySQL; the deployment guide documents compatible managed MySQL options and
the exact environment wiring. Deployment is only declared complete after live URL verification.
