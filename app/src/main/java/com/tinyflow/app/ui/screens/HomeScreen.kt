package com.tinyflow.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tinyflow.app.asr.EngineState
import com.tinyflow.app.data.UserSettings
import com.tinyflow.app.models.ModelCatalog
import com.tinyflow.app.service.DictationPhase
import com.tinyflow.app.service.DictationUiState
import com.tinyflow.app.ui.components.MicOrb
import com.tinyflow.app.ui.theme.AccentAmber
import com.tinyflow.app.ui.theme.AccentEmerald
import com.tinyflow.app.ui.theme.AccentRose
import com.tinyflow.app.ui.theme.BgCard
import com.tinyflow.app.ui.theme.BgCardElevated
import com.tinyflow.app.ui.theme.BgSurface
import com.tinyflow.app.ui.theme.BorderSubtle
import com.tinyflow.app.ui.theme.BrandCyan
import com.tinyflow.app.ui.theme.BrandIndigoLight
import com.tinyflow.app.ui.theme.TextMuted
import com.tinyflow.app.ui.theme.TextPrimary
import com.tinyflow.app.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    settings: UserSettings,
    engineState: EngineState,
    dictation: DictationUiState,
    hasMicPermission: Boolean,
    hasOverlayPermission: Boolean,
    isKeyboardEnabled: Boolean,
    isOverlayRunning: Boolean,
    onMicToggle: () -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    onClear: () -> Unit,
    onOpenLanguages: () -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
    onRequestMic: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenKeyboardSettings: () -> Unit,
    onPickKeyboard: () -> Unit
) {
    var showRaw by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()

    val langLabel = ModelCatalog.findLanguageLabel(settings.activePack, settings.activeLang)
    val allPermissionsReady = hasMicPermission && hasOverlayPermission && isKeyboardEnabled

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "TinyFlow",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    letterSpacing = (-0.5).sp
                )
                EngineStatusRow(engineState)
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = BgCard,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.clickable { onOpenLanguages() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.Language,
                        contentDescription = null,
                        tint = BrandCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = langLabel,
                        fontSize = 12.5.sp,
                        color = TextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Floating Dictation Bubble Toggle Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = BgCard),
            border = BorderStroke(1.dp, if (isOverlayRunning) BrandCyan.copy(alpha = 0.5f) else BorderSubtle)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isOverlayRunning) BrandCyan.copy(alpha = 0.16f) else BgCardElevated
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = if (isOverlayRunning) BrandCyan else BrandIndigoLight,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Floating Bubble & Keyboard",
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = if (isOverlayRunning) {
                                "Bubble active • Copies & saves to Notes"
                            } else {
                                "Play Protect–friendly • Works in WhatsApp, Teams & Notes"
                            },
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = isOverlayRunning,
                        onCheckedChange = onToggleOverlay,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = BrandCyan
                        )
                    )
                }

                if (isKeyboardEnabled) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onPickKeyboard,
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, BrandCyan.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BrandCyan)
                    ) {
                        Text("Switch to TinyFlow Voice Keyboard", fontSize = 12.5.sp)
                    }
                }

                AnimatedVisibility(visible = !allPermissionsReady) {
                    Column(
                        modifier = Modifier.padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PermissionRow(
                            title = "Microphone access",
                            subtitle = "Required for offline TinyASR capture",
                            granted = hasMicPermission,
                            onClick = onRequestMic
                        )
                        PermissionRow(
                            title = "TinyFlow Voice Keyboard",
                            subtitle = "Inserts text directly in any app (no Accessibility needed)",
                            granted = isKeyboardEnabled,
                            onClick = onOpenKeyboardSettings
                        )
                        PermissionRow(
                            title = "Display over other apps",
                            subtitle = "Optional floating bubble (copies & saves to Notes)",
                            granted = hasOverlayPermission,
                            onClick = onOpenOverlaySettings
                        )
                    }
                }
            }
        }

        // Transcript Output Studio Card
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = BgSurface),
            border = BorderStroke(
                1.dp,
                when (dictation.phase) {
                    DictationPhase.LISTENING -> BrandCyan.copy(alpha = 0.65f)
                    DictationPhase.PROCESSING -> AccentAmber.copy(alpha = 0.65f)
                    else -> BorderSubtle
                }
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (settings.smartCleanupEnabled) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = BrandCyan,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = when (dictation.phase) {
                                DictationPhase.LISTENING -> "Live stream"
                                DictationPhase.PROCESSING -> "Polishing with second pass…"
                                DictationPhase.PREPARING -> "Loading model…"
                                DictationPhase.DONE -> if (showRaw) "Raw TinyASR output" else "Polished transcript"
                                DictationPhase.ERROR -> "Error"
                                DictationPhase.IDLE -> "Ready to dictate"
                            },
                            color = when (dictation.phase) {
                                DictationPhase.LISTENING -> BrandCyan
                                DictationPhase.PROCESSING -> AccentAmber
                                DictationPhase.ERROR -> AccentRose
                                else -> TextSecondary
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (dictation.phase == DictationPhase.DONE &&
                        dictation.rawTranscript.isNotBlank() &&
                        dictation.rawTranscript != dictation.finalTranscript
                    ) {
                        TextButton(onClick = { showRaw = !showRaw }) {
                            Text(
                                text = if (showRaw) "Show Cleaned" else "Show Raw",
                                fontSize = 11.5.sp,
                                color = BrandIndigoLight
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    val isLive = dictation.phase == DictationPhase.LISTENING ||
                        dictation.phase == DictationPhase.PROCESSING

                    if (isLive) {
                        val annotated = buildAnnotatedString {
                            if (dictation.committedText.isNotEmpty()) {
                                withStyle(SpanStyle(color = TextPrimary)) {
                                    append(dictation.committedText)
                                }
                            }
                            if (dictation.partialText.isNotEmpty()) {
                                if (dictation.committedText.isNotEmpty()) append(" ")
                                withStyle(SpanStyle(color = BrandCyan, fontStyle = FontStyle.Italic)) {
                                    append(dictation.partialText)
                                }
                            }
                        }
                        if (annotated.isEmpty()) {
                            Text(
                                text = "Listening… start speaking naturally.",
                                color = TextMuted,
                                fontSize = 16.sp,
                                fontStyle = FontStyle.Italic
                            )
                        } else {
                            Text(
                                text = annotated,
                                fontSize = 17.sp,
                                lineHeight = 25.sp
                            )
                        }
                    } else {
                        val display = when {
                            dictation.phase == DictationPhase.ERROR -> dictation.statusNote
                            showRaw && dictation.rawTranscript.isNotEmpty() -> dictation.rawTranscript
                            dictation.finalTranscript.isNotEmpty() -> dictation.finalTranscript
                            else -> ""
                        }
                        if (display.isEmpty()) {
                            Text(
                                text = "Tap the mic below to test Telegram TinyASR offline — or switch on the floating bubble to dictate inside any app.",
                                color = TextMuted,
                                fontSize = 15.sp,
                                lineHeight = 22.sp
                            )
                        } else {
                            Text(
                                text = display,
                                color = if (dictation.phase == DictationPhase.ERROR) AccentRose else TextPrimary,
                                fontSize = 17.sp,
                                lineHeight = 25.sp
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val activeText = if (showRaw && dictation.rawTranscript.isNotEmpty()) {
                        dictation.rawTranscript
                    } else {
                        dictation.finalTranscript.ifEmpty { dictation.liveDisplayText }
                    }

                    OutlinedButton(
                        onClick = { onCopy(activeText) },
                        enabled = activeText.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, BorderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy", fontSize = 13.sp)
                    }
                    OutlinedButton(
                        onClick = { onShare(activeText) },
                        enabled = activeText.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, BorderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share", fontSize = 13.sp)
                    }
                    IconButton(
                        onClick = {
                            showRaw = false
                            onClear()
                        },
                        enabled = activeText.isNotBlank() && dictation.phase != DictationPhase.LISTENING
                    ) {
                        Icon(
                            Icons.Rounded.Clear,
                            contentDescription = "Clear transcript",
                            tint = if (activeText.isNotBlank()) TextSecondary else TextMuted
                        )
                    }
                }
            }
        }

        // Centered interactive mic orb
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MicOrb(
                phase = dictation.phase,
                amplitude = dictation.amplitude,
                onClick = onMicToggle
            )
            Text(
                text = when (dictation.phase) {
                    DictationPhase.LISTENING -> "Tap to finish & polish"
                    DictationPhase.PREPARING -> "Starting TinyASR engine…"
                    DictationPhase.PROCESSING -> "Running second-pass decode…"
                    else -> "Tap to dictate offline"
                },
                color = TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            if (dictation.statusNote.isNotBlank() && dictation.phase == DictationPhase.DONE) {
                Text(
                    text = dictation.statusNote,
                    color = AccentEmerald,
                    fontSize = 11.5.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun EngineStatusRow(state: EngineState) {
    val (dotColor, label) = when (state) {
        is EngineState.Ready -> AccentEmerald to "Offline • TinyASR (${state.threads}t)"
        is EngineState.Loading -> BrandCyan to state.label
        is EngineState.Error -> AccentRose to "Engine error"
        EngineState.Unloaded -> TextMuted to "Initializing model…"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            color = TextSecondary,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = BgCardElevated,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !granted) { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.Tune,
                contentDescription = null,
                tint = if (granted) AccentEmerald else AccentAmber,
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(subtitle, color = TextSecondary, fontSize = 11.sp)
            }
            if (!granted) {
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = "Enable",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
