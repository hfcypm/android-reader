package com.hfcypm.reader.feature.home

import java.util.Locale
import android.content.Context
import com.hfcypm.reader.core.designsystem.R as DesignR

internal fun formatWordCount(count: Int, context: Context): String = when {
    count >= 10_000 && context.resources.configuration.locales[0].language != "en" ->
        context.getString(DesignR.string.unit_ten_thousand, count / 10_000f)
    count > 0 -> String.format(Locale.getDefault(), "%,d", count)
    else -> "—"
}

internal fun formatPlainCount(count: Int): String =
    if (count > 0) String.format(Locale.getDefault(), "%,d", count) else "—"

internal fun categoryLabel(context: Context, category: String): String {
    val id = when (category) {
        "全部" -> DesignR.string.category_all
        "小说" -> DesignR.string.category_fiction
        "散文" -> DesignR.string.category_essays
        "社科" -> DesignR.string.category_social_science
        "科幻" -> DesignR.string.category_scifi
        "本地导入" -> DesignR.string.category_local
        else -> return category
    }
    return context.getString(id)
}
