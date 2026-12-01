package methodica.android

import android.graphics.Bitmap
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import methodica.android.model.*
import methodica.android.theme.MethodicaTheme
import methodica.android.ui.screens.FlowBuilderScreen
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class FlowBuilderScreenTest {
    @Test
    fun shortFlowCannotSaveAndDeleteRequiresConfirmation() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val deleted = AtomicInteger()
        val created = AtomicInteger()
        val updated = AtomicInteger()
        val started = AtomicInteger()
        val rendered = CountDownLatch(1)
        val short = StudyFlow(title = "Short saved flow", blocks = listOf(StudyBlock(title = "Practice", durationMinutes = 4)))
        val valid = StudyFlow(title = "Keep this flow", blocks = listOf(StudyBlock(title = "Recall", durationMinutes = 5)))
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    var flows by remember { mutableStateOf(listOf(short, valid)) }
                    var selected by remember { mutableStateOf<StudyFlow?>(short) }
                    LaunchedEffect(Unit) { withFrameNanos { }; withFrameNanos { }; rendered.countDown() }
                    MethodicaTheme {
                        FlowBuilderScreen(flows, selected,
                            onSelectFlow = { id -> selected = flows.find { it.id == id } },
                            onSaveFlow = { updated.incrementAndGet(); true },
                            onCreateNewFlow = { title, subject, description, blocks ->
                                val flow = StudyFlow(title = title, subject = subject, description = description, blocks = blocks)
                                flows = flows + flow
                                selected = flow
                                created.incrementAndGet()
                                flow
                            },
                            onDeleteFlow = { id ->
                                flows = flows.filter { it.id != id }
                                if (selected?.id == id) selected = flows.firstOrNull()
                                deleted.incrementAndGet()
                                true
                            }, onStartTimerWithFlow = { started.incrementAndGet() })
                    }
                }
            }
            assertTrue(rendered.await(10, TimeUnit.SECONDS))
            fun idle() { instrumentation.waitForIdleSync(); instrumentation.uiAutomation.waitForIdle(500, 10000) }
            fun node(label: String): AccessibilityNodeInfo {
                idle()
                val queue = ArrayDeque<AccessibilityNodeInfo>()
                queue.add(requireNotNull(instrumentation.uiAutomation.rootInActiveWindow))
                while (queue.isNotEmpty()) {
                    val item = queue.removeFirst()
                    if (item.text?.toString() == label || item.contentDescription?.toString() == label) return item
                    for (index in 0 until item.childCount) item.getChild(index)?.let(queue::addLast)
                }
                error("Missing visible control: $label")
            }
            fun click(label: String) {
                val bounds = Rect()
                node(label).getBoundsInScreen(bounds)
                instrumentation.uiAutomation.executeShellCommand("input tap ${bounds.centerX()} ${bounds.centerY()}").use { descriptor -> FileInputStream(descriptor.fileDescriptor).use { it.readBytes() } }
                idle()
            }
            click("Save Flow")
            click("Start Timer")
            assertEquals(0, updated.get())
            assertEquals(0, created.get())
            assertEquals(0, started.get())
            val screenshot = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
            val file = File(instrumentation.targetContext.getExternalFilesDir(null), "flow-builder-minimum.png")
            file.outputStream().use { screenshot.compress(Bitmap.CompressFormat.PNG, 100, it) }
            instrumentation.uiAutomation.executeShellCommand("cp ${file.absolutePath} /data/local/tmp/methodica-flow-builder.png").use { descriptor -> FileInputStream(descriptor.fileDescriptor).use { it.readBytes() } }
            click("Delete Short saved flow")
            click("Cancel")
            assertEquals(0, deleted.get())
            click("Delete Short saved flow")
            click("Delete flow")
            idle()
            assertEquals(1, deleted.get())
            click("New Flow")
            click("Save Flow")
            idle()
            assertEquals(1, created.get())
            assertEquals(0, updated.get())
        }
    }
}
