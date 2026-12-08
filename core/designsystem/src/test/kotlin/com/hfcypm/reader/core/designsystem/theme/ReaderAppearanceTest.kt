package com.hfcypm.reader.core.designsystem.theme

import android.content.Context
import android.content.res.Configuration
import android.view.ContextThemeWrapper
import com.hfcypm.reader.core.designsystem.R
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReaderAppearanceTest {
    private val context: Context = RuntimeEnvironment.getApplication()

    @After
    fun clearPreferences() {
        context.getSharedPreferences("reader_appearance", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun `skins persist and apply distinct colors in light and dark modes`() {
        ReaderAppearance.setSkin(context, ReaderSkin.OCEAN)
        assertEquals(ReaderSkin.OCEAN, ReaderAppearance.skin(context))
        for (nightMode in listOf(Configuration.UI_MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_YES)) {
            val configuration = Configuration(context.resources.configuration).apply {
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or nightMode
            }
            val themed = ContextThemeWrapper(context.createConfigurationContext(configuration), R.style.Theme_Reader)
            ReaderAppearance.applySkin(themed)
            assertEquals(themed.getColor(R.color.skin_ocean_paper), ReaderTheme.resolveAttrColor(themed, R.attr.readerPaper))
            ReaderAppearance.setSkin(context, ReaderSkin.AMBER)
            val amber = ContextThemeWrapper(context.createConfigurationContext(configuration), R.style.Theme_Reader)
            ReaderAppearance.applySkin(amber)
            assertEquals(amber.getColor(R.color.skin_amber_paper), ReaderTheme.resolveAttrColor(amber, R.attr.readerPaper))
            assertNotEquals(ReaderTheme.resolveAttrColor(themed, R.attr.readerPaper), ReaderTheme.resolveAttrColor(amber, R.attr.readerPaper))
            ReaderAppearance.setSkin(context, ReaderSkin.OCEAN)
        }
    }

    @Test
    fun `each skin resolves a background and survives a new themed context`() {
        val tops = ReaderSkin.entries.map { skin ->
            ReaderAppearance.setSkin(context, skin)
            val themed = ContextThemeWrapper(context, R.style.Theme_Reader)
            ReaderAppearance.applySkin(themed)
            assertEquals(skin, ReaderAppearance.skin(themed))
            ReaderTheme.resolveAttrColor(themed, R.attr.readerBackgroundTop)
        }
        assertEquals(ReaderSkin.entries.size, tops.size)
        org.junit.Assert.assertTrue(tops.all { it != 0 })
    }

    @Test
    fun `invalid skin falls back to classic`() {
        context.getSharedPreferences("reader_appearance", Context.MODE_PRIVATE).edit().putString("skin", "unknown").commit()
        assertEquals(ReaderSkin.CLASSIC, ReaderAppearance.skin(context))
    }

    @Test
    fun `english and chinese resources are available`() {
        fun label(locale: Locale): String {
            val configuration = Configuration(context.resources.configuration).apply { setLocale(locale) }
            return context.createConfigurationContext(configuration).getString(R.string.language)
        }
        assertEquals("Language", label(Locale.ENGLISH))
        assertEquals("语言", label(Locale.SIMPLIFIED_CHINESE))
    }
}
