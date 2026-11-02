"""API HTTP e WebSocket para a UI de treino."""

from __future__ import annotations

import asyncio
from contextlib import asynccontextmanager
from pathlib import Path
from typing import Any

from fastapi import FastAPI, HTTPException, WebSocket, WebSocketDisconnect
from fastapi.responses import FileResponse
from fastapi.staticfiles import StaticFiles
from typing import Literal

from pydantic import BaseModel, Field

from chesstier.app.service import TrainingApp
from chesstier.coach.provider import CoachService

STATIC_DIR = Path(__file__).resolve().parent / "static"


class StartGameBody(BaseModel):
    user_color: Literal["white", "black"] = "white"


class SimulateMoveBody(BaseModel):
    uci: str = Field(min_length=4, max_length=5)


class LessonBody(BaseModel):
    topic: str
    phase: str = Field(default="middlegame")


@asynccontextmanager
async def lifespan(app: FastAPI):
    training: TrainingApp = app.state.training
    await training.startup()
    yield
    await training.shutdown()


def create_app(training: TrainingApp | None = None) -> FastAPI:
    app = FastAPI(title="ChessTier", lifespan=lifespan)
    app.state.training = training or TrainingApp()
    app.state.coach = CoachService()

    @app.get("/api/status")
    async def get_status() -> dict[str, Any]:
        return app.state.training.status()

    @app.post("/api/game/start")
    async def start_game(body: StartGameBody) -> dict[str, str]:
        await app.state.training.start_game(user_color=body.user_color)
        return {"ok": "true"}

    @app.post("/api/game/reset")
    async def reset_game() -> dict[str, str]:
        await app.state.training.reset_game()
        return {"ok": "true"}

    @app.post("/api/simulate/move")
    async def simulate_move(body: SimulateMoveBody) -> dict[str, str]:
        try:
            await app.state.training.simulate_move(body.uci)
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
        except RuntimeError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
        return {"ok": "true"}

    @app.get("/api/journal/games")
    async def journal_games() -> list[dict[str, Any]]:
        return app.state.training.journal.recent_games()

    @app.get("/api/journal/notes")
    async def journal_notes() -> list[dict[str, Any]]:
        return app.state.training.journal.recent_notes()

    @app.post("/api/coach/lesson")
    async def coach_lesson(body: LessonBody) -> dict[str, str]:
        profile = app.state.training.journal.get_profile().__dict__
        text = await app.state.coach.lesson(body.topic, body.phase, profile)
        app.state.training.journal.add_coach_note(f"lesson_{body.phase}", text)
        return {"content": text}

    @app.post("/api/coach/progress")
    async def coach_progress() -> dict[str, str]:
        journal = app.state.training.journal
        profile = journal.get_profile().__dict__
        games = journal.recent_games(5)
        text = await app.state.coach.progress_summary(profile, games)
        journal.add_coach_note("progress", text)
        return {"content": text}

    @app.websocket("/ws/events")
    async def ws_events(websocket: WebSocket) -> None:
        await websocket.accept()
        training: TrainingApp = app.state.training
        try:
            while True:
                try:
                    event = await asyncio.wait_for(training.events.get(), timeout=1.0)
                    await websocket.send_json(
                        {"kind": event.kind, "detail": event.detail}
                    )
                except asyncio.TimeoutError:
                    await websocket.send_json({"kind": "ping"})
        except WebSocketDisconnect:
            return

    app.mount("/static", StaticFiles(directory=STATIC_DIR), name="static")

    @app.get("/")
    async def index() -> FileResponse:
        return FileResponse(STATIC_DIR / "index.html")

    return app


app = create_app()
