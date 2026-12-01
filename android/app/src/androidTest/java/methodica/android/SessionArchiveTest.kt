package methodica.android

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import methodica.android.model.*
import methodica.android.theme.MethodicaTheme
import methodica.android.ui.screens.TimerScreen
import methodica.android.viewmodel.MethodicaViewModel
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SessionArchiveTest {
    @Test
    fun timerAndQuizRenderInBothThemes() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        for (dark in listOf(false, true)) {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val rendered = CountDownLatch(1)
                scenario.onActivity { activity ->
                    val viewModel = MethodicaViewModel()
                    viewModel.updateStudy("Cell biology", "Compare the energy processes after class.")
                    viewModel.attachMaterial(StudyMaterial("biology.txt", "Photosynthesis converts sunlight into chemical energy in plants. Chlorophyll absorbs the light that powers this process. Mitochondria release energy through cellular respiration in cells."))
                    viewModel.advanceTimerBy(300)
                    viewModel.finishSession()
                    activity.setContent {
                        LaunchedEffect(dark) {
                            withFrameNanos { }
                            withFrameNanos { }
                            rendered.countDown()
                        }
                        MethodicaTheme(darkTheme = dark) {
                            TimerScreen(activeFlow = viewModel.activeFlow, isTimerRunning = false, currentBlockIndex = 0, remainingSeconds = viewModel.remainingSeconds.value,
                                elapsedStudySeconds = 300, elapsedBreakSeconds = 0, timerCompleted = true, onStartTimer = {}, onPauseTimer = {}, onSkipBlock = {}, onFinishSession = {},
                                study = viewModel.study.value, quizPending = true, quizAnswers = emptyList(), sessionSaved = false, canSkip = false,
                                onNotes = { _, _ -> }, onMaterial = { false }, onQuizAnswer = { _, _ -> }, onQuizSubmit = {}, onQuizSkip = {}, onReflect = {}, onReset = {})
                        }
                    }
                }
                assertTrue(rendered.await(10, TimeUnit.SECONDS))
                instrumentation.waitForIdleSync()
                instrumentation.uiAutomation.waitForIdle(500, 10000)
                val screenshot = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
                val file = File(instrumentation.targetContext.getExternalFilesDir(null), if (dark) "timer-dark.png" else "timer-light.png")
                file.outputStream().use { screenshot.compress(Bitmap.CompressFormat.PNG, 100, it) }
                assertTrue(file.length() > 0)
                instrumentation.uiAutomation.executeShellCommand("cp ${file.absolutePath} /data/local/tmp/methodica-${file.name}").use { descriptor -> FileInputStream(descriptor.fileDescriptor).use { it.readBytes() } }
                // Use Android's public input command; this also works on newer
                // emulators where older Espresso input reflection is unavailable.
                val x = screenshot.width / 2
                repeat(2) {
                    instrumentation.uiAutomation.executeShellCommand("input swipe $x ${screenshot.height * 4 / 5} $x ${screenshot.height / 5} 400").use { descriptor -> FileInputStream(descriptor.fileDescriptor).use { it.readBytes() } }
                }
                instrumentation.waitForIdleSync()
                val quizScreenshot = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
                val quizFile = File(instrumentation.targetContext.getExternalFilesDir(null), if (dark) "quiz-dark.png" else "quiz-light.png")
                quizFile.outputStream().use { quizScreenshot.compress(Bitmap.CompressFormat.PNG, 100, it) }
                assertTrue(quizFile.length() > 0)
                instrumentation.uiAutomation.executeShellCommand("cp ${quizFile.absolutePath} /data/local/tmp/methodica-${quizFile.name}").use { descriptor -> FileInputStream(descriptor.fileDescriptor).use { it.readBytes() } }
            }
        }
    }

    @Test
    fun notesMaterialQuizAndReflectionSurviveReopeningStorage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences("test-session-archive", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        try {
            val study = SessionStudy("Cells", "Compare energy processes", StudyMaterial("biology.txt", "Photosynthesis converts sunlight into chemical energy in plants."), listOf("Photosynthesis"))
            val session = StudySession(id = "archive-session", flowId = "flow", flowTitle = "Biology", subject = "Biology", totalMinutes = 5, completedBlocks = 1, totalBlocks = 1, reflectionId = "reflection", study = study)
            val reflection = Reflection(id = "reflection", sessionId = session.id, flowTitle = session.flowTitle, subject = session.subject, notes = "Review again")
            assertTrue(SessionArchive(preferences).write(listOf(session), listOf(reflection)))
            val restored = requireNotNull(SessionArchive(context.getSharedPreferences("test-session-archive", Context.MODE_PRIVATE)).read())
            assertEquals(listOf(session), restored.first)
            assertEquals(listOf(reflection), restored.second)
            preferences.edit().putString("sessions-v1", "corrupt").commit()
            assertTrue(runCatching { SessionArchive(preferences).read() }.isFailure)
            assertEquals("corrupt", preferences.getString("sessions-v1", null))
        } finally { preferences.edit().clear().commit() }
    }

    @Test
    fun savedFlowChangesAndEmptyLibrarySurviveReopeningStorage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences("test-flow-archive", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        try {
            val viewModel = MethodicaViewModel()
            viewModel.attachArchive(SessionArchive(preferences))
            val flow = requireNotNull(viewModel.saveNewFlow("Keep this flow", "Biology", "", listOf(StudyBlock(title = "Recall", durationMinutes = 5, type = BlockType.RECALL))))
            val reopened = MethodicaViewModel()
            reopened.attachArchive(SessionArchive(preferences))
            assertTrue(reopened.flows.value.any { it.id == flow.id })
            assertTrue(reopened.updateFlow(flow.copy(title = "Renamed flow")))
            assertEquals("Renamed flow", SessionArchive(preferences).readFlows()?.find { it.id == flow.id }?.title)
            reopened.flows.value.toList().forEach { assertTrue(reopened.deleteFlow(it.id)) }
            val empty = MethodicaViewModel()
            empty.attachArchive(SessionArchive(preferences))
            assertTrue(empty.flows.value.isEmpty())
            assertNull(empty.activeFlow)
        } finally { preferences.edit().clear().commit() }
    }
}
