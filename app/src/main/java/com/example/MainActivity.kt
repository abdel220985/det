package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.firebase.configureAppCheck
import com.example.firebase.signOutUser
import com.example.ui.components.AppearanceSettingsSheet
import com.example.ui.screens.ArchiveHomeScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CameraCaptureScreen
import com.example.ui.screens.DocumentWorkspaceScreen
import com.example.ui.theme.EditorialPapierweissTheme
import com.example.ui.theme.EditorialThemeSettings
import com.example.ui.theme.ReadingScale
import com.example.ui.theme.ThemePreferencesRepository
import com.example.util.DocumentSpeechManager
import com.example.viewmodel.KlarDokumentViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1 (REQUIRED): Configure App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )

        val themePrefs = ThemePreferencesRepository(applicationContext)

        setContent {
            val themeSettings by themePrefs.settings.collectAsStateWithLifecycle(
                initialValue = EditorialThemeSettings()
            )
            val scope = rememberCoroutineScope()
            var showAppearanceSheet by remember { mutableStateOf(false) }

            LaunchedEffect(themeSettings.darkModeEnabled) {
                val barStyle = if (themeSettings.darkModeEnabled) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }

            EditorialPapierweissTheme(
                darkTheme = themeSettings.darkModeEnabled,
                readingScale = themeSettings.readingScale
            ) {
                KlarDokumentRoot(
                    onOpenAppearanceSettings = { showAppearanceSheet = true }
                )

                if (showAppearanceSheet) {
                    AppearanceSettingsSheet(
                        settings = themeSettings,
                        onSelectDarkMode = { enabled ->
                            scope.launch { themePrefs.setDarkMode(enabled) }
                        },
                        onSelectReadingScale = { scale: ReadingScale ->
                            scope.launch { themePrefs.setReadingScale(scale) }
                        },
                        onDismiss = { showAppearanceSheet = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun KlarDokumentRoot(
    onOpenAppearanceSettings: () -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onOpenAppearanceSettings = onOpenAppearanceSettings
        )
    } else {
        key(signedInUser.uid) {
            AuthenticatedKlarDokumentApp(
                user = signedInUser,
                onOpenAppearanceSettings = onOpenAppearanceSettings,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@Composable
private fun AuthenticatedKlarDokumentApp(
    user: FirebaseUser,
    onOpenAppearanceSettings: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val speechManager = remember(context) { DocumentSpeechManager(context) }
    DisposableEffect(speechManager) {
        onDispose { speechManager.shutdown() }
    }

    val viewModel: KlarDokumentViewModel = viewModel(
        key = user.uid,
        factory = KlarDokumentViewModel.provideFactory(context, user.uid)
    )

    val documentsState by viewModel.documentsState.collectAsStateWithLifecycle()
    val selectedDocument by viewModel.selectedDocument.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val scanState by viewModel.scanState.collectAsStateWithLifecycle()
    val plainLanguageState by viewModel.plainLanguageState.collectAsStateWithLifecycle()
    val summaryExplanationState by viewModel.summaryExplanationState.collectAsStateWithLifecycle()
    val translationState by viewModel.translationState.collectAsStateWithLifecycle()
    val replyState by viewModel.replyState.collectAsStateWithLifecycle()
    val graphicState by viewModel.graphicState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val speechState by speechManager.state.collectAsStateWithLifecycle()
    var showCameraCapture by remember { mutableStateOf(false) }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    LaunchedEffect(speechState.statusNotice) {
        val notice = speechState.statusNotice
        if (notice != null) {
            snackbarHostState.showSnackbar(notice)
            speechManager.clearNotice()
        }
    }

    val activeDoc = selectedDocument
    if (showCameraCapture) {
        CameraCaptureScreen(
            onPhotoCaptured = { uri ->
                showCameraCapture = false
                viewModel.analyzeImageUri(context, uri)
            },
            onClose = { showCameraCapture = false }
        )
    } else if (activeDoc != null) {
        DocumentWorkspaceScreen(
            document = activeDoc,
            plainLanguageState = plainLanguageState,
            summaryExplanationState = summaryExplanationState,
            translationState = translationState,
            replyState = replyState,
            graphicState = graphicState,
            speechState = speechState,
            snackbarHostState = snackbarHostState,
            onBack = {
                speechManager.stop()
                viewModel.closeDocument()
            },
            onDeleteDocument = {
                speechManager.stop()
                viewModel.deleteDocument(activeDoc.id)
            },
            onSaveEditedDocument = { title, text ->
                viewModel.saveEditedDocument(activeDoc.id, title, text)
            },
            onSummarizeExtractedText = { textOverride ->
                viewModel.summarizeAndExplainExtractedText(activeDoc, textOverride)
            },
            onGeneratePlainLanguage = {
                viewModel.generatePlainLanguageAndGlossary(activeDoc)
            },
            onSelectTranslationLanguage = { lang ->
                speechManager.stop()
                viewModel.selectTranslationLanguage(lang)
            },
            onSelectTranslationSourceMode = viewModel::selectTranslationSourceMode,
            onTranslate = {
                speechManager.stop()
                viewModel.translateDocument(activeDoc)
            },
            onTranslateExtractedText = { text, lang ->
                speechManager.stop()
                viewModel.translateDocument(
                    document = activeDoc,
                    textOverride = text,
                    languageOverride = lang
                )
            },
            onUpdateReplyFormat = viewModel::updateReplyFormat,
            onUpdateReplyTone = viewModel::updateReplyTone,
            onUpdateReplyNote = viewModel::updateReplyUserNote,
            onGenerateReply = { viewModel.generateReplyDraft(activeDoc) },
            onSaveReplyDraft = { draft -> viewModel.saveReplyDraft(activeDoc.id, draft) },
            onSelectGraphicRatio = viewModel::selectGraphicAspectRatio,
            onUpdateGraphicFocus = viewModel::updateGraphicFocus,
            onGenerateGraphic = { viewModel.generateExplanatoryGraphic(activeDoc) },
            onToggleSpeak = { key, text, locale, label ->
                speechManager.toggleSpeak(key, text, locale, label)
            },
            onShowMessage = viewModel::showMessage,
            onOpenAppearanceSettings = onOpenAppearanceSettings
        )
    } else {
        ArchiveHomeScreen(
            userDisplayName = user.displayName,
            documentsState = documentsState,
            scanState = scanState,
            searchQuery = searchQuery,
            selectedCategory = selectedCategory,
            snackbarHostState = snackbarHostState,
            onSearchQueryChange = viewModel::updateSearchQuery,
            onSelectCategory = viewModel::selectCategory,
            onOpenCamera = {
                speechManager.stop()
                showCameraCapture = true
            },
            onImageSelected = { uri -> viewModel.analyzeImageUri(context, uri) },
            onOpenDocument = { id ->
                speechManager.stop()
                viewModel.openDocument(id)
            },
            onDeleteDocument = viewModel::deleteDocument,
            onDismissScanError = viewModel::clearScanError,
            onOpenAppearanceSettings = onOpenAppearanceSettings,
            onSignOut = {
                speechManager.stop()
                signOutUser(
                    credentialManager = credentialManager,
                    scope = scope,
                    onSignOutComplete = onSignedOut
                )
            }
        )
    }
}
