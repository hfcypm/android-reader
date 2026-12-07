package com.hfcypm.reader.feature.home

import java.util.Locale

internal fun formatWordCount(count: Int): String = when {
    count >= 10_000 -> String.format(Locale.CHINA, "%.1f 万", count / 10_000f)
    count > 0 -> String.format(Locale.CHINA, "%,d", count)
    else -> "—"
}

internal fun formatPlainCount(count: Int): String =
    if (count > 0) String.format(Locale.CHINA, "%,d", count) else "—"
