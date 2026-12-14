package io.github.shihabxpro.rootvoice.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.shihabxpro.rootvoice.data.LlmProvider
import io.github.shihabxpro.rootvoice.data.TtsEngineChoice
import io.github.shihabxpro.rootvoice.root.RootState
import io.github.shihabxpro.rootvoice.ui.common.FieldLabel
import io.github.shihabxpro.rootvoice.ui.common.LabelledRow
import io.github.shihabxpro.rootvoice.ui.common.SectionCard
import io.github.shihabxpro.rootvoice.ui.common.ThinProgress
import io.github.shihabxpro.rootvoice.ui.theme.Ink

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink.Background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { SettingsHeader(onBack) }

        state.notice?.let { notice ->
            item {
                Text(
                    text = notice,
                    style = MaterialTheme.typography.bodySmall,
                    color = Ink.Amber,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }

        state.download?.let { download ->
            item {
                SectionCard(title = "চলছে") {
                    ThinProgress(
                        fraction = download.fraction,
                        note = "${download.label} — ${download.note}",
                    )
                }
            }
        }

        item { ModelSection(state, viewModel) }
        item { VoiceSection(state, viewModel) }
        item { SecuritySection(state, viewModel) }
        item { DeviceSection(state, viewModel) }
        item {
            Text(
                text = "API কী এই ডিভাইসের অ্যাপ-স্টোরেজেই থাকে; রুট থাকা অ্যাপ সেটি পড়তে পারে। " +
                    "Piper ভয়েস শেরপা-অনএক্সের মাধ্যমে চলে, তাই লাইসেন্স আলাদা করে দেখে নিন।",
                style = MaterialTheme.typography.bodySmall,
                color = Ink.Muted.copy(alpha = 0.8f),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun SettingsHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "←",
            style = MaterialTheme.typography.titleLarge,
            color = Ink.Muted,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { onBack() }
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text("সেটিংস", style = MaterialTheme.typography.titleLarge, color = Ink.Text)
            Text(
                "মডেল · কণ্ঠ · নিরাপত্তা",
                style = MaterialTheme.typography.bodySmall,
                color = Ink.Muted,
            )
        }
    }
}

@Composable
private fun ModelSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    SectionCard(title = "মডেল") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProviderChip("Groq", state.provider == LlmProvider.GROQ) {
                viewModel.onProviderChange(LlmProvider.GROQ)
            }
            ProviderChip("Gemini", state.provider == LlmProvider.GEMINI) {
                viewModel.onProviderChange(LlmProvider.GEMINI)
            }
        }

        when (state.provider) {
            LlmProvider.GROQ -> {
                SettingField(
                    label = "GROQ API KEY",
                    value = state.groqKey,
                    onValueChange = viewModel::onGroqKeyChange,
                    placeholder = "gsk_…",
                    secret = true,
                )
                SettingField(
                    label = "মডেল",
                    value = state.groqModel,
                    onValueChange = viewModel::onGroqModelChange,
                    placeholder = LlmProvider.GROQ.defaultModel,
                )
            }

            LlmProvider.GEMINI -> {
                SettingField(
                    label = "GEMINI API KEY",
                    value = state.geminiKey,
                    onValueChange = viewModel::onGeminiKeyChange,
                    placeholder = "AIza…",
                    secret = true,
                )
                SettingField(
                    label = "মডেল",
                    value = state.geminiModel,
                    onValueChange = viewModel::onGeminiModelChange,
                    placeholder = LlmProvider.GEMINI.defaultModel,
                )
            }
        }

        SettingField(
            label = "সিস্টেম প্রম্পট",
            value = state.systemPrompt,
            onValueChange = viewModel::onSystemPromptChange,
            placeholder = "তুমি …",
            singleLine = false,
            minLines = 4,
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = viewModel::save,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Ink.Signal,
                    contentColor = Ink.OnSignal,
                ),
            ) {
                Text("সংরক্ষণ", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.width(12.dp))
            Text(
                if (state.provider == LlmProvider.GROQ) "groq.com" else "ai.google.dev",
                style = MaterialTheme.typography.labelSmall,
                color = Ink.Muted,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

@Composable
private fun VoiceSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    SectionCard(title = "কণ্ঠ ও কথা") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProviderChip("স্বয়ংক্রিয়", state.ttsChoice == TtsEngineChoice.AUTO) {
                viewModel.onTtsChoiceChange(TtsEngineChoice.AUTO)
            }
            ProviderChip("Android", state.ttsChoice == TtsEngineChoice.ANDROID) {
                viewModel.onTtsChoiceChange(TtsEngineChoice.ANDROID)
            }
            ProviderChip("Piper", state.ttsChoice == TtsEngineChoice.PIPER) {
                viewModel.onTtsChoiceChange(TtsEngineChoice.PIPER)
            }
        }

        Text(
            text = "Piper অফলাইনে চলে, ইংরেজি ভয়েসে। বাংলা লেখা স্বয়ংক্রিয়ভাবে ফোনের নিজের কণ্ঠে যাবে।",
            style = MaterialTheme.typography.bodySmall,
            color = Ink.Muted,
        )

        viewModel.voices.forEach { voice ->
            val installed = state.installedVoices.contains(voice.id)
            val selected = state.ttsVoiceId == voice.id
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .border(
                        1.dp,
                        if (selected) Ink.Signal.copy(alpha = 0.5f) else Ink.Line,
                        RoundedCornerShape(10.dp),
                    )
                    .background(if (selected) Ink.Signal.copy(alpha = 0.06f) else Ink.Background.copy(alpha = 0.35f))
                    .clickable { if (installed) viewModel.onVoiceSelected(voice.id) }
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = voice.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Ink.Text,
                        )
                        Text(
                            text = "${voice.sizeMb} MB · ${if (installed) "ইনস্টল করা" else "ইনস্টল করা নেই"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (installed) Ink.Signal else Ink.Muted,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    if (installed) {
                        TextButton(onClick = { viewModel.removeVoice(voice.id) }) {
                            Text("মুছুন", style = MaterialTheme.typography.labelSmall, color = Ink.Muted)
                        }
                    } else {
                        Button(
                            onClick = { viewModel.downloadVoice(voice) },
                            enabled = state.download == null,
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Ink.SurfaceHigh,
                                contentColor = Ink.Text,
                                disabledContainerColor = Ink.SurfaceHigh,
                                disabledContentColor = Ink.Muted,
                            ),
                        ) {
                            Text("ডাউনলোড", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FieldLabel("গতি — ${"%.1f".format(state.speed)}×")
            Slider(
                value = state.speed,
                onValueChange = viewModel::onSpeedChange,
                onValueChangeFinished = { viewModel.onSpeedChangeFinished(state.speed) },
                valueRange = 0.5f..2.0f,
                steps = 5,
                colors = SliderDefaults.colors(
                    thumbColor = Ink.Signal,
                    activeTrackColor = Ink.Signal,
                    inactiveTrackColor = Ink.SurfaceHigh,
                    activeTickColor = Ink.Background,
                    inactiveTickColor = Ink.Muted,
                ),
            )
        }

        ToggleRow(
            title = "উত্তর পড়ে শোনাও",
            subtitle = "প্রতিটি উত্তর আসার পর কণ্ঠে শোনাবে",
            checked = state.speakReplies,
            onCheckedChange = viewModel::onSpeakRepliesChange,
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = viewModel::testVoice,
                enabled = !state.busy,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Ink.SurfaceHigh,
                    contentColor = Ink.Text,
                ),
            ) {
                Text("কণ্ঠ পরীক্ষা", style = MaterialTheme.typography.labelSmall)
            }
        }

        Spacer(Modifier.size(2.dp))
        FieldLabel("VOSK STT")
        Text(
            text = if (state.sttReady) "মডেল প্রস্তুত" else "মডেল ডাউনলোড করা হয়নি",
            style = MaterialTheme.typography.bodySmall,
            color = if (state.sttReady) Ink.Signal else Ink.Muted,
        )
        SettingField(
            label = "মডেল URL",
            value = state.sttModelUrl,
            onValueChange = viewModel::onSttUrlChange,
            placeholder = "https://…/vosk-model.zip",
        )
        Button(
            onClick = viewModel::downloadSttModel,
            enabled = state.download == null,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Ink.SurfaceHigh,
                contentColor = Ink.Text,
                disabledContainerColor = Ink.SurfaceHigh,
                disabledContentColor = Ink.Muted,
            ),
        ) {
            Text(
                if (state.sttReady) "আবার ডাউনলোড" else "STT মডেল ডাউনলোড",
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun SecuritySection(state: SettingsUiState, viewModel: SettingsViewModel) {
    SectionCard(title = "নিরাপত্তা") {
        ToggleRow(
            title = "শেল কমান্ড প্রস্তাব",
            subtitle = "মডেল ডিভাইসের কমান্ড দিতে পারবে",
            checked = state.allowShell,
            onCheckedChange = viewModel::onAllowShellChange,
        )
        ToggleRow(
            title = "শুধু-পাঠ্য মোড",
            subtitle = "পড়া-যাচাই কমান্ড ছাড়া বাকি সব আটকে দেয়",
            checked = state.safeMode,
            onCheckedChange = viewModel::onSafeModeChange,
        )
        Text(
            text = "প্রতিটি কমান্ড চালানোর আগে অ্যাপ আলাদা অনুমতি চায় — টগল বন্ধ থাকলেও।",
            style = MaterialTheme.typography.bodySmall,
            color = Ink.Muted,
        )
    }
}

@Composable
private fun DeviceSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    SectionCard(title = "ডিভাইস") {
        LabelledRow("রুট", rootLabel(state.rootState))
        LabelledRow("প্যাকেজ", "io.github.shihabxpro.rootvoice")
        LabelledRow("কণ্ঠ", state.ttsChoice.wireName)
        LabelledRow("ভয়েস", state.ttsVoiceId.ifBlank { "—" })
        TextButton(onClick = viewModel::checkRoot, contentPadding = PaddingValues(horizontal = 2.dp)) {
            Text(
                text = if (state.busy) "যাচাই হচ্ছে…" else "রুট যাচাই",
                style = MaterialTheme.typography.labelSmall,
                color = Ink.Signal,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

@Composable
private fun ProviderChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        shape = RoundedCornerShape(8.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Ink.SurfaceHigh,
            labelColor = Ink.Muted,
            selectedContainerColor = Ink.Signal.copy(alpha = 0.18f),
            selectedLabelColor = Ink.Signal,
        ),
    )
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = Ink.Text)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Ink.Muted,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Ink.OnSignal,
                checkedTrackColor = Ink.Signal,
                uncheckedThumbColor = Ink.Muted,
                uncheckedTrackColor = Ink.SurfaceHigh,
            ),
        )
    }
}

@Composable
private fun SettingField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    secret: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(label)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(placeholder, style = MaterialTheme.typography.bodySmall, color = Ink.Muted.copy(alpha = 0.6f))
            },
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            textStyle = MaterialTheme.typography.bodyMedium,
            singleLine = singleLine,
            minLines = minLines,
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Ink.Signal.copy(alpha = 0.7f),
                unfocusedBorderColor = Ink.Line,
                focusedTextColor = Ink.Text,
                unfocusedTextColor = Ink.Text,
                cursorColor = Ink.Signal,
                focusedContainerColor = Ink.SurfaceHigh,
                unfocusedContainerColor = Ink.SurfaceHigh,
            ),
        )
    }
}

private fun rootLabel(state: RootState): String = when (state) {
    RootState.GRANTED -> "অনুমতি আছে"
    RootState.DENIED -> "অনুমতি নেই"
    RootState.UNAVAILABLE -> "su নেই"
    RootState.UNKNOWN -> "যাচাই হয়নি"
}
