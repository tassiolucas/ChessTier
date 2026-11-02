"""Configuração da aplicação."""

from __future__ import annotations

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=".env", extra="ignore")

    board_mode: str = "mock"
    chessnut_address: str | None = None
    host: str = "127.0.0.1"
    port: int = 8765
    stockfish_path: str = "stockfish"
    data_dir: str = "data"


settings = Settings()
