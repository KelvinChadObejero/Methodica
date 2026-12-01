package methodica.android.ui.screens

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import methodica.android.model.*

@Composable
fun StudyNotesCard(study: SessionStudy, enabled: Boolean, onNotes: (String, String) -> Unit, onMaterial: (StudyMaterial?) -> Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            reading = true
            error = ""
            try {
                val material = withContext(Dispatchers.IO) {
                    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    } ?: ""
                    require(name.endsWith(".txt", true) || name.endsWith(".md", true)) { "Choose a text (.txt) or Markdown (.md) file." }
                    val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                        val buffer = ByteArray(MAX_MATERIAL_BYTES + 1)
                        var count = 0
                        while (count < buffer.size) {
                            val next = input.read(buffer, count, buffer.size - count)
                            if (next <= 0) break
                            count += next
                        }
                        require(count <= MAX_MATERIAL_BYTES) { "Study material must be at most 64 KB." }
                        buffer.copyOf(count)
                    } ?: error("The file could not be opened.")
                    StudyMaterial(name, bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF").trim())
                }
                if (!onMaterial(material)) error = "Use readable text up to 50,000 characters, with a sentence of six or more words. Material can only be added before the session ends."
            } catch (cause: Exception) { error = cause.message ?: "This file could not be read." }
            finally { reading = false }
        }
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) { Text(if (expanded) "Hide lesson notes & material" else "Add lesson notes & material (optional)") }
            if (expanded) {
                Text("Upload study material for a short recall quiz when the timer ends.")
                OutlinedTextField(value = study.lesson, onValueChange = { if (it.length <= 120) onNotes(it, study.notes) }, label = { Text("Lesson or topic") }, enabled = enabled && !reading, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = study.notes, onValueChange = { if (it.length <= 5000) onNotes(study.lesson, it) }, label = { Text("Study notes") }, minLines = 3, enabled = enabled && !reading, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }, enabled = enabled && !reading, modifier = Modifier.fillMaxWidth()) { Text("Upload study material (.txt / .md)") }
                Text("Up to 64 KB / 50,000 characters. Saved on this device with your session.", style = MaterialTheme.typography.bodySmall)
                study.material?.let { material ->
                    Text("${material.name} · ${materialQuiz(material.text).size} quiz questions ready")
                    OutlinedButton(onClick = { onMaterial(null); error = "" }, enabled = enabled && !reading) { Text("Remove material") }
                }
                if (reading) Text("Reading study material…")
                if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun SessionQuizCard(study: SessionStudy, answers: List<String>, onAnswer: (Int, String) -> Unit, onSubmit: () -> Unit, onSkip: () -> Unit) {
    val questions = materialQuiz(study.material?.text ?: return)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("What stayed with you?", style = MaterialTheme.typography.titleLarge)
            Text("Fill in the missing words from ${study.material.name}. The timer has stopped; quiz time is not counted.")
            questions.forEachIndexed { index, question ->
                Text("${index + 1}. ${question.prompt}")
                OutlinedTextField(value = answers.getOrElse(index) { "" }, onValueChange = { onAnswer(index, it) }, label = { Text("Answer ${index + 1}") }, modifier = Modifier.fillMaxWidth())
            }
            Button(onClick = onSubmit, modifier = Modifier.fillMaxWidth()) { Text("Check answers & save session") }
            OutlinedButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) { Text("Skip quiz & save session") }
        }
    }
}

@Composable
fun StudyQuizResults(study: SessionStudy) {
    val questions = materialQuiz(study.material?.text ?: return)
    val answers = study.quizAnswers ?: return
    val score = questions.indices.count { correctAnswer(answers.getOrElse(it) { "" }, questions[it].answer) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Recall quiz: $score/${questions.size}", style = MaterialTheme.typography.titleMedium)
        questions.forEachIndexed { index, question ->
            Text(question.source)
            Text("Your answer: ${answers.getOrElse(index) { "" }.ifBlank { "No answer" }} · Expected: ${question.answer}", style = MaterialTheme.typography.bodySmall)
        }
    }
}
