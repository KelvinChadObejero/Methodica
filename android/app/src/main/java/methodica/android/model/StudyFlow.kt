package methodica.android.model

import java.util.UUID

data class StudyFlow(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String = "",
    val subject: String = "General",
    val blocks: List<StudyBlock> = emptyList(),
    val isTemplate: Boolean = false
) {
    val totalMinutes: Int
        get() = blocks.sumOf { it.durationMinutes }

    val focusMinutes: Int
        get() = blocks.filter { it.type == BlockType.FOCUS || it.type == BlockType.RECALL }.sumOf { it.durationMinutes }
}

fun flowValidationError(blocks: List<StudyBlock>): String? = when {
    blocks.isEmpty() || blocks.size > 20 -> "A flow needs 1–20 study blocks."
    blocks.any { it.title.isBlank() || it.durationMinutes !in 1..120 } -> "Each block needs a name and a duration of 1–120 minutes."
    blocks.none { it.type == BlockType.FOCUS || it.type == BlockType.RECALL } -> "Include at least one study block."
    blocks.sumOf { it.durationMinutes } < 5 -> "A flow must total at least 5 minutes before it can be saved."
    blocks.sumOf { it.durationMinutes } > 480 -> "A flow cannot exceed 480 minutes."
    else -> null
}
