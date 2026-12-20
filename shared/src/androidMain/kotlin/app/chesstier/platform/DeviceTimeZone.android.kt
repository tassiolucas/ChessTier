package app.chesstier.platform

actual fun deviceUtcOffsetMs(atMs: Long): Long = java.util.TimeZone.getDefault().getOffset(atMs).toLong()
