package io.github.shihabxpro.rootvoice

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.github.shihabxpro.rootvoice.assistant.ListeningService
import io.github.shihabxpro.rootvoice.ui.home.HomeScreen
import io.github.shihabxpro.rootvoice.ui.home.HomeViewModel
import io.github.shihabxpro.rootvoice.ui.settings.SettingsScreen
import io.github.shihabxpro.rootvoice.ui.settings.SettingsViewModel
import io.github.shihabxpro.rootvoice.ui.theme.RootVoiceTheme

class MainActivity : ComponentActivity() {

    private lateinit var container: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        container = (application as RootVoiceApp).container
        setContent {
            RootVoiceTheme {
                RootVoiceNav(container)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        container.engine.refreshUiPermissions()
        resumeWakeWord()
    }

    /**
     * Always-listening is a setting, but Android only lets us start a
     * microphone foreground service while the app is visible. Starting it here
     * makes the toggle survive leaving and re-entering the app.
     */
    private fun resumeWakeWord() {
        if (!container.engine.state.value.alwaysListening) return
        if (ListeningService.running) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return
        ListeningService.start(this)
    }
}

@Composable
private fun RootVoiceNav(container: AppContainer) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            val viewModel: HomeViewModel = viewModel(factory = homeFactory(container))
            val state by viewModel.state.collectAsStateWithLifecycle()
            val context = LocalContext.current

            val micPermission = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { granted ->
                if (granted) {
                    ListeningService.talk(context)
                } else {
                    viewModel.report("মাইক অনুমতি ছাড়া কথা শোনা যাবে না")
                }
            }

            HomeScreen(
                state = state,
                onSend = viewModel::send,
                onMic = {
                    when {
                        state.listening -> ListeningService.stop(context)
                        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                            PackageManager.PERMISSION_GRANTED -> ListeningService.talk(context)

                        else -> micPermission.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                onStopSpeaking = viewModel::stopSpeaking,
                onUndo = viewModel::undo,
                onConfirmShell = viewModel::confirmShell,
                onCancelShell = viewModel::cancelShell,
                onRetry = viewModel::retry,
                onOpenSettings = {
                    navController.navigate("settings")
                },
            )
        }

        composable("settings") {
            val viewModel: SettingsViewModel = viewModel(factory = settingsFactory(container))
            val state by viewModel.ui.collectAsStateWithLifecycle()

            SettingsScreen(
                state = state,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }
    }
}

private fun homeFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
    initializer { HomeViewModel(container) }
}

private fun settingsFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
    initializer { SettingsViewModel(container) }
}
