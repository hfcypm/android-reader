package com.hfcypm.reader.core.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.hfcypm.reader.core.common.dispatcher.IoDispatcher
import com.hfcypm.reader.core.common.result.AppError
import com.hfcypm.reader.core.common.result.AppResult
import com.hfcypm.reader.core.data.catalog.SeedBooks
import com.hfcypm.reader.core.database.dao.BookDao
import com.hfcypm.reader.core.database.entity.BookEntity
import com.hfcypm.reader.core.domain.repository.LibraryRepository
import com.hfcypm.reader.core.model.Book
import com.hfcypm.reader.core.model.BookChapter
import com.hfcypm.reader.core.model.BookFormats
import com.hfcypm.reader.core.model.BookImportProgress
import com.hfcypm.reader.core.reader.BookContentStore
import com.hfcypm.reader.core.reader.BookParseException
import com.hfcypm.reader.core.reader.LocalBookParser
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import kotlin.math.absoluteValue

class DefaultLibraryRepository @Inject constructor(
    private val bookDao: BookDao,
    private val bookParser: LocalBookParser,
    private val contentStore: BookContentStore,
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : LibraryRepository {
    override fun observeBooks(): Flow<List<Book>> = bookDao.observeBooks().map { entities ->
        entities.map(BookEntity::toDomain)
    }

    override fun observeBook(bookId: String): Flow<Book?> = bookDao.observeBook(bookId).map { it?.toDomain() }

    override suspend fun setFavorite(bookId: String, favorite: Boolean) {
        bookDao.setFavorite(bookId, favorite)
    }

    override suspend fun addToBookshelf(bookId: String) {
        bookDao.addToShelf(bookId)
    }

    override suspend fun removeFromBookshelf(bookId: String) {
        bookDao.setInBookshelf(bookId, false)
    }

    override suspend fun reorderBookshelf(bookIds: List<String>) {
        bookDao.updateShelfOrders(bookIds.distinct())
    }

    override suspend fun discardImport(bookId: String) {
        val book = bookDao.getBook(bookId) ?: return
        if (book.isInBookshelf) return
        bookDao.deleteUnshelvedBook(bookId)
        contentStore.delete(bookId)
        book.localPath.takeIf { it.isNotBlank() }?.let { path ->
            File(path).parentFile?.deleteRecursively()
        }
    }

    override suspend fun updateReadingProgress(bookId: String, progress: Int, chapterIndex: Int) {
        bookDao.updateReadingProgress(bookId, progress, chapterIndex)
    }

    override suspend fun importBook(
        source: String,
        onProgress: (BookImportProgress) -> Unit,
    ): AppResult<Book> = withContext(ioDispatcher) {
        val id = "local_${UUID.randomUUID()}"
        val directory = File(context.filesDir, "imports/$id")
        var copiedFile: File? = null
        try {
            val uri = Uri.parse(source)
            val displayName = queryDisplayName(uri) ?: uri.lastPathSegment.orEmpty()
            val extension = BookFormats.extensionOf(displayName).ifBlank {
                extensionFromMime(context.contentResolver.getType(uri))
            }
            if (extension !in BookFormats.supportedExtensions) {
                return@withContext AppResult.Failure(
                    AppError("UNSUPPORTED_FORMAT", "暂不支持这种文件，请选择 TXT、EPUB、PDF、MOBI、FB2、HTML、DOCX 等格式"),
                )
            }
            onProgress(BookImportProgress(3, "正在准备导入"))
            directory.mkdirs()
            val target = File(directory, "source.$extension").also { copiedFile = it }
            copyToPrivateStorage(uri, target) { percent ->
                onProgress(BookImportProgress(5 + percent * 35 / 100, "正在复制文件到书架 · $percent%"))
            }
            onProgress(BookImportProgress(42, "正在解析 ${BookFormats.displayName(extension)}"))
            val parserName = if (BookFormats.extensionOf(displayName).isBlank()) {
                "${displayName.ifBlank { "book" }}.$extension"
            } else {
                displayName
            }
            val parsed = bookParser.parse(target, parserName) { percent, message ->
                onProgress(BookImportProgress(42 + percent * 43 / 100, message))
            }
            onProgress(BookImportProgress(90, "正在建立本地阅读索引"))
            contentStore.save(id, parsed.chapters)
            val now = System.currentTimeMillis()
            val entity = BookEntity(
                id = id,
                title = parsed.title.trim().ifBlank { displayName.substringBeforeLast('.') },
                author = parsed.author.trim().ifBlank { "佚名" },
                summary = parsed.summary.trim().ifBlank { BookTextUtilsForData.summary(parsed.chapters.first().content) },
                category = Book.LOCAL_CATEGORY,
                coverColor = coverColorFor(parsed.title),
                rating = 0.0,
                progress = 0,
                totalMinutes = parsed.totalMinutes,
                isFavorite = false,
                sortOrder = 0,
                format = parsed.format,
                localPath = target.absolutePath,
                isInBookshelf = false,
                chapterCount = parsed.chapters.size,
                wordCount = parsed.wordCount,
                importedAt = now,
                lastReadChapter = 0,
                shelfOrder = 0,
            )
            bookDao.upsert(entity)
            onProgress(BookImportProgress(100, "导入成功"))
            AppResult.Success(entity.toDomain())
        } catch (cancelled: CancellationException) {
            copiedFile?.delete()
            directory.deleteRecursively()
            contentStore.delete(id)
            throw cancelled
        } catch (error: BookParseException) {
            copiedFile?.delete()
            directory.deleteRecursively()
            contentStore.delete(id)
            AppResult.Failure(AppError("PARSE_FAILED", error.message ?: "文件解析失败，请确认文件未损坏"))
        } catch (error: Exception) {
            copiedFile?.delete()
            directory.deleteRecursively()
            contentStore.delete(id)
            AppResult.Failure(AppError("IMPORT_FAILED", error.message?.takeIf { it.isNotBlank() } ?: "导入失败，请重新选择文件"))
        }
    }

    override suspend fun loadChapters(bookId: String): AppResult<List<BookChapter>> = withContext(ioDispatcher) {
        val book = bookDao.getBook(bookId)
            ?: return@withContext AppResult.Failure(AppError("BOOK_NOT_FOUND", "没有找到这本书"))
        contentStore.load(bookId)?.let { return@withContext AppResult.Success(it) }
        if (book.localPath.isNotBlank()) {
            val source = File(book.localPath)
            if (source.exists()) {
                runCatching {
                    val parsed = bookParser.parse(source, source.name) { _, _ -> }
                    contentStore.save(bookId, parsed.chapters)
                    return@withContext AppResult.Success(parsed.chapters)
                }
            }
            return@withContext AppResult.Failure(AppError("CONTENT_MISSING", "正文索引已丢失，请重新导入这本书"))
        }
        // Built-in catalog entries are metadata-only samples; local imports always have full chapters.
        AppResult.Success(
            listOf(
                BookChapter(
                    index = 0,
                    title = "书籍导读",
                    content = "${book.title}\n${book.author}\n\n${book.summary}\n\n这是阅见内置的示例书目。通过首页的“导入本地书”，可以把手机里的 TXT、EPUB、PDF 等文件加入书架，享受完整的本地阅读体验。",
                ),
            ),
        )
    }

    suspend fun seedIfEmpty() = bookDao.seedIfEmpty(SeedBooks.all)

    private fun queryDisplayName(uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
            }
        }.getOrNull()
    }

    private fun copyToPrivateStorage(uri: Uri, target: File, onProgress: (Int) -> Unit) {
        val total = querySize(uri)
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("无法打开所选文件，可能已被移动或没有访问权限")
        input.use { sourceStream ->
            target.outputStream().use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var copied = 0L
                var lastPercent = -1
                while (true) {
                    val count = sourceStream.read(buffer)
                    if (count < 0) break
                    output.write(buffer, 0, count)
                    copied += count
                    if (total > 0) {
                        val percent = (copied * 100 / total).toInt().coerceIn(0, 100)
                        if (percent != lastPercent) {
                            lastPercent = percent
                            onProgress(percent)
                        }
} else {
                    // Unknown length: report a monotonic, deliberately coarse estimate.
                    onProgress((copied / 65_536).toInt().coerceIn(1, 95))
                }
                }
            }
        }
        onProgress(100)
    }

    private fun querySize(uri: Uri): Long = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (index >= 0 && cursor.moveToFirst() && !cursor.isNull(index)) cursor.getLong(index) else -1L
        }
    }.getOrNull() ?: -1L

    private fun extensionFromMime(mime: String?): String = when (mime?.lowercase()) {
        "text/plain" -> "txt"
        "text/markdown" -> "md"
        "text/html" -> "html"
        "application/epub+zip", "application/zip", "application/x-zip-compressed" -> "epub"
        "application/pdf" -> "pdf"
        "application/x-mobipocket-ebook" -> "mobi"
        "application/vnd.amazon.ebook" -> "azw3"
        "application/x-fictionbook+xml" -> "fb2"
        "application/rtf", "text/rtf" -> "rtf"
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
        "application/vnd.oasis.opendocument.text" -> "odt"
        else -> ""
    }

    private fun coverColorFor(title: String): Long {
        val colors = longArrayOf(
            0xFF3F5968, 0xFF61785A, 0xFF9A7054, 0xFF786786,
            0xFFB08A46, 0xFF496D68, 0xFF875D68, 0xFF4C6582,
        )
        return colors[((title.hashCode().toLong().absoluteValue) % colors.size).toInt()]
    }
}

private object BookTextUtilsForData {
    fun summary(text: String): String {
        val compact = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" ")
        return if (compact.length <= 120) compact else compact.take(120).trimEnd() + "…"
    }
}

private fun BookEntity.toDomain() = Book(
    id = id,
    title = title,
    author = author,
    summary = summary,
    category = category,
    coverColor = coverColor,
    rating = rating,
    progress = progress,
    totalMinutes = totalMinutes,
    isFavorite = isFavorite,
    format = format,
    localPath = localPath,
    isInBookshelf = isInBookshelf,
    chapterCount = chapterCount,
    wordCount = wordCount,
    importedAt = importedAt,
    lastReadChapter = lastReadChapter,
    shelfOrder = shelfOrder,
)
