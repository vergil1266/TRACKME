package de.trackme.app.ui.i18n

import de.trackme.app.data.geo.CountryShape

fun CountryShape.localizedName(): String =
    if (AppLanguage.isGerman) name else nameEn.ifBlank { name }
