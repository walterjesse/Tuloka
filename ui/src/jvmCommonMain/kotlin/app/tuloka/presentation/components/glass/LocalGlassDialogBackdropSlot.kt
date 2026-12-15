package app.tuloka.presentation.components.glass

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.staticCompositionLocalOf

val LocalGlassDialogBackdropSlot = staticCompositionLocalOf<MutableState<GlassBackdrop?>?> { null }
