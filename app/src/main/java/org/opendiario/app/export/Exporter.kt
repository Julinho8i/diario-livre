package org.opendiario.app.export

import org.opendiario.app.data.JournalEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Exportação independente de formato proprietário: Markdown legível. */
object MarkdownExporter {
    private val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR"))

    fun entryToMarkdown(entry: JournalEntry): String = buildString {
        append("# ").append(entry.title.ifBlank { "Sem título" }).append("\n\n")
        append("_").append(dateFormat.format(Date(entry.createdAt)))
        append(" · ").append(entry.moodCategory.label).append("_\n\n")
        append(entry.body).append("\n")
    }

    fun allToMarkdown(entries: List<JournalEntry>): String =
        entries.joinToString(separator = "\n---\n\n") { entryToMarkdown(it) }
}
