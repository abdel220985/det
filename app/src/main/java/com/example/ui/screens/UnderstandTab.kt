package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GlossaryTerm
import com.example.data.ScannedDocument
import com.example.ui.components.GlossaryHighlightChips
import com.example.ui.components.HighlightedDocumentText
import com.example.ui.components.SelectedTermExplanationCard
import com.example.util.SpeechState
import com.example.viewmodel.PlainLanguageUiState
import com.example.viewmodel.SummaryExplanationUiState
import java.util.Locale

@Composable
fun UnderstandTab(
    document: ScannedDocument,
    plainLanguageState: PlainLanguageUiState,
    summaryExplanationState: SummaryExplanationUiState,
    speechState: SpeechState,
    onSummarizeFromExtractedText: () -> Unit,
    onGeneratePlainLanguage: () -> Unit,
    onToggleSpeak: (key: String, text: String, locale: Locale, label: String) -> Unit
) {
    var selectedTerm by remember(document.id) { mutableStateOf<GlossaryTerm?>(null) }
    var showMarkedFullText by remember(document.id) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Immediate Plain-German Explanation Card with Interactive Textmarker
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Sofort verständlich erklärt",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    val summaryKey = "summary_${document.id}"
                    val isSpeakingSummary = speechState.speaking && speechState.activeKey == summaryKey
                    FilledTonalButton(
                        onClick = {
                            onToggleSpeak(summaryKey, document.summary, Locale.GERMAN, "Deutsch")
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("speak_summary_button")
                    ) {
                        Icon(
                            imageVector = if (isSpeakingSummary) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isSpeakingSummary) "Stoppen" else "Vorlesen",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                if (document.glossary.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Highlight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Gelb markierte Fachbegriffe antippen für Erklärung",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                HighlightedDocumentText(
                    text = document.summary.ifBlank { "Keine Zusammenfassung vorhanden." },
                    glossary = document.glossary,
                    selectedTerm = selectedTerm,
                    onTermSelected = { term ->
                        selectedTerm = if (selectedTerm?.term.equals(term.term, ignoreCase = true)) null else term
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                val hasSourceText = document.editableText.isNotBlank() || document.extractedText.isNotBlank()
                if (hasSourceText) {
                    if (summaryExplanationState is SummaryExplanationUiState.Error) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = summaryExplanationState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    val isSummarizing = summaryExplanationState is SummaryExplanationUiState.Loading
                    OutlinedButton(
                        onClick = onSummarizeFromExtractedText,
                        enabled = !isSummarizing,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("resummarize_from_text_button")
                    ) {
                        if (isSummarizing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.summarizing_with_gemini_loading),
                                maxLines = 1
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_summarize_from_text_short),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Selected Highlighter Term Explanation Popout
        val termSpeechKey = "term_${selectedTerm?.term}"
        SelectedTermExplanationCard(
            term = selectedTerm,
            isSpeaking = speechState.speaking && speechState.activeKey == termSpeechKey,
            onSpeakTerm = { term ->
                onToggleSpeak(
                    termSpeechKey,
                    "${term.term}: ${term.explanation}",
                    Locale.GERMAN,
                    "Deutsch"
                )
            },
            onDismiss = { selectedTerm = null }
        )

        // Key Points Card
        if (document.keyPoints.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Wichtigste Punkte & Fristen",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    document.keyPoints.forEachIndexed { idx, point ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircleOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = point,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (idx < document.keyPoints.lastIndex) {
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }
                }
            }
        }

        // Plain Language & Highlighted Technical Terms Card
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Highlight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Leichte Sprache & Fachbegriffe",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Tippen Sie einen markierten Fachbegriff im Text oder in der Auswahl an, um die Erklärung in leichter Sprache zu sehen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (document.glossary.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    GlossaryHighlightChips(
                        glossary = document.glossary,
                        selectedTerm = selectedTerm,
                        onTermSelected = { term ->
                            selectedTerm = if (selectedTerm?.term.equals(term.term, ignoreCase = true)) null else term
                        }
                    )
                }

                if (document.simpleExplanation.isNotBlank()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Fassung in leichter Sprache",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        val simpleKey = "simple_${document.id}"
                        val isSpeakingSimple = speechState.speaking && speechState.activeKey == simpleKey
                        TextButton(
                            onClick = {
                                onToggleSpeak(simpleKey, document.simpleExplanation, Locale.GERMAN, "Deutsch")
                            },
                            modifier = Modifier.testTag("speak_simple_language_button")
                        ) {
                            Icon(
                                imageVector = if (isSpeakingSimple) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isSpeakingSimple) "Stoppen" else "Vorlesen")
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    HighlightedDocumentText(
                        text = document.simpleExplanation,
                        glossary = document.glossary,
                        selectedTerm = selectedTerm,
                        onTermSelected = { term -> selectedTerm = term },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (plainLanguageState is PlainLanguageUiState.Error) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = plainLanguageState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onGeneratePlainLanguage,
                    enabled = plainLanguageState !is PlainLanguageUiState.Loading,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("generate_plain_language_button")
                ) {
                    if (plainLanguageState is PlainLanguageUiState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Leichte Sprache & Begriffe werden erstellt…")
                    } else {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (document.simpleExplanation.isBlank()) {
                                "Leichte Sprache & alle Fachbegriffe markieren"
                            } else {
                                "Leichte Sprache & Begriffe aktualisieren"
                            }
                        )
                    }
                }
            }
        }

        // Expandable Original/Editable Document Text with Live Textmarker Highlights
        val fullText = document.editableText.ifBlank { document.extractedText }
        if (fullText.isNotBlank()) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Originaltext mit Textmarker-Markierungen",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { showMarkedFullText = !showMarkedFullText },
                            modifier = Modifier.testTag("toggle_marked_fulltext_button")
                        ) {
                            Text(if (showMarkedFullText) "Ausblenden" else "Anzeigen")
                            Icon(
                                imageVector = if (showMarkedFullText) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null
                            )
                        }
                    }

                    AnimatedVisibility(visible = showMarkedFullText) {
                        Column {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            HighlightedDocumentText(
                                text = fullText,
                                glossary = document.glossary,
                                selectedTerm = selectedTerm,
                                onTermSelected = { term -> selectedTerm = term },
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
