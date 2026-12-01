package methodica.android

import methodica.android.model.BlockType
import methodica.android.model.StudyBlock
import methodica.android.model.StudyMaterial
import methodica.android.model.materialQuiz
import methodica.android.model.correctAnswer
import methodica.android.viewmodel.MethodicaViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MethodicaViewModelTest {

    private lateinit var viewModel: MethodicaViewModel

    @Before
    fun setup() {
        viewModel = MethodicaViewModel()
    }

    @Test
    fun defaultFlowsAreLoaded() {
        val flows = viewModel.flows.value
        assertTrue(flows.isNotEmpty())
        assertNotNull(viewModel.activeFlow)
    }

    @Test
    fun saveNewFlowAddsToStateAndSelectsIt() {
        val initialCount = viewModel.flows.value.size
        val blocks = listOf(
            StudyBlock(title = "Focus 1", durationMinutes = 20, type = BlockType.FOCUS),
            StudyBlock(title = "Break 1", durationMinutes = 5, type = BlockType.SHORT_BREAK)
        )
        val created = requireNotNull(viewModel.saveNewFlow(
            title = "Organic Chemistry Sprint",
            subject = "Chemistry",
            description = "Reaction mechanisms focus",
            blocks = blocks
        ))

        assertEquals(initialCount + 1, viewModel.flows.value.size)
        assertEquals(created.id, viewModel.selectedFlowId.value)
        assertEquals("Organic Chemistry Sprint", viewModel.activeFlow?.title)
    }

    @Test
    fun finishSessionAndSaveReflectionRecordsSession() {
        val initialSessionCount = viewModel.sessionHistory.value.size
        viewModel.advanceTimerBy(300)
        val session = requireNotNull(viewModel.finishSession())

        assertEquals(initialSessionCount + 1, viewModel.sessionHistory.value.size)

        viewModel.saveReflection(
            sessionId = session.id,
            comprehensionScore = 5,
            fatigueScore = 2,
            notes = "Great session on algorithms"
        )

        val updatedSession = viewModel.sessionHistory.value.find { it.id == session.id }
        assertNotNull(updatedSession?.reflectionId)
        val reflection = viewModel.reflections.value.find { it.sessionId == session.id }
        assertNotNull(reflection)
        assertEquals(5, reflection?.comprehensionScore)
    }

    @Test
    fun loadTechniqueAsFlowCreatesValidFlow() {
        val technique = viewModel.techniques.first { it.id == "pomodoro" }
        val flow = requireNotNull(viewModel.loadTechniqueAsFlow(technique))

        assertEquals("Pomodoro Technique", flow.title)
        assertTrue(flow.blocks.isNotEmpty())
        assertEquals(flow.id, viewModel.selectedFlowId.value)
    }

    @Test
    fun minimumRejectsShortRunsAndSavedRunCannotBeDuplicated() {
        val count = viewModel.sessionHistory.value.size
        assertEquals(null, viewModel.finishSession())
        viewModel.advanceTimerBy(299)
        assertEquals(null, viewModel.finishSession())
        assertEquals(count, viewModel.sessionHistory.value.size)
        viewModel.advanceTimerBy(1)
        val saved = requireNotNull(viewModel.finishSession())
        assertEquals(5, saved.totalMinutes)
        assertEquals(saved.id, viewModel.finishSession()?.id)
        assertEquals(count + 1, viewModel.sessionHistory.value.size)
    }

    @Test
    fun materialQuizStopsTimerAndSavesNotesAndAnswersOnlyOnce() {
        val material = StudyMaterial("biology.md", "Photosynthesis converts sunlight into chemical energy in plants. Chlorophyll absorbs the light that powers this process. Mitochondria release energy through cellular respiration in cells.")
        viewModel.updateStudy("Cell biology", "Compare the energy processes")
        assertTrue(viewModel.attachMaterial(material))
        val questions = materialQuiz(material.text)
        assertEquals(3, questions.size)
        questions.forEach { assertEquals(it.source, it.prompt.replace("______", it.answer)) }
        assertTrue(correctAnswer(" PHOTOSYNTHESIS ", questions.first().answer))
        viewModel.advanceTimerBy(300)
        assertEquals(null, viewModel.finishSession())
        assertTrue(viewModel.quizPending.value)
        questions.forEachIndexed { index, question -> viewModel.updateQuizAnswer(index, question.answer) }
        val saved = requireNotNull(viewModel.submitQuiz())
        assertEquals("Cell biology", saved.study.lesson)
        assertEquals(material, saved.study.material)
        assertEquals(questions.map { it.answer }, saved.study.quizAnswers)
        assertEquals(saved.id, viewModel.submitQuiz()?.id)
    }

    @Test
    fun quizCanBeSkippedAndNoQuizAppearsWithoutMaterial() {
        assertTrue(!viewModel.attachMaterial(StudyMaterial("empty.txt", "Title only")))
        viewModel.updateStudy("Topic", "Notes without material")
        viewModel.advanceTimerBy(300)
        val notesOnly = requireNotNull(viewModel.finishSession())
        assertTrue(!viewModel.quizPending.value)
        assertEquals("Notes without material", notesOnly.study.notes)
        viewModel.resetTimerForActiveFlow()
        viewModel.attachMaterial(StudyMaterial("lesson.txt", "Photosynthesis converts sunlight into chemical energy in plants."))
        viewModel.advanceTimerBy(300)
        viewModel.finishSession()
        val skipped = requireNotNull(viewModel.submitQuiz(skip = true))
        assertNotNull(skipped.study.material)
        assertEquals(null, skipped.study.quizAnswers)
    }

    @Test
    fun skipsCannotMakeSessionShorterThanFiveMinutes() {
        viewModel.saveNewFlow("Short blocks", "Biology", "", listOf(StudyBlock(title = "First", durationMinutes = 3, type = BlockType.FOCUS), StudyBlock(title = "Second", durationMinutes = 3, type = BlockType.RECALL)))
        assertTrue(!viewModel.canSkipBlock)
        viewModel.skipBlock()
        assertEquals(0, viewModel.currentBlockIndex.value)
        viewModel.advanceTimerBy(120)
        assertTrue(viewModel.canSkipBlock)
        viewModel.skipBlock()
        assertEquals(1, viewModel.currentBlockIndex.value)
        viewModel.advanceTimerBy(180)
        assertEquals(5, viewModel.savedSession.value?.totalMinutes)
        assertEquals(1, viewModel.savedSession.value?.completedBlocks)
    }

    @Test
    fun shortFlowsCannotBeCreatedOrUpdatedAndFiveMinutesIsValid() {
        val count = viewModel.flows.value.size
        val blocks = listOf(StudyBlock(title = "Practice", durationMinutes = 4, type = BlockType.FOCUS))
        assertTrue(runCatching { viewModel.saveNewFlow("Too short", "Biology", "", blocks) }.isFailure)
        assertEquals(count, viewModel.flows.value.size)
        val valid = requireNotNull(viewModel.saveNewFlow("Five minutes", "Biology", "", listOf(blocks.first().copy(durationMinutes = 5))))
        assertEquals(5, valid.totalMinutes)
        assertTrue(runCatching { viewModel.updateFlow(valid.copy(blocks = blocks)) }.isFailure)
        assertEquals(5, viewModel.flows.value.last().totalMinutes)
    }

    @Test
    fun deletingFlowsPreservesHistoryAndAllowsAnEmptyLibrary() {
        viewModel.advanceTimerBy(300)
        val saved = requireNotNull(viewModel.finishSession())
        val history = viewModel.sessionHistory.value
        viewModel.flows.value.toList().forEach { assertTrue(viewModel.deleteFlow(it.id)) }
        assertTrue(viewModel.flows.value.isEmpty())
        assertEquals(null, viewModel.activeFlow)
        assertEquals(null, viewModel.selectedFlowId.value)
        assertEquals(history, viewModel.sessionHistory.value)
        assertTrue(viewModel.sessionHistory.value.any { it.id == saved.id })
        val newFlow = requireNotNull(viewModel.saveNewFlow("Fresh flow", "Biology", "", listOf(StudyBlock(title = "Recall", durationMinutes = 5, type = BlockType.RECALL))))
        assertEquals(newFlow.id, viewModel.activeFlow?.id)
    }
}
