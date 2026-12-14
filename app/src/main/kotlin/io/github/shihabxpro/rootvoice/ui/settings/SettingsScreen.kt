@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.shihabxpro.rootvoice.ui.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.shihabxpro.rootvoice.data.LlmProvider
import io.github.shihabxpro.rootvoice.data.SpeechLanguage
import io.github.shihabxpro.rootvoice.root.RootState

@Composable
fun SettingsScreen(
    state: SettingsUi,
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var revealKey by rememberSaveable { mutableStateOf(false) }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshPermissions() }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshPermissions() }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbar.showSnackbar(message)
        viewModel.consumeMessage()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("সেটিংস") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "ফিরুন")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { inner ->
        if (!state.loaded) {
            Box(
                modifier = Modifier.fillMaxSize().padding(inner),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val draft = state.draft
        val isGroq = draft.provider == LlmProvider.GROQ

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Section("মডেল") {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    LlmProvider.entries.forEachIndexed { index, provider ->
                        SegmentedButton(
                            selected = draft.provider == provider,
                            onClick = { viewModel.setProvider(provider) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = LlmProvider.entries.size,
                            ),
                            label = { Text(provider.label) },
                        )
                    }
                }

                OutlinedTextField(
                    value = if (isGroq) draft.groqApiKey else draft.geminiApiKey,
                    onValueChange = viewModel::setKey,
                    label = { Text(if (isGroq) "Groq API কী" else "Gemini API কী") },
                    placeholder = { Text(if (isGroq) "gsk_…" else "AIza…") },
                    singleLine = true,
                    visualTransformation = if (revealKey) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        TextButton(onClick = { revealKey = !revealKey }) {
                            Text(if (revealKey) "লুকাও" else "দেখাও")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = if (isGroq) draft.groqModel else draft.geminiModel,
                    onValueChange = viewModel::setModel,
                    label = { Text("মডেল") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Button(onClick = viewModel::save, modifier = Modifier.fillMaxWidth()) {
                    Text("সংরক্ষণ")
                }

                Text(
                    text = "কী শুধু এই ফোনের অ্যাপ স্টোরেজে থাকে, কোডে বা রিপোতে যায় না।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Section("কণ্ঠ ও শোনা") {
                SwitchRow(
                    title = "সবসময় শুনবে",
                    subtitle = "“${draft.wakeWord}” বললেই শুনব",
                    checked = draft.alwaysListening,
                    onCheckedChange = viewModel::setAlwaysListening,
                )
                HorizontalDivider()
                SwitchRow(
                    title = "উত্তর পড়ে শোনাবে",
                    subtitle = "প্রতিটি উত্তর ফোনের নিজের কণ্ঠে",
                    checked = draft.speakReplies,
                    onCheckedChange = viewModel::setSpeakReplies,
                )
                HorizontalDivider()

                Text("কথার ভাষা", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SpeechLanguage.entries.forEachIndexed { index, language ->
                        SegmentedButton(
                            selected = draft.speechLanguage == language,
                            onClick = { viewModel.setLanguage(language) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = SpeechLanguage.entries.size,
                            ),
                            label = { Text(language.label) },
                        )
                    }
                }

                if (draft.alwaysListening) {
                    OutlinedTextField(
                        value = draft.wakeWord,
                        onValueChange = viewModel::setWakeWord,
                        label = { Text("ডাকার নাম") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                OutlinedButton(
                    onClick = viewModel::testVoice,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("কণ্ঠ পরীক্ষা")
                }

                Text(
                    text = "বাংলা কণ্ঠ না শোনালে ফোনের Text-to-speech সেটিংসে বাংলা ভয়েস ইনস্টল করো।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Section("অনুমতি") {
                PermissionRow(
                    title = "মাইক",
                    status = if (state.micGranted) "অনুমতি আছে" else "কথা বলতে অনুমতি দরকার",
                    granted = state.micGranted,
                    actionLabel = if (state.micGranted) null else "অনুমতি",
                    onAction = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                )
                HorizontalDivider()

                PermissionRow(
                    title = "নোটিফিকেশন",
                    status = if (state.notificationsGranted) "চালু" else "শোনা চালু থাকলে দেখানোর জন্য",
                    granted = state.notificationsGranted,
                    actionLabel = if (state.notificationsGranted) {
                        null
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        "অনুমতি"
                    } else {
                        null
                    },
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                )
                HorizontalDivider()

                PermissionRow(
                    title = "অ্যাক্সেসিবিলিটি",
                    status = if (state.accessibility) {
                        "চালু — ব্যাক, হোম, সাম্প্রতিক কাজ করবে"
                    } else {
                        "ব্যাক, হোম, সাম্প্রতিকের জন্য দরকার"
                    },
                    granted = state.accessibility,
                    actionLabel = if (state.accessibility) "সেটিংস" else "চালু করো",
                    onAction = {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    },
                )
                HorizontalDivider()

                PermissionRow(
                    title = "অন্য অ্যাপের উপরে",
                    status = if (state.overlay) {
                        "অনুমতি আছে"
                    } else {
                        "পেছন থেকে অ্যাপ খুলতে দরকার"
                    },
                    granted = state.overlay,
                    actionLabel = if (state.overlay) null else "অনুমতি",
                    onAction = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}"),
                        )
                        runCatching { context.startActivity(intent) }.onFailure {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
                            }
                        }
                    },
                )
                HorizontalDivider()

                val rootGranted = state.rootState == RootState.GRANTED
                PermissionRow(
                    title = "রুট",
                    status = when (state.rootState) {
                        RootState.GRANTED -> "আছে — শেল কমান্ড চলবে"
                        RootState.DENIED -> "রুট ম্যানেজার অনুমতি দেয়নি"
                        RootState.UNAVAILABLE -> "su পাওয়া যায়নি"
                        RootState.UNKNOWN -> "যাচাই করা হয়নি"
                    },
                    granted = rootGranted,
                    actionLabel = "যাচাই",
                    onAction = viewModel::probeRoot,
                )
            }

            Section("উন্নত") {
                SwitchRow(
                    title = "ধ্বংসাত্মক কমান্ড আটকাও",
                    subtitle = "rm, dd, mkfs, pm uninstall ব্লক থাকবে",
                    checked = draft.safeMode,
                    onCheckedChange = viewModel::setSafeMode,
                )
                HorizontalDivider()
                Text("সিস্টেম প্রম্পট", style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    value = draft.systemPrompt,
                    onValueChange = viewModel::setPrompt,
                    minLines = 5,
                    maxLines = 10,
                    textStyle = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = viewModel::resetPrompt) {
                    Text("ডিফল্ট প্রম্পটে ফেরাও")
                }
            }

            Text(
                text = "রুটভয়েস 2.0.0 · Android ${Build.VERSION.RELEASE}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            )
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PermissionRow(
    title: String,
    status: String,
    granted: Boolean,
    actionLabel: String?,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        if (actionLabel != null) {
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}
