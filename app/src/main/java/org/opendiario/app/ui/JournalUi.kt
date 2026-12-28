package org.opendiario.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import org.opendiario.app.data.JournalEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface Screen {
    data object List : Screen
    data object Settings : Screen
    data class Editor(val entryId: Long?) : Screen
}

private fun formatDate(millis: Long): String =
    SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date(millis))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalApp(viewModel: JournalViewModel, initialEntryId: Long?) {
    var screen by remember { mutableStateOf<Screen>(Screen.List) }
    val context = LocalContext.current

    LaunchedEffect(initialEntryId) {
        if (initialEntryId != null && initialEntryId > 0) {
            screen = Screen.Editor(initialEntryId)
        }
    }

    // Pede permissão de notificações uma vez (Android 13+).
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    when (val current = screen) {
        is Screen.List -> EntryListScreen(
            viewModel = viewModel,
            onOpen = { screen = Screen.Editor(it) },
            onNew = { screen = Screen.Editor(null) },
            onSettings = { screen = Screen.Settings }
        )
        is Screen.Settings -> SettingsScreen(
            viewModel = viewModel,
            onBack = { screen = Screen.List }
        )
        is Screen.Editor -> {
            // id 0 = entrada nova (nenhuma linha no Room); demais carregam do banco.
            val existing by viewModel.entry(current.entryId ?: 0L)
                .collectAsState(initial = null)
            EntryEditorScreen(
                viewModel = viewModel,
                existing = existing,
                onBack = { screen = Screen.List }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryListScreen(
    viewModel: JournalViewModel,
    onOpen: (Long) -> Unit,
    onNew: () -> Unit,
    onSettings: () -> Unit
) {
    val entries by viewModel.entries.collectAsState()
    val query by viewModel.searchQuery.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Diário Livre") },
                actions = {
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Configurações")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onNew) {
                Icon(Icons.Filled.Add, contentDescription = "Nova entrada")
            }
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { viewModel.searchQuery.value = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text("Buscar nas entradas") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            )
            if (entries.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (query.isBlank()) {
                            "Nenhuma entrada ainda.\nToque em + para escrever a primeira."
                        } else {
                            "Nada encontrado para \"$query\"."
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(entries, key = { it.id }) { entry ->
                        Card(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onOpen(entry.id) }
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text(
                                    entry.title.ifBlank { "Sem título" },
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    entry.moodCategory.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (entry.body.isNotBlank()) {
                                    Text(
                                        entry.body.take(160),
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(top = 6.dp)
                                    )
                                }
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        formatDate(entry.updatedAt),
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    entry.reminderAt?.let { at ->
                                        Icon(
                                            Icons.Filled.Alarm,
                                            contentDescription = "Lembrete",
                                            modifier = Modifier.padding(end = 4.dp)
                                        )
                                        Text(
                                            formatDate(at),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: JournalViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val biometricEnabled by viewModel.biometricLock.collectAsState()
    var exportText by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null) {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(exportText.toByteArray(Charsets.UTF_8))
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Configurações") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Fingerprint,
                        contentDescription = null,
                        Modifier.padding(end = 12.dp)
                    )
                    Column(Modifier.weight(1f)) {
                        Text("Bloqueio biométrico", style = MaterialTheme.typography.titleMedium)
                        Text("Pedir biometria ao abrir o app")
                    }
                    Switch(
                        checked = biometricEnabled,
                        onCheckedChange = { viewModel.setBiometricLock(it) }
                    )
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Exportar diário", style = MaterialTheme.typography.titleMedium)
                    Text("Gera um único arquivo Markdown com todas as entradas.")
                    Button(onClick = {
                        scope.launch {
                            exportText = viewModel.exportMarkdown()
                            exportLauncher.launch("diario-livre.md")
                        }
                    }) { Text("Exportar em Markdown") }
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Saúde (sono e exercício)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Integração opcional futura via Health Connect, " +
                            "para sugerir reflexões a partir do sono e da atividade. " +
                            "Nenhum dado de saúde é coletado nesta versão."
                    )
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sobre", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Diário Livre é um projeto open-source local-first, " +
                            "construído do zero (clean-room). Seus dados ficam " +
                            "no aparelho; nada é enviado a servidores próprios."
                    )
                }
            }
        }
    }
}
