package com.hfcypm.reader.core.reader

import android.content.Context
import com.hfcypm.reader.core.model.BookChapter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Stores normalized chapters separately from Room so metadata queries stay small. */
@Singleton
class BookContentStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun save(bookId: String, chapters: List<BookChapter>): File = withContext(Dispatchers.IO) {
        val directory = File(context.filesDir, "book_content").apply { mkdirs() }
        val target = File(directory, "$bookId.json")
        val temporary = File(directory, "$bookId.json.tmp")
        temporary.writeText(json.encodeToString(ChapterEnvelope.serializer(), ChapterEnvelope(chapters)))
        if (!temporary.renameTo(target)) {
            temporary.copyTo(target, overwrite = true)
            temporary.delete()
        }
        target
    }

    suspend fun load(bookId: String): List<BookChapter>? = withContext(Dispatchers.IO) {
        val target = File(File(context.filesDir, "book_content"), "$bookId.json")
        if (!target.exists()) return@withContext null
        runCatching {
            json.decodeFromString(ChapterEnvelope.serializer(), target.readText()).chapters
        }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    fun delete(bookId: String) {
        File(File(context.filesDir, "book_content"), "$bookId.json").delete()
        File(File(context.filesDir, "book_content"), "$bookId.json.tmp").delete()
    }
}

@Serializable
private data class ChapterEnvelope(val chapters: List<BookChapter>)
