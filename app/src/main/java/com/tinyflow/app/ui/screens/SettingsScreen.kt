package com.tinyflow.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tinyflow.app.data.UserSettings
import com.tinyflow.app.ui.theme.BgCard
import com.tinyflow.app.ui.theme.BgCardElevated
import com.tinyflow.app.ui.theme.BorderSubtle
import com.tinyflow.app.ui.theme.BrandCyan
import com.tinyflow.app.ui.theme.TextMuted
import com.tinyflow.app.ui.theme.TextPrimary
import com.tinyflow.app.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    settings: UserSettings,
    tinyAsrVersion: Int,
    onUpdateSmartCleanup: (Boolean) -> Unit,
    onUpdateRemoveFillers: (Boolean) -> Unit,
    onUpdateSpokenPunctuation: (Boolean) -> Unit,
    onUpdateSelfCorrection: (Boolean) -> Unit,
    onUpdateAutoCapitalize: (Boolean) -> Unit,
    onUpdateBubbleOnlyTextField: (Boolean) -> Unit,
    onUpdateAutoPaste: (Boolean) -> Unit,
    onUpdateHaptic: (Boolean) -> Unit,
    onUpdateBeam: (Int) -> Unit,
    onUpdateThreads: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column {
            Text(
                text = "Settings",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Text(
                text = "Customize Smart Cleanup, floating bubble, and TinyASR decoding",
                fontSize = 12.sp,
                color = TextSecondary
            )
        }

        SectionCard(title = "Smart Cleanup") {
            SettingToggleRow(
                title = "Enable Smart Cleanup",
                subtitle = "Polish transcripts automatically after second-pass decode",
                checked = settings.smartCleanupEnabled,
                onCheckedChange = onUpdateSmartCleanup
            )
            HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
            SettingToggleRow(
                title = "Remove filler words",
                subtitle = "Strips um, uh, erm, hmm, and simple word stutters",
                checked = settings.removeFillers,
                enabled = settings.smartCleanupEnabled,
                onCheckedChange = onUpdateRemoveFillers
            )
            HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
            SettingToggleRow(
                title = "Spoken punctuation",
                subtitle = "Converts “comma”, “question mark”, “new line”, etc.",
                checked = settings.spokenPunctuation,
                enabled = settings.smartCleanupEnabled,
                onCheckedChange = onUpdateSpokenPunctuation
            )
            HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
            SettingToggleRow(
                title = "Self-correction rules",
                subtitle = "Handles “actually”, “no wait”, and “scratch that”",
                checked = settings.selfCorrection,
                enabled = settings.smartCleanupEnabled,
                onCheckedChange = onUpdateSelfCorrection
            )
            HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
            SettingToggleRow(
                title = "Auto-capitalization",
                subtitle = "Capitalizes sentence starts and standalone “I”",
                checked = settings.autoCapitalize,
                enabled = settings.smartCleanupEnabled,
                onCheckedChange = onUpdateAutoCapitalize
            )
        }

        SectionCard(title = "Floating Bubble") {
            SettingToggleRow(
                title = "Show only in text fields",
                subtitle = "Wispr Flow–style auto-show when Accessibility detects an input",
                checked = settings.showBubbleOnlyInTextField,
                onCheckedChange = onUpdateBubbleOnlyTextField
            )
            HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
            SettingToggleRow(
                title = "Clipboard paste fallback",
                subtitle = "Use paste for WebViews and apps that block direct setText",
                checked = settings.autoPasteFallback,
                onCheckedChange = onUpdateAutoPaste
            )
            HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
            SettingToggleRow(
                title = "Haptic feedback",
                subtitle = "Subtle vibration when dictation starts and stops",
                checked = settings.hapticFeedback,
                onCheckedChange = onUpdateHaptic
            )
        }

        SectionCard(title = "TinyASR Engine") {
            Text("Second-pass accuracy", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text("Beam width 4 gives best accuracy; beam 1 is fastest greedy decoding", color = TextSecondary, fontSize = 11.5.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to "Fast (1)", 4 to "Balanced (4)", 8 to "High (8)").forEach { (beam, label) ->
                    FilterChip(
                        selected = settings.beamWidth == beam,
                        onClick = { onUpdateBeam(beam) },
                        label = { Text(label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandCyan.copy(alpha = 0.22f),
                            selectedLabelColor = BrandCyan,
                            containerColor = BgCardElevated,
                            labelColor = TextSecondary
                        )
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text("CPU threads", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text("Auto pins TinyASR to your phone's fastest big cores", color = TextSecondary, fontSize = 11.5.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Auto", 1 to "1", 2 to "2", 4 to "4").forEach { (t, label) ->
                    FilterChip(
                        selected = settings.threads == t,
                        onClick = { onUpdateThreads(t) },
                        label = { Text(label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandCyan.copy(alpha = 0.22f),
                            selectedLabelColor = BrandCyan,
                            containerColor = BgCardElevated,
                            labelColor = TextSecondary
                        )
                    )
                }
            }
        }

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = BgCard),
            border = BorderStroke(1.dp, BorderSubtle)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("About TinyFlow v1.0", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Powered 100% on-device by Telegram's TinyASR (C API v$tinyAsrVersion, INT4 Zipformer + Silero VAD + tinypar). Licensed under Apache 2.0. Audio never leaves your device.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = BgCard),
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title.uppercase(),
                color = BrandCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (enabled) TextPrimary else TextMuted,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = if (enabled) TextSecondary else TextMuted,
                fontSize = 11.5.sp
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = BrandCyan
            )
        )
    }
}
