package io.github.shihabxpro.rootvoice.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shihabxpro.rootvoice.R
import io.github.shihabxpro.rootvoice.root.CommandGuard
import io.github.shihabxpro.rootvoice.root.RootState
import io.github.shihabxpro.rootvoice.ui.common.Dot
import io.github.shihabxpro.rootvoice.ui.common.StatusChip
import io.github.shihabxpro.rootvoice.ui.theme.Ink

@Composable
fun ChatScreen(
    state: ChatUiState,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onMicClick: () -> Unit,
    onStopSpeech: () -> Unit,
    onRunCommand: (Long) -> Unit,
    onDismissCommand: (Long) -> Unit,
    onSpeak: (String) -> Unit,
    onDismissBanner: () -> Unit,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink.Background)
            .statusBarsPadding(),
    ) {
        Header(state = state, onOpenSettings = onOpenSettings, onStopSpeech = onStopSpeech)

        state.banner?.let { banner ->
            Banner(text = banner, onDismiss = onDismissBanner)
        }

        val listState = rememberLazyListState()
        LaunchedEffect(state.messages.size, state.busy) {
            if (state.messages.isNotEmpty()) {
                listState.animateScrollToItem(state.messages.lastIndex)
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            if (state.messages.isEmpty()) {
                EmptyState(onExample = onInputChange)
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(items = state.messages, key = { it.id }) { message ->
                        MessageRow(
                            message = message,
                            onRunCommand = onRunCommand,
                            onDismissCommand = onDismissCommand,
                            onSpeak = onSpeak,
                            onRetry = onRetry,
                        )
                    }
                    if (state.busy) {
                        item { ThinkingRow() }
                    }
                }
            }

            if (state.busy && state.messages.isEmpty()) {
                ThinkingRow(modifier = Modifier.padding(horizontal = 16.dp))
            }
        }

        Composer(
            state = state,
            onInputChange = onInputChange,
            onSend = onSend,
            onMicClick = onMicClick,
        )
    }
}

@Composable
private fun Header(
    state: ChatUiState,
    onOpenSettings: () -> Unit,
    onStopSpeech: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "রুটভয়েস",
                style = MaterialTheme.typography.titleLarge,
                color = Ink.Text,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusChip(label = rootLabel(state.rootState), color = rootColor(state.rootState))
                StatusChip(
                    label = buildString {
                        append(state.settings.provider.wireName)
                        append(" · ")
                        append(state.settings.activeModel.take(16))
                    },
                    color = if (state.settings.isConfigured()) Ink.Signal else Ink.Amber,
                )
                if (state.speaking) {
                    StatusChip(
                        label = "থামাও",
                        color = Ink.Amber,
                        modifier = Modifier.clickable { onStopSpeech() },
                    )
                }
            }
        }
        IconButton(onClick = onOpenSettings) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "সেটিংস",
                tint = Ink.Muted,
            )
        }
    }
}

@Composable
private fun Banner(text: String, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Ink.Danger.copy(alpha = 0.12f))
            .border(1.dp, Ink.Danger.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = Ink.Text,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Filled.Close, contentDescription = "বন্ধ", tint = Ink.Muted, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun EmptyState(onExample: (String) -> Unit) {
    val examples = listOf(
        "ব্যাটারি, র‍্যাম আর স্টোরেজের অবস্থা দেখাও",
        "সবচেয়ে বেশি জায়গা নিচ্ছে কোন ফোল্ডারগুলো?",
        "এই ফোনের CPU আর কার্নেল কী?",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "শুরু করুন",
                style = MaterialTheme.typography.displaySmall,
                color = Ink.Text,
            )
            Text(
                text = "রুট শেল আর তোমার নিজের কণ্ঠ — দুটোই এই ফোনে। প্রশ্ন করো, অ্যাপ দরকার হলে কমান্ড প্রস্তাব করবে; চালানোর আগে অনুমতি নেবে।",
                style = MaterialTheme.typography.bodyMedium,
                color = Ink.Muted,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            examples.forEach { example ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Ink.Surface)
                        .border(1.dp, Ink.Line, RoundedCornerShape(10.dp))
                        .clickable { onExample(example) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "›",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Ink.Signal,
                        fontFamily = FontFamily.Monospace,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = example,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ink.Text,
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageRow(
    message: ChatMessageUi,
    onRunCommand: (Long) -> Unit,
    onDismissCommand: (Long) -> Unit,
    onSpeak: (String) -> Unit,
    onRetry: () -> Unit,
) {
    when (message.author) {
        Author.USER -> Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp))
                    .background(Ink.Signal.copy(alpha = 0.14f))
                    .border(
                        width = 1.dp,
                        color = Ink.Signal.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp),
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Ink.Text,
                )
            }
        }

        Author.ASSISTANT -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(Ink.Signal.copy(alpha = 0.5f)),
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Ink.Text,
                )
                message.command?.let { command ->
                    CommandCard(
                        command = command,
                        onRun = { onRunCommand(message.id) },
                        onDismiss = { onDismissCommand(message.id) },
                    )
                }
                TextButton(
                    onClick = { onSpeak(message.text) },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                ) {
                    Text(
                        text = "শোনাও",
                        style = MaterialTheme.typography.labelSmall,
                        color = Ink.Muted,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }

        Author.SYSTEM -> Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Ink.Surface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Dot(Ink.Danger, size = 6)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = Ink.Danger,
                )
            }
            TextButton(
                onClick = onRetry,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                modifier = Modifier.padding(start = 16.dp),
            ) {
                Text(
                    text = "আবার চেষ্টা",
                    style = MaterialTheme.typography.labelSmall,
                    color = Ink.Signal,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}

@Composable
private fun CommandCard(
    command: CommandUi,
    onRun: () -> Unit,
    onDismiss: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Ink.Surface)
            .border(1.dp, Ink.Line, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "শেল",
                style = MaterialTheme.typography.labelSmall,
                color = Ink.Muted,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                text = CommandGuard.describe(command.risk),
                style = MaterialTheme.typography.labelSmall,
                color = when (command.risk) {
                    CommandGuard.Risk.LOW -> Ink.Muted
                    CommandGuard.Risk.ATTENTION -> Ink.Amber
                    CommandGuard.Risk.DESTRUCTIVE -> Ink.Danger
                },
                fontFamily = FontFamily.Monospace,
            )
        }

        Text(
            text = command.script,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 19.sp),
            color = Ink.Code,
            fontFamily = FontFamily.Monospace,
        )

        when (command.status) {
            CommandStatus.PROPOSED -> Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onRun, contentPadding = PaddingValues(horizontal = 10.dp)) {
                    Text("চালান", style = MaterialTheme.typography.labelLarge, color = Ink.OnSignal)
                }
                TextButton(onClick = onDismiss, contentPadding = PaddingValues(horizontal = 10.dp)) {
                    Text("বাতিল", style = MaterialTheme.typography.labelLarge, color = Ink.Muted)
                }
            }

            CommandStatus.RUNNING -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Dot(Ink.Amber, size = 6)
                Text(
                    text = "চলছে…",
                    style = MaterialTheme.typography.labelSmall,
                    color = Ink.Muted,
                    fontFamily = FontFamily.Monospace,
                )
            }

            CommandStatus.DONE, CommandStatus.FAILED -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (command.status == CommandStatus.DONE) "আউটপুট" else "ব্যর্থ",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (command.status == CommandStatus.DONE) Ink.Muted else Ink.Danger,
                    fontFamily = FontFamily.Monospace,
                )
                Text(
                    text = command.output.orEmpty().take(4_000),
                    style = MaterialTheme.typography.bodySmall,
                    color = Ink.Text,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 16,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            CommandStatus.BLOCKED -> Text(
                text = command.output ?: "আটকে দেওয়া হয়েছে",
                style = MaterialTheme.typography.bodySmall,
                color = Ink.Amber,
            )

            CommandStatus.DISMISSED -> Text(
                text = "বাতিল করা হয়েছে",
                style = MaterialTheme.typography.labelSmall,
                color = Ink.Muted,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

@Composable
private fun ThinkingRow(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Ink.Surface)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Dot(Ink.Signal, size = 6)
        Text(
            text = "ভাবছি…",
            style = MaterialTheme.typography.labelSmall,
            color = Ink.Muted,
            fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
private fun Composer(
    state: ChatUiState,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onMicClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (state.listening) {
            Text(
                text = state.partial.ifBlank { "শুনছি…" },
                style = MaterialTheme.typography.bodySmall,
                color = Ink.Signal,
                modifier = Modifier.padding(start = 8.dp, bottom = 6.dp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Ink.Surface)
                .border(1.dp, Ink.Line, RoundedCornerShape(18.dp))
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Box(modifier = Modifier.weight(1f).padding(vertical = 10.dp)) {
                if (state.input.isEmpty()) {
                    Text(
                        text = "কমান্ড বা প্রশ্ন লিখুন…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Ink.Muted,
                    )
                }
                BasicTextField(
                    value = state.input,
                    onValueChange = onInputChange,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ink.Text),
                    cursorBrush = SolidColor(Ink.Signal),
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            IconButton(onClick = onMicClick, modifier = Modifier.size(40.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_mic),
                    contentDescription = "মাইক",
                    tint = if (state.listening) Ink.Danger else Ink.Muted,
                    modifier = Modifier.size(20.dp),
                )
            }

            FilledIconButton(
                onClick = onSend,
                enabled = state.input.isNotBlank() && !state.busy,
                modifier = Modifier.size(40.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Ink.Signal,
                    contentColor = Ink.OnSignal,
                    disabledContainerColor = Ink.SurfaceHigh,
                    disabledContentColor = Ink.Muted,
                ),
            ) {
                Icon(
                    imageVector = Icons.Filled.Send,
                    contentDescription = "পাঠান",
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = buildString {
                append(if (state.sttReady) "STT ✓" else "STT —")
                append("   ")
                append(if (state.piperReady) "Piper ✓" else "Piper —")
                append("   ")
                append(if (state.settings.safeMode) "safe" else "unrestricted")
            },
            style = MaterialTheme.typography.labelSmall,
            color = Ink.Muted.copy(alpha = 0.7f),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Normal,
            modifier = Modifier.padding(start = 8.dp, top = 6.dp),
        )
    }
}

private fun rootLabel(state: RootState): String = when (state) {
    RootState.GRANTED -> "root"
    RootState.DENIED -> "root নেই"
    RootState.UNAVAILABLE -> "su নেই"
    RootState.UNKNOWN -> "root ?"
}

private fun rootColor(state: RootState) = when (state) {
    RootState.GRANTED -> Ink.Signal
    RootState.DENIED -> Ink.Amber
    RootState.UNAVAILABLE -> Ink.Danger
    RootState.UNKNOWN -> Ink.Muted
}
