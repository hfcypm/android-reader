package com.hfcypm.reader.core.designsystem.theme

import android.content.Context
import com.hfcypm.reader.core.designsystem.R

/** The skin is independent of the system/light/dark appearance and reading-page background. */
enum class ReaderSkin { CLASSIC, SPRING_FESTIVAL, CHRISTMAS, HALLOWEEN, MID_AUTUMN, QIXI, DUANWU, GREEN, OCEAN, AMBER }

object ReaderAppearance {
    private const val PREFERENCES = "reader_appearance"
    private const val SKIN = "skin"

    fun skin(context: Context): ReaderSkin {
        val value = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getString(SKIN, null)
        return ReaderSkin.entries.firstOrNull { it.name == value } ?: ReaderSkin.CLASSIC
    }

    fun setSkin(context: Context, skin: ReaderSkin) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit().putString(SKIN, skin.name).apply()
    }

    fun applySkin(context: Context) = applySkin(context, skin(context))

    fun applySkin(context: Context, skin: ReaderSkin) {
        val style = when (skin) {
            ReaderSkin.CLASSIC -> R.style.ThemeOverlay_Reader_Classic
            ReaderSkin.SPRING_FESTIVAL -> R.style.ThemeOverlay_Reader_Spring
            ReaderSkin.CHRISTMAS -> R.style.ThemeOverlay_Reader_Christmas
            ReaderSkin.HALLOWEEN -> R.style.ThemeOverlay_Reader_Halloween
            ReaderSkin.MID_AUTUMN -> R.style.ThemeOverlay_Reader_Midautumn
            ReaderSkin.QIXI -> R.style.ThemeOverlay_Reader_Qixi
            ReaderSkin.DUANWU -> R.style.ThemeOverlay_Reader_Duanwu
            ReaderSkin.GREEN -> R.style.ThemeOverlay_Reader_Forest
            ReaderSkin.OCEAN -> R.style.ThemeOverlay_Reader_Ocean
            ReaderSkin.AMBER -> R.style.ThemeOverlay_Reader_Amber
        }
        context.theme.applyStyle(style, true)
    }
}
