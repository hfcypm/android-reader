package com.hfcypm.reader.core.ui.navigation

import com.hfcypm.reader.core.designsystem.theme.ReaderSkin

/** Changes the app skin without replacing the host Activity's window. */
interface SkinChangeHost {
    fun changeSkin(skin: ReaderSkin)
}
