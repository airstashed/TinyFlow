package com.tinyflow.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tinyflow.app.asr.EngineState
import com.tinyflow.app.data.SavedNote
import com.tinyflow.app.data.UserSettings
import com.tinyflow.app.models.ModelCatalog
import com.tinyflow.app.service.DictationPhase
import com.tinyflow.app.service.DictationUiState
import com.tinyflow.app.ui.components.TactileMicButton
import com.tinyflow.app.ui.components.TinyFlowLogoMark
import com.tinyflow.app.ui.theme.MonoFont
import com.tinyflow.app.ui.theme.OffWhite
import com.tinyflow.app.ui.theme.TinyFlowColors
import kotlinx.coroutines.delay

/**
 * Refined 3-section editorial home screen for TinyFlow:
 * 1. Top Header & single-row Floating Overlay Status Card (with inline permission prompts)
 * 2. Flat 2-column Compact Metrics Strip (Words Dictated | Avg Latency)
 * 3. Chronological Transcript History grouped by date (Today / Yesterday)
 */
@Composable
fun HomeScreen(
    settings: UserSettings,
    engineState: EngineState,
    dictation: DictationUiState,
    notes: List<SavedNote>,
    hasMicPermission: Boolean,
    hasOverlayPermission: Boolean,
    isInserterReady: Boolean,
    isOverlayRunning: Boolean,
    onMicToggle: () -> Unit,
    onCopy: (String) -> Unit,
    onOpenLanguages: () -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
    onRequestMic: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenInserterSettings: () -> Unit
) {
    val palette = TinyFlowColors.current
    val haptic = LocalHapticFeedback.current

    val totalWords = remember(notes) { notes.sumOf { it.wordCount } }
    val avgLatencyMs = remember(notes) {
        val measured = notes.map { it.latencyMs }.filter { it > 0L }
        if (measured.isEmpty()) 0L else measured.average().toLong()
    }
    val groupedNotes = remember(notes) {
        notes.groupBy { it.dateGroupLabel() }
    }
    val allPermissionsReady = hasMicPermission && hasOverlayPermission && isInserterReady
    val isActiveRecording = dictation.phase == DictationPhase.LISTENING ||
        dictation.phase == DictationPhase.PREPARING ||
        dictation.phase == DictationPhase.PROCESSING

    val statusLabel = when (engineState) {
        is EngineState.Loading -> "Loading model…"
        is EngineState.Error -> "Model error"
        else -> "Offline • TinyASR"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // SECTION 1: Top Header & Status Card
            item(key = "header_and_overlay") {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Minimal wordmark header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TinyFlowLogoMark(
                                size = 24.dp,
                                barColor = palette.textPrimary,
                                dotColor = palette.accent
                            )
                            Text(
                                text = "TinyFlow",
                                fontSize = 21.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                letterSpacing = (-0.5).sp
                            )
                        }

                        // Subtle Offline • TinyASR pill badge
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.surface)
                                .border(1.dp, palette.border, RoundedCornerShape(50))
                                .clickable { onOpenLanguages() }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isActiveRecording -> palette.accent
                                            engineState is EngineState.Ready -> palette.success
                                            else -> palette.textSecondary
                                        }
                                    )
                            )
                            Text(
                                text = statusLabel,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.textSecondary
                            )
                        }
                    }

                    // Single-row Floating Overlay Card + quiet inline permission prompts
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.surface)
                            .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Floating Overlay",
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = if (isOverlayRunning) {
                                        if (com.tinyflow.app.service.OverlayTextInserter.supportsDirectInsert) {
                                            "Active · Direct chat insert"
                                        } else {
                                            "Active · Drag to any edge"
                                        }
                                    } else {
                                        ModelCatalog.findLanguageLabel(settings.activePack, settings.activeLang) +
                                            " • On-device dictation"
                                    },
                                    fontSize = 12.sp,
                                    color = palette.textSecondary
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Switch(
                                checked = isOverlayRunning,
                                onCheckedChange = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleOverlay(it)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = OffWhite,
                                    checkedTrackColor = palette.accent,
                                    checkedBorderColor = palette.accent,
                                    uncheckedThumbColor = palette.textSecondary,
                                    uncheckedTrackColor = palette.background,
                                    uncheckedBorderColor = palette.border
                                )
                            )
                        }

                        AnimatedVisibility(
                            visible = !allPermissionsReady,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column {
                                HorizontalDivider(thickness = 1.dp, color = palette.border)
                                InlinePermissionItem(
                                    label = "Microphone",
                                    detail = if (hasMicPermission) "Allowed" else "Required to record",
                                    granted = hasMicPermission,
                                    onClick = onRequestMic
                                )
                                HorizontalDivider(thickness = 1.dp, color = palette.border)
                                InlinePermissionItem(
                                    label = "Overlay",
                                    detail = if (hasOverlayPermission) "Allowed" else "Show floating bubble",
                                    granted = hasOverlayPermission,
                                    onClick = onOpenOverlaySettings
                                )
                                HorizontalDivider(thickness = 1.dp, color = palette.border)
                                InlinePermissionItem(
                                    label = com.tinyflow.app.service.OverlayTextInserter.permissionLabel,
                                    detail = com.tinyflow.app.service.OverlayTextInserter.permissionDetail(isInserterReady),
                                    granted = isInserterReady,
                                    onClick = onOpenInserterSettings
                                )
                            }
                        }
                    }

                    // Subtle live transcript strip — only visible during active dictation or error
                    AnimatedVisibility(
                        visible = isActiveRecording || dictation.phase == DictationPhase.ERROR,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.surface)
                                .border(
                                    1.dp,
                                    if (isActiveRecording) palette.accent.copy(alpha = 0.65f) else palette.border,
                                    RoundedCornerShape(14.dp)
                                )
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = when (dictation.phase) {
                                    DictationPhase.PREPARING -> "LOADING MODEL"
                                    DictationPhase.LISTENING -> "LISTENING"
                                    DictationPhase.PROCESSING -> "FINALIZING"
                                    DictationPhase.ERROR -> "ERROR"
                                    else -> ""
                                },
                                fontFamily = MonoFont,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.accent,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = when {
                                    dictation.phase == DictationPhase.ERROR -> dictation.statusNote
                                    dictation.liveDisplayText.isNotBlank() -> dictation.liveDisplayText
                                    else -> "Speak naturally…"
                                },
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                                color = if (dictation.liveDisplayText.isBlank() && dictation.phase != DictationPhase.ERROR) {
                                    palette.textSecondary
                                } else {
                                    palette.textPrimary
                                },
                                fontStyle = if (dictation.liveDisplayText.isBlank() && dictation.phase == DictationPhase.LISTENING) {
                                    FontStyle.Italic
                                } else {
                                    FontStyle.Normal
                                }
                            )
                        }
                    }
                }
            }

            // SECTION 2: Compact 2-column Metrics Strip (flat, hairline-separated, zero elevation)
            item(key = "metrics_strip") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.border, RoundedCornerShape(14.dp)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetricCell(
                        label = "WORDS DICTATED",
                        value = totalWords.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    VerticalDivider(
                        modifier = Modifier.fillMaxHeight(0.58f),
                        thickness = 1.dp,
                        color = palette.border
                    )
                    MetricCell(
                        label = "AVG LATENCY",
                        value = if (avgLatencyMs > 0L) "$avgLatencyMs ms" else "—",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // SECTION 3: Chronological Transcript History (grouped by Today / Yesterday)
            if (groupedNotes.isEmpty()) {
                item(key = "empty_history") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 44.dp, horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.surface)
                                .border(1.dp, palette.border, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "No transcripts yet",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Tap the dictation button below or enable the floating overlay to capture your first note offline.",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            } else {
                groupedNotes.forEach { (dateLabel, itemsForDate) ->
                    item(key = "section_$dateLabel") {
                        Text(
                            text = dateLabel.uppercase(),
                            fontFamily = MonoFont,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.textSecondary,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                        )
                    }
                    items(itemsForDate, key = { it.id }) { note ->
                        TranscriptHistoryRow(
                            note = note,
                            onCopy = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onCopy(note.content)
                            }
                        )
                    }
                }
            }
        }

        // Anchored tactile squircle dictation trigger (clean, zero heavy shadow)
        TactileMicButton(
            phase = dictation.phase,
            amplitude = dictation.amplitude,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onMicToggle()
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 18.dp)
        )
    }
}

@Composable
private fun InlinePermissionItem(
    label: String,
    detail: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    val palette = TinyFlowColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !granted) { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = if (granted) palette.textSecondary else palette.textPrimary
            )
            Text(
                text = detail,
                fontSize = 11.5.sp,
                color = palette.textSecondary
            )
        }
        if (granted) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Granted",
                tint = palette.success,
                modifier = Modifier.size(16.dp)
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Configure",
                tint = palette.accent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun MetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val palette = TinyFlowColors.current
    Column(
        modifier = modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            fontFamily = MonoFont,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = palette.textSecondary,
            letterSpacing = 0.7.sp
        )
        Text(
            text = value,
            fontFamily = MonoFont,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary
        )
    }
}

@Composable
private fun TranscriptHistoryRow(
    note: SavedNote,
    onCopy: () -> Unit
) {
    val palette = TinyFlowColors.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1400L)
            copied = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(14.dp))
            .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = note.content,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = palette.textPrimary,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp)
            )
            IconButton(
                onClick = {
                    copied = true
                    onCopy()
                },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = "Copy transcript",
                    tint = if (copied) palette.success else palette.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = note.formattedTime(),
                fontFamily = MonoFont,
                fontSize = 11.sp,
                color = palette.textSecondary
            )
            Text(text = "·", fontSize = 11.sp, color = palette.border)
            Text(
                text = note.source.label,
                fontSize = 11.sp,
                color = palette.textSecondary
            )
            if (note.latencyMs > 0L) {
                Text(text = "·", fontSize = 11.sp, color = palette.border)
                Text(
                    text = "${note.latencyMs} ms",
                    fontFamily = MonoFont,
                    fontSize = 11.sp,
                    color = palette.textSecondary
                )
            }
            if (copied) {
                Spacer(Modifier.weight(1f))
                Text(
                    text = "Copied",
                    fontFamily = MonoFont,
                    fontSize = 10.5.sp,
                    color = palette.success
                )
            }
        }
    }
}
