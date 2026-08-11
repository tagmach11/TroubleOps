"""Application settings — secrets must come from environment variables."""

from functools import lru_cache
from typing import List

from pydantic import Field, field_validator
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        case_sensitive=False,
        extra="ignore",
    )

    app_name: str = "SecureOffice AI"
    app_env: str = "development"
    backend_host: str = "0.0.0.0"
    backend_port: int = 8000

    postgres_user: str = "secureoffice"
    postgres_password: str = "change_me_db_password"
    postgres_db: str = "secureoffice"
    postgres_host: str = "localhost"
    postgres_port: int = 5432

    jwt_secret_key: str = Field(
        default="change_me_to_a_long_random_secret_key_at_least_32_chars"
    )
    jwt_algorithm: str = "HS256"
    access_token_expire_minutes: int = 30
    refresh_token_expire_days: int = 7

    backend_cors_origins: str = (
        "http://localhost:5173,http://localhost:3000,http://127.0.0.1:5173"
    )

    ollama_base_url: str = "http://host.docker.internal:11434"
    ollama_model: str = "qwen2.5:7b"
    llm_provider: str = "ollama"

    documents_path: str = "./documents"

    seed_admin_username: str = "admin"
    seed_admin_password: str = "Admin123!"
    seed_admin_email: str = "admin@secureoffice.local"

    @property
    def database_url(self) -> str:
        return (
            f"postgresql+asyncpg://{self.postgres_user}:{self.postgres_password}"
            f"@{self.postgres_host}:{self.postgres_port}/{self.postgres_db}"
        )

    @property
    def database_url_sync(self) -> str:
        return (
            f"postgresql+psycopg2://{self.postgres_user}:{self.postgres_password}"
            f"@{self.postgres_host}:{self.postgres_port}/{self.postgres_db}"
        )

    @property
    def cors_origins(self) -> List[str]:
        return [o.strip() for o in self.backend_cors_origins.split(",") if o.strip()]

    @field_validator("jwt_secret_key")
    @classmethod
    def secret_not_empty(cls, v: str) -> str:
        if not v or len(v) < 16:
            raise ValueError("JWT_SECRET_KEY must be at least 16 characters")
        return v


@lru_cache
def get_settings() -> Settings:
    return Settings()
