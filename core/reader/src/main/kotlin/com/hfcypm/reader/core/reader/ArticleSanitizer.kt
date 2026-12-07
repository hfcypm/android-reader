package com.hfcypm.reader.core.reader

import com.hfcypm.reader.core.common.result.AppError
import com.hfcypm.reader.core.common.result.AppResult
import org.jsoup.Jsoup

/** Plain-text extraction boundary for a future native reading screen. */
class ArticleSanitizer {
    fun extract(html: String): AppResult<String> {
        val text = Jsoup.parse(html).text()
        if (text.length < MIN_ARTICLE_LENGTH) {
            return AppResult.Failure(AppError("ARTICLE_TOO_SHORT", "Article content is too short"))
        }
        return AppResult.Success(text.take(MAX_ARTICLE_LENGTH))
    }

    companion object {
        const val MIN_ARTICLE_LENGTH = 20
        const val MAX_ARTICLE_LENGTH = 100_000
    }
}
