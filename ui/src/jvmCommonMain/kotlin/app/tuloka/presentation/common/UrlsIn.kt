package app.tuloka.presentation.common

import app.tuloka.core.files.Urls

fun urlsIn(text: String): List<String> = Urls.all(text)
