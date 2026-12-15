package app.tuloka.presentation.onboarding.steps

import androidx.compose.material.icons.Icons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import app.tuloka.core.telegram.CodeDeliveryChannel
import app.tuloka.presentation.common.UiText
import app.tuloka.resources.Res
import app.tuloka.resources.onboarding_code
import app.tuloka.resources.onboarding_email_code_title
import app.tuloka.resources.onboarding_verify
import org.jetbrains.compose.resources.stringResource
import app.tuloka.presentation.onboarding.components.OnboardingPage
import app.tuloka.presentation.onboarding.components.OnboardingField
import app.tuloka.presentation.onboarding.components.ErrorAndAction
import androidx.compose.material.icons.filled.Email

@Composable
internal fun EmailCodeStep(
    working: Boolean,
    error: UiText?,
    emailPattern: String,
    codeLength: Int?,
    onSubmit: (String) -> Unit
) {
    var code by rememberSaveable { mutableStateOf("") }
    OnboardingPage(
        icon = Icons.Filled.Email,
        title = stringResource(Res.string.onboarding_email_code_title),
        description = codeDeliveryText(CodeDeliveryChannel.EMAIL, emailPattern)
    ) {
        OnboardingField(
            value = code,
            onChange = { input ->
                code = input.filter(Char::isDigit).let {
                    if (codeLength != null) it.take(codeLength) else it
                }
            },
            label = stringResource(Res.string.onboarding_code),
            keyboardType = KeyboardType.NumberPassword,
            enabled = !working
        )
        ErrorAndAction(
            working = working,
            error = error,
            actionLabel = stringResource(Res.string.onboarding_verify),
            enabled = code.isNotBlank(),
            onAction = { onSubmit(code) }
        )
    }
}
