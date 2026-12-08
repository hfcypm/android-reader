package com.hfcypm.reader.feature.bookshelf

import android.graphics.Rect

internal const val BOOKSHELF_COLUMNS = 2

/** The tablet shell already consumes its system insets; the phone shell overlays navigation. */
internal fun bookshelfBottomClearance(base: Int, systemBottom: Int, includeSystemInset: Boolean): Int =
    base + if (includeSystemInset) systemBottom.coerceAtLeast(0) else 0

/** Grazing the target is not enough to trigger a potentially destructive action. */
internal fun isBookOverDeleteZone(book: Rect, zone: Rect): Boolean =
    !book.isEmpty && zone.contains(book.centerX(), book.centerY())
