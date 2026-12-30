package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class DocumentRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Bitte melden Sie sich zuerst mit Google an.")
        }
        return uid
    }

    private fun userDocumentsRef(uid: String) =
        db.collection("users").document(uid).collection("documents")

    fun observeDocuments(expectedUid: String): Flow<List<ScannedDocument>> = flow {
        if (expectedUid.isBlank() || auth.currentUser?.uid != expectedUid) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$expectedUid/documents"
        emitAll(
            userDocumentsRef(expectedUid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ScannedDocument::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createDocument(analysis: DocumentAnalysisResult): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/documents"
        return try {
            val uid = requireUserId()
            val docRef = userDocumentsRef(uid).document()
            docPath = docRef.path

            val safeTitle = analysis.title.trim().ifBlank { "Neues Dokument" }.take(200)
            val safeCategory = analysis.category.trim().ifBlank { "Sonstiges" }.take(50)
            val safeSummary = analysis.summary.trim().take(15000)
            val safeKeyPoints = analysis.keyPoints
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .take(30)
            val safeExtracted = analysis.extractedText.trim().take(60000)
            val safeGlossary = analysis.glossary
                .filter { it.term.isNotBlank() && it.explanation.isNotBlank() }
                .take(50)
                .map { mapOf("term" to it.term.trim(), "explanation" to it.explanation.trim()) }

            val payload = mapOf(
                "userId" to uid,
                "title" to safeTitle,
                "category" to safeCategory,
                "summary" to safeSummary,
                "keyPoints" to safeKeyPoints,
                "extractedText" to safeExtracted,
                "editableText" to safeExtracted,
                "simpleExplanation" to "",
                "glossary" to safeGlossary,
                "translations" to emptyMap<String, String>(),
                "replyDraft" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTitleAndText(
        documentId: String,
        title: String,
        editableText: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/documents/$documentId"
        return try {
            val uid = requireUserId()
            require(documentId.isNotBlank()) { "Dokument-ID fehlt." }
            val safeTitle = title.trim().ifBlank { "Unbenanntes Dokument" }.take(200)
            val safeText = editableText.take(60000)
            val docRef = userDocumentsRef(uid).document(documentId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to safeTitle,
                    "editableText" to safeText,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePlainLanguageAndGlossary(
        documentId: String,
        simpleExplanation: String,
        glossary: List<GlossaryTerm>
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/documents/$documentId"
        return try {
            val uid = requireUserId()
            require(documentId.isNotBlank()) { "Dokument-ID fehlt." }
            val safeSimple = simpleExplanation.trim().take(20000)
            val safeGlossary = glossary
                .filter { it.term.isNotBlank() && it.explanation.isNotBlank() }
                .take(50)
                .map { mapOf("term" to it.term.trim(), "explanation" to it.explanation.trim()) }
            val docRef = userDocumentsRef(uid).document(documentId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "simpleExplanation" to safeSimple,
                    "glossary" to safeGlossary,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSummaryAndExplanation(
        documentId: String,
        editableText: String,
        summary: String,
        simpleExplanation: String,
        keyPoints: List<String>,
        glossary: List<GlossaryTerm>
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/documents/$documentId"
        return try {
            val uid = requireUserId()
            require(documentId.isNotBlank()) { "Dokument-ID fehlt." }
            val safeText = editableText.take(60000)
            val safeSummary = summary.trim().take(15000)
            val safeSimple = simpleExplanation.trim().take(20000)
            val safeKeyPoints = keyPoints
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .take(30)
            val safeGlossary = glossary
                .filter { it.term.isNotBlank() && it.explanation.isNotBlank() }
                .take(50)
                .map { mapOf("term" to it.term.trim(), "explanation" to it.explanation.trim()) }
            val docRef = userDocumentsRef(uid).document(documentId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "editableText" to safeText,
                    "summary" to safeSummary,
                    "simpleExplanation" to safeSimple,
                    "keyPoints" to safeKeyPoints,
                    "glossary" to safeGlossary,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTranslation(
        documentId: String,
        language: TargetLanguage,
        translatedText: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/documents/$documentId"
        return try {
            val uid = requireUserId()
            require(documentId.isNotBlank()) { "Dokument-ID fehlt." }
            val docRef = userDocumentsRef(uid).document(documentId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "translations.${language.code}" to translatedText.trim().take(40000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateReplyDraft(
        documentId: String,
        replyDraft: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/documents/$documentId"
        return try {
            val uid = requireUserId()
            require(documentId.isNotBlank()) { "Dokument-ID fehlt." }
            val docRef = userDocumentsRef(uid).document(documentId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "replyDraft" to replyDraft.take(30000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDocument(documentId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/documents/$documentId"
        return try {
            val uid = requireUserId()
            require(documentId.isNotBlank()) { "Dokument-ID fehlt." }
            val docRef = userDocumentsRef(uid).document(documentId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
