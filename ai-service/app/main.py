"""FastAPI application entry point for the HYDRO RAIN GUARD AI service.

Run locally:
    uvicorn app.main:app --reload --port 8000

The service is intentionally usable without any LLM key: health and
rainfall-analytics endpoints work offline, while AI endpoints report an
honest "provider not configured" error until a key is supplied.
"""
from __future__ import annotations

import logging
import time
from contextlib import asynccontextmanager

from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse

from app.config import get_settings
from app.routes import health

logger = logging.getLogger("hydrorainguard")


@asynccontextmanager
async def lifespan(app: FastAPI):
    settings = get_settings()
    logging.basicConfig(level=settings.log_level.upper())
    logger.info(
        "AI service starting (environment=%s, llm_provider=%s, llm_configured=%s)",
        settings.environment,
        settings.llm_provider,
        settings.llm_configured,
    )
    if settings.is_production and settings.internal_api_key == "dev-internal-key-change-me":
        logger.warning("INTERNAL_API_KEY is still the development default in production!")
    yield
    logger.info("AI service shutting down")


def create_app() -> FastAPI:
    app = FastAPI(
        title="HYDRO RAIN GUARD AI Service",
        description=(
            "Rainfall analytics, LLM gateway, RAG knowledge assistant and "
            "LangGraph planning agent. Authoritative water calculations live "
            "in the Spring Boot backend; this service never recomputes them."
        ),
        version="1.0.0",
        lifespan=lifespan,
    )

    app.include_router(health.router)

    @app.middleware("http")
    async def timing_and_logging(request: Request, call_next):
        start = time.perf_counter()
        response = await call_next(request)
        elapsed_ms = (time.perf_counter() - start) * 1000
        # Never log request bodies or headers: they may contain keys or
        # personal data. Only method, path, status and latency are logged.
        logger.info(
            "%s %s -> %d (%.1f ms)",
            request.method, request.url.path, response.status_code, elapsed_ms,
        )
        response.headers["X-Response-Time-Ms"] = f"{elapsed_ms:.1f}"
        return response

    @app.exception_handler(Exception)
    async def unhandled_exception_handler(request: Request, exc: Exception):
        logger.exception("Unhandled error on %s %s", request.method, request.url.path)
        return JSONResponse(
            status_code=500,
            content={"error": "internal_error", "message": "An unexpected error occurred."},
        )

    @app.get("/", tags=["meta"])
    async def root():
        return {
            "service": "hydro-rain-guard-ai",
            "version": "1.0.0",
            "docs": "/docs",
            "health": "/health",
        }

    return app


app = create_app()
