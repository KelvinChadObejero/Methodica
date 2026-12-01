package methodica.android.model

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

// Keep native session notes and uploaded text in this app's private storage.
class SessionArchive(private val preferences: SharedPreferences) {
    fun read(): Pair<List<StudySession>, List<Reflection>>? {
        val raw = preferences.getString("sessions-v1", null) ?: return null
        val root = JSONObject(raw)
        require(root.getInt("version") == 1)
        val sessions = root.getJSONArray("sessions").objects().map { row ->
            val study = row.optJSONObject("study")
            StudySession(
                id = row.getString("id"), flowId = row.getString("flowId"), flowTitle = row.getString("flowTitle"), subject = row.getString("subject"),
                startTimeMillis = row.getLong("startTimeMillis"), totalMinutes = row.getInt("totalMinutes"), completedBlocks = row.getInt("completedBlocks"), totalBlocks = row.getInt("totalBlocks"),
                reflectionId = row.optString("reflectionId").takeIf { it.isNotEmpty() },
                study = if (study == null) SessionStudy() else SessionStudy(
                    lesson = study.getString("lesson"), notes = study.getString("notes"),
                    material = study.optJSONObject("material")?.let { StudyMaterial(it.getString("name"), it.getString("text")) },
                    quizAnswers = study.optJSONArray("quizAnswers")?.let { values -> (0 until values.length()).map { values.getString(it) } }
                )
            )
        }
        val reflections = root.getJSONArray("reflections").objects().map { row ->
            Reflection(row.getString("id"), row.getString("sessionId"), row.getString("flowTitle"), row.getString("subject"), row.getLong("timestampMillis"), row.getInt("comprehensionScore"), row.getInt("fatigueScore"), row.getString("notes"))
        }
        return sessions to reflections
    }

    fun write(sessions: List<StudySession>, reflections: List<Reflection>): Boolean {
        val root = JSONObject().put("version", 1)
        root.put("sessions", JSONArray(sessions.map { session ->
            JSONObject().put("id", session.id).put("flowId", session.flowId).put("flowTitle", session.flowTitle).put("subject", session.subject)
                .put("startTimeMillis", session.startTimeMillis).put("totalMinutes", session.totalMinutes).put("completedBlocks", session.completedBlocks).put("totalBlocks", session.totalBlocks)
                .put("reflectionId", session.reflectionId).put("study", JSONObject().put("lesson", session.study.lesson).put("notes", session.study.notes).apply {
                    session.study.material?.let { put("material", JSONObject().put("name", it.name).put("text", it.text)) }
                    session.study.quizAnswers?.let { put("quizAnswers", JSONArray(it)) }
                })
        }))
        root.put("reflections", JSONArray(reflections.map { reflection ->
            JSONObject().put("id", reflection.id).put("sessionId", reflection.sessionId).put("flowTitle", reflection.flowTitle).put("subject", reflection.subject)
                .put("timestampMillis", reflection.timestampMillis).put("comprehensionScore", reflection.comprehensionScore).put("fatigueScore", reflection.fatigueScore).put("notes", reflection.notes)
        }))
        return preferences.edit().putString("sessions-v1", root.toString()).commit()
    }
}

private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
