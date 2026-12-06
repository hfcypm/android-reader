package com.hfcypm.reader.core.model

import kotlinx.serialization.Serializable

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
) {
    val isFinished: Boolean get() = progress >= 100
}

@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class ReaderProfile(
    val nickname: String = "拾页人",
    val motto: String = "在书里，遇见更大的世界",
    val dailyGoalMinutes: Int = 30,
)

data class ReaderSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dailyGoalMinutes: Int = 30,
)

enum class MainTab(val route: String) {
    HOME("home"),
    MINE("mine"),
}
