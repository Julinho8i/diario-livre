package org.opendiario.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Categorias de reflexão próprias (não reutiliza textos/marcas de terceiros). */
enum class MoodCategory(val label: String) {
    NEUTRO("Sem categoria"),
    REFLEXAO("Reflexão diária"),
    ATENCAO_PLENA("Atenção plena"),
    CRIATIVIDADE("Criatividade"),
    SAUDE("Saúde e bem-estar"),
    PRODUTIVIDADE("Produtividade"),
    CRESCIMENTO("Crescimento pessoal"),
    HISTORIA("História de vida")
}

enum class AttachmentKind { IMAGE, AUDIO, VIDEO, OTHER }

@Entity(tableName = "entries")
data class JournalEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val mood: String = MoodCategory.NEUTRO.name,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /** Epoch millis do lembrete; null = sem lembrete. */
    val reminderAt: Long? = null
) {
    val moodCategory: MoodCategory
        get() = runCatching { MoodCategory.valueOf(mood) }.getOrDefault(MoodCategory.NEUTRO)
}

@Entity(
    tableName = "attachments",
    foreignKeys = [
        ForeignKey(
            entity = JournalEntry::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("entryId")]
)
data class Attachment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryId: Long,
    val kind: String,
    /** Caminho absoluto dentro do armazenamento interno do app. */
    val path: String,
    val mimeType: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val attachmentKind: AttachmentKind
        get() = runCatching { AttachmentKind.valueOf(kind) }.getOrDefault(AttachmentKind.OTHER)
}
