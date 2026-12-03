"""Environment-driven configuration. No secret is ever hardcoded.

All values come from environment variables (or a local ``.env`` file that
is git-ignored). The service starts even when no LLM key is configured;
AI endpoints then return an honest 503 "provider not configured" instead
of fabricating answers.
"""
from __future__ import annotations

from functools import lru_cache
from pathlib import Path

from pydantic_settings import BaseSettings, SettingsConfigDict

BASE_DIR = Path(__file__).resolve().parent.parent


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=str(BASE_DIR / ".env"),
        env_file_encoding="utf-8",
        extra="ignore",
    )

    # --- service identity / security ---------------------------------
    environment: str = "development"
    # Shared secret for Java <-> Python calls. MUST be overridden in prod.
    internal_api_key: str = "dev-internal-key-change-me"
    # Where the authoritative Spring Boot backend lives.
    java_backend_url: str = "http://localhost:8080"

    # --- LLM provider abstraction ------------------------------------
    # "gemini" | "openai" | "none" (none = AI features disabled honestly)
    llm_provider: str = "none"
    gemini_api_key: str = ""
    gemini_model: str = "gemini-2.0-flash"
    openai_api_key: str = ""
    openai_model: str = "gpt-4o-mini"

    # --- embeddings / RAG --------------------------------------------
    # "gemini" | "openai" — follows llm_provider when empty.
    embedding_provider: str = ""
    gemini_embedding_model: str = "text-embedding-004"
    openai_embedding_model: str = "text-embedding-3-small"
    chroma_persist_dir: str = str(BASE_DIR / "data" / "chroma")
    rag_chunk_size: int = 900
    rag_chunk_overlap: int = 150
    rag_top_k: int = 4

    # --- data ---------------------------------------------------------
    data_dir: str = str(BASE_DIR / "data")

    # --- observability -------------------------------------------------
    log_level: str = "INFO"

    @property
    def is_production(self) -> bool:
        return self.environment.lower() in ("production", "prod")

    @property
    def llm_configured(self) -> bool:
        if self.llm_provider == "gemini":
            return bool(self.gemini_api_key)
        if self.llm_provider == "openai":
            return bool(self.openai_api_key)
        return False

    @property
    def effective_embedding_provider(self) -> str:
        return self.embedding_provider or self.llm_provider


@lru_cache
def get_settings() -> Settings:
    return Settings()
