package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GraphicAspectRatio
import com.example.data.ReplyFormat
import com.example.data.ReplyTone
import com.example.data.ScannedDocument
import com.example.data.TargetLanguage
import com.example.data.TranslationSourceMode
import com.example.ui.components.AppearanceToggleButton
import com.example.ui.components.EditorialHairlineDivider
import com.example.ui.components.editorialPaperBackdrop
import com.example.util.SpeechState
import com.example.util.sharePlainText
import com.example.viewmodel.GraphicStudioState
import com.example.viewmodel.PlainLanguageUiState
import com.example.viewmodel.ReplyUiState
import com.example.viewmodel.SummaryExplanationUiState
import com.example.viewmodel.TranslationUiState
import java.util.Locale

private enum class WorkspaceTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    UNDERSTAND(
        R.string.tab_understand,
        Icons.Filled.Description,
        Icons.Outlined.Description,
        "workspace_tab_understand"
    ),
    EDIT(
        R.string.tab_edit,
        Icons.Filled.EditNote,
        Icons.Outlined.EditNote,
        "workspace_tab_edit"
    ),
    REACT(
        R.string.tab_react,
        Icons.Filled.Translate,
        Icons.Outlined.Translate,
        "workspace_tab_react"
    ),
    GRAPHIC(
        R.string.tab_graphic,
        Icons.Filled.AspectRatio,
        Icons.Outlined.AspectRatio,
        "workspace_tab_graphic"
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentWorkspaceScreen(
    document: ScannedDocument,
    plainLanguageState: PlainLanguageUiState,
    summaryExplanationState: SummaryExplanationUiState,
    translationState: TranslationUiState,
    replyState: ReplyUiState,
    graphicState: GraphicStudioState,
    speechState: SpeechState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onDeleteDocument: () -> Unit,
    onSaveEditedDocument: (title: String, editableText: String) -> Unit,
    onSummarizeExtractedText: (String?) -> Unit,
    onGeneratePlainLanguage: () -> Unit,
    onSelectTranslationLanguage: (TargetLanguage) -> Unit,
    onSelectTranslationSourceMode: (TranslationSourceMode) -> Unit,
    onTranslate: () -> Unit,
    onTranslateExtractedText: (text: String, language: TargetLanguage) -> Unit,
    onUpdateReplyFormat: (ReplyFormat) -> Unit,
    onUpdateReplyTone: (ReplyTone) -> Unit,
    onUpdateReplyNote: (String) -> Unit,
    onGenerateReply: () -> Unit,
    onSaveReplyDraft: (String) -> Unit,
    onSelectGraphicRatio: (GraphicAspectRatio) -> Unit,
    onUpdateGraphicFocus: (String) -> Unit,
    onGenerateGraphic: () -> Unit,
    onToggleSpeak: (key: String, text: String, locale: Locale, label: String) -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenAppearanceSettings: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var activeTab by rememberSaveable(document.id) { mutableStateOf(WorkspaceTab.UNDERSTAND) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.editorialPaperBackdrop(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Column {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        ),
                        navigationIcon = {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("workspace_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_back),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = document.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = document.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    val shareBody = buildString {
                                        appendLine(document.title)
                                        appendLine()
                                        if (document.summary.isNotBlank()) {
                                            appendLine("Erklärung:")
                                            appendLine(document.summary)
                                            appendLine()
                                        }
                                        val body = document.editableText.ifBlank { document.extractedText }
                                        if (body.isNotBlank()) {
                                            appendLine("Text:")
                                            appendLine(body)
                                        }
                                    }
                                    sharePlainText(context, document.title, shareBody.trim())
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("workspace_share_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Dokument teilen",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            AppearanceToggleButton(onClick = onOpenAppearanceSettings)
                            IconButton(
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("workspace_delete_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_delete_document),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    )
                    EditorialHairlineDivider()
                }
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        WorkspaceTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        WorkspaceTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                    ) {
                        when (activeTab) {
                            WorkspaceTab.UNDERSTAND -> UnderstandTab(
                                document = document,
                                plainLanguageState = plainLanguageState,
                                summaryExplanationState = summaryExplanationState,
                                speechState = speechState,
                                onSummarizeFromExtractedText = { onSummarizeExtractedText(null) },
                                onGeneratePlainLanguage = onGeneratePlainLanguage,
                                onToggleSpeak = onToggleSpeak
                            )

                            WorkspaceTab.EDIT -> EditTextTab(
                                document = document,
                                summaryExplanationState = summaryExplanationState,
                                translationState = translationState,
                                speechState = speechState,
                                onSave = onSaveEditedDocument,
                                onSummarizeWithGemini = { text -> onSummarizeExtractedText(text) },
                                onTranslateWithGemini = onTranslateExtractedText,
                                onOpenUnderstandTab = { activeTab = WorkspaceTab.UNDERSTAND },
                                onOpenReactTab = { activeTab = WorkspaceTab.REACT },
                                onToggleSpeak = onToggleSpeak,
                                onShowMessage = onShowMessage
                            )

                            WorkspaceTab.REACT -> ReactTab(
                                document = document,
                                translationState = translationState,
                                replyState = replyState,
                                speechState = speechState,
                                onSelectLanguage = onSelectTranslationLanguage,
                                onSelectSourceMode = onSelectTranslationSourceMode,
                                onTranslate = onTranslate,
                                onUpdateReplyFormat = onUpdateReplyFormat,
                                onUpdateReplyTone = onUpdateReplyTone,
                                onUpdateReplyNote = onUpdateReplyNote,
                                onGenerateReply = onGenerateReply,
                                onSaveReplyDraft = onSaveReplyDraft,
                                onToggleSpeak = onToggleSpeak,
                                onShowMessage = onShowMessage
                            )

                            WorkspaceTab.GRAPHIC -> GraphicStudioTab(
                                document = document,
                                graphicState = graphicState,
                                onSelectRatio = onSelectGraphicRatio,
                                onUpdateFocus = onUpdateGraphicFocus,
                                onGenerateGraphic = onGenerateGraphic,
                                onShowMessage = onShowMessage
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Dokument löschen?") },
            text = { Text("„${document.title}“ wird dauerhaft aus Ihrem Cloud-Archiv entfernt.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteDocument()
                    }
                ) {
                    Text("Löschen", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Abbrechen")
                }
            }
        )
    }
}
