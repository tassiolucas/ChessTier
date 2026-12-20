package app.chesstier.platform

/** Deslocamento do fuso do aparelho em relação ao UTC, em milissegundos, no instante [atMs] (considera o horário de verão). */
expect fun deviceUtcOffsetMs(atMs: Long): Long
