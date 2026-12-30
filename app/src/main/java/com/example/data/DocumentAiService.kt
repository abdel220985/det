package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "DocumentAiService"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val GRAPHIC_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class DocumentAiService {

    private val documentAnalysisSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Kurzer, eindeutiger deutscher Titel des Dokuments (max. 80 Zeichen)"),
            "category" to Schema.enumeration(
                values = listOf("Behörde", "Vertrag", "Rechnung", "Medizin", "Brief", "Sonstiges"),
                description = "Passende Dokumentkategorie"
            ),
            "summary" to Schema.string(
                description = "Sofort verständliche Erklärung auf klarem Alltag-Deutsch: Worum geht es, wer schreibt, was ist wichtig und ob Handlungsbedarf besteht."
            ),
            "keyPoints" to Schema.array(
                items = Schema.string(),
                description = "3 bis 8 präzise Stichpunkte mit Fristen, Beträgen, Aktenzeichen oder konkreten Schritten"
            ),
            "extractedText" to Schema.string(
                description = "Vollständiger, sauber formatierter und direkt bearbeitbarer Text aus dem fotografierten Dokument"
            ),
            "glossary" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "term" to Schema.string(description = "Schwieriger Fachbegriff exakt so geschrieben, wie er im Text oder der Erklärung vorkommt"),
                        "explanation" to Schema.string(description = "Kurze, alltagsnahe Erklärung in leichter Sprache")
                    )
                ),
                description = "Liste schwieriger juristischer, behördlicher, medizinischer oder fachlicher Begriffe aus dem Dokument"
            )
        )
    )

    private val summaryExplanationSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(
                description = "Verständliche, präzise Zusammenfassung des Dokumentinhalts auf klarem Deutsch (2 bis 4 Sätze): Worum geht es, wer ist beteiligt und was ist zu tun?"
            ),
            "simpleExplanation" to Schema.string(
                description = "Einfache Erklärung des gesamten Inhalts in leicht verständlicher Alltagssprache (kurze Sätze, klare Absätze, ohne unnötiges Amts- oder Fachdeutsch)."
            ),
            "keyPoints" to Schema.array(
                items = Schema.string(),
                description = "3 bis 6 wichtige Stichpunkte mit Terminen, Fristen, Beträgen oder konkreten nächsten Schritten"
            ),
            "glossary" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "term" to Schema.string(description = "Schwieriger Fachbegriff exakt wie im Text oder in der Zusammenfassung geschrieben"),
                        "explanation" to Schema.string(description = "Kurze, leicht verständliche Erklärung in 1 bis 2 einfachen Sätzen")
                    )
                ),
                description = "Wichtige schwierige Fachbegriffe, Behördenwörter oder Abkürzungen aus dem Text"
            )
        )
    )

    private val plainLanguageSchema = Schema.obj(
        properties = mapOf(
            "simpleExplanation" to Schema.string(
                description = "Sehr leicht verständliche Erklärung des gesamten Dokuments in Leichter Sprache (kurze Sätze, einfache Wörter, klare Absätze)."
            ),
            "glossary" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "term" to Schema.string(description = "Exakter Fachbegriff aus dem Dokumenttext oder der Erklärung"),
                        "explanation" to Schema.string(description = "Sehr einfache, freundliche Erklärung in 1 bis 2 kurzen Sätzen")
                    )
                ),
                description = "Alle schwierigen Fachbegriffe, Behördenwörter oder Abkürzungen im Dokument"
            )
        )
    )

    private fun createStructuredModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val primaryAnalysisModel by lazy {
        createStructuredModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, documentAnalysisSchema, 8192)
    }
    private val fallbackAnalysisModel by lazy {
        createStructuredModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, documentAnalysisSchema, 8192)
    }

    private val primarySummaryExplanationModel by lazy {
        createStructuredModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, summaryExplanationSchema, 4096)
    }
    private val fallbackSummaryExplanationModel by lazy {
        createStructuredModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, summaryExplanationSchema, 4096)
    }

    private val primaryPlainLanguageModel by lazy {
        createStructuredModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, plainLanguageSchema, 4096)
    }
    private val fallbackPlainLanguageModel by lazy {
        createStructuredModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, plainLanguageSchema, 4096)
    }

    private val primaryTextModel by lazy {
        createTextModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW)
    }
    private val fallbackTextModel by lazy {
        createTextModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeDocument(bitmap: Bitmap): DocumentAnalysisResult {
        try {
            val prompt = content {
                image(bitmap)
                text(
                    """
                    Analysiere dieses fotografierte Dokument sorgfältig auf Deutsch.
                    1. Erstelle einen klaren deutschen Titel und ordne die passende Kategorie zu.
                    2. Erkläre den Inhalt sofort verständlich in Alltagssprache (summary): Worum geht es, was bedeutet das für den Empfänger und gibt es Fristen oder Aufgaben?
                    3. Liste die wichtigsten Fakten, Daten, Beträge und Handlungsschritte als Stichpunkte (keyPoints).
                    4. Extrahiere den gesamten lesbaren Text des Dokuments sauber mit Absätzen als bearbeitbaren Text (extractedText).
                    5. Identifiziere schwierige Fachbegriffe, Amtsdeutsch oder Abkürzungen, die im Text oder der Erklärung vorkommen, und erkläre sie einfach (glossary). Verwende im Feld 'term' die exakte Schreibweise aus dem Text, damit sie per Textmarker hervorgehoben werden können.
                    """.trimIndent()
                )
            }
            val rawJson = runWithFallback(primaryAnalysisModel, fallbackAnalysisModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (rawJson.isBlank()) {
                throw IllegalStateException("Das KI-Modell hat keine Antwort zurückgegeben.")
            }
            val json = JSONObject(rawJson)

            val title = json.optString("title", "Analysiertes Dokument").ifBlank { "Analysiertes Dokument" }
            val category = json.optString("category", "Sonstiges").ifBlank { "Sonstiges" }
            val summary = json.optString("summary", "")
            val extractedText = json.optString("extractedText", "")
            val keyPoints = parseStringArray(json, "keyPoints")
            val glossary = parseGlossaryArray(json)

            return DocumentAnalysisResult(
                title = title,
                category = category,
                summary = summary,
                keyPoints = keyPoints,
                extractedText = extractedText,
                glossary = glossary
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Document analysis timed out", e)
            throw IllegalStateException("Die Dokumentanalyse hat länger als 60 Sekunden gedauert. Bitte versuchen Sie es erneut.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Document analysis failed", e)
            throw e
        }
    }

    suspend fun summarizeAndExplainText(documentText: String): TextSummaryExplanationResult {
        val cleaned = documentText.trim()
        require(cleaned.isNotBlank()) { "Kein extrahierter Text zum Erklären vorhanden." }
        try {
            val prompt = """
                Lies den folgenden extrahierten Dokumenttext sorgfältig und erstelle auf Deutsch:
                1. Eine verständliche Zusammenfassung (summary): Worum geht es genau, was ist der Kern des Dokuments und besteht Handlungsbedarf?
                2. Eine einfache Erklärung (simpleExplanation): Erkläre den Inhalt in klaren, kurzen Sätzen und alltäglicher Sprache, sodass jeder ihn sofort versteht.
                3. Die wichtigsten Stichpunkte (keyPoints) mit konkreten Daten, Fristen, Beträgen oder Schritten.
                4. Schwierige Fachbegriffe oder Behördenwörter (glossary), jeweils mit exakter Schreibweise aus dem Text ('term') und kurzer, einfacher Erklärung ('explanation').

                Extrahierter Dokumenttext:
                ${cleaned.take(14000)}
            """.trimIndent()

            val rawJson = runWithFallback(
                primarySummaryExplanationModel,
                fallbackSummaryExplanationModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (rawJson.isBlank()) {
                throw IllegalStateException("Gemini hat keine Zusammenfassung zurückgegeben.")
            }

            val json = JSONObject(rawJson)
            val summary = json.optString("summary", "").trim()
            val simpleExplanation = json.optString("simpleExplanation", "").trim()
            if (summary.isBlank() && simpleExplanation.isBlank()) {
                throw IllegalStateException("Die Antwort enthielt weder Zusammenfassung noch Erklärung.")
            }

            return TextSummaryExplanationResult(
                summary = summary.ifBlank { simpleExplanation },
                simpleExplanation = simpleExplanation.ifBlank { summary },
                keyPoints = parseStringArray(json, "keyPoints"),
                glossary = parseGlossaryArray(json)
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Summary and explanation generation timed out", e)
            throw IllegalStateException("Zeitüberschreitung nach 60 Sekunden. Bitte erneut versuchen.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Summary and explanation generation failed", e)
            throw e
        }
    }

    suspend fun generatePlainLanguageAndGlossary(
        documentText: String,
        summary: String
    ): PlainLanguageResult {
        try {
            val prompt = """
                Erkläre das folgende Dokument in besonders leichter, klarer deutscher Sprache (kurze Sätze, keine Fremdwörter ohne Erklärung) und finde ALLE schwierigen Fachbegriffe, Rechtswörter, medizinischen Begriffe oder Behördenausdrücke.
                Wichtig: Das Feld 'term' im Glossar MUSS exakt so geschrieben sein, wie das Wort im Dokumenttext oder in der Zusammenfassung vorkommt, damit es im Text per Textmarker sichtbar markiert und angetippt werden kann.

                Zusammenfassung:
                $summary

                Dokumenttext:
                ${documentText.take(12000)}
            """.trimIndent()

            val rawJson = runWithFallback(
                primaryPlainLanguageModel,
                fallbackPlainLanguageModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (rawJson.isBlank()) {
                throw IllegalStateException("Leere Antwort bei der Vereinfachung erhalten.")
            }
            val json = JSONObject(rawJson)
            return PlainLanguageResult(
                simpleExplanation = json.optString("simpleExplanation", "").trim(),
                glossary = parseGlossaryArray(json)
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Plain language generation timed out", e)
            throw IllegalStateException("Zeitüberschreitung nach 60 Sekunden. Bitte erneut versuchen.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Plain language generation failed", e)
            throw e
        }
    }

    fun translateStream(
        sourceText: String,
        targetLanguage: TargetLanguage
    ): Flow<String> = flow {
        val prompt = """
            Übersetze den folgenden Text präzise, natürlich und leicht verständlich ins ${targetLanguage.germanName} (${targetLanguage.nativeName}).
            Gib ausschließlich die fertige Übersetzung ohne einleitende Kommentare oder Markdown-Codeblöcke aus. Behalte Absätze und wichtige Zahlen/Daten genau bei.

            Text:
            ${sourceText.take(14000)}
        """.trimIndent()

        try {
            val finalText = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
                val accumulated = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        emit(accumulated.toString())
                    }
                }
                accumulated.toString()
            }
            if (finalText.isBlank()) {
                throw IllegalStateException("Keine Übersetzung vom Modell erhalten.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Translation stream timed out", e)
            throw IllegalStateException("Die Übersetzung hat das Zeitlimit von 60 Sekunden überschritten.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Translation failed", e)
            throw e
        }
    }

    fun generateReplyDraftStream(
        documentTitle: String,
        documentText: String,
        format: ReplyFormat,
        tone: ReplyTone,
        userNote: String
    ): Flow<String> = flow {
        val formatInstruction = when (format) {
            ReplyFormat.LETTER -> "einen vollständigen, druckfertigen deutschen Brief (mit Platzhaltern für Absender, Datum, Betreff, Anrede und Grußformel)"
            ReplyFormat.EMAIL -> "eine klare, versandfertige deutsche E-Mail (mit Betreffzeile, Anrede, Hauptteil und Grußformel)"
        }
        val toneInstruction = when (tone) {
            ReplyTone.POLITE -> "höflich, freundlich und kooperativ"
            ReplyTone.FORMAL -> "sehr sachlich, rechtssicher und förmlich"
            ReplyTone.INQUIRY -> "klar und bestimmt mit konkreten Rückfragen oder Bitte um Klärung"
        }
        val extraUserNote = if (userNote.isNotBlank()) {
            "\nWichtige eigene Punkte des Nutzers, die unbedingt einfließen sollen:\n$userNote\n"
        } else {
            ""
        }

        val prompt = """
            Erstelle auf Basis des folgenden Dokuments $formatInstruction.
            Der Tonfall soll $toneInstruction sein.
            $extraUserNote
            Gib ausschließlich den fertigen, direkt bearbeitbaren Antwortentwurf auf Deutsch aus (ohne erklärende Vorbemerkungen).

            Dokumenttitel: $documentTitle
            Dokumenttext:
            ${documentText.take(12000)}
        """.trimIndent()

        try {
            val finalDraft = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
                val accumulated = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        emit(accumulated.toString())
                    }
                }
                accumulated.toString()
            }
            if (finalDraft.isBlank()) {
                throw IllegalStateException("Kein Antwortentwurf vom Modell erhalten.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Reply draft timed out", e)
            throw IllegalStateException("Der Antwortentwurf hat das Zeitlimit von 60 Sekunden überschritten.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Reply draft failed", e)
            throw e
        }
    }

    suspend fun generateExplanatoryGraphic(
        title: String,
        summary: String,
        keyPoints: List<String>,
        aspectRatio: GraphicAspectRatio,
        customFocus: String
    ): Bitmap {
        try {
            val sdkAspectRatio = when (aspectRatio) {
                GraphicAspectRatio.RATIO_1_1 -> AspectRatio.SQUARE_1x1
                GraphicAspectRatio.RATIO_2_3 -> AspectRatio.PORTRAIT_2x3
                GraphicAspectRatio.RATIO_3_2 -> AspectRatio.LANDSCAPE_3x2
                GraphicAspectRatio.RATIO_3_4 -> AspectRatio.PORTRAIT_3x4
                GraphicAspectRatio.RATIO_4_3 -> AspectRatio.LANDSCAPE_4x3
                GraphicAspectRatio.RATIO_9_16 -> AspectRatio.PORTRAIT_9x16
                GraphicAspectRatio.RATIO_16_9 -> AspectRatio.LANDSCAPE_16x9
                GraphicAspectRatio.RATIO_21_9 -> AspectRatio.LANDSCAPE_21x9
            }
            val imageConfigBuilder = ImageConfig.builder()
                .setAspectRatio(sdkAspectRatio)
                .setImageSize(ImageSize.SIZE_1K)
            val model = Firebase.ai.generativeModel(
                modelName = "gemini-nano-banana-2.1",
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.IMAGE)
                    imageConfig = imageConfigBuilder.build()
                }
            )

            val focusLine = if (customFocus.isNotBlank()) {
                "Spezieller Schwerpunkt des Nutzers: $customFocus."
            } else {
                "Stelle die wichtigsten Schritte, Fristen oder Zusammenhänge klar visuell dar."
            }
            val pointsBullet = keyPoints.take(5).joinToString("; ")

            val prompt = """
                Create a clean, modern European editorial infographic illustration explaining the core meaning of this document visually.
                Visual style: Warm paper-white background (#F8F6F1), deep ink navy (#16325B) icons and structured diagrams, soft slate blue (#455E82) cards, and warm terracotta (#B85D3B) & amber highlighter accents.
                Composition: Well-balanced visual diagram tailored for a ${aspectRatio.label} frame with clean geometric icons, numbered visual step flow, clear visual hierarchy, generous whitespace, minimal short German labels where helpful, crisp vector print quality, no cluttered walls of text.
                Document topic: $title
                Summary: ${summary.take(600)}
                Key facts: $pointsBullet
                $focusLine
            """.trimIndent()

            val response = withTimeout(GRAPHIC_TIMEOUT_MS) {
                model.generateContent(prompt)
            }
            val bitmap = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image

            return bitmap
                ?: throw IllegalStateException("Das Bildmodell hat keine Erklärgrafik zurückgegeben.")
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Graphic generation timed out", e)
            throw IllegalStateException("Die Grafikerstellung dauerte länger als 60 Sekunden. Bitte erneut versuchen.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Graphic generation failed", e)
            throw e
        }
    }

    private fun parseStringArray(json: JSONObject, key: String): List<String> {
        val array = json.optJSONArray(key) ?: return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optString(i).trim()
                if (item.isNotBlank()) add(item)
            }
        }
    }

    private fun parseGlossaryArray(json: JSONObject): List<GlossaryTerm> {
        val array = json.optJSONArray("glossary") ?: return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val term = obj.optString("term").trim()
                val explanation = obj.optString("explanation").trim()
                if (term.isNotBlank() && explanation.isNotBlank()) {
                    add(GlossaryTerm(term = term, explanation = explanation))
                }
            }
        }
    }
}
