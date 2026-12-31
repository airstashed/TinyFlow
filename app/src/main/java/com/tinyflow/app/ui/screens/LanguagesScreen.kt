package com.tinyflow.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.tinyflow.app.models.ModelCatalog
import com.tinyflow.app.models.ModelPack
import com.tinyflow.app.models.PackDownloadState
import com.tinyflow.app.ui.theme.MonoFont
import com.tinyflow.app.ui.theme.TinyFlowColors
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LanguagesScreen(
    activePack: String,
    activeLang: String,
    installedPacks: Set<String>,
    downloadStates: Map<String, PackDownloadState>,
    storageMb: Double,
    onSelectLanguage: (packFile: String, langCode: String) -> Unit,
    onDownloadPack: (ModelPack) -> Unit,
    onCancelDownload: (String) -> Unit,
    onDeletePack: (String) -> Unit
) {
    val palette = TinyFlowColors.current
    var query by remember { mutableStateOf("") }

    val filtered = remember(query, installedPacks) {
        val q = query.trim().lowercase(Locale.ROOT)
        val list = if (q.isEmpty()) {
            ModelCatalog.packs
        } else {
            ModelCatalog.packs.filter { pack ->
                pack.displayName.lowercase(Locale.ROOT).contains(q) ||
                    pack.fileName.lowercase(Locale.ROOT).contains(q) ||
                    pack.languages.any {
                        it.label.lowercase(Locale.ROOT).contains(q) ||
                            it.code.lowercase(Locale.ROOT).contains(q)
                    }
            }
        }
        list.sortedWith(
            compareByDescending<ModelPack> { it.fileName == activePack }
                .thenByDescending { installedPacks.contains(it.fileName) }
                .thenByDescending { it.bundled }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column {
                Text(
                    text = "Languages",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    letterSpacing = (-0.4).sp
                )
                Text(
                    text = "75 TinyASR languages · offline packs",
                    fontSize = 12.sp,
                    color = palette.textSecondary
                )
            }
            Text(
                text = String.format(Locale.US, "%.1f MB", storageMb),
                fontFamily = MonoFont,
                fontSize = 11.5.sp,
                color = palette.textSecondary
            )
        }

        Spacer(Modifier.height(14.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search Hindi, Spanish, Tamil, Japanese…", color = palette.textSecondary, fontSize = 13.5.sp) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = palette.surface,
                unfocusedContainerColor = palette.surface,
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = palette.border,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary
            )
        )

        Spacer(Modifier.height(14.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.fileName }) { pack ->
                val isInstalled = installedPacks.contains(pack.fileName)
                val dlState = downloadStates[pack.fileName]
                val isActivePack = pack.fileName == activePack

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surface)
                        .border(
                            1.dp,
                            if (isActivePack) palette.accent.copy(alpha = 0.65f) else palette.border,
                            RoundedCornerShape(14.dp)
                        )
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pack.displayName,
                                color = palette.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = buildString {
                                    append(String.format(Locale.US, "%.1f MB", pack.sizeMb))
                                    if (pack.bundled) append(" · Bundled")
                                    else if (isInstalled) append(" · Installed")
                                },
                                fontFamily = MonoFont,
                                color = if (isInstalled) palette.success else palette.textSecondary,
                                fontSize = 11.sp
                            )
                        }

                        when {
                            dlState is PackDownloadState.Downloading -> {
                                IconButton(onClick = { onCancelDownload(pack.fileName) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = palette.accent, modifier = Modifier.size(18.dp))
                                }
                            }
                            dlState is PackDownloadState.Extracting -> {
                                Text("Unpacking…", fontFamily = MonoFont, color = palette.accent, fontSize = 11.sp)
                            }
                            isInstalled && !pack.bundled -> {
                                IconButton(onClick = { onDeletePack(pack.fileName) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete pack", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                            !isInstalled -> {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(palette.background)
                                        .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                                        .clickable { onDownloadPack(pack) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(14.dp))
                                    Text("Get", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }

                    if (dlState is PackDownloadState.Downloading) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { dlState.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = palette.accent,
                            trackColor = palette.border
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "%.1f / %.1f MB",
                                dlState.bytesRead / 1_048_576.0,
                                dlState.totalBytes / 1_048_576.0
                            ),
                            fontFamily = MonoFont,
                            color = palette.textSecondary,
                            fontSize = 10.5.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    } else if (dlState is PackDownloadState.Error) {
                        Text(
                            text = dlState.message,
                            color = palette.accent,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pack.languages.forEach { lang ->
                            val selected = isActivePack && lang.code.equals(activeLang, ignoreCase = true)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        when {
                                            selected -> palette.accentSoft
                                            isInstalled -> palette.background
                                            else -> palette.background.copy(alpha = 0.55f)
                                        }
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) palette.accent else palette.border,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable(enabled = isInstalled) {
                                        onSelectLanguage(pack.fileName, lang.code)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.accent, modifier = Modifier.size(12.dp))
                                }
                                Text(
                                    text = lang.label,
                                    color = when {
                                        selected -> palette.accent
                                        isInstalled -> palette.textPrimary
                                        else -> palette.textSecondary
                                    },
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
