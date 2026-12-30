package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale

@Keep
@IgnoreExtraProperties
data class GlossaryTerm(
    val term: String = "",
    val explanation: String = ""
)

@Keep
@IgnoreExtraProperties
data class ScannedDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "Sonstiges",
    val summary: String = "",
    val keyPoints: List<String> = emptyList(),
    val extractedText: String = "",
    val editableText: String = "",
    val simpleExplanation: String = "",
    val glossary: List<GlossaryTerm> = emptyList(),
    val translations: Map<String, String> = emptyMap(),
    val replyDraft: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class DocumentAnalysisResult(
    val title: String,
    val category: String,
    val summary: String,
    val keyPoints: List<String>,
    val extractedText: String,
    val glossary: List<GlossaryTerm>
)

data class PlainLanguageResult(
    val simpleExplanation: String,
    val glossary: List<GlossaryTerm>
)

data class TextSummaryExplanationResult(
    val summary: String,
    val simpleExplanation: String,
    val keyPoints: List<String>,
    val glossary: List<GlossaryTerm>
)

enum class TargetLanguage(
    val code: String,
    val germanName: String,
    val nativeName: String,
    val locale: Locale,
    val rtlDirection: Boolean
) {
    ARABIC("ar", "Arabisch", "العربية", Locale("ar"), true),
    POLISH("pl", "Polnisch", "Polski", Locale("pl"), false),
    ENGLISH("en", "Englisch", "English", Locale.ENGLISH, false),
    CHINESE("zh", "Chinesisch", "中文", Locale.SIMPLIFIED_CHINESE, false),
    RUSSIAN("ru", "Russisch", "Русский", Locale("ru"), false)
}

enum class TranslationSourceMode(val label: String) {
    SUMMARY("Erklärung"),
    FULL_TEXT("Volltext")
}

enum class ReplyFormat(val label: String) {
    LETTER("Brief"),
    EMAIL("E-Mail")
}

enum class ReplyTone(val label: String) {
    POLITE("Höflich"),
    FORMAL("Förmlich"),
    INQUIRY("Rückfrage")
}

enum class GraphicAspectRatio(
    val label: String,
    val subtitle: String,
    val apiValue: String,
    val previewRatio: Float
) {
    RATIO_1_1("1:1", "Quadrat", "1:1", 1f),
    RATIO_2_3("2:3", "Hochformat", "2:3", 2f / 3f),
    RATIO_3_2("3:2", "Foto", "3:2", 3f / 2f),
    RATIO_3_4("3:4", "Dokument", "3:4", 3f / 4f),
    RATIO_4_3("4:3", "Klassisch", "4:3", 4f / 3f),
    RATIO_9_16("9:16", "Story", "9:16", 9f / 16f),
    RATIO_16_9("16:9", "Breitbild", "16:9", 16f / 9f),
    RATIO_21_9("21:9", "Panorama", "21:9", 21f / 9f)
}
