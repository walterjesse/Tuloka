package app.tuloka.presentation.components.glass

import androidx.compose.runtime.Composable

@Composable
fun rememberScaffoldBackdrop(): GlassBackdrop? =
    if (LocalLiquidGlass.current) rememberGlassBackdrop() else null
