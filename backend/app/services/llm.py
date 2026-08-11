"""LLM Provider abstraction — Ollama first, vLLM later."""

from abc import ABC, abstractmethod
from typing import AsyncIterator, List, Optional

import httpx

from app.core.config import get_settings
from app.core.logging import get_logger

logger = get_logger(__name__)


class LLMProvider(ABC):
    @abstractmethod
    async def chat(
        self,
        messages: List[dict],
        *,
        system: Optional[str] = None,
    ) -> str:
        raise NotImplementedError

    @abstractmethod
    async def stream(
        self,
        messages: List[dict],
        *,
        system: Optional[str] = None,
    ) -> AsyncIterator[str]:
        raise NotImplementedError

    @abstractmethod
    async def embedding(self, text: str) -> List[float]:
        raise NotImplementedError

    @abstractmethod
    async def health(self) -> bool:
        raise NotImplementedError


class OllamaProvider(LLMProvider):
    def __init__(self, base_url: str, model: str):
        self.base_url = base_url.rstrip("/")
        self.model = model

    async def health(self) -> bool:
        try:
            async with httpx.AsyncClient(timeout=3.0) as client:
                resp = await client.get(f"{self.base_url}/api/tags")
                return resp.status_code == 200
        except Exception:
            return False

    async def chat(
        self,
        messages: List[dict],
        *,
        system: Optional[str] = None,
    ) -> str:
        payload_messages = []
        if system:
            payload_messages.append({"role": "system", "content": system})
        payload_messages.extend(messages)

        async with httpx.AsyncClient(timeout=120.0) as client:
            resp = await client.post(
                f"{self.base_url}/api/chat",
                json={
                    "model": self.model,
                    "messages": payload_messages,
                    "stream": False,
                },
            )
            resp.raise_for_status()
            data = resp.json()
            return data.get("message", {}).get("content", "")

    async def stream(
        self,
        messages: List[dict],
        *,
        system: Optional[str] = None,
    ) -> AsyncIterator[str]:
        # Phase 2 will wire full SSE streaming; Phase 1 yields once.
        text = await self.chat(messages, system=system)
        yield text

    async def embedding(self, text: str) -> List[float]:
        # Phase 3 — local embedding model
        raise NotImplementedError("Embeddings arrive in PHASE 3")


class StubLLMProvider(LLMProvider):
    """Fallback when Ollama is offline — keeps Chat UI usable in Phase 1."""

    async def health(self) -> bool:
        return False

    async def chat(
        self,
        messages: List[dict],
        *,
        system: Optional[str] = None,
    ) -> str:
        last = messages[-1]["content"] if messages else ""
        return (
            "[SecureOffice AI — Phase 1]\n\n"
            "Ollama에 연결되지 않아 로컬 LLM 응답을 생성할 수 없습니다.\n"
            "PC에서 `ollama serve` 후 모델(예: `ollama pull qwen2.5:7b`)을 준비하세요.\n\n"
            f"수신한 메시지: {last}"
        )

    async def stream(
        self,
        messages: List[dict],
        *,
        system: Optional[str] = None,
    ) -> AsyncIterator[str]:
        yield await self.chat(messages, system=system)

    async def embedding(self, text: str) -> List[float]:
        raise NotImplementedError("Embeddings arrive in PHASE 3")


def get_llm_provider() -> LLMProvider:
    settings = get_settings()
    if settings.llm_provider.lower() == "ollama":
        return OllamaProvider(settings.ollama_base_url, settings.ollama_model)
    return StubLLMProvider()
