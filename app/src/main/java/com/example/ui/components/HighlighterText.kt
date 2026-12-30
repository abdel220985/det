package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.GlossaryTerm
import com.example.ui.theme.EditorialTheme

/**
 * Renders text with visible highlighter-marker spans on every matching [GlossaryTerm].
 * Tapping any highlighted term selects it and reveals its plain-language explanation.
 */
@Composable
fun HighlightedDocumentText(
    text: String,
    glossary: List<GlossaryTerm>,
    selectedTerm: GlossaryTerm?,
    onTermSelected: (GlossaryTerm) -> Unit,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge
) {
    val editorialColors = EditorialTheme.colors
    val highlightBg = editorialColors.highlighter
    val selectedBg = editorialColors.highlighterSelected
    val textColor = MaterialTheme.colorScheme.onSurface
    val currentOnTermSelected by rememberUpdatedState(onTermSelected)

    val annotated: AnnotatedString = remember(text, glossary, selectedTerm, editorialColors, textColor) {
        if (text.isBlank() || glossary.isEmpty()) {
            AnnotatedString(text)
        } else {
            val validTerms = glossary
                .filter { it.term.trim().length >= 2 }
                .sortedByDescending { it.term.length }

            data class MatchRange(val start: Int, val end: Int, val term: GlossaryTerm)

            val matches = mutableListOf<MatchRange>()
            val occupied = BooleanArray(text.length)

            for (entry in validTerms) {
                val needle = entry.term.trim()
                var searchFrom = 0
                while (searchFrom < text.length) {
                    val idx = text.indexOf(needle, startIndex = searchFrom, ignoreCase = true)
                    if (idx < 0) break
                    val end = idx + needle.length
                    var overlaps = false
                    for (pos in idx until end) {
                        if (occupied[pos]) {
                            overlaps = true
                            break
                        }
                    }
                    if (!overlaps) {
                        for (pos in idx until end) occupied[pos] = true
                        matches.add(MatchRange(idx, end, entry))
                    }
                    searchFrom = end
                }
            }

            matches.sortBy { it.start }

            buildAnnotatedString {
                var cursor = 0
                for (match in matches) {
                    if (match.start > cursor) {
                        append(text.substring(cursor, match.start))
                    }
                    val isSelected = selectedTerm?.term.equals(match.term.term, ignoreCase = true)
                    val spanStyle = SpanStyle(
                        background = if (isSelected) selectedBg else highlightBg,
                        color = textColor,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = TextDecoration.Underline
                    )
                    val link = LinkAnnotation.Clickable(
                        tag = "glossary_${match.term.term}",
                        styles = TextLinkStyles(style = spanStyle),
                        linkInteractionListener = { currentOnTermSelected(match.term) }
                    )
                    pushLink(link)
                    append(text.substring(match.start, match.end))
                    pop()
                    cursor = match.end
                }
                if (cursor < text.length) {
                    append(text.substring(cursor))
                }
            }
        }
    }

    Text(
        text = annotated,
        style = style.copy(color = textColor),
        modifier = modifier
    )
}

@Composable
fun SelectedTermExplanationCard(
    term: GlossaryTerm?,
    isSpeaking: Boolean,
    onSpeakTerm: (GlossaryTerm) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentBg = EditorialTheme.colors.highlighter.copy(alpha = 0.48f)

    AnimatedVisibility(
        visible = term != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        if (term != null) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = accentBg),
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("selected_glossary_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Highlight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = term.term,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onSpeakTerm(term) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("speak_glossary_term_button")
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isSpeaking) "Vorlesen stoppen" else "Erklärung vorlesen",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("close_glossary_card_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Erklärung schließen",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = term.explanation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlossaryHighlightChips(
    glossary: List<GlossaryTerm>,
    selectedTerm: GlossaryTerm?,
    onTermSelected: (GlossaryTerm) -> Unit,
    modifier: Modifier = Modifier
) {
    val editorialColors = EditorialTheme.colors
    val highlightBg = editorialColors.highlighter
    val selectedBg = editorialColors.highlighterSelected

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        glossary.forEach { entry ->
            val isSelected = selectedTerm?.term.equals(entry.term, ignoreCase = true)
            Surface(
                onClick = { onTermSelected(entry) },
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) selectedBg else highlightBg,
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)
                    }
                ),
                modifier = Modifier.testTag("glossary_chip_${entry.term.lowercase().take(16)}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Highlight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = entry.term,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
