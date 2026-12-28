package org.opendiario.app.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class JournalRepository(context: Context) {
    private val db = JournalDatabase.get(context)
    private val entries = db.entryDao()
    private val attachments = db.attachmentDao()

    fun entriesFlow(query: String = ""): Flow<List<JournalEntry>> =
        if (query.isBlank()) entries.observeAll() else entries.search(query.trim())

    suspend fun allEntriesOnce(): List<JournalEntry> = entries.observeAll().first()

    suspend fun getEntry(id: Long): JournalEntry? = entries.getById(id)

    fun observeEntry(id: Long): Flow<JournalEntry?> = entries.observeById(id)

    fun observeAttachments(entryId: Long): Flow<List<Attachment>> =
        attachments.observeForEntry(entryId)

    suspend fun save(entry: JournalEntry): Long {
        val now = System.currentTimeMillis()
        val toSave = entry.copy(updatedAt = now)
        return if (toSave.id == 0L) entries.insert(toSave) else {
            entries.update(toSave); toSave.id
        }
    }

    suspend fun deleteEntry(id: Long) = entries.deleteById(id)

    suspend fun addAttachment(
        entryId: Long,
        kind: AttachmentKind,
        path: String,
        mimeType: String? = null
    ): Long = attachments.insert(
        Attachment(entryId = entryId, kind = kind.name, path = path, mimeType = mimeType)
    )

    suspend fun deleteAttachment(id: Long) = attachments.deleteById(id)
}
