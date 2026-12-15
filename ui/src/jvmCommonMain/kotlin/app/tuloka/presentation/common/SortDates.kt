package app.tuloka.presentation.common

import app.tuloka.domain.model.DriveFile
import app.tuloka.domain.model.FileSortField

fun DriveFile.dateFor(field: FileSortField): Long = when (field) {
    FileSortField.DATE_ADDED -> addedAt
    FileSortField.DATE_TAKEN -> createdAt
    else -> modifiedAt
}
