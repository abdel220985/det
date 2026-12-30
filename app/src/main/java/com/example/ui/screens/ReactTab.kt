package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.ReplyFormat
import com.example.data.ReplyTone
import com.example.data.ScannedDocument
import com.example.data.TargetLanguage
import com.example.data.TranslationSourceMode
import com.example.util.SpeechState
import com.example.util.copyTextToClipboard
import com.example.util.sharePlainText
import com.example.viewmodel.ReplyUiState
import com.example.viewmodel.TranslationUiState
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReactTab(
    document: ScannedDocument,
    translationState: TranslationUiState,
    replyState: ReplyUiState,
    speechState: SpeechState,
    onSelectLanguage: (TargetLanguage) -> Unit,
    onSelectSourceMode: (TranslationSourceMode) -> Unit,
    onTranslate: () -> Unit,
    onUpdateReplyFormat: (ReplyFormat) -> Unit,
    onUpdateReplyTone: (ReplyTone) -> Unit,
    onUpdateReplyNote: (String) -> Unit,
    onGenerateReply: () -> Unit,
    onSaveReplyDraft: (String) -> Unit,
    onToggleSpeak: (key: String, text: String, locale: Locale, label: String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val selectedLang = translationState.selectedLanguage
    val savedTranslation = document.translations[selectedLang.code].orEmpty()
    val displayedTranslation = if (translationState.loading || translationState.streamingText.isNotBlank()) {
        translationState.streamingText
    } else {
        savedTranslation
    }

    var editableReply by remember(document.id, document.replyDraft) {
        mutableStateOf(document.replyDraft)
    }

    LaunchedEffect(replyState.streamingText, replyState.loading) {
        if (replyState.streamingText.isNotBlank()) {
            editableReply = replyState.streamingText
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // SECTION 1: Multilingual Translation (5 Languages + Read Aloud)
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Translate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Übersetzen & Vorlesen",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Wählen Sie eine Zielsprache und lassen Sie die Übersetzung direkt vorlesen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(14.dp))

                // 5 Target Language Chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TargetLanguage.entries.forEach { lang ->
                        val isSelected = lang == selectedLang
                        val hasSaved = !document.translations[lang.code].isNullOrBlank()
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectLanguage(lang) },
                            label = {
                                Text(
                                    text = "${lang.germanName} · ${lang.nativeName}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            leadingIcon = if (hasSaved) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Gespeichert",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else {
                                null
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("lang_chip_${lang.code}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Source Mode Toggle (Erklärung vs Volltext)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TranslationSourceMode.entries.forEach { mode ->
                        FilterChip(
                            selected = translationState.sourceMode == mode,
                            onClick = { onSelectSourceMode(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("translate_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = onTranslate,
                    enabled = !translationState.loading,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("translate_now_button")
                ) {
                    if (translationState.loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Übersetze ins ${selectedLang.germanName}…")
                    } else {
                        Icon(
                            imageVector = Icons.Default.Translate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (savedTranslation.isBlank()) {
                                "Ins ${selectedLang.germanName} übersetzen"
                            } else {
                                "${selectedLang.germanName} neu übersetzen"
                            }
                        )
                    }
                }

                if (translationState.error != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = translationState.error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (displayedTranslation.isNotBlank()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(14.dp))

                    val speechKey = "translation_${document.id}_${selectedLang.code}"
                    val isSpeaking = speechState.speaking && speechState.activeKey == speechKey

                    // Prominent Read Aloud + Copy + Share Toolbar for Translation
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                onToggleSpeak(
                                    speechKey,
                                    displayedTranslation,
                                    selectedLang.locale,
                                    selectedLang.germanName
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSpeaking) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                },
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("speak_translation_button")
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isSpeaking) "Stoppen" else "Vorlesen (${selectedLang.code.uppercase()})",
                                maxLines = 1
                            )
                        }

                        FilledTonalButton(
                            onClick = {
                                copyTextToClipboard(
                                    context,
                                    "${document.title} (${selectedLang.germanName})",
                                    displayedTranslation
                                )
                                onShowMessage("Übersetzung kopiert.")
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("copy_translation_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Übersetzung kopieren",
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        FilledTonalButton(
                            onClick = {
                                sharePlainText(
                                    context,
                                    "${document.title} (${selectedLang.germanName})",
                                    displayedTranslation
                                )
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("share_translation_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Übersetzung teilen",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val targetDirection = if (selectedLang.rtlDirection) {
                        LayoutDirection.Rtl
                    } else {
                        LayoutDirection.Ltr
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides targetDirection) {
                            Text(
                                text = displayedTranslation,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                                    .testTag("translation_result_text")
                            )
                        }
                    }
                }
            }
        }

        // SECTION 2: Reply Draft Generator (Letter or Email)
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Reply,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Antwortentwurf erstellen",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Erzeugen Sie direkt einen passenden Brief oder eine E-Mail als Reaktion auf dieses Dokument.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReplyFormat.entries.forEach { format ->
                        FilterChip(
                            selected = replyState.format == format,
                            onClick = { onUpdateReplyFormat(format) },
                            label = { Text(format.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("reply_format_${format.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReplyTone.entries.forEach { tone ->
                        FilterChip(
                            selected = replyState.tone == tone,
                            onClick = { onUpdateReplyTone(tone) },
                            label = { Text(tone.label) },
                            modifier = Modifier.testTag("reply_tone_${tone.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = replyState.userNote,
                    onValueChange = onUpdateReplyNote,
                    label = { Text("Eigener Hinweis (optional)") },
                    placeholder = { Text("z. B. Ratenzahlung anfragen oder Termin verschieben…") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reply_note_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = onGenerateReply,
                    enabled = !replyState.loading,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("generate_reply_button")
                ) {
                    if (replyState.loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Antwortentwurf wird formuliert…")
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Reply,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("${replyState.format.label}-Entwurf erstellen")
                    }
                }

                if (replyState.error != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = replyState.error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (editableReply.isNotBlank()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = editableReply,
                        onValueChange = { editableReply = it.take(30000) },
                        label = { Text("Bearbeitbarer Antwortentwurf") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp)
                            .testTag("reply_draft_editor")
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onSaveReplyDraft(editableReply) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_reply_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Save,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Speichern", maxLines = 1)
                        }

                        val replySpeechKey = "reply_${document.id}"
                        val isSpeakingReply = speechState.speaking && speechState.activeKey == replySpeechKey
                        FilledTonalButton(
                            onClick = {
                                onToggleSpeak(replySpeechKey, editableReply, Locale.GERMAN, "Deutsch")
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("speak_reply_button")
                        ) {
                            Icon(
                                imageVector = if (isSpeakingReply) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Antwortentwurf vorlesen",
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        FilledTonalButton(
                            onClick = {
                                copyTextToClipboard(context, "Antwort: ${document.title}", editableReply)
                                onShowMessage("Antwortentwurf kopiert.")
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("copy_reply_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Antwortentwurf kopieren",
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        FilledTonalButton(
                            onClick = {
                                sharePlainText(context, "Antwort: ${document.title}", editableReply)
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("share_reply_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Antwortentwurf teilen",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
