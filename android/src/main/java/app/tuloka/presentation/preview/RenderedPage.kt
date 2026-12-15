package app.tuloka.presentation.preview

import android.graphics.Bitmap

internal data class RenderedPage(val bitmap: Bitmap, val links: List<PdfLink>)
