-- =====================================================================
-- HYDRO RAIN GUARD AI — initial schema (MySQL 8)
-- Every table uses InnoDB, utf8mb4, foreign keys and purposeful indexes.
-- =====================================================================

CREATE TABLE users (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    email           VARCHAR(255) NOT NULL,
    password_hash   VARCHAR(100) NOT NULL,
    full_name       VARCHAR(150) NOT NULL,
    role            VARCHAR(20)  NOT NULL DEFAULT 'USER',
    enabled         BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT ck_users_role CHECK (role IN ('USER', 'ADMIN'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- Assessments: the user's site inputs (Module 2)
-- ---------------------------------------------------------------------
CREATE TABLE assessments (
    id                          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id                     BIGINT       NOT NULL,
    name                        VARCHAR(200) NOT NULL,
    location                    VARCHAR(300) NOT NULL,
    city                        VARCHAR(120) NOT NULL,
    state                       VARCHAR(120) NOT NULL,
    postal_code                 VARCHAR(20)  NOT NULL,
    latitude                    DECIMAL(9,6) NULL,
    longitude                   DECIMAL(9,6) NULL,
    rooftop_area_m2             DECIMAL(10,2) NOT NULL,
    roof_type                   VARCHAR(20)  NOT NULL,
    annual_rainfall_mm          DECIMAL(8,2) NOT NULL,
    runoff_coefficient          DECIMAL(4,3) NOT NULL,
    monthly_rainfall_json       JSON         NULL COMMENT '12 monthly totals (mm), same order Jan..Dec',
    rainfall_source             VARCHAR(200) NOT NULL DEFAULT 'MANUAL',
    rainfall_period             VARCHAR(120) NULL,
    rainfall_units              VARCHAR(20)  NOT NULL DEFAULT 'mm/year',
    rainfall_retrieved_at       TIMESTAMP    NULL,
    rainfall_is_local_override  BOOLEAN      NOT NULL DEFAULT FALSE,
    household_members           INT          NOT NULL,
    daily_water_requirement_lpd DECIMAL(8,2) NOT NULL COMMENT 'litres per person per day',
    available_land_area_m2      DECIMAL(10,2) NOT NULL,
    soil_type                   VARCHAR(20)  NOT NULL,
    infiltration_rate_mm_hr     DECIMAL(6,2) NULL COMMENT 'measured or soil-table default',
    groundwater_depth_m         DECIMAL(6,2) NULL,
    existing_storage_capacity_l DECIMAL(12,2) NOT NULL DEFAULT 0,
    water_tariff_per_kl         DECIMAL(8,2) NULL COMMENT 'blended avoided cost, INR per 1000 L',
    status                      VARCHAR(20)  NOT NULL DEFAULT 'COMPLETED',
    created_at                  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_assessments_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_assessments_roof CHECK (roof_type IN ('RCC','METAL','TILE','GREEN','ASPHALT')),
    CONSTRAINT ck_assessments_soil CHECK (soil_type IN ('SANDY','GRAVELLY','LOAMY','SILTY','CLAY')),
    CONSTRAINT ck_assessments_status CHECK (status IN ('DRAFT','COMPLETED','ARCHIVED')),
    INDEX idx_assessments_user_created (user_id, created_at DESC),
    INDEX idx_assessments_city (city)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- Deterministic calculation outputs (Module 3) — Java is the only writer
-- ---------------------------------------------------------------------
CREATE TABLE assessment_results (
    id                        BIGINT AUTO_INCREMENT PRIMARY KEY,
    assessment_id             BIGINT        NOT NULL,
    theoretical_runoff_l      DECIMAL(14,2) NOT NULL,
    first_flush_loss_l        DECIMAL(14,2) NOT NULL,
    filtration_loss_l         DECIMAL(14,2) NOT NULL,
    collectible_water_l       DECIMAL(14,2) NOT NULL,
    storage_limited_water_l   DECIMAL(14,2) NOT NULL,
    annual_demand_l           DECIMAL(14,2) NOT NULL,
    monthly_demand_l          DECIMAL(14,2) NOT NULL,
    monthly_availability_json JSON          NOT NULL COMMENT '12 values, litres usable per month',
    storage_requirement_l     DECIMAL(14,2) NOT NULL,
    demand_coverage_pct       DECIMAL(6,2)  NOT NULL,
    surplus_water_l           DECIMAL(14,2) NOT NULL,
    recharge_potential_l      DECIMAL(14,2) NOT NULL,
    peak_runoff_rate_m3_hr    DECIMAL(10,4) NOT NULL,
    curve_number              DECIMAL(5,2)  NOT NULL,
    scs_cn_crosscheck_l       DECIMAL(14,2) NOT NULL,
    calculation_version       VARCHAR(20)   NOT NULL,
    assumptions_json          JSON          NOT NULL,
    created_at                TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_results_assessment FOREIGN KEY (assessment_id) REFERENCES assessments (id) ON DELETE CASCADE,
    CONSTRAINT uk_results_assessment UNIQUE (assessment_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- Rule-based recharge recommendations (Module 5), AHP-ranked
-- ---------------------------------------------------------------------
CREATE TABLE recharge_recommendations (
    id                            BIGINT AUTO_INCREMENT PRIMARY KEY,
    assessment_id                 BIGINT        NOT NULL,
    structure_type                VARCHAR(60)   NOT NULL,
    suitability_score             DECIMAL(5,2)  NOT NULL,
    rank_position                 INT           NOT NULL,
    estimated_installation_cost_inr DECIMAL(12,2) NOT NULL,
    estimated_annual_maintenance_inr DECIMAL(12,2) NOT NULL,
    dimensions_json               JSON          NOT NULL,
    criteria_json                 JSON          NOT NULL COMMENT 'per-criterion AHP breakdown',
    reasons_json                  JSON          NOT NULL,
    assumptions_json              JSON          NOT NULL,
    warnings_json                 JSON          NOT NULL,
    created_at                    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_reco_assessment FOREIGN KEY (assessment_id) REFERENCES assessments (id) ON DELETE CASCADE,
    INDEX idx_reco_assessment_rank (assessment_id, rank_position)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- Economic analysis (Module 6)
-- ---------------------------------------------------------------------
CREATE TABLE cost_analyses (
    id                        BIGINT AUTO_INCREMENT PRIMARY KEY,
    assessment_id             BIGINT        NOT NULL,
    total_installation_cost_inr DECIMAL(12,2) NOT NULL,
    component_breakdown_json  JSON          NOT NULL,
    annual_maintenance_inr    DECIMAL(12,2) NOT NULL,
    annual_water_savings_l    DECIMAL(14,2) NOT NULL,
    annual_savings_inr        DECIMAL(12,2) NOT NULL,
    annual_recharge_value_inr DECIMAL(12,2) NOT NULL,
    net_annual_savings_inr    DECIMAL(12,2) NOT NULL,
    payback_years               DECIMAL(6,2)  NULL COMMENT 'NULL = never pays back at modelled tariff',
    roi_pct                     DECIMAL(8,2)  NOT NULL,
    economically_viable         BOOLEAN       NOT NULL,
    water_tariff_per_kl         DECIMAL(8,2)  NOT NULL,
    scenarios_json              JSON          NOT NULL,
    assumptions_json            JSON          NOT NULL,
    created_at                  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cost_assessment FOREIGN KEY (assessment_id) REFERENCES assessments (id) ON DELETE CASCADE,
    CONSTRAINT uk_cost_assessment UNIQUE (assessment_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- Generated PDF reports (Module 7)
-- ---------------------------------------------------------------------
CREATE TABLE reports (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    assessment_id   BIGINT       NOT NULL,
    file_path       VARCHAR(500) NOT NULL,
    file_size_bytes BIGINT       NOT NULL,
    ai_summary      TEXT         NULL,
    prompt_version  VARCHAR(20)  NULL,
    generated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_reports_assessment FOREIGN KEY (assessment_id) REFERENCES assessments (id) ON DELETE CASCADE,
    INDEX idx_reports_assessment (assessment_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- Historical rainfall datasets (Module 4) — CSV ingestion via Python
-- ---------------------------------------------------------------------
CREATE TABLE rainfall_datasets (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    name          VARCHAR(200) NOT NULL,
    source        VARCHAR(300) NOT NULL,
    period_start  VARCHAR(20)  NULL,
    period_end    VARCHAR(20)  NULL,
    units         VARCHAR(20)  NOT NULL DEFAULT 'mm',
    region        VARCHAR(200) NULL,
    description   TEXT         NULL,
    visibility    VARCHAR(20)  NOT NULL DEFAULT 'PRIVATE',
    uploaded_by   BIGINT       NOT NULL,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rainfall_user FOREIGN KEY (uploaded_by) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_rainfall_visibility CHECK (visibility IN ('PRIVATE','PUBLIC')),
    INDEX idx_rainfall_user (uploaded_by)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE rainfall_records (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    dataset_id   BIGINT       NOT NULL,
    record_year  INT          NOT NULL,
    record_month INT          NOT NULL,
    rainfall_mm  DECIMAL(8,2) NOT NULL,
    CONSTRAINT fk_records_dataset FOREIGN KEY (dataset_id) REFERENCES rainfall_datasets (id) ON DELETE CASCADE,
    CONSTRAINT uk_records UNIQUE (dataset_id, record_year, record_month),
    CONSTRAINT ck_records_month CHECK (record_month BETWEEN 1 AND 12),
    INDEX idx_records_dataset_year (dataset_id, record_year)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- AI conversations & messages (Module 8)
-- ---------------------------------------------------------------------
CREATE TABLE ai_conversations (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id       BIGINT       NOT NULL,
    assessment_id BIGINT       NULL,
    title         VARCHAR(200) NOT NULL,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_conv_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_conv_assessment FOREIGN KEY (assessment_id) REFERENCES assessments (id) ON DELETE SET NULL,
    INDEX idx_conv_user (user_id, updated_at DESC)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE ai_messages (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    conversation_id BIGINT      NOT NULL,
    role            VARCHAR(20) NOT NULL,
    content         MEDIUMTEXT  NOT NULL,
    citations_json  JSON        NULL,
    provider        VARCHAR(30) NULL,
    model           VARCHAR(80) NULL,
    prompt_version  VARCHAR(20) NULL,
    tokens_in       INT         NULL,
    tokens_out      INT         NULL,
    cost_usd        DECIMAL(10,6) NULL,
    latency_ms      INT         NULL,
    created_at      TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_msg_conv FOREIGN KEY (conversation_id) REFERENCES ai_conversations (id) ON DELETE CASCADE,
    CONSTRAINT ck_msg_role CHECK (role IN ('USER','ASSISTANT','SYSTEM')),
    INDEX idx_msg_conv (conversation_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- AI usage monitoring (Module 14) — every provider call is logged
-- ---------------------------------------------------------------------
CREATE TABLE ai_usage_logs (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT        NULL,
    provider    VARCHAR(30)   NOT NULL,
    model       VARCHAR(80)   NOT NULL,
    purpose     VARCHAR(40)   NOT NULL COMMENT 'CHAT, RAG_ANSWER, AGENT, REPORT_SUMMARY, EMBEDDING, EVALUATION',
    tokens_in   INT           NOT NULL DEFAULT 0,
    tokens_out  INT           NOT NULL DEFAULT 0,
    cost_usd    DECIMAL(10,6) NOT NULL DEFAULT 0,
    latency_ms  INT           NOT NULL DEFAULT 0,
    success     BOOLEAN       NOT NULL DEFAULT TRUE,
    error_code  VARCHAR(60)   NULL,
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_usage_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE SET NULL,
    INDEX idx_usage_created (created_at),
    INDEX idx_usage_user (user_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- RAG knowledge base (Module 10) — metadata here, vectors in ChromaDB
-- ---------------------------------------------------------------------
CREATE TABLE knowledge_documents (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id    BIGINT       NULL COMMENT 'NULL = public/system document',
    title       VARCHAR(300) NOT NULL,
    source_url  VARCHAR(500) NULL,
    license     VARCHAR(200) NULL,
    visibility  VARCHAR(20)  NOT NULL DEFAULT 'PRIVATE',
    file_hash   CHAR(64)     NOT NULL COMMENT 'SHA-256 of content, deduplication',
    file_path   VARCHAR(500) NOT NULL,
    mime_type   VARCHAR(100) NOT NULL,
    status      VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    chunk_count INT          NOT NULL DEFAULT 0,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_doc_owner FOREIGN KEY (owner_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uk_doc_hash UNIQUE (file_hash),
    CONSTRAINT ck_doc_visibility CHECK (visibility IN ('PRIVATE','PUBLIC')),
    CONSTRAINT ck_doc_status CHECK (status IN ('PENDING','PROCESSING','READY','FAILED')),
    INDEX idx_doc_owner (owner_id),
    INDEX idx_doc_visibility_status (visibility, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE document_chunks (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    document_id   BIGINT       NOT NULL,
    chunk_index   INT          NOT NULL,
    page_ref      VARCHAR(40)  NULL,
    section_ref   VARCHAR(200) NULL,
    content       MEDIUMTEXT   NOT NULL,
    chroma_id     VARCHAR(100) NOT NULL,
    token_estimate INT         NOT NULL DEFAULT 0,
    CONSTRAINT fk_chunk_doc FOREIGN KEY (document_id) REFERENCES knowledge_documents (id) ON DELETE CASCADE,
    CONSTRAINT uk_chunk_doc_index UNIQUE (document_id, chunk_index),
    CONSTRAINT uk_chunk_chroma UNIQUE (chroma_id),
    INDEX idx_chunk_doc (document_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- LangGraph agent runs (Modules 11–12)
-- ---------------------------------------------------------------------
CREATE TABLE agent_runs (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id       BIGINT      NOT NULL,
    assessment_id BIGINT      NULL,
    request_text  TEXT        NOT NULL,
    status        VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    state_json    JSON        NULL,
    steps_json    JSON        NULL,
    result_json   JSON        NULL,
    approved_by   BIGINT      NULL,
    approved_at   TIMESTAMP   NULL,
    created_at    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_agent_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_agent_assessment FOREIGN KEY (assessment_id) REFERENCES assessments (id) ON DELETE SET NULL,
    CONSTRAINT fk_agent_approver FOREIGN KEY (approved_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_agent_status CHECK (status IN ('PENDING','RUNNING','AWAITING_APPROVAL','COMPLETED','FAILED','REJECTED')),
    INDEX idx_agent_user (user_id, created_at DESC)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- AI evaluation (Module 13) — measured results only
-- ---------------------------------------------------------------------
CREATE TABLE evaluation_runs (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    name            VARCHAR(200) NOT NULL,
    prompt_version  VARCHAR(20)  NOT NULL,
    dataset_version VARCHAR(20)  NOT NULL,
    provider        VARCHAR(30)  NULL,
    model           VARCHAR(80)  NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'RUNNING',
    total_questions INT          NOT NULL DEFAULT 0,
    metrics_json    JSON         NULL,
    started_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at    TIMESTAMP    NULL,
    CONSTRAINT ck_eval_status CHECK (status IN ('RUNNING','COMPLETED','FAILED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE evaluation_results (
    id                     BIGINT AUTO_INCREMENT PRIMARY KEY,
    run_id                 BIGINT       NOT NULL,
    question_id            VARCHAR(40)  NOT NULL,
    category               VARCHAR(60)  NOT NULL,
    question               TEXT         NOT NULL,
    expected_answer        TEXT         NULL,
    actual_answer          MEDIUMTEXT   NULL,
    relevant_chunk_ids_json  JSON       NULL,
    retrieved_chunk_ids_json JSON       NULL,
    recall_at_k            DECIMAL(5,4) NULL,
    answer_relevance       DECIMAL(5,4) NULL,
    faithfulness           DECIMAL(5,4) NULL,
    citation_correctness   DECIMAL(5,4) NULL,
    tool_success           BOOLEAN      NULL,
    task_completed         BOOLEAN      NULL,
    refusal_correct        BOOLEAN      NULL,
    latency_ms             INT          NULL,
    tokens_in              INT          NULL,
    tokens_out             INT          NULL,
    cost_usd               DECIMAL(10,6) NULL,
    notes                  TEXT         NULL,
    created_at             TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_evalresult_run FOREIGN KEY (run_id) REFERENCES evaluation_runs (id) ON DELETE CASCADE,
    INDEX idx_evalresult_run (run_id),
    INDEX idx_evalresult_question (question_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
