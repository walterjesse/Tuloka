package app.tuloka.presentation.common

import app.tuloka.core.files.Urls

fun normalizeUrl(url: String): String = Urls.normalize(url)
