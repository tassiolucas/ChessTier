"""Diário de progresso local (SQLite)."""

from __future__ import annotations

import json
import sqlite3
from dataclasses import dataclass, field
from datetime import datetime, timezone
from pathlib import Path
from typing import Any


@dataclass
class PlayerProfile:
    name: str = "Jogador"
    estimated_rating: int = 1200
    engine_elo: int = 1200
    games_played: int = 0
    wins: int = 0
    losses: int = 0
    draws: int = 0
    recurring_mistakes: list[str] = field(default_factory=list)


class ProgressJournal:
    def __init__(self, db_path: str | Path = "data/progress.db") -> None:
        self.db_path = Path(db_path)
        self.db_path.parent.mkdir(parents=True, exist_ok=True)
        self._init_db()

    def _connect(self) -> sqlite3.Connection:
        conn = sqlite3.connect(self.db_path)
        conn.row_factory = sqlite3.Row
        return conn

    def _init_db(self) -> None:
        with self._connect() as conn:
            conn.executescript(
                """
                CREATE TABLE IF NOT EXISTS profile (
                    id INTEGER PRIMARY KEY CHECK (id = 1),
                    name TEXT NOT NULL,
                    estimated_rating INTEGER NOT NULL,
                    engine_elo INTEGER NOT NULL,
                    games_played INTEGER NOT NULL,
                    wins INTEGER NOT NULL,
                    losses INTEGER NOT NULL,
                    draws INTEGER NOT NULL,
                    recurring_mistakes TEXT NOT NULL
                );
                CREATE TABLE IF NOT EXISTS games (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    played_at TEXT NOT NULL,
                    result TEXT NOT NULL,
                    pgn TEXT NOT NULL,
                    user_color TEXT NOT NULL,
                    engine_elo INTEGER NOT NULL,
                    analysis_json TEXT
                );
                CREATE TABLE IF NOT EXISTS coach_notes (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    created_at TEXT NOT NULL,
                    kind TEXT NOT NULL,
                    content TEXT NOT NULL
                );
                """
            )
            row = conn.execute("SELECT 1 FROM profile WHERE id = 1").fetchone()
            if not row:
                conn.execute(
                    """
                    INSERT INTO profile (id, name, estimated_rating, engine_elo,
                        games_played, wins, losses, draws, recurring_mistakes)
                    VALUES (1, 'Jogador', 1200, 1200, 0, 0, 0, 0, '[]')
                    """
                )

    def get_profile(self) -> PlayerProfile:
        with self._connect() as conn:
            row = conn.execute("SELECT * FROM profile WHERE id = 1").fetchone()
        assert row is not None
        return PlayerProfile(
            name=row["name"],
            estimated_rating=row["estimated_rating"],
            engine_elo=row["engine_elo"],
            games_played=row["games_played"],
            wins=row["wins"],
            losses=row["losses"],
            draws=row["draws"],
            recurring_mistakes=json.loads(row["recurring_mistakes"]),
        )

    def record_game(
        self,
        result: str,
        pgn: str,
        user_color: str,
        engine_elo: int,
        analysis: dict[str, Any] | None = None,
    ) -> int:
        profile = self.get_profile()
        w, l, d = profile.wins, profile.losses, profile.draws
        if result == "1-0":
            w += 1 if user_color == "white" else 0
            l += 1 if user_color == "black" else 0
        elif result == "0-1":
            l += 1 if user_color == "white" else 0
            w += 1 if user_color == "black" else 0
        else:
            d += 1

        new_rating = self._update_estimated_rating(profile.estimated_rating, result, user_color)
        new_engine_elo = self._suggest_engine_elo(new_rating, profile.engine_elo)

        mistakes = list(profile.recurring_mistakes)
        if analysis and analysis.get("recurring_themes"):
            for theme in analysis["recurring_themes"]:
                if theme not in mistakes:
                    mistakes.append(theme)
            mistakes = mistakes[-10:]

        now = datetime.now(timezone.utc).isoformat()
        with self._connect() as conn:
            cur = conn.execute(
                """
                INSERT INTO games (played_at, result, pgn, user_color, engine_elo, analysis_json)
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                (
                    now,
                    result,
                    pgn,
                    user_color,
                    engine_elo,
                    json.dumps(analysis or {}, ensure_ascii=False),
                ),
            )
            game_id = int(cur.lastrowid)
            conn.execute(
                """
                UPDATE profile SET
                    estimated_rating = ?,
                    engine_elo = ?,
                    games_played = games_played + 1,
                    wins = ?, losses = ?, draws = ?,
                    recurring_mistakes = ?
                WHERE id = 1
                """,
                (new_rating, new_engine_elo, w, l, d, json.dumps(mistakes, ensure_ascii=False)),
            )
        return game_id

    def add_coach_note(self, kind: str, content: str) -> None:
        now = datetime.now(timezone.utc).isoformat()
        with self._connect() as conn:
            conn.execute(
                "INSERT INTO coach_notes (created_at, kind, content) VALUES (?, ?, ?)",
                (now, kind, content),
            )

    def recent_games(self, limit: int = 10) -> list[dict[str, Any]]:
        with self._connect() as conn:
            rows = conn.execute(
                "SELECT * FROM games ORDER BY id DESC LIMIT ?", (limit,)
            ).fetchall()
        return [dict(r) for r in rows]

    def recent_notes(self, limit: int = 10) -> list[dict[str, Any]]:
        with self._connect() as conn:
            rows = conn.execute(
                "SELECT * FROM coach_notes ORDER BY id DESC LIMIT ?", (limit,)
            ).fetchall()
        return [dict(r) for r in rows]

    @staticmethod
    def _update_estimated_rating(current: int, result: str, user_color: str) -> int:
        score = 0.5
        if result == "1-0":
            score = 1.0 if user_color == "white" else 0.0
        elif result == "0-1":
            score = 0.0 if user_color == "white" else 1.0
        delta = int((score - 0.5) * 32)
        return max(800, min(2400, current + delta))

    @staticmethod
    def _suggest_engine_elo(estimated: int, current_engine: int) -> int:
        target = estimated
        if estimated > current_engine + 80:
            return min(current_engine + 50, estimated)
        if estimated < current_engine - 120:
            return max(current_engine - 50, 800)
        return current_engine
