"""Ponto de entrada: python -m chesstier"""

from __future__ import annotations

import uvicorn

from chesstier.config import settings


def main() -> None:
    uvicorn.run(
        "chesstier.api.main:app",
        host=settings.host,
        port=settings.port,
        reload=False,
    )


if __name__ == "__main__":
    main()
