package app.chesstier.ui

import androidx.compose.runtime.Composable

@Composable
actual fun rememberSystemReduceMotionNow(): () -> Boolean = { false }

@Composable
actual fun rememberSystemReduceMotion(): Boolean = false
