package app.tuloka.presentation.components

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf

val LocalAppHasFocus = staticCompositionLocalOf<State<Boolean>> { mutableStateOf(false) }
