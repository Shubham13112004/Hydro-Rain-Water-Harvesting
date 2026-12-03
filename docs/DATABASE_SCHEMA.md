# Database Schema

MySQL 8 · InnoDB · utf8mb4 · managed by **Flyway** (`backend-java/src/main/resources/db/migration/mysql/`).

Design rules:
- Normalised relational tables; JSON columns only for genuinely semi-structured payloads
  (monthly series, AHP breakdowns, scenario lists, agent state) — never as a substitute for relations.
- Every child table has a foreign key with an explicit delete behaviour.
- Indexes exist for the actual query patterns (user history, conversation messages, usage over time).
- JPA entities are never exposed through controllers; DTOs only.

## Entity relationship diagram

```mermaid
erDiagram
    users ||--o{ assessments : owns
    users ||--o{ rainfall_datasets : uploads
    users ||--o{ ai_conversations : starts
    users ||--o{ knowledge_documents : owns
    users ||--o{ agent_runs : requests
    users ||--o{ ai_usage_logs : generates

    assessments ||--|| assessment_results : produces
    assessments ||--o{ recharge_recommendations : ranks
    assessments ||--|| cost_analyses : evaluates
    assessments ||--o{ reports : renders
    assessments ||--o{ ai_conversations : "context for"
    assessments ||--o{ agent_runs : "plans for"

    rainfall_datasets ||--o{ rainfall_records : contains
    ai_conversations ||--o{ ai_messages : contains
    knowledge_documents ||--o{ document_chunks : splits
    evaluation_runs ||--o{ evaluation_results : measures
```

## Tables

### Identity
| Table | Purpose | Key columns |
|---|---|---|
| `users` | Accounts, BCrypt hashes, roles | `email` (unique), `role` ∈ USER/ADMIN, `enabled` |

### Assessment domain (Java is the only writer of calculated values)
| Table | Purpose | Notes |
|---|---|---|
| `assessments` | Site inputs from the form | rainfall provenance (`rainfall_source`, `rainfall_period`, `rainfall_units`, `rainfall_retrieved_at`, `rainfall_is_local_override`); `monthly_rainfall_json` keeps the 12-month distribution used for monthly availability |
| `assessment_results` | Deterministic outputs | theoretical runoff → first-flush → filtration → collectible → storage-limited; demand, coverage, storage requirement, recharge potential, SCS-CN cross-check, `calculation_version`, `assumptions_json` |
| `recharge_recommendations` | AHP-ranked structures | score, rank, per-criterion JSON, reasons/assumptions/warnings, dimensions, costs |
| `cost_analyses` | Economics | component breakdown, maintenance, savings, `payback_years` **NULL when never viable**, scenarios, tariff used |
| `reports` | Generated PDFs | file path, size, AI executive summary + prompt version |

### Rainfall analytics
| Table | Purpose |
|---|---|
| `rainfall_datasets` | Uploaded historical CSV datasets with source/period/units/visibility |
| `rainfall_records` | One row per (dataset, year, month); unique constraint prevents duplicates |

### AI layer
| Table | Purpose |
|---|---|
| `ai_conversations` | Per-user chat threads, optionally linked to an assessment |
| `ai_messages` | Roles USER/ASSISTANT/SYSTEM, citations JSON, provider/model/prompt version, tokens, cost, latency |
| `ai_usage_logs` | Every provider call (chat, RAG, agent, summary, embedding, evaluation) for monitoring |
| `knowledge_documents` | RAG documents: owner (NULL = public), SHA-256 dedupe, visibility, processing status |
| `document_chunks` | Chunk metadata mirror of ChromaDB (page/section refs, `chroma_id`); vectors live only in Chroma |
| `agent_runs` | LangGraph runs: state, step log, result, human-approval fields |

### Evaluation
| Table | Purpose |
|---|---|
| `evaluation_runs` | One run = prompt version × dataset version × provider; aggregate metrics JSON |
| `evaluation_results` | Per-question measured metrics: Recall@K, relevance, faithfulness, citation correctness, tool success, refusal correctness, latency, tokens, cost |

## Delete behaviour

- Deleting a user cascades their assessments, conversations, documents, datasets, agent runs.
- Deleting an assessment cascades results/recommendations/costs/reports; conversations and agent
  runs keep existing with `assessment_id = NULL` (history is preserved).
- Deleting a document cascades its chunk metadata; the Chroma vectors are deleted by the RAG
  service in the same operation.

## Migrations

- `V1__initial_schema.sql` — everything above.
- Future changes are additive Flyway versions; never edit an applied migration.
- The `demo` profile uses an H2-compatible variant under `db/migration/h2/` so the zero-dependency
  preview runs the same logical schema.
