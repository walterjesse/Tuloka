package app.tuloka.presentation.onboarding.steps

import androidx.compose.runtime.Composable
import app.tuloka.resources.Res
import app.tuloka.resources.app_name
import app.tuloka.resources.ic_launcher_monochrome
import app.tuloka.resources.onboarding_files_live_own_private
import app.tuloka.resources.onboarding_get_started
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.tuloka.presentation.onboarding.components.OnboardingPage
import app.tuloka.presentation.onboarding.components.BigButton

@Composable
internal fun WelcomeStep(onContinue: () -> Unit) {
    OnboardingPage(
        iconPainter = painterResource(Res.drawable.ic_launcher_monochrome),
        title = stringResource(Res.string.app_name),
        description = stringResource(Res.string.onboarding_files_live_own_private)
    ) {
        BigButton(label = stringResource(Res.string.onboarding_get_started), onClick = onContinue)
    }
}
