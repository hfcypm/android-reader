package com.hfcypm.reader.core.ui.navigation

/** Allows a host to refresh localized UI without recreating its window. */
interface LanguageChangeHost {
    fun changeLanguage(languageTag: String)
}
