# Reference Project Inspection Report

**Date:** 2026-12-03
**Reference repository inspected:** [`Shubham13112004/HydroRainGuard`](https://github.com/Shubham13112004/HydroRainGuard)
**Inspection method:** full source review of a read-only clone (the reference repository was **not** modified).

> Note: the workspace repository `Shubham13112004/Hydro-Rain-Water-Harvesting` contained only a
> title README (no code). The account's `HydroRainGuard` repository is the real existing project
> ("HYDRO RAIN GUARD — Intelligent Rainwater Harvesting & Artificial Groundwater Recharge
> Assessment System", ICICIS 2026 paper project) and was used as the reference.

---

## 1. What the existing project is

A decision-support tool for rooftop rainwater harvesting and artificial groundwater recharge:

| Layer | Technology | Notes |
|---|---|---|
| Backend | Python 3.10+, FastAPI, Pydantic v2, SQLAlchemy (async) | Single service, ~3,500 lines |
| Database | SQLite locally / Postgres (Neon) in production | One flat `assessments` table + full JSON blob |
| Frontend | Next.js 14 (App Router), Tailwind, Recharts | 3-step wizard, results dashboard, AR page |
| Rainfall | NOAA PSL CMAP 2.5° global monthly climatology (1991–2020), public domain | Bilinear interpolation, provenance reporting, annual-total override |
| Hydrology | Rational/volumetric method + SCS Curve Number cross-check | Roof-type coefficients, first-flush loss |
| Recommendations | Analytic Hierarchy Process (AHP) over 5 criteria, 5 structure types | Consistency ratio audit trail (CR = 0.015) |
| Economics | Installation cost, blended avoided-water tariff, payback, 10-yr ROI | Honest `None` payback when not viable |
| Reports | ReportLab PDF with HarfBuzz Devanagari shaping | English / Hindi / Marathi |
| Extras | 3D/AR viewer (react-three-fiber), Leaflet map picker, i18n | |
| Tests | 38 pytest tests (grid sampler, runoff, AHP, API, PDF shaping) | |
| Auth | **None** — assessments are public; admin token only gates maintenance endpoints | |

## 2. What is genuinely good and worth reusing

These are **domain assets and validated engineering decisions**, reused as knowledge/data — not blindly copied code:

1. **Rainfall data asset** — `precip_climatology.bin` + `.json` provenance (NOAA PSL CMAP,
   public domain, US Government work). Real global coverage, reproducible builder script.
   → Copied to `ai-service/data/` with the builder script and license/provenance intact.
2. **Runoff coefficient & curve-number tables** per roof type (RCC 0.90/CN98, METAL 0.85/CN97,
   TILE 0.75/CN95, GREEN 0.30/CN75, ASPHALT 0.80/CN96) — sourced from CGWB 2007 / USDA-NRCS TR-55 practice.
3. **Soil infiltration rates** (sandy 25, gravelly 30, loamy 12.5, silty 6.5, clay 2.5 mm/hr).
4. **AHP decision model** — the stated pairwise matrix, geometric-mean weights, λmax/CI/CR
   consistency check, 0–1 utility normalisation, hard physical filters before scoring.
5. **Structure catalogue** — 5 structure types with minimum space/yield constraints, rainfall /
   infiltration / groundwater-depth suitability bands, dimensions and installation notes.
6. **Economic model rationale** — blended avoided-cost tariff (municipal ~₹15/kL vs tanker
   ₹100–400/kL), conservative recharge valuation factor, maintenance as % of capital,
   `null` payback instead of a fake sentinel.
7. **Provenance discipline** — every rainfall number carries source, period, grid cell,
   resolution and whether a local override was applied; estimates are labelled as estimates.
8. **First-flush loss model** (2 mm discarded per rain event) and monthly loss allocation
   proportional to monthly runoff (keeps monthly and annual series consistent).

## 3. What must be redesigned (and why)

| Existing weakness | Redesign in HYDRO RAIN GUARD AI |
|---|---|
| No users/auth; anyone can read all assessments | Spring Security, BCrypt, USER/ADMIN roles, per-user ownership enforced in service layer |
| Single flat table + JSON blob; no relational integrity | Normalised MySQL schema, foreign keys, indexes, Flyway migrations |
| All logic in Python; no authoritative calculation boundary | **Java owns all deterministic calculations** (tested with JUnit); Python never recomputes them |
| No demand analysis, storage/filtration losses, scenarios | Full demand engine, first-flush + filtration + storage-limit losses, monthly availability, scenario comparison |
| No AI of any kind | LLM provider abstraction (Gemini/OpenAI), RAG (LangChain + ChromaDB), LangGraph agent with real tools |
| No evaluation | 40+ question evaluation dataset, Recall@K / faithfulness / citation metrics, measured latency/tokens/cost |
| Next.js SPA (separate deploy, CORS, build-time env baked in) | Thymeleaf + Bootstrap 5 + Chart.js server-rendered UI inside Spring Boot — one deployable, no CORS |
| SQLite ephemeral on serverless | MySQL + Flyway; Docker Compose for local; Render + managed MySQL for production |
| AR/3D, i18n, Devanagari PDF shaping | **Out of scope** for the new project (documented as future work) — keeps the codebase focused and honest |

## 4. What is deliberately NOT carried over

- AR/WebXR viewer, 3D scene, Leaflet/CARTO map picker (external tile keys, heavy JS).
- Hindi/Marathi i18n and HarfBuzz PDF shaping (large complexity, orthogonal to the AI goal).
- OpenWeatherMap "live weather" decoration (it never provided rainfall; the grid is the source).
- The `full_response_json` blob pattern (replaced by normalised result tables).

## 5. Verification of reference claims

The reference README's claims were checked against code: the CMAP sampler, both runoff methods,
the AHP consistency check, the cost model and the 38 tests all exist and match the documentation.
The reference project is honest about its limits (2.5° resolution, SCS-CN monthly approximation,
estimate labelling). The new project keeps that standard.
