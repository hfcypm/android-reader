package com.hfcypm.reader.core.model

import kotlinx.serialization.Serializable
import java.util.Locale

/** A local bookshelf entry. Infrastructure modules own persistence and mapping. */
data class Book(
    val id: String,
    val title: String,
    val author: String,
    val summary: String,
    val category: String,
    val coverColor: Long,
    val rating: Double,
    val progress: Int,
    val totalMinutes: Int,
    val isFavorite: Boolean = false,
    val format: String = DEFAULT_FORMAT,
    val localPath: String = "",
    val isInBookshelf: Boolean = true,
    val chapterCount: Int = 0,
    val wordCount: Int = 0,
    val importedAt: Long = 0L,
    val lastReadChapter: Int = 0,
    val shelfOrder: Int = 0,
) {
    val isFinished: Boolean get() = progress >= 100
    val isLocal: Boolean get() = localPath.isNotBlank()
    val hasRating: Boolean get() = rating > 0.0

    companion object {
        const val DEFAULT_FORMAT = "精选"
        const val LOCAL_CATEGORY = "本地导入"
    }
}

/** A normalized chapter that the native reader can render without format-specific code. */
@Serializable
data class BookChapter(
    val index: Int,
    val title: String,
    val content: String,
)

@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Serializable
enum class ReaderPageTheme { PAPER, GREEN, NIGHT }

@Serializable
enum class ReaderPageMode { SIMULATION, COVER, SLIDE, SCROLL, NONE }

data class ReaderProfile(
    val nickname: String = "拾页人",
    val motto: String = "在书里，遇见更大的世界",
    val dailyGoalMinutes: Int = 30,
)

data class ReaderSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dailyGoalMinutes: Int = 30,
    val readerFontSize: Int = 18,
    val readerPageTheme: ReaderPageTheme = ReaderPageTheme.PAPER,
    val readerPageMode: ReaderPageMode = ReaderPageMode.SIMULATION,
)

/**
 * Config-driven root navigation tabs. The stable [route] doubles as the Fragment tag so each
 * tab keeps its view-state and ViewModel while the shell switches with show/hide transactions.
 */
enum class MainTab(
    val index: Int,
    val pageKey: String,
    val route: String,
) {
    HOME(0, "home", "home"),
    BOOKSHELF(1, "bookshelf", "bookshelf"),
    MINE(2, "mine", "mine"),
    ;

    companion object {
        val TABS_CONFIG: List<MainTab> = entries
    }
}

/** User-visible progress emitted while a document is copied, parsed and indexed. */
data class BookImportProgress(
    val percent: Int,
    val message: String,
)

/** Formats that have a native import path. Other files are rejected with a clear message. */
object BookFormats {
    val supportedExtensions = setOf(
        "txt", "text", "log", "md", "markdown",
        "epub", "pdf", "mobi", "prc", "azw", "azw3",
        "fb2", "html", "htm", "xhtml", "docx", "odt", "rtf",
    )

    val pickerMimeTypes = arrayOf(
        "text/plain",
        "text/markdown",
        "text/x-markdown",
        "text/html",
        "application/epub+zip",
        "application/zip",
        "application/x-zip-compressed",
        "application/pdf",
        "application/x-mobipocket-ebook",
        "application/vnd.amazon.ebook",
        "application/x-fictionbook+xml",
        "application/rtf",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.oasis.opendocument.text",
        "application/octet-stream",
        // Some document providers expose unfamiliar extensions as binary. The
        // parser still validates the extension before reading anything.
        "*/*",
    )

    fun extensionOf(fileName: String): String = fileName.substringAfterLast('.', "").lowercase()

    fun isSupported(fileName: String): Boolean = extensionOf(fileName) in supportedExtensions

    fun displayName(extension: String): String = when (extension.lowercase()) {
        "txt", "text", "log" -> "TXT"
        "md", "markdown" -> "Markdown"
        "epub" -> "EPUB"
        "pdf" -> "PDF"
        "mobi", "prc" -> "MOBI"
        "azw", "azw3" -> "AZW3"
        "fb2" -> "FB2"
        "html", "htm", "xhtml" -> "HTML"
        "docx" -> "DOCX"
        "odt" -> "ODT"
        "rtf" -> "RTF"
        else -> extension.uppercase(Locale.US).ifBlank { "未知格式" }
    }
}
