package app.tuloka.presentation.components

import app.tuloka.domain.model.ViewMode

fun GridZoomLevel.zoomedIn(): GridZoomLevel = when {
    viewMode == ViewMode.LIST -> GridZoomLevel(ViewMode.GRID, MAX_GRID_COLUMNS)
    else -> GridZoomLevel(ViewMode.GRID, (gridSize - 1).coerceAtLeast(MIN_GRID_COLUMNS))
}

fun GridZoomLevel.zoomedOut(): GridZoomLevel = when {
    viewMode == ViewMode.LIST -> this
    gridSize >= MAX_GRID_COLUMNS -> GridZoomLevel(ViewMode.LIST, gridSize)
    else -> GridZoomLevel(ViewMode.GRID, gridSize + 1)
}
