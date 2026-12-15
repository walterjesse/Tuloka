package app.tuloka.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.tuloka.domain.model.ThemeColor
import app.tuloka.domain.model.ThemeStyle
import app.tuloka.presentation.components.HorizontalScrollbar
import app.tuloka.presentation.components.horizontalFadingEdges
import app.tuloka.presentation.components.wheelToHorizontalScroll
import app.tuloka.presentation.settings.components.ThemeColorTile
import app.tuloka.presentation.theme.paletteStyle
import app.tuloka.presentation.theme.platformColorScheme
import app.tuloka.presentation.theme.seedColor
import com.materialkolor.rememberDynamicColorScheme

@Composable
fun ThemeColorPicker(
    colors: List<ThemeColor>,
    labels: Map<ThemeColor, String>,
    selected: ThemeColor,
    style: ThemeStyle,
    onSelect: (ThemeColor) -> Unit
) {
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = colors.indexOf(selected).coerceAtLeast(0)
    )
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalFadingEdges(listState)
                .wheelToHorizontalScroll(listState)
        ) {
            items(colors, key = { it.name }) { color ->
                ThemeColorTile(
                    scheme = previewScheme(color, style),
                    label = labels[color].orEmpty(),
                    selected = color == selected,
                    onClick = { onSelect(color) }
                )
            }
        }
        HorizontalScrollbar(listState)
    }
}

@Composable
private fun previewScheme(color: ThemeColor, style: ThemeStyle): ColorScheme =
    (if (color == ThemeColor.AUTO) platformColorScheme(true) else null)
        ?: rememberDynamicColorScheme(
            seedColor = color.seedColor,
            isDark = true,
            style = style.paletteStyle
        )
