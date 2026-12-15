package app.tuloka.presentation.onboarding.steps

import androidx.compose.material.icons.Icons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import app.tuloka.presentation.common.UiText
import app.tuloka.resources.Res
import app.tuloka.resources.onboarding_enter_password
import app.tuloka.resources.onboarding_password
import app.tuloka.resources.onboarding_sign
import app.tuloka.resources.onboarding_two_step_verification
import org.jetbrains.compose.resources.stringResource
import app.tuloka.presentation.onboarding.components.OnboardingPage
import app.tuloka.presentation.onboarding.components.OnboardingField
import app.tuloka.presentation.onboarding.components.ErrorAndAction
import androidx.compose.material.icons.filled.Lock

@Composable
internal fun PasswordStep(
    working: Boolean,
    error: UiText?,
    hint: String?,
    onSubmit: (String) -> Unit
) {
    var password by rememberSaveable { mutableStateOf("") }
    OnboardingPage(
        icon = Icons.Filled.Lock,
        title = stringResource(Res.string.onboarding_two_step_verification),
        description = hint?.let { "Enter your Telegram password. Hint: $it" }
            ?: stringResource(Res.string.onboarding_enter_password)
    ) {
        OnboardingField(
            value = password,
            onChange = { password = it },
            label = stringResource(Res.string.onboarding_password),
            keyboardType = KeyboardType.Password,
            password = true,
            enabled = !working
        )
        ErrorAndAction(
            working = working,
            error = error,
            actionLabel = stringResource(Res.string.onboarding_sign),
            enabled = password.isNotEmpty(),
            onAction = { onSubmit(password) }
        )
    }
}
