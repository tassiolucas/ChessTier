"""Coach LLM com interface plugável (OpenAI-compatible por padrão)."""

from __future__ import annotations

import json
import os
from abc import ABC, abstractmethod
from dataclasses import dataclass
from typing import Any

import httpx


@dataclass
class CoachRequest:
    kind: str
    context: dict[str, Any]


class CoachProvider(ABC):
    @abstractmethod
    async def complete(self, system: str, user: str) -> str: ...


class MockCoachProvider(CoachProvider):
    async def complete(self, system: str, user: str) -> str:
        return (
            "**Coach (modo simulado)**\n\n"
            "Configure `COACH_API_KEY` e `COACH_API_BASE` para análises reais.\n\n"
            f"Tema solicitado: {user[:200]}..."
        )


class OpenAICompatibleCoach(CoachProvider):
    def __init__(
        self,
        api_key: str,
        base_url: str = "https://api.openai.com/v1",
        model: str | None = None,
    ) -> None:
        self.api_key = api_key
        self.base_url = base_url.rstrip("/")
        self.model = model or os.environ.get("COACH_MODEL", "gpt-4o-mini")

    async def complete(self, system: str, user: str) -> str:
        payload = {
            "model": self.model,
            "messages": [
                {"role": "system", "content": system},
                {"role": "user", "content": user},
            ],
            "temperature": 0.4,
        }
        headers = {
            "Authorization": f"Bearer {self.api_key}",
            "Content-Type": "application/json",
        }
        async with httpx.AsyncClient(timeout=120.0) as client:
            resp = await client.post(
                f"{self.base_url}/chat/completions",
                headers=headers,
                json=payload,
            )
            resp.raise_for_status()
            data = resp.json()
            return data["choices"][0]["message"]["content"]


def build_coach_provider() -> CoachProvider:
    key = os.environ.get("COACH_API_KEY", "").strip()
    if not key:
        return MockCoachProvider()
    base = os.environ.get("COACH_API_BASE", "https://api.openai.com/v1")
    return OpenAICompatibleCoach(api_key=key, base_url=base)


SYSTEM_PROMPT = """Você é o treinador de xadrez do ChessTier.
Responda sempre em português do Brasil, de forma clara e encorajadora.
Use notação algébrica quando citar lances. Foque em padrões repetidos e planos práticos."""


class CoachService:
    def __init__(self, provider: CoachProvider | None = None) -> None:
        self.provider = provider or build_coach_provider()

    async def post_game_review(self, pgn: str, analysis: dict[str, Any], profile: dict[str, Any]) -> str:
        user = (
            f"Revisão pós-partida.\n\nPGN:\n{pgn}\n\n"
            f"Análise Stockfish (resumo): {json.dumps(analysis, ensure_ascii=False)}\n\n"
            f"Perfil: {json.dumps(profile, ensure_ascii=False)}\n\n"
            "Liste: erros críticos, padrões a revisar, e 3 exercícios curtos."
        )
        return await self.provider.complete(SYSTEM_PROMPT, user)

    async def lesson(self, topic: str, phase: str, profile: dict[str, Any]) -> str:
        user = (
            f"Aula de {phase}: {topic}.\n"
            f"Nível estimado: {profile.get('estimated_rating', 1200)}.\n"
            f"Erros recorrentes: {profile.get('recurring_mistakes', [])}.\n"
            "Inclua exemplo de partida modelo (fragmento) e checklist de estudo."
        )
        return await self.provider.complete(SYSTEM_PROMPT, user)

    async def progress_summary(self, profile: dict[str, Any], recent_games: list[dict[str, Any]]) -> str:
        user = (
            f"Resumo de progresso para o diário.\nPerfil: {json.dumps(profile, ensure_ascii=False)}\n"
            f"Últimas partidas: {json.dumps(recent_games[:5], ensure_ascii=False)}\n"
            "Sugira próximo foco de estudo e se deve subir a força do motor."
        )
        return await self.provider.complete(SYSTEM_PROMPT, user)

    async def extract_analysis_themes(self, review_text: str) -> list[str]:
        """Heurística simples quando LLM real não está disponível."""
        themes: list[str] = []
        lowered = review_text.lower()
        for keyword, label in [
            ("abertura", "Abertura"),
            ("final", "Finais"),
            ("tempo", "Perda de tempo"),
            ("tática", "Tática"),
            ("peão", "Estrutura de peões"),
        ]:
            if keyword in lowered:
                themes.append(label)
        return themes or ["Revisão geral"]
