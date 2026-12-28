package org.opendiario.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.opendiario.app.data.AttachmentKind
import org.opendiario.app.data.JournalEntry
import org.opendiario.app.data.JournalRepository
import org.opendiario.app.data.SettingsRepository
import org.opendiario.app.export.MarkdownExporter
import org.opendiario.app.media.CompressImageWorker
import org.opendiario.app.reminder.ReminderScheduler
import java.io.File

data class PendingAttachment(
    val path: String,
    val kind: AttachmentKind,
    val mimeType: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class JournalViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = JournalRepository(app)
    private val settings = SettingsRepository(app)

    val searchQuery = MutableStateFlow("")

    val entries: StateFlow<List<JournalEntry>> = searchQuery
        .flatMapLatest { repository.entriesFlow(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val biometricLock: StateFlow<Boolean> =
        settings.biometricLock.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun entry(id: Long) = repository.observeEntry(id)
    fun attachments(id: Long) = repository.observeAttachments(id)

    fun save(
        entry: JournalEntry,
        pending: List<PendingAttachment>,
        onSaved: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val savedId = repository.save(entry)
            pending.forEach { item ->
                repository.addAttachment(savedId, item.kind, item.path, item.mimeType)
                if (item.kind == AttachmentKind.IMAGE) {
                    CompressImageWorker.enqueue(getApplication(), item.path)
                }
            }
            val reminderAt = entry.reminderAt
            if (reminderAt != null && reminderAt > System.currentTimeMillis()) {
                ReminderScheduler.schedule(
                    getApplication(),
                    savedId,
                    entry.title,
                    reminderAt
                )
            } else {
                ReminderScheduler.cancel(getApplication(), savedId)
            }
            onSaved(savedId)
        }
    }

    fun addAttachmentNow(
        entryId: Long,
        kind: AttachmentKind,
        path: String,
        mimeType: String?
    ) {
        viewModelScope.launch {
            repository.addAttachment(entryId, kind, path, mimeType)
            if (kind == AttachmentKind.IMAGE) {
                CompressImageWorker.enqueue(getApplication(), path)
            }
        }
    }

    fun deleteAttachment(id: Long, path: String) {
        viewModelScope.launch {
            repository.deleteAttachment(id)
            runCatching { File(path).delete() }
        }
    }

    fun deleteEntry(entry: JournalEntry) {
        viewModelScope.launch {
            val files = repository.observeAttachments(entry.id).first()
            files.forEach { runCatching { File(it.path).delete() } }
            ReminderScheduler.cancel(getApplication(), entry.id)
            repository.deleteEntry(entry.id)
        }
    }

    suspend fun exportMarkdown(): String =
        MarkdownExporter.allToMarkdown(repository.allEntriesOnce())

    fun setBiometricLock(enabled: Boolean) {
        viewModelScope.launch { settings.setBiometricLock(enabled) }
    }
}
