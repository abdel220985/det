package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.DocumentAiService
import com.example.data.DocumentRepository
import com.example.data.GraphicAspectRatio
import com.example.data.ReplyFormat
import com.example.data.ReplyTone
import com.example.data.ScannedDocument
import com.example.data.TargetLanguage
import com.example.data.TextSummaryExplanationResult
import com.example.data.TranslationSourceMode
import com.example.util.loadScaledBitmapFromUri
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "KlarDokumentVM"

sealed interface DocumentsUiState {
    data object Loading : DocumentsUiState
    data class Success(val documents: List<ScannedDocument>) : DocumentsUiState
    data class Error(val message: String) : DocumentsUiState
}

sealed interface ScanUiState {
    data object Idle : ScanUiState
    data class Analyzing(val previewBitmap: Bitmap?) : ScanUiState
    data class Error(val message: String) : ScanUiState
}

sealed interface PlainLanguageUiState {
    data object Idle : PlainLanguageUiState
    data object Loading : PlainLanguageUiState
    data class Error(val message: String) : PlainLanguageUiState
}

sealed interface SummaryExplanationUiState {
    data object Idle : SummaryExplanationUiState
    data object Loading : SummaryExplanationUiState
    data class Success(val result: TextSummaryExplanationResult) : SummaryExplanationUiState
    data class Error(val message: String) : SummaryExplanationUiState
}

data class TranslationUiState(
    val selectedLanguage: TargetLanguage = TargetLanguage.ARABIC,
    val sourceMode: TranslationSourceMode = TranslationSourceMode.SUMMARY,
    val loading: Boolean = false,
    val streamingText: String = "",
    val error: String? = null
)

data class ReplyUiState(
    val format: ReplyFormat = ReplyFormat.EMAIL,
    val tone: ReplyTone = ReplyTone.POLITE,
    val userNote: String = "",
    val loading: Boolean = false,
    val streamingText: String = "",
    val error: String? = null
)

sealed interface GraphicGenerationState {
    data object Idle : GraphicGenerationState
    data object Loading : GraphicGenerationState
    data class Success(val bitmap: Bitmap, val ratio: GraphicAspectRatio) : GraphicGenerationState
    data class Error(val message: String) : GraphicGenerationState
}

data class GraphicStudioState(
    val selectedRatio: GraphicAspectRatio = GraphicAspectRatio.RATIO_16_9,
    val customFocus: String = "",
    val generation: GraphicGenerationState = GraphicGenerationState.Idle
)

class KlarDokumentViewModel(
    private val userId: String,
    private val repository: DocumentRepository,
    private val aiService: DocumentAiService
) : ViewModel() {

    val documentsState: StateFlow<DocumentsUiState> = repository.observeDocuments(userId)
        .map<List<ScannedDocument>, DocumentsUiState> { DocumentsUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(
                DocumentsUiState.Error(
                    rootError.localizedMessage ?: "Dokumente konnten nicht geladen werden."
                )
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = DocumentsUiState.Loading
        )

    private val _selectedDocumentId = MutableStateFlow<String?>(null)
    val selectedDocumentId: StateFlow<String?> = _selectedDocumentId.asStateFlow()

    val selectedDocument: StateFlow<ScannedDocument?> = combine(
        documentsState,
        _selectedDocumentId
    ) { docsState, docId ->
        if (docId == null) return@combine null
        (docsState as? DocumentsUiState.Success)?.documents?.firstOrNull { it.id == docId }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = null
    )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    private val _scanState = MutableStateFlow<ScanUiState>(ScanUiState.Idle)
    val scanState: StateFlow<ScanUiState> = _scanState.asStateFlow()

    private val _plainLanguageState = MutableStateFlow<PlainLanguageUiState>(PlainLanguageUiState.Idle)
    val plainLanguageState: StateFlow<PlainLanguageUiState> = _plainLanguageState.asStateFlow()

    private val _summaryExplanationState =
        MutableStateFlow<SummaryExplanationUiState>(SummaryExplanationUiState.Idle)
    val summaryExplanationState: StateFlow<SummaryExplanationUiState> =
        _summaryExplanationState.asStateFlow()

    private val _translationState = MutableStateFlow(TranslationUiState())
    val translationState: StateFlow<TranslationUiState> = _translationState.asStateFlow()

    private val _replyState = MutableStateFlow(ReplyUiState())
    val replyState: StateFlow<ReplyUiState> = _replyState.asStateFlow()

    private val _graphicState = MutableStateFlow(GraphicStudioState())
    val graphicState: StateFlow<GraphicStudioState> = _graphicState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private var summaryExplanationJob: Job? = null
    private var translationJob: Job? = null
    private var replyJob: Job? = null
    private var graphicJob: Job? = null

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(category: String?) {
        _selectedCategory.value = category
    }

    fun openDocument(documentId: String) {
        _selectedDocumentId.value = documentId
        resetWorkspaceTransientState()
    }

    fun closeDocument() {
        _selectedDocumentId.value = null
        resetWorkspaceTransientState()
    }

    private fun resetWorkspaceTransientState() {
        summaryExplanationJob?.cancel()
        translationJob?.cancel()
        replyJob?.cancel()
        graphicJob?.cancel()
        _plainLanguageState.value = PlainLanguageUiState.Idle
        _summaryExplanationState.value = SummaryExplanationUiState.Idle
        _translationState.value = TranslationUiState()
        _replyState.value = ReplyUiState()
        _graphicState.value = GraphicStudioState()
    }

    fun clearScanError() {
        if (_scanState.value is ScanUiState.Error) {
            _scanState.value = ScanUiState.Idle
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun analyzeImageUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _scanState.value = ScanUiState.Analyzing(null)
            try {
                val bitmap = loadScaledBitmapFromUri(context, uri)
                    ?: throw IllegalStateException("Das ausgewählte Bild konnte nicht gelesen werden.")
                _scanState.value = ScanUiState.Analyzing(bitmap)

                val analysis = aiService.analyzeDocument(bitmap)
                val saveResult = repository.createDocument(analysis)
                saveResult.fold(
                    onSuccess = { newDocId ->
                        _scanState.value = ScanUiState.Idle
                        openDocument(newDocId)
                        _snackbarMessage.value = "Dokument analysiert und in der Cloud gespeichert."
                    },
                    onFailure = { err ->
                        _scanState.value = ScanUiState.Error(
                            err.localizedMessage ?: "Speichern in der Cloud fehlgeschlagen."
                        )
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image analysis failed", e)
                _scanState.value = ScanUiState.Error(
                    e.localizedMessage ?: "Die Dokumentanalyse ist fehlgeschlagen."
                )
            }
        }
    }

    fun saveEditedDocument(documentId: String, title: String, editableText: String) {
        viewModelScope.launch {
            val result = repository.updateTitleAndText(documentId, title, editableText)
            result.fold(
                onSuccess = { _snackbarMessage.value = "Änderungen in der Cloud gespeichert." },
                onFailure = { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Speichern fehlgeschlagen."
                }
            )
        }
    }

    fun summarizeAndExplainExtractedText(
        document: ScannedDocument,
        textOverride: String? = null
    ) {
        val sourceText = (textOverride ?: document.editableText.ifBlank { document.extractedText }).trim()
        if (sourceText.isBlank()) {
            _summaryExplanationState.value = SummaryExplanationUiState.Error(
                "Es ist kein Text zum Zusammenfassen und Erklären vorhanden."
            )
            return
        }

        summaryExplanationJob?.cancel()
        summaryExplanationJob = viewModelScope.launch {
            _summaryExplanationState.value = SummaryExplanationUiState.Loading
            try {
                val result = aiService.summarizeAndExplainText(sourceText)
                val mergedGlossary = (result.glossary + document.glossary)
                    .distinctBy { it.term.lowercase() }
                    .take(50)
                val saveResult = repository.updateSummaryAndExplanation(
                    documentId = document.id,
                    editableText = sourceText,
                    summary = result.summary,
                    simpleExplanation = result.simpleExplanation,
                    keyPoints = result.keyPoints.ifEmpty { document.keyPoints },
                    glossary = mergedGlossary
                )
                saveResult.fold(
                    onSuccess = {
                        _summaryExplanationState.value = SummaryExplanationUiState.Success(result)
                        _snackbarMessage.value = "Zusammenfassung & einfache Erklärung wurden erstellt."
                    },
                    onFailure = { err ->
                        _summaryExplanationState.value = SummaryExplanationUiState.Error(
                            err.localizedMessage ?: "Speichern der Erklärung fehlgeschlagen."
                        )
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Summary and explanation generation failed", e)
                _summaryExplanationState.value = SummaryExplanationUiState.Error(
                    e.localizedMessage ?: "Zusammenfassung und Erklärung konnten nicht erstellt werden."
                )
            }
        }
    }

    fun generatePlainLanguageAndGlossary(document: ScannedDocument) {
        viewModelScope.launch {
            _plainLanguageState.value = PlainLanguageUiState.Loading
            try {
                val sourceText = document.editableText.ifBlank { document.extractedText }
                val result = aiService.generatePlainLanguageAndGlossary(
                    documentText = sourceText,
                    summary = document.summary
                )
                val mergedGlossary = (result.glossary + document.glossary)
                    .distinctBy { it.term.lowercase() }
                    .take(50)
                val saveResult = repository.updatePlainLanguageAndGlossary(
                    documentId = document.id,
                    simpleExplanation = result.simpleExplanation,
                    glossary = mergedGlossary
                )
                saveResult.fold(
                    onSuccess = {
                        _plainLanguageState.value = PlainLanguageUiState.Idle
                        _snackbarMessage.value = "Leichte Sprache & Textmarker-Begriffe aktualisiert."
                    },
                    onFailure = { err ->
                        _plainLanguageState.value = PlainLanguageUiState.Error(
                            err.localizedMessage ?: "Speichern fehlgeschlagen."
                        )
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Plain language failed", e)
                _plainLanguageState.value = PlainLanguageUiState.Error(
                    e.localizedMessage ?: "Erstellung der leichten Sprache fehlgeschlagen."
                )
            }
        }
    }

    fun selectTranslationLanguage(language: TargetLanguage) {
        if (_translationState.value.selectedLanguage != language) {
            translationJob?.cancel()
            _translationState.value = _translationState.value.copy(
                selectedLanguage = language,
                loading = false,
                streamingText = "",
                error = null
            )
        } else {
            _translationState.value = _translationState.value.copy(error = null)
        }
    }

    fun selectTranslationSourceMode(mode: TranslationSourceMode) {
        _translationState.value = _translationState.value.copy(
            sourceMode = mode,
            error = null
        )
    }

    fun translateDocument(
        document: ScannedDocument,
        textOverride: String? = null,
        languageOverride: TargetLanguage? = null
    ) {
        val current = _translationState.value
        val language = languageOverride ?: current.selectedLanguage
        val effectiveMode = if (textOverride != null) {
            TranslationSourceMode.FULL_TEXT
        } else {
            current.sourceMode
        }
        val sourceText = when {
            textOverride != null -> textOverride.trim()
            effectiveMode == TranslationSourceMode.SUMMARY -> document.summary.ifBlank { document.editableText }
            else -> document.editableText.ifBlank { document.extractedText }
        }
        if (sourceText.isBlank()) {
            _translationState.value = current.copy(
                selectedLanguage = language,
                sourceMode = effectiveMode,
                loading = false,
                error = "Kein Text zum Übersetzen vorhanden."
            )
            return
        }

        translationJob?.cancel()
        translationJob = viewModelScope.launch {
            _translationState.value = current.copy(
                selectedLanguage = language,
                sourceMode = effectiveMode,
                loading = true,
                streamingText = "",
                error = null
            )
            var latestText = ""
            try {
                aiService.translateStream(sourceText, language).collect { partial ->
                    latestText = partial
                    _translationState.value = _translationState.value.copy(
                        loading = true,
                        streamingText = partial
                    )
                }
                _translationState.value = _translationState.value.copy(
                    loading = false,
                    streamingText = latestText
                )
                val saveRes = repository.updateTranslation(document.id, language, latestText)
                saveRes.fold(
                    onSuccess = {
                        _snackbarMessage.value = "Übersetzung (${language.germanName}) gespeichert."
                    },
                    onFailure = { err ->
                        _translationState.value = _translationState.value.copy(
                            error = err.localizedMessage ?: "Übersetzung konnte nicht gespeichert werden."
                        )
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Translation failed", e)
                _translationState.value = _translationState.value.copy(
                    loading = false,
                    error = e.localizedMessage ?: "Übersetzung fehlgeschlagen."
                )
            }
        }
    }

    fun updateReplyFormat(format: ReplyFormat) {
        _replyState.value = _replyState.value.copy(format = format, error = null)
    }

    fun updateReplyTone(tone: ReplyTone) {
        _replyState.value = _replyState.value.copy(tone = tone, error = null)
    }

    fun updateReplyUserNote(note: String) {
        _replyState.value = _replyState.value.copy(userNote = note)
    }

    fun generateReplyDraft(document: ScannedDocument) {
        val current = _replyState.value
        val sourceText = document.editableText.ifBlank { document.extractedText.ifBlank { document.summary } }
        replyJob?.cancel()
        replyJob = viewModelScope.launch {
            _replyState.value = current.copy(
                loading = true,
                streamingText = "",
                error = null
            )
            var latestDraft = ""
            try {
                aiService.generateReplyDraftStream(
                    documentTitle = document.title,
                    documentText = sourceText,
                    format = current.format,
                    tone = current.tone,
                    userNote = current.userNote
                ).collect { partial ->
                    latestDraft = partial
                    _replyState.value = _replyState.value.copy(
                        loading = true,
                        streamingText = partial
                    )
                }
                _replyState.value = _replyState.value.copy(
                    loading = false,
                    streamingText = latestDraft
                )
                repository.updateReplyDraft(document.id, latestDraft).fold(
                    onSuccess = { _snackbarMessage.value = "Antwortentwurf gespeichert." },
                    onFailure = { err ->
                        _replyState.value = _replyState.value.copy(
                            error = err.localizedMessage ?: "Entwurf konnte nicht gespeichert werden."
                        )
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Reply draft failed", e)
                _replyState.value = _replyState.value.copy(
                    loading = false,
                    error = e.localizedMessage ?: "Antwortentwurf fehlgeschlagen."
                )
            }
        }
    }

    fun saveReplyDraft(documentId: String, draft: String) {
        viewModelScope.launch {
            repository.updateReplyDraft(documentId, draft).fold(
                onSuccess = { _snackbarMessage.value = "Antwortentwurf in der Cloud gespeichert." },
                onFailure = { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Speichern fehlgeschlagen."
                }
            )
        }
    }

    fun selectGraphicAspectRatio(ratio: GraphicAspectRatio) {
        _graphicState.value = _graphicState.value.copy(selectedRatio = ratio)
    }

    fun updateGraphicFocus(focus: String) {
        _graphicState.value = _graphicState.value.copy(customFocus = focus)
    }

    fun generateExplanatoryGraphic(document: ScannedDocument) {
        val current = _graphicState.value
        graphicJob?.cancel()
        graphicJob = viewModelScope.launch {
            _graphicState.value = current.copy(generation = GraphicGenerationState.Loading)
            try {
                val bitmap = aiService.generateExplanatoryGraphic(
                    title = document.title,
                    summary = document.summary,
                    keyPoints = document.keyPoints,
                    aspectRatio = current.selectedRatio,
                    customFocus = current.customFocus
                )
                _graphicState.value = _graphicState.value.copy(
                    generation = GraphicGenerationState.Success(bitmap, current.selectedRatio)
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Graphic generation failed", e)
                _graphicState.value = _graphicState.value.copy(
                    generation = GraphicGenerationState.Error(
                        e.localizedMessage ?: "Erklärgrafik konnte nicht erstellt werden."
                    )
                )
            }
        }
    }

    fun deleteDocument(documentId: String) {
        viewModelScope.launch {
            repository.deleteDocument(documentId).fold(
                onSuccess = {
                    if (_selectedDocumentId.value == documentId) {
                        closeDocument()
                    }
                    _snackbarMessage.value = "Dokument gelöscht."
                },
                onFailure = { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Löschen fehlgeschlagen."
                }
            )
        }
    }

    companion object {
        fun provideFactory(
            context: Context,
            userId: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                KlarDokumentViewModel(
                    userId = userId,
                    repository = DocumentRepository(context),
                    aiService = DocumentAiService()
                )
            }
        }
    }
}
