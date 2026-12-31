package com.tinyflow.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import com.tinyflow.app.ui.theme.AccentEmerald
import com.tinyflow.app.ui.theme.AccentRose
import com.tinyflow.app.ui.theme.BgCard
import com.tinyflow.app.ui.theme.BgCardElevated
import com.tinyflow.app.ui.theme.BorderSubtle
import com.tinyflow.app.ui.theme.BrandCyan
import com.tinyflow.app.ui.theme.BrandIndigoLight
import com.tinyflow.app.ui.theme.TextMuted
import com.tinyflow.app.ui.theme.TextPrimary
import com.tinyflow.app.ui.theme.TextSecondary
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
        // Keep bundled + installed packs at the top
        list.sortedWith(
            compareByDescending<ModelPack> { it.fileName == activePack }
                .thenByDescending { installedPacks.contains(it.fileName) }
                .thenByDescending { it.bundled }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column {
                Text(
                    text = "Languages",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "75 TinyASR languages • Offline packs (~30–38 MB)",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
            Text(
                text = String.format(Locale.US, "%.1f MB used", storageMb),
                fontSize = 11.5.sp,
                color = BrandCyan,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search Hindi, Spanish, Tamil, Japanese…", color = TextMuted) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = TextSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = BgCard,
                unfocusedContainerColor = BgCard,
                focusedBorderColor = BrandCyan,
                unfocusedBorderColor = BorderSubtle,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            )
        )

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.fileName }) { pack ->
                val isInstalled = installedPacks.contains(pack.fileName)
                val dlState = downloadStates[pack.fileName]
                val isActivePack = pack.fileName == activePack

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = BgCard),
                    border = BorderStroke(
                        1.dp,
                        if (isActivePack) BrandCyan.copy(alpha = 0.65f) else BorderSubtle
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = pack.displayName,
                                        color = TextPrimary,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = buildString {
                                        append(String.format(Locale.US, "%.1f MB", pack.sizeMb))
                                        if (pack.bundled) append(" • Bundled offline")
                                        else if (isInstalled) append(" • Downloaded")
                                        else append(" • Tap to download")
                                    },
                                    color = if (isInstalled) AccentEmerald else TextSecondary,
                                    fontSize = 11.5.sp
                                )
                            }

                            when {
                                dlState is PackDownloadState.Downloading -> {
                                    IconButton(onClick = { onCancelDownload(pack.fileName) }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = AccentRose)
                                    }
                                }
                                dlState is PackDownloadState.Extracting -> {
                                    Text("Unpacking…", color = BrandCyan, fontSize = 11.5.sp)
                                }
                                isInstalled && !pack.bundled -> {
                                    IconButton(onClick = { onDeletePack(pack.fileName) }) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete pack",
                                            tint = TextSecondary
                                        )
                                    }
                                }
                                !isInstalled -> {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = BrandIndigoLight.copy(alpha = 0.16f),
                                        modifier = Modifier.clickable { onDownloadPack(pack) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Download,
                                                contentDescription = null,
                                                tint = BrandCyan,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text("Get", color = BrandCyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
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
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = BrandCyan,
                                trackColor = BgCardElevated
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "Downloading %.1f / %.1f MB",
                                    dlState.bytesRead / 1_048_576.0,
                                    dlState.totalBytes / 1_048_576.0
                                ),
                                color = TextSecondary,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        } else if (dlState is PackDownloadState.Error) {
                            Text(
                                text = dlState.message,
                                color = AccentRose,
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
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = when {
                                        selected -> BrandCyan.copy(alpha = 0.22f)
                                        isInstalled -> BgCardElevated
                                        else -> BgCardElevated.copy(alpha = 0.55f)
                                    },
                                    border = if (selected) BorderStroke(1.dp, BrandCyan) else null,
                                    modifier = Modifier.clickable(enabled = isInstalled) {
                                        onSelectLanguage(pack.fileName, lang.code)
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (selected) {
                                            Icon(
                                                Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = BrandCyan,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                        Text(
                                            text = lang.label,
                                            color = if (selected) BrandCyan else if (isInstalled) TextPrimary else TextMuted,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
