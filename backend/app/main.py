"""SecureOffice AI — FastAPI entrypoint (PHASE 1)."""

from contextlib import asynccontextmanager

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

from app.api.v1.router import api_router
from app.core.config import get_settings
from app.core.exceptions import register_exception_handlers
from app.core.logging import get_logger, setup_logging
from app.db.seed import seed_data
from app.db.session import AsyncSessionLocal, init_db
from app.schemas import HealthResponse
from app.services.llm import get_llm_provider

settings = get_settings()
setup_logging(settings.app_env)
logger = get_logger(__name__)


@asynccontextmanager
async def lifespan(_: FastAPI):
    logger.info("starting", app=settings.app_name, env=settings.app_env)
    await init_db()
    async with AsyncSessionLocal() as session:
        await seed_data(session)
        await session.commit()
    yield
    logger.info("shutdown")


app = FastAPI(
    title=settings.app_name,
    version="0.1.0",
    description="Secure internal AI office platform — PHASE 1 MVP",
    lifespan=lifespan,
)

# Development: allow LAN phone browsers. Production: use explicit CORS list.
_cors_origins = (
    ["*"] if settings.app_env == "development" else settings.cors_origins
)
app.add_middleware(
    CORSMiddleware,
    allow_origins=_cors_origins,
    allow_credentials=_cors_origins != ["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)

register_exception_handlers(app)
app.include_router(api_router)


@app.get("/health", response_model=HealthResponse)
async def health():
    llm = get_llm_provider()
    reachable = await llm.health()
    return HealthResponse(
        status="ok",
        app=settings.app_name,
        phase="PHASE_1",
        llm_provider=settings.llm_provider,
        llm_reachable=reachable,
    )


@app.get("/")
async def root():
    return {
        "name": settings.app_name,
        "phase": 1,
        "docs": "/docs",
        "health": "/health",
    }
