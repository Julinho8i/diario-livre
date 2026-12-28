package org.opendiario.app.intelligence

/**
 * Pipeline de texto 100% local e sem modelos proprietários.
 * Substitui, de forma aproximada, a identificação de idioma e a
 * classificação de texto feitas por modelos embarcados em apps fechados.
 */
data class TextInsights(
    val likelyLanguage: String,
    val readingMinutes: Int,
    val wordCount: Int,
    val topKeywords: List<String>
)

object TextInsightsAnalyzer {
    private val ptStopwords = setOf(
        "de", "a", "o", "que", "e", "do", "da", "em", "um", "para", "com", "não",
        "uma", "os", "no", "se", "na", "por", "mais", "as", "dos", "como", "mas",
        "foi", "ao", "ele", "das", "tem", "à", "seu", "sua", "ou", "ser", "quando"
    )
    private val enStopwords = setOf(
        "the", "be", "to", "of", "and", "a", "in", "that", "it", "was", "for", "on",
        "are", "as", "with", "his", "they", "i", "at", "be", "this", "have", "from"
    )
    private val stopwords = ptStopwords + enStopwords

    fun analyze(text: String): TextInsights {
        val words = Regex("[\\p{L}]+", RegexOption.IGNORE_CASE)
            .findAll(text.lowercase())
            .map { it.value }
            .toList()
        val pt = words.count { it in ptStopwords }
        val en = words.count { it in enStopwords }
        val language = when {
            words.isEmpty() -> "—"
            pt > en -> "português (provável)"
            en > pt -> "inglês (provável)"
            else -> "indefinido"
        }
        val keywords = words
            .filter { it.length > 3 && it !in stopwords }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(5)
            .map { it.key }
        return TextInsights(
            likelyLanguage = language,
            readingMinutes = if (words.isEmpty()) 0 else maxOf(1, (words.size + 199) / 200),
            wordCount = words.size,
            topKeywords = keywords
        )
    }
}
