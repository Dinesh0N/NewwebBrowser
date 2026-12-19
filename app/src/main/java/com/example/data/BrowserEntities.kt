package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bookmarks",
    indices = [Index(value = ["url"], unique = true)],
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val domain: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val domain: String,
    val visitedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "tab_snapshots")
data class TabSnapshotEntity(
    @PrimaryKey val id: String,
    val url: String,
    val title: String,
    val orderIndex: Int,
    val lastActiveAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "migration_step_progress")
data class MigrationStepProgressEntity(
    @PrimaryKey val stepId: String,
    val completed: Boolean,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val systemDownloadId: Long = -1L,
    val fileName: String,
    val url: String,
    val mimeType: String,
    val contentLengthBytes: Long = -1L,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "pinned_shortcuts",
    indices = [Index(value = ["url"], unique = true)],
)
data class PinnedShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val monogram: String,
    val orderIndex: Int = 0,
)

@Entity(
    tableName = "offline_pages",
    indices = [Index(value = ["url"], unique = true)],
)
data class OfflinePageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val domain: String,
    val filePath: String,
    val sizeBytes: Long = 0L,
    val savedAt: Long = System.currentTimeMillis(),
)

enum class SearchEngine(
    val displayName: String,
    val queryPrefix: String,
    val homeUrl: String,
) {
    GOOGLE("Google", "https://www.google.com/search?q=", "https://www.google.com"),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=", "https://duckduckgo.com"),
    BRAVE("Brave Search", "https://search.brave.com/search?q=", "https://search.brave.com"),
    WIKIPEDIA("Wikipedia", "https://en.wikipedia.org/wiki/Special:Search?search=", "https://en.wikipedia.org"),
}

enum class ThemeMode(val displayName: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class AccentTheme(val displayName: String, val swatchArgb: Long) {
    DYNAMIC("Dynamic", 0xFF6750A4),
    COPPER("Copper", 0xFF9C4221),
    OCEAN("Ocean", 0xFF0B57D0),
    EMERALD("Emerald", 0xFF146C2E),
    AMETHYST("Amethyst", 0xFF6E41C0),
    CRIMSON("Crimson", 0xFFB3261E),
}

val DefaultPinnedShortcuts = listOf(
    PinnedShortcutEntity(title = "Google", url = "https://www.google.com/", monogram = "G", orderIndex = 0),
    PinnedShortcutEntity(title = "YouTube", url = "https://m.youtube.com/", monogram = "YT", orderIndex = 1),
    PinnedShortcutEntity(title = "GitHub", url = "https://github.com/", monogram = "GH", orderIndex = 2),
    PinnedShortcutEntity(title = "Wikipedia", url = "https://en.wikipedia.org/", monogram = "W", orderIndex = 3),
    PinnedShortcutEntity(title = "Rust", url = "https://www.rust-lang.org/", monogram = "Rs", orderIndex = 4),
    PinnedShortcutEntity(title = "MDN", url = "https://developer.mozilla.org/", monogram = "M", orderIndex = 5),
    PinnedShortcutEntity(title = "HN", url = "https://news.ycombinator.com/", monogram = "Y", orderIndex = 6),
    PinnedShortcutEntity(title = "Reddit", url = "https://www.reddit.com/", monogram = "R", orderIndex = 7),
)
