package app.tuloka.presentation.components

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember

@Composable
fun rememberToolbarLift(scrollState: ScrollableState): State<Boolean> = remember(scrollState) {
    derivedStateOf { scrollState.canScrollBackward }
}
