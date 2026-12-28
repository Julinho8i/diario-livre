package org.opendiario.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import org.opendiario.app.data.Attachment
import org.opendiario.app.data.AttachmentKind
import org.opendiario.app.data.JournalEntry
import org.opendiario.app.data.MoodCategory
import org.opendiario.app.intelligence.TextInsightsAnalyzer
import org.opendiario.app.media.MediaFiles
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private fun formatDateTime(millis: Long): String =
    SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(millis)

private fun tomorrowAt9Am(): Long {
    val cal = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, 1)
        set(Calendar.HOUR_OF_DAY, 9)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryEditorScreen(
    viewModel: JournalViewModel,
    existing: JournalEntry?,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var title by remember(existing?.id) { mutableStateOf(TextFieldValue(existing?.title.orEmpty())) }
    var body by remember(existing?.id) { mutableStateOf(TextFieldValue(existing?.body.orEmpty())) }
    var mood by remember(existing?.id) {
        mutableStateOf(existing?.moodCategory ?: MoodCategory.NEUTRO)
    }
    var reminderAt by remember(existing?.id) { mutableStateOf(existing?.reminderAt) }
    var reminderEnabled by remember(existing?.id) { mutableStateOf(existing?.reminderAt != null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordingFile by remember { mutableStateOf<File?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var playingPath by remember { mutableStateOf<String?>(null) }
    val pending = remember { mutableStateListOf<PendingAttachment>() }

    val existingAttachments: List<Attachment> by viewModel
        .attachments(existing?.id ?: 0L)
        .collectAsState(initial = emptyList())

    DisposableEffect(Unit) {
        onDispose {
            runCatching { recorder?.stop() }
            runCatching { recorder?.release() }
            runCatching { player?.release() }
        }
    }

    fun handlePicked(uri: Uri?, kind: AttachmentKind) {
        if (uri == null) return
        val mime = context.contentResolver.getType(uri)
        val file = MediaFiles.copyUriToInternal(
            context, uri, MediaFiles.extensionOf(mime)
        ) ?: return
        if (existing != null && existing.id != 0L) {
            viewModel.addAttachmentNow(existing.id, kind, file.absolutePath, mime)
        } else {
            pending += PendingAttachment(file.absolutePath, kind, mime)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> handlePicked(uri, AttachmentKind.IMAGE) }
    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> handlePicked(uri, AttachmentKind.VIDEO) }

    fun startRecording(file: File): Boolean = runCatching {
        val newRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION") MediaRecorder()
        }
        newRecorder.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = newRecorder
        true
    }.isSuccess

    val recordPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val file = MediaFiles.newAudioFile(context)
            if (startRecording(file)) {
                recordingFile = file
                isRecording = true
            }
        }
    }

    fun toggleRecording() {
        if (isRecording) {
            runCatching { recorder?.stop() }
            runCatching { recorder?.release() }
            recorder = null
            isRecording = false
            recordingFile?.let { file ->
                val item = PendingAttachment(
                    file.absolutePath, AttachmentKind.AUDIO, "audio/mp4"
                )
                if (existing != null && existing.id != 0L) {
                    viewModel.addAttachmentNow(
                        existing.id, AttachmentKind.AUDIO, item.path, item.mimeType
                    )
                } else {
                    pending += item
                }
            }
            recordingFile = null
        } else if (ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            val file = MediaFiles.newAudioFile(context)
            if (startRecording(file)) {
                recordingFile = file
                isRecording = true
            }
        } else {
            recordPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun togglePlayback(path: String) {
        if (playingPath == path) {
            runCatching { player?.stop() }
            runCatching { player?.release() }
            player = null
            playingPath = null
            return
        }
        runCatching { player?.release() }
        player = MediaPlayer().apply {
            setDataSource(path)
            setOnCompletionListener {
                player = null
                playingPath = null
                it.release()
            }
            prepare()
            start()
        }
        playingPath = path
    }

    val insights = remember(title.text, body.text) {
        TextInsightsAnalyzer.analyze(title.text + "\n" + body.text)
    }
    val now = System.currentTimeMillis()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "Nova entrada" else "Editar entrada") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    if (existing != null) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Excluir entrada")
                        }
                    }
                    IconButton(onClick = {
                        val entry = JournalEntry(
                            id = existing?.id ?: 0L,
                            title = title.text.trim(),
                            body = body.text.trim(),
                            mood = mood.name,
                            createdAt = existing?.createdAt ?: now,
                            reminderAt = if (reminderEnabled) reminderAt else null
                        )
                        viewModel.save(entry, pending.toList()) { onBack() }
                    }) {
                        Icon(Icons.Filled.Save, contentDescription = "Salvar")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Título") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text("Escreva sua reflexão…") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
            )

            Text("Categoria")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MoodCategory.entries.toList()) { category ->
                    FilterChip(
                        selected = mood == category,
                        onClick = { mood = category },
                        label = { Text(category.label) }
                    )
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Resumo local")
                    Text("Idioma provável: ${insights.likelyLanguage}")
                    Text("Palavras: ${insights.wordCount} · leitura ≈ ${insights.readingMinutes} min")
                    if (insights.topKeywords.isNotEmpty()) {
                        Text("Palavras-chave: ${insights.topKeywords.joinToString(", ")}")
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = reminderEnabled,
                    onCheckedChange = { enabled ->
                        reminderEnabled = enabled
                        if (enabled && reminderAt == null) {
                            reminderAt = now + 60 * 60 * 1000L
                        }
                    }
                )
                Text("Lembrar-me de escrever", Modifier.padding(start = 8.dp))
            }
            if (reminderEnabled) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        AssistChip(
                            onClick = { reminderAt = now + 60 * 60 * 1000L },
                            label = { Text("Daqui a 1 hora") }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = { reminderAt = tomorrowAt9Am() },
                            label = { Text("Amanhã, 9h") }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = { reminderAt = now + 7L * 24 * 60 * 60 * 1000 },
                            label = { Text("Em 7 dias") }
                        )
                    }
                }
                reminderAt?.let { Text("Lembrete: ${formatDateTime(it)}") }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                    Text(" Foto", Modifier.padding(start = 4.dp))
                }
                Button(onClick = {
                    videoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                    )
                }) {
                    Icon(Icons.Filled.Videocam, contentDescription = null)
                    Text(" Vídeo", Modifier.padding(start = 4.dp))
                }
                Button(onClick = ::toggleRecording) {
                    Icon(
                        if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = null
                    )
                    Text(if (isRecording) " Parar" else " Áudio", Modifier.padding(start = 4.dp))
                }
            }

            val allPaths = existingAttachments.map { it.path } + pending.map { it.path }
            if (allPaths.isNotEmpty()) {
                Text("Anexos (${allPaths.size})")
                allPaths.forEach { path ->
                    val isAudio = path.endsWith(".m4a", ignoreCase = true)
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            File(path).name,
                            Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        if (isAudio) {
                            IconButton(onClick = { togglePlayback(path) }) {
                                Icon(
                                    Icons.Filled.PlayArrow,
                                    contentDescription = "Tocar áudio"
                                )
                            }
                        }
                        val saved = existingAttachments.firstOrNull { it.path == path }
                        if (saved != null) {
                            IconButton(onClick = {
                                viewModel.deleteAttachment(saved.id, saved.path)
                            }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remover anexo")
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Excluir entrada?") },
            text = { Text("Esta ação remove a entrada e seus anexos.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.deleteEntry(existing)
                    onBack()
                }) { Text("Excluir") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") }
            }
        )
    }

    LaunchedEffect(existing?.id) {
        // Recarrega insights ao abrir uma entrada existente.
        insights.hashCode()
    }
}
