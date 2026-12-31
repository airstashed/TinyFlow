package com.tinyflow.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class NoteSource(val label: String) {
    DICTATION("Dictation"),
    BUBBLE("Overlay"),
    KEYBOARD("Keyboard"),
    AUDIO_FILE("File");

    companion object {
        fun fromName(name: String): NoteSource =
            entries.firstOrNull { it.name == name } ?: DICTATION
    }
}

data class SavedNote(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val content: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val language: String = "en",
    val source: NoteSource = NoteSource.DICTATION,
    val latencyMs: Long = 0L
) {
    val wordCount: Int
        get() = content.trim().split(Regex("""\s+""")).count { it.isNotEmpty() }

    fun formattedTime(): String {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        return fmt.format(Date(createdAtMs))
    }

    fun formattedDate(): String {
        val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
        return fmt.format(Date(createdAtMs))
    }

    fun dateGroupLabel(nowMs: Long = System.currentTimeMillis()): String {
        val calNow = Calendar.getInstance().apply { timeInMillis = nowMs }
        val calNote = Calendar.getInstance().apply { timeInMillis = createdAtMs }

        val sameYear = calNow.get(Calendar.YEAR) == calNote.get(Calendar.YEAR)
        val dayDiff = calNow.get(Calendar.DAY_OF_YEAR) - calNote.get(Calendar.DAY_OF_YEAR)

        return when {
            sameYear && dayDiff == 0 -> "Today"
            sameYear && dayDiff == 1 -> "Yesterday"
            else -> SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(createdAtMs))
        }
    }

    fun toMarkdown(): String = buildString {
        append("# ").append(title).append("\n\n")
        append("- **Date:** ").append(formattedDate()).append('\n')
        append("- **Source:** ").append(source.label).append('\n')
        append("- **Language:** ").append(language).append('\n')
        append("- **Words:** ").append(wordCount).append('\n')
        if (latencyMs > 0L) append("- **Latency:** ").append(latencyMs).append(" ms\n")
        append("\n---\n\n")
        append(content.trim()).append('\n')
    }
}

/**
 * Pure offline, atomic JSON-backed notes repository stored privately inside app filesDir.
 */
class NotesRepository(context: Context) {
    private val notesFile = File(File(context.filesDir, "notes").apply { mkdirs() }, "notes.json")
    private val _notes = MutableStateFlow<List<SavedNote>>(emptyList())
    val notes: StateFlow<List<SavedNote>> = _notes.asStateFlow()

    init {
        _notes.value = loadFromDisk()
    }

    suspend fun addNote(
        content: String,
        source: NoteSource,
        language: String,
        titleOverride: String? = null,
        latencyMs: Long = 0L
    ): SavedNote? = withContext(Dispatchers.IO) {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return@withContext null

        val autoTitle = titleOverride?.takeIf { it.isNotBlank() }
            ?: trimmed.lineSequence().firstOrNull()?.take(48)?.trim()?.ifBlank { "Voice Note" }
            ?: "Voice Note"

        val note = SavedNote(
            title = autoTitle,
            content = trimmed,
            createdAtMs = System.currentTimeMillis(),
            language = language,
            source = source,
            latencyMs = latencyMs
        )
        val updated = listOf(note) + _notes.value
        persist(updated)
        _notes.value = updated
        note
    }

    suspend fun updateNote(id: String, title: String, content: String) = withContext(Dispatchers.IO) {
        val updated = _notes.value.map { note ->
            if (note.id == id) {
                note.copy(
                    title = title.trim().ifBlank { note.title },
                    content = content.trim()
                )
            } else note
        }
        persist(updated)
        _notes.value = updated
    }

    suspend fun deleteNote(id: String) = withContext(Dispatchers.IO) {
        val updated = _notes.value.filterNot { it.id == id }
        persist(updated)
        _notes.value = updated
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        persist(emptyList())
        _notes.value = emptyList()
    }

    private fun loadFromDisk(): List<SavedNote> {
        if (!notesFile.exists()) return emptyList()
        return try {
            val arr = JSONArray(notesFile.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        SavedNote(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            title = obj.optString("title", "Note"),
                            content = obj.optString("content", ""),
                            createdAtMs = obj.optLong("createdAtMs", 0L),
                            language = obj.optString("language", "en"),
                            source = NoteSource.fromName(obj.optString("source", "DICTATION")),
                            latencyMs = obj.optLong("latencyMs", 0L)
                        )
                    )
                }
            }.sortedByDescending { it.createdAtMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persist(list: List<SavedNote>) {
        val arr = JSONArray()
        list.forEach { note ->
            arr.put(
                JSONObject().apply {
                    put("id", note.id)
                    put("title", note.title)
                    put("content", note.content)
                    put("createdAtMs", note.createdAtMs)
                    put("language", note.language)
                    put("source", note.source.name)
                    put("latencyMs", note.latencyMs)
                }
            )
        }
        val tmp = File(notesFile.parentFile, "notes.json.tmp")
        tmp.writeText(arr.toString(), Charsets.UTF_8)
        if (notesFile.exists()) notesFile.delete()
        if (!tmp.renameTo(notesFile)) {
            tmp.copyTo(notesFile, overwrite = true)
            tmp.delete()
        }
    }
}
