package app.tuloka.presentation.onboarding.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.tuloka.presentation.platform.LocalPlatformCapabilities
import app.tuloka.resources.Res
import app.tuloka.resources.onboarding_step_counter
import org.jetbrains.compose.resources.stringResource
import app.tuloka.presentation.onboarding.OnboardingStep

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun StepHeader(
    step: OnboardingStep,
    includeCredentials: Boolean,
    modifier: Modifier = Modifier
) {
    val capabilities = LocalPlatformCapabilities.current
    val counted = OnboardingStep.counted(
        includeCredentials = includeCredentials,
        includePermissions = capabilities.requiresPermissions,
        includeBackup = capabilities.supportsAutoBackup
    )
    val stepNumber = step.displayNumber(counted)
    val totalSteps = counted.size
    Column(modifier = modifier.semantics(mergeDescendants = true) {}) {
        Surface(
            shape = RoundedCornerShape(100),
            color = MaterialTheme.colorScheme.secondaryContainer
        ) {
            Text(
                text = stringResource(Res.string.onboarding_step_counter, stepNumber, totalSteps),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        LinearWavyProgressIndicator(
            progress = { stepNumber.toFloat() / totalSteps },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
