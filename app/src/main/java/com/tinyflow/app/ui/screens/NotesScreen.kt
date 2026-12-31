package com.tinyflow.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tinyflow.app.data.SavedNote
import com.tinyflow.app.ui.theme.MonoFont
import com.tinyflow.app.ui.theme.OffWhite
import com.tinyflow.app.ui.theme.TinyFlowColors
import java.util.Locale

@Composable
fun NotesScreen(
    notes: List<SavedNote>,
    fileProgress: Float?,
    fileStatus: String,
    onImportAudioFile: () -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    onShareMarkdown: (SavedNote) -> Unit,
    onUpdateNote: (id: String, title: String, content: String) -> Unit,
    onDeleteNote: (String) -> Unit
) {
    val palette = TinyFlowColors.current
    var query by remember { mutableStateOf("") }
    var selectedNote by remember { mutableStateOf<SavedNote?>(null) }

    val filtered = remember(notes, query) {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) notes
        else notes.filter {
            it.title.lowercase(Locale.ROOT).contains(q) ||
                it.content.lowercase(Locale.ROOT).contains(q) ||
                it.source.label.lowercase(Locale.ROOT).contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Notes",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    letterSpacing = (-0.4).sp
                )
                Text(
                    text = "${notes.size} saved locally",
                    fontFamily = MonoFont,
                    fontSize = 11.5.sp,
                    color = palette.textSecondary
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.overlayBg)
                    .border(1.dp, palette.overlayBorder, RoundedCornerShape(10.dp))
                    .clickable(enabled = fileProgress == null) { onImportAudioFile() }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Rounded.AudioFile,
                    contentDescription = null,
                    tint = OffWhite,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Transcribe File",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = OffWhite
                )
            }
        }

        AnimatedVisibility(visible = fileProgress != null || fileStatus.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surface)
                    .border(1.dp, if (fileProgress != null) palette.accent.copy(alpha = 0.5f) else palette.border, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = fileStatus,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (fileProgress != null) palette.accent else palette.success
                )
                if (fileProgress != null) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { fileProgress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = palette.accent,
                        trackColor = palette.border
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search notes & recordings…", color = palette.textSecondary, fontSize = 13.5.sp) },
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

        if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (query.isEmpty()) "No notes yet" else "No matching notes",
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.5.sp
                )
                Text(
                    text = "Dictations and imported audio files are stored privately on your device.",
                    color = palette.textSecondary,
                    fontSize = 12.5.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { note ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.surface)
                            .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                            .clickable { selectedNote = note }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = note.title,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = note.source.label.uppercase(),
                                fontFamily = MonoFont,
                                fontSize = 10.sp,
                                color = palette.textSecondary,
                                letterSpacing = 0.5.sp
                            )
                        }
                        Text(
                            text = note.content,
                            color = palette.textSecondary,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${note.formattedDate()} · ${note.wordCount}w · ${note.language}",
                                fontFamily = MonoFont,
                                fontSize = 10.5.sp,
                                color = palette.textSecondary
                            )
                            Row {
                                IconButton(onClick = { onCopy(note.content) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = palette.textSecondary, modifier = Modifier.size(15.dp))
                                }
                                IconButton(onClick = { onShare(note.content) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Share", tint = palette.textSecondary, modifier = Modifier.size(15.dp))
                                }
                                IconButton(onClick = { onDeleteNote(note.id) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = palette.accent, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedNote?.let { note ->
        var editedTitle by remember(note.id) { mutableStateOf(note.title) }
        var editedContent by remember(note.id) { mutableStateOf(note.content) }

        AlertDialog(
            onDismissRequest = { selectedNote = null },
            containerColor = palette.background,
            shape = RoundedCornerShape(16.dp),
            title = {
                OutlinedTextField(
                    value = editedTitle,
                    onValueChange = { editedTitle = it },
                    label = { Text("Title", color = palette.textSecondary) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.border,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    )
                )
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(
                        value = editedContent,
                        onValueChange = { editedContent = it },
                        label = { Text("Transcript", color = palette.textSecondary) },
                        minLines = 6,
                        maxLines = 14,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.border,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        )
                    )
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { onShareMarkdown(note.copy(title = editedTitle, content = editedContent)) }) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp), tint = palette.accent)
                        Spacer(Modifier.width(6.dp))
                        Text("Export Markdown (.md)", color = palette.accent, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateNote(note.id, editedTitle, editedContent)
                        selectedNote = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = OffWhite),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedNote = null }) {
                    Text("Close", color = palette.textSecondary)
                }
            }
        )
    }
}
