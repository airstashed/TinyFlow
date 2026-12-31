package com.tinyflow.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tinyflow.app.asr.VoiceSnippet
import com.tinyflow.app.data.UserSettings
import com.tinyflow.app.service.OverlayTextInserter
import com.tinyflow.app.ui.theme.MonoFont
import com.tinyflow.app.ui.theme.OffWhite
import com.tinyflow.app.ui.theme.TinyFlowColors

@Composable
fun SettingsScreen(
    settings: UserSettings,
    tinyAsrVersion: Int,
    onUpdateSmartCleanup: (Boolean) -> Unit,
    onUpdateRemoveFillers: (Boolean) -> Unit,
    onUpdateSpokenPunctuation: (Boolean) -> Unit,
    onUpdateSelfCorrection: (Boolean) -> Unit,
    onUpdateFormatLists: (Boolean) -> Unit,
    onUpdateAutoCapitalize: (Boolean) -> Unit,
    onUpdateCustomVocabulary: (String) -> Unit,
    onUpdateSnippets: (List<VoiceSnippet>) -> Unit,
    onUpdateAutoDetectLang: (Boolean) -> Unit,
    onUpdateAutoShowInTextFields: (Boolean) -> Unit,
    onUpdateAutoReturnKeyboard: (Boolean) -> Unit,
    onUpdateAutoSaveNotes: (Boolean) -> Unit,
    onUpdateHaptic: (Boolean) -> Unit,
    onUpdateBeam: (Int) -> Unit,
    onUpdateThreads: (Int) -> Unit
) {
    val palette = TinyFlowColors.current
    var vocabDraft by remember(settings.customVocabulary) { mutableStateOf(settings.customVocabulary) }
    var newTrigger by remember { mutableStateOf("") }
    var newExpansion by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            Text(
                text = "Settings",
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                letterSpacing = (-0.4).sp
            )
            Text(
                text = "Cleanup, vocabulary, snippets, and TinyASR decoding",
                fontSize = 12.sp,
                color = palette.textSecondary
            )
        }

        EditorialSection(title = "SMART CLEANUP") {
            EditorialToggleRow(
                title = "Enable Smart Cleanup",
                subtitle = "Polish text after second-pass decode",
                checked = settings.smartCleanupEnabled,
                onCheckedChange = onUpdateSmartCleanup
            )
            HorizontalDivider(thickness = 1.dp, color = palette.border)
            EditorialToggleRow(
                title = "Remove filler words",
                subtitle = "Strips um, uh, erm, hmm, and simple stutters",
                checked = settings.removeFillers,
                enabled = settings.smartCleanupEnabled,
                onCheckedChange = onUpdateRemoveFillers
            )
            HorizontalDivider(thickness = 1.dp, color = palette.border)
            EditorialToggleRow(
                title = "Spoken punctuation",
                subtitle = "Comma, question mark, new line, new paragraph",
                checked = settings.spokenPunctuation,
                enabled = settings.smartCleanupEnabled,
                onCheckedChange = onUpdateSpokenPunctuation
            )
            HorizontalDivider(thickness = 1.dp, color = palette.border)
            EditorialToggleRow(
                title = "Self-correction rules",
                subtitle = "Handles “actually”, “no wait”, and “scratch that”",
                checked = settings.selfCorrection,
                enabled = settings.smartCleanupEnabled,
                onCheckedChange = onUpdateSelfCorrection
            )
            HorizontalDivider(thickness = 1.dp, color = palette.border)
            EditorialToggleRow(
                title = "Format numbered & bullet lists",
                subtitle = "Handles “1. apples 2. bananas” and “bullet point …”",
                checked = settings.formatLists,
                enabled = settings.smartCleanupEnabled,
                onCheckedChange = onUpdateFormatLists
            )
            HorizontalDivider(thickness = 1.dp, color = palette.border)
            EditorialToggleRow(
                title = "Auto-capitalization",
                subtitle = "Sentence starts and standalone “I”",
                checked = settings.autoCapitalize,
                enabled = settings.smartCleanupEnabled,
                onCheckedChange = onUpdateAutoCapitalize
            )
        }

        EditorialSection(title = "AUTOMATION") {
            EditorialToggleRow(
                title = "Auto-detect language (tinylid)",
                subtitle = "Detects spoken language across the active pack offline",
                checked = settings.autoDetectLanguage,
                onCheckedChange = onUpdateAutoDetectLang
            )
            if (OverlayTextInserter.supportsDirectInsert) {
                HorizontalDivider(thickness = 1.dp, color = palette.border)
                EditorialToggleRow(
                    title = "Auto-show overlay in text fields",
                    subtitle = "Shows the squircle only when typing in another app",
                    checked = settings.autoShowOverlayOnlyInTextFields,
                    onCheckedChange = onUpdateAutoShowInTextFields
                )
            }
            HorizontalDivider(thickness = 1.dp, color = palette.border)
            EditorialToggleRow(
                title = "Return to previous keyboard",
                subtitle = "Switches back to Gboard after Voice Keyboard inserts text",
                checked = settings.autoReturnKeyboard,
                onCheckedChange = onUpdateAutoReturnKeyboard
            )
        }

        EditorialSection(title = "CUSTOM VOCABULARY") {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Bias TinyASR toward uncommon names, brands, and acronyms (comma or line separated).",
                    fontSize = 12.sp,
                    color = palette.textSecondary,
                    lineHeight = 17.sp
                )
                OutlinedTextField(
                    value = vocabDraft,
                    onValueChange = { vocabDraft = it },
                    placeholder = {
                        Text(
                            "e.g. Kubernetes, Bengaluru, Aditya, TinyFlow",
                            color = palette.textSecondary,
                            fontSize = 13.sp
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = palette.background,
                        unfocusedContainerColor = palette.background,
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.border,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    )
                )
                val isDirty = vocabDraft.trim() != settings.customVocabulary.trim()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = if (isDirty) "Save vocabulary" else "Saved",
                        fontFamily = MonoFont,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isDirty) OffWhite else palette.textSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isDirty) palette.accent else palette.background)
                            .border(1.dp, if (isDirty) palette.accent else palette.border, RoundedCornerShape(8.dp))
                            .clickable(enabled = isDirty) { onUpdateCustomVocabulary(vocabDraft) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        EditorialSection(title = "VOICE SNIPPETS") {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Speak a short trigger phrase to expand it automatically (e.g. “my email” → your address).",
                    fontSize = 12.sp,
                    color = palette.textSecondary,
                    lineHeight = 17.sp
                )

                settings.snippets.forEachIndexed { idx, snippet ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.background)
                            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = snippet.trigger,
                                fontFamily = MonoFont,
                                fontSize = 12.sp,
                                color = palette.accent,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = snippet.expansion,
                                fontSize = 12.5.sp,
                                color = palette.textPrimary
                            )
                        }
                        IconButton(
                            onClick = {
                                val next = settings.snippets.toMutableList().apply { removeAt(idx) }
                                onUpdateSnippets(next)
                            },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Remove snippet",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newTrigger,
                        onValueChange = { newTrigger = it },
                        placeholder = { Text("Trigger", color = palette.textSecondary, fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(0.42f),
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = palette.background,
                            unfocusedContainerColor = palette.background,
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.border,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        )
                    )
                    OutlinedTextField(
                        value = newExpansion,
                        onValueChange = { newExpansion = it },
                        placeholder = { Text("Expands to…", color = palette.textSecondary, fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(0.58f),
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = palette.background,
                            unfocusedContainerColor = palette.background,
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.border,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        )
                    )
                }

                val canAdd = newTrigger.isNotBlank() && newExpansion.isNotBlank()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (canAdd) palette.overlayBg else palette.background)
                            .border(1.dp, if (canAdd) palette.overlayBorder else palette.border, RoundedCornerShape(8.dp))
                            .clickable(enabled = canAdd) {
                                val updated = settings.snippets + VoiceSnippet(newTrigger.trim(), newExpansion.trim())
                                onUpdateSnippets(updated)
                                newTrigger = ""
                                newExpansion = ""
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = null,
                            tint = if (canAdd) OffWhite else palette.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Add snippet",
                            fontFamily = MonoFont,
                            fontSize = 11.5.sp,
                            color = if (canAdd) OffWhite else palette.textSecondary
                        )
                    }
                }
            }
        }

        EditorialSection(title = "NOTES & FEEDBACK") {
            EditorialToggleRow(
                title = "Auto-save transcripts",
                subtitle = "Store dictations privately on this device",
                checked = settings.autoSaveNotes,
                onCheckedChange = onUpdateAutoSaveNotes
            )
            HorizontalDivider(thickness = 1.dp, color = palette.border)
            EditorialToggleRow(
                title = "Haptic feedback",
                subtitle = "Subtle tick on record start and commit",
                checked = settings.hapticFeedback,
                onCheckedChange = onUpdateHaptic
            )
        }

        EditorialSection(title = "TINYASR ENGINE") {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column {
                    Text("Beam width", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("4 balances speed & accuracy · 1 is greedy", color = palette.textSecondary, fontSize = 11.5.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1 to "1 Fast", 4 to "4 Balanced", 8 to "8 High").forEach { (beam, label) ->
                        SegmentedOption(
                            label = label,
                            selected = settings.beamWidth == beam,
                            onClick = { onUpdateBeam(beam) }
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Column {
                    Text("CPU threads", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("Auto pins TinyASR to performance cores", color = palette.textSecondary, fontSize = 11.5.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Auto", 1 to "1", 2 to "2", 4 to "4").forEach { (t, label) ->
                        SegmentedOption(
                            label = label,
                            selected = settings.threads == t,
                            onClick = { onUpdateThreads(t) }
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.surface)
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val modeLabel = if (OverlayTextInserter.supportsDirectInsert) "DIRECT INSERT" else "SAFE"
            Text(
                text = "TINYFLOW v1.4 · $modeLabel · TINYASR API v$tinyAsrVersion",
                fontFamily = MonoFont,
                fontSize = 10.5.sp,
                color = palette.textSecondary,
                letterSpacing = 0.7.sp
            )
            Text(
                text = "100% on-device speech recognition powered by Telegram's TinyASR (INT4 Zipformer, Silero VAD, tinypar). Apache 2.0. Audio never leaves your phone.",
                color = palette.textSecondary,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun EditorialSection(
    title: String,
    content: @Composable () -> Unit
) {
    val palette = TinyFlowColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            fontFamily = MonoFont,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = palette.textSecondary,
            letterSpacing = 0.8.sp
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.surface)
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
        ) {
            content()
        }
    }
}

@Composable
private fun EditorialToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = TinyFlowColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (enabled) palette.textPrimary else palette.textSecondary.copy(alpha = 0.6f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = palette.textSecondary.copy(alpha = if (enabled) 1f else 0.6f),
                fontSize = 11.5.sp
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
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
}

@Composable
private fun SegmentedOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = TinyFlowColors.current
    Text(
        text = label,
        fontFamily = MonoFont,
        fontSize = 11.5.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        color = if (selected) palette.accent else palette.textSecondary,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) palette.accentSoft else palette.background)
            .border(1.dp, if (selected) palette.accent else palette.border, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 7.dp)
    )
}
