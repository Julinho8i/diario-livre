package org.opendiario.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import org.opendiario.app.ui.JournalApp
import org.opendiario.app.ui.JournalViewModel

class MainActivity : ComponentActivity() {

    private var initialEntryId: Long? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        initialEntryId = intent?.getLongExtra(EXTRA_OPEN_ENTRY_ID, 0L)?.takeIf { it > 0 }
        setContent {
            DiarioTheme {
                val vm: JournalViewModel = viewModel()
                val lockEnabled by vm.biometricLock.collectAsState()
                var unlocked by remember { mutableStateOf(false) }

                if (lockEnabled && !unlocked) {
                    LockScreen(onUnlock = { unlocked = true })
                } else {
                    JournalApp(vm, initialEntryId)
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        initialEntryId = intent.getLongExtra(EXTRA_OPEN_ENTRY_ID, 0L).takeIf { it > 0 }
        // Recompõe com a nova deep link do lembrete.
        recreate()
    }

    companion object {
        const val EXTRA_OPEN_ENTRY_ID = "open_entry_id"
    }
}

@Composable
private fun DiarioTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (dark) {
        darkColorScheme()
    } else {
        lightColorScheme()
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
private fun LockScreen(onUnlock: () -> Unit) {
    val activity = LocalContext.current as? ComponentActivity
    var message by remember { mutableStateOf<String?>(null) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Filled.Fingerprint,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            Text("Diário Livre bloqueado", style = MaterialTheme.typography.headlineSmall)
            message?.let {
                Text(it, Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.error)
            }
            Button(
                onClick = {
                    if (activity == null) {
                        onUnlock()
                        return@Button
                    }
                    showBiometricPrompt(
                        activity = activity,
                        onSuccess = onUnlock,
                        onError = { message = it }
                    )
                },
                modifier = Modifier.padding(top = 24.dp)
            ) { Text("Desbloquear") }
        }
    }
}

private fun showBiometricPrompt(
    activity: ComponentActivity,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val manager = BiometricManager.from(activity)
    val can = manager.canAuthenticate(
        BiometricManager.Authenticators.BIOMETRIC_WEAK
    )
    if (can != BiometricManager.BIOMETRIC_SUCCESS) {
        onError("Biometria não disponível neste aparelho.")
        return
    }
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt = BiometricPrompt(
        activity,
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(
                result: BiometricPrompt.AuthenticationResult
            ) {
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                onError(errString.toString())
            }

            override fun onAuthenticationFailed() {
                onError("Biometria não reconhecida. Tente de novo.")
            }
        }
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle("Desbloquear Diário Livre")
        .setSubtitle("Confirme sua biometria")
        .setNegativeButtonText("Cancelar")
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
        .build()
    prompt.authenticate(info)
}
