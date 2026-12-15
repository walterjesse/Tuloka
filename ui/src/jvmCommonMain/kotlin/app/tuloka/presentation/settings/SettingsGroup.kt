package app.tuloka.presentation.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import app.tuloka.presentation.components.GroupedList
import app.tuloka.presentation.components.GroupedListScope

@Composable
fun SettingsGroup(content: GroupedListScope.() -> Unit) {
    GroupedList(horizontalPadding = 16.dp, content = content)
}

@Composable
fun SettingsGroup(title: String, content: GroupedListScope.() -> Unit) {
    if (GroupedListScope().apply(content).items.any { it.visible }) {
        SettingsSectionTitle(title)
    }
    SettingsGroup(content)
}
