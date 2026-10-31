"""Ponto de entrada: python -m chesster"""

from __future__ import annotations

import uvicorn

from chesster.config import settings


def main() -> None:
    uvicorn.run(
        "chesster.api.main:app",
        host=settings.host,
        port=settings.port,
        reload=False,
    )


if __name__ == "__main__":
    main()
