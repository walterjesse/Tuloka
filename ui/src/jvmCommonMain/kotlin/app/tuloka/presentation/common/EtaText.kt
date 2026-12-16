package app.tuloka.presentation.common

import androidx.compose.runtime.Composable
import app.tuloka.resources.Res
import app.tuloka.resources.transfer_eta_hours
import app.tuloka.resources.transfer_eta_minutes
import app.tuloka.resources.transfer_eta_seconds
import org.jetbrains.compose.resources.stringResource

/** "12s", "4m 05s" or "2h 10m", shared by per-file rows and queue-wide estimates. */
@Composable
fun etaText(seconds: Long): String = when {
    seconds < 60 -> stringResource(Res.string.transfer_eta_seconds, seconds)
    seconds < 3600 -> stringResource(Res.string.transfer_eta_minutes, seconds / 60, seconds % 60)
    else -> stringResource(Res.string.transfer_eta_hours, seconds / 3600, (seconds % 3600) / 60)
}