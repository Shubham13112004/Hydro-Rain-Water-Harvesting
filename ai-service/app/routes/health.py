"""Health and readiness endpoints.

``/health`` is public (used by Render/Docker health checks) and reports
configuration status honestly — it never claims an LLM is connected when
no key is configured.
"""
from __future__ import annotations

from pathlib import Path

from fastapi import APIRouter

from app.config import get_settings

router = APIRouter(tags=["health"])


@router.get("/health")
async def health() -> dict:
    settings = get_settings()
    chroma_dir = Path(settings.chroma_persist_dir)
    grid_file = Path(settings.data_dir) / "precip_climatology.bin"
    return {
        "status": "ok",
        "service": "hydro-rain-guard-ai",
        "environment": settings.environment,
        "llm_provider": settings.llm_provider,
        "llm_configured": settings.llm_configured,
        "rainfall_grid_available": grid_file.is_file(),
        "chroma_persist_dir": str(chroma_dir),
        "chroma_dir_exists": chroma_dir.is_dir(),
    }


@router.get("/health/ready")
async def ready() -> dict:
    """Readiness: the process is up and the rainfall data asset is present."""
    settings = get_settings()
    grid_file = Path(settings.data_dir) / "precip_climatology.bin"
    ready_now = grid_file.is_file()
    return {"ready": ready_now, "rainfall_grid_available": grid_file.is_file()}
