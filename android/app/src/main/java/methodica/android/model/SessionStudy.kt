package methodica.android.model

import java.text.Normalizer

const val MIN_SESSION_SECONDS = 5 * 60
const val MAX_MATERIAL_BYTES = 64 * 1024

data class StudyMaterial(val name: String, val text: String)
data class SessionStudy(
    val lesson: String = "",
    val notes: String = "",
    val material: StudyMaterial? = null,
    val quizAnswers: List<String>? = null
)
data class QuizQuestion(val prompt: String, val answer: String, val source: String)

fun materialQuiz(text: String): List<QuizQuestion> {
    val ignored = "about after again before being between could every first from have into more most other should some than that their there these they this through under using very what when where which while with would your".split(" ").toSet()
    val seen = mutableSetOf<String>()
    val candidates = text.split(Regex("(?<=[.!?])\\s+|[\\r\\n]+" )).mapNotNull { part ->
        val source = part.replace(Regex("\\s+"), " ").trim()
        val words = Regex("\\p{L}[\\p{L}\\p{N}'’-]*").findAll(source).toList()
        if (source.length > 400 || words.size < 6) return@mapNotNull null
        val word = words.filter { it.value.length in 4..40 && it.value.lowercase() !in ignored && it.value.lowercase() !in seen }.maxByOrNull { it.value.length }
            ?: return@mapNotNull null
        seen.add(word.value.lowercase())
        QuizQuestion(source.replaceRange(word.range, "______"), word.value, source)
    }
    return if (candidates.size <= 3) candidates else listOf(candidates.first(), candidates[candidates.size / 2], candidates.last())
}

fun correctAnswer(answer: String, expected: String): Boolean =
    Normalizer.normalize(answer.trim(), Normalizer.Form.NFKC).equals(Normalizer.normalize(expected, Normalizer.Form.NFKC), ignoreCase = true)
