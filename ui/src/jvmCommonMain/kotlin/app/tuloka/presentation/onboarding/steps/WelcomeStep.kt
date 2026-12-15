package app.tuloka.presentation.onboarding.steps

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.tuloka.presentation.common.UiText
import app.tuloka.resources.Res
import app.tuloka.resources.app_name
import app.tuloka.resources.ic_launcher_monochrome
import app.tuloka.resources.onboarding_files_live_own_private
import app.tuloka.resources.onboarding_get_started
import app.tuloka.resources.onboarding_use_own_api_keys
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.tuloka.presentation.onboarding.components.ErrorAndAction
import app.tuloka.presentation.onboarding.components.OnboardingPage

@Composable
internal fun WelcomeStep(
    working: Boolean,
    error: UiText?,
    onContinue: () -> Unit,
    onUseOwnKeys: () -> Unit
) {
    OnboardingPage(
        iconPainter = painterResource(Res.drawable.ic_launcher_monochrome),
        title = stringResource(Res.string.app_name),
        description = stringResource(Res.string.onboarding_files_live_own_private)
    ) {
        ErrorAndAction(
            working = working,
            error = error,
            actionLabel = stringResource(Res.string.onboarding_get_started),
            enabled = !working,
            onAction = onContinue
        )
        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = onUseOwnKeys,
            enabled = !working,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text(stringResource(Res.string.onboarding_use_own_api_keys))
        }
    }
}
