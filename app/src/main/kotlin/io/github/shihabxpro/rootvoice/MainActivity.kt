package io.github.shihabxpro.rootvoice

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import io.github.shihabxpro.rootvoice.ui.chat.ChatScreen
import io.github.shihabxpro.rootvoice.ui.chat.ChatViewModel
import io.github.shihabxpro.rootvoice.ui.settings.SettingsScreen
import io.github.shihabxpro.rootvoice.ui.settings.SettingsViewModel
import io.github.shihabxpro.rootvoice.ui.theme.RootVoiceTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as RootVoiceApp).container
        setContent {
            RootVoiceTheme {
                RootVoiceNav(container)
            }
        }
    }
}

@Composable
private fun RootVoiceNav(container: AppContainer) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = "chat") {
        composable("chat") {
            val viewModel: ChatViewModel = viewModel(factory = chatFactory(container))
            val state by viewModel.ui.collectAsStateWithLifecycle()
            val context = LocalContext.current

            val micPermission = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { granted ->
                if (granted) viewModel.startListening()
            }

            LaunchedEffect(Unit) { viewModel.refreshEnvironment() }

            ChatScreen(
                state = state,
                onInputChange = viewModel::onInputChange,
                onSend = viewModel::send,
                onMicClick = {
                    when {
                        state.listening -> viewModel.stopListening()
                        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                            PackageManager.PERMISSION_GRANTED -> viewModel.startListening()

                        else -> micPermission.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                onStopSpeech = viewModel::stopSpeech,
                onRunCommand = viewModel::runCommand,
                onDismissCommand = viewModel::dismissCommand,
                onSpeak = viewModel::speak,
                onDismissBanner = viewModel::dismissBanner,
                onRetry = viewModel::retry,
                onOpenSettings = {
                    viewModel.stopListening()
                    navController.navigate("settings")
                },
            )
        }

        composable("settings") {
            val viewModel: SettingsViewModel = viewModel(factory = settingsFactory(container))
            SettingsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }
    }
}

private fun chatFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
    initializer { ChatViewModel(container) }
}

private fun settingsFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
    initializer { SettingsViewModel(container) }
}
