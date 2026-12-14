package io.github.shihabxpro.rootvoice.ui.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.shihabxpro.rootvoice.R
import io.github.shihabxpro.rootvoice.assistant.AssistantState
import io.github.shihabxpro.rootvoice.assistant.PendingShell
import io.github.shihabxpro.rootvoice.assistant.ReceiptUi

@Composable
fun HomeScreen(
    state: AssistantState,
    onSend: (String) -> Unit,
    onMic: () -> Unit,
    onStopSpeaking: () -> Unit,
    onUndo: (Long) -> Unit,
    onConfirmShell: () -> Unit,
    onCancelShell: () -> Unit,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .imePadding()
                .padding(horizontal = 20.dp),
        ) {
            Header(state, onOpenSettings)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(8.dp))

                if (!state.configured) {
                    AssistChip(
                        onClick = onOpenSettings,
                        label = { Text("API কী দরকার") },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Warning,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                }

                VoiceStage(
                    state = state,
                    onMic = onMic,
                    onStopSpeaking = onStopSpeaking,
                    onRetry = onRetry,
                    onOpenSettings = onOpenSettings,
                )

                state.pending?.let { pending ->
                    Spacer(Modifier.height(18.dp))
                    ShellCard(pending, onConfirmShell, onCancelShell)
                }

                if (state.receipts.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.receipts.forEach { receipt ->
                            ReceiptCard(receipt, onUndo)
                        }
                    }
                }

                if (state.reply.isBlank() &&
                    state.transcript.isBlank() &&
                    !state.busy &&
                    state.error == null &&
                    state.receipts.isEmpty()
                ) {
                    Spacer(Modifier.height(22.dp))
                    Suggestions(onSend)
                }

                Spacer(Modifier.height(16.dp))
            }

            Composer(busy = state.busy, onSend = onSend)
        }
    }
}

@Composable
private fun Header(state: AssistantState, onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "রুটভয়েস",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = state.engineLabel.ifBlank { "বাংলা ভয়েস সহকারী" },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onOpenSettings) {
            Icon(Icons.Filled.Settings, contentDescription = "সেটিংস")
        }
    }
}

@Composable
private fun VoiceStage(
    state: AssistantState,
    onMic: () -> Unit,
    onStopSpeaking: () -> Unit,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (state.transcript.isNotBlank()) {
            Text(
                text = "তুমি",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = state.transcript,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(22.dp))
        } else if (state.reply.isBlank() && !state.busy) {
            Spacer(Modifier.height(14.dp))
            Text(
                text = "কী করতে হবে বলো",
                style = MaterialTheme.typography.displaySmall,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (state.alwaysListening) {
                    "“${state.wakeWord}” বলে ডাকো, তারপর কাজটা বলো"
                } else {
                    "মাইক চাপো, অথবা নিচে লিখে পাঠাও"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(26.dp))
        }

        ListenOrb(
            listening = state.listening,
            busy = state.busy,
            onClick = onMic,
        )

        Spacer(Modifier.height(14.dp))
        StatusCaption(state, onStopSpeaking)

        if (state.reply.isNotBlank() && !state.busy) {
            Spacer(Modifier.height(20.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = state.reply,
                    modifier = Modifier.padding(20.dp),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }

        state.error?.let { message ->
            Spacer(Modifier.height(16.dp))
            ErrorCard(
                message = message,
                onRetry = if (state.configured) onRetry else null,
                onSettings = onOpenSettings,
            )
        }
    }
}

@Composable
private fun ListenOrb(
    listening: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val fill = when {
        busy -> scheme.secondaryContainer
        listening -> scheme.primary
        else -> scheme.primaryContainer
    }
    val tint = when {
        busy -> scheme.onSecondaryContainer
        listening -> scheme.onPrimary
        else -> scheme.onPrimaryContainer
    }

    val transition = rememberInfiniteTransition(label = "orb")
    val wave by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave",
    )
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "spin",
    )

    Box(
        modifier = Modifier.size(196.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            if (listening) {
                val base = size.minDimension / 2f * 0.7f
                drawCircle(
                    color = scheme.primary.copy(alpha = (1f - wave) * 0.22f),
                    radius = base * (1f + wave * 0.35f),
                )
                drawCircle(
                    color = scheme.primary.copy(alpha = (1f - wave) * 0.1f),
                    radius = base * (1f + wave * 0.58f),
                )
            } else if (busy) {
                val radius = size.minDimension / 2f * 0.72f
                drawArc(
                    color = scheme.tertiary.copy(alpha = 0.85f),
                    startAngle = spin,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }

        Box(
            modifier = Modifier
                .size(132.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(fill, fill.copy(alpha = 0.82f))))
                .clickable(
                    role = Role.Button,
                    onClickLabel = if (listening) "শোনা বন্ধ করো" else "কথা বলো",
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (busy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(38.dp),
                    color = tint,
                    strokeWidth = 3.dp,
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_mic),
                    contentDescription = if (listening) "শোনা বন্ধ করো" else "কথা বলো",
                    tint = tint,
                    modifier = Modifier.size(46.dp),
                )
            }
        }
    }
}

@Composable
private fun StatusCaption(state: AssistantState, onStopSpeaking: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val label = when {
            state.busy -> "ভাবছি…"
            state.speaking -> "বলছি…"
            state.listening -> "শুনছি…"
            state.alwaysListening -> "“${state.wakeWord}” বলে ডাকো"
            else -> "মাইক চাপো বা লিখো"
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (state.listening || state.busy) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        if (state.speaking) {
            Spacer(Modifier.width(4.dp))
            TextButton(
                onClick = onStopSpeaking,
                contentPadding = PaddingValues(horizontal = 10.dp),
            ) {
                Text("থামাও", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ErrorCard(
    message: String,
    onRetry: (() -> Unit)?,
    onSettings: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.errorContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    Icons.Filled.Warning,
                    contentDescription = null,
                    tint = scheme.onErrorContainer,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onErrorContainer,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                if (onRetry != null) {
                    TextButton(onClick = onRetry) {
                        Text("আবার চেষ্টা", color = scheme.onErrorContainer)
                    }
                }
                TextButton(onClick = onSettings) {
                    Text("সেটিংস", color = scheme.onErrorContainer)
                }
            }
        }
    }
}

@Composable
private fun ShellCard(
    pending: PendingShell,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "শেল কমান্ড",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = pending.risk,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = pending.command,
                    modifier = Modifier.padding(14.dp),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onCancel) { Text("বাতিল") }
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(onClick = onConfirm) { Text("চালান") }
            }
        }
    }
}

@Composable
private fun ReceiptCard(receipt: ReceiptUi, onUndo: (Long) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (receipt.ok) scheme.primaryContainer else scheme.errorContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (receipt.ok) Icons.Filled.Check else Icons.Filled.Close,
                    contentDescription = null,
                    tint = if (receipt.ok) scheme.onPrimaryContainer else scheme.onErrorContainer,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = receipt.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                )
                receipt.detail?.let { detail ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        fontFamily = if (receipt.mono) FontFamily.Monospace else FontFamily.Default,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            receipt.undoLabel?.let { label ->
                TextButton(
                    onClick = { onUndo(receipt.id) },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Suggestions(onSend: (String) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "এভাবে বলতে পারো",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "টর্চ জ্বালাও",
                "১০ মিনিটের টাইমার দাও",
                "ইউটিউব খোলো",
            ).forEach { text ->
                SuggestionChip(
                    onClick = { onSend(text) },
                    label = { Text(text) },
                )
            }
        }
    }
}

@Composable
private fun Composer(busy: Boolean, onSend: (String) -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val submit = {
        val text = input.trim()
        if (text.isNotEmpty() && !busy) {
            onSend(text)
            input = ""
            focus.clearFocus()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            modifier = Modifier.weight(1f),
            placeholder = { Text("লিখে বলো…") },
            shape = MaterialTheme.shapes.extraLarge,
            maxLines = 4,
            textStyle = MaterialTheme.typography.bodyLarge,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { submit() }),
            trailingIcon = {
                FilledIconButton(
                    onClick = { submit() },
                    enabled = input.isNotBlank() && !busy,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_send),
                        contentDescription = "পাঠাও",
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
        )
    }
}
