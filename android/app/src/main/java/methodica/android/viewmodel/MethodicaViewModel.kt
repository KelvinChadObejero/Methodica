package methodica.android.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import methodica.android.model.BlockType
import methodica.android.model.Reflection
import methodica.android.model.SampleStudyTypes
import methodica.android.model.StudyBlock
import methodica.android.model.StudyFlow
import methodica.android.model.StudySession
import methodica.android.model.StudyType
import methodica.android.model.SessionStudy
import methodica.android.model.SessionArchive
import methodica.android.model.StudyMaterial
import methodica.android.model.MIN_SESSION_SECONDS
import methodica.android.model.MAX_MATERIAL_BYTES
import methodica.android.model.materialQuiz
import methodica.android.model.flowValidationError
import java.util.UUID

class MethodicaViewModel : ViewModel() {

    // Default Sample Flows
    private val defaultFlows = listOf(
        StudyFlow(
            id = "flow-pomodoro-core",
            title = "Core Pomodoro Focus",
            description = "Standard 25min study sprint with 5min breaks.",
            subject = "General Study",
            blocks = listOf(
                StudyBlock(title = "Focus Sprint 1", durationMinutes = 25, type = BlockType.FOCUS),
                StudyBlock(title = "Rest & Stretch", durationMinutes = 5, type = BlockType.SHORT_BREAK),
                StudyBlock(title = "Focus Sprint 2", durationMinutes = 25, type = BlockType.FOCUS),
                StudyBlock(title = "Long Recovery Break", durationMinutes = 15, type = BlockType.LONG_BREAK)
            )
        ),
        StudyFlow(
            id = "flow-active-recall-math",
            title = "Math Active Recall & Drill",
            description = "30min theory review followed by 15min self-testing.",
            subject = "Mathematics",
            blocks = listOf(
                StudyBlock(title = "Formula Review & Practice", durationMinutes = 30, type = BlockType.FOCUS),
                StudyBlock(title = "Active Formula Self-Test", durationMinutes = 15, type = BlockType.RECALL),
                StudyBlock(title = "Hydration Break", durationMinutes = 5, type = BlockType.SHORT_BREAK)
            )
        ),
        StudyFlow(
            id = "flow-feynman-physics",
            title = "Physics Feynman Breakdown",
            description = "Isolate physics concepts and explain in plain language.",
            subject = "Physics",
            blocks = listOf(
                StudyBlock(title = "Concept Study", durationMinutes = 20, type = BlockType.FOCUS),
                StudyBlock(title = "Plain English Draft", durationMinutes = 15, type = BlockType.RECALL),
                StudyBlock(title = "Refine Gaps", durationMinutes = 15, type = BlockType.FOCUS)
            )
        )
    )

    private val _flows = MutableStateFlow<List<StudyFlow>>(defaultFlows)
    val flows: StateFlow<List<StudyFlow>> = _flows.asStateFlow()

    private val _selectedFlowId = MutableStateFlow<String?>(defaultFlows.first().id)
    val selectedFlowId: StateFlow<String?> = _selectedFlowId.asStateFlow()

    val activeFlow: StudyFlow?
        get() = _flows.value.find { it.id == _selectedFlowId.value } ?: _flows.value.firstOrNull()

    // Timer State
    private val _isTimerRunning = MutableStateFlow(false)
    val isTimerRunning: StateFlow<Boolean> = _isTimerRunning.asStateFlow()

    private val _currentBlockIndex = MutableStateFlow(0)
    val currentBlockIndex: StateFlow<Int> = _currentBlockIndex.asStateFlow()

    private val _remainingSeconds = MutableStateFlow(25 * 60)
    val remainingSeconds: StateFlow<Int> = _remainingSeconds.asStateFlow()

    private val _elapsedStudySeconds = MutableStateFlow(0)
    val elapsedStudySeconds: StateFlow<Int> = _elapsedStudySeconds.asStateFlow()

    private val _elapsedBreakSeconds = MutableStateFlow(0)
    val elapsedBreakSeconds: StateFlow<Int> = _elapsedBreakSeconds.asStateFlow()

    private val _timerCompleted = MutableStateFlow(false)
    val timerCompleted: StateFlow<Boolean> = _timerCompleted.asStateFlow()

    private val _study = MutableStateFlow(SessionStudy())
    val study: StateFlow<SessionStudy> = _study.asStateFlow()
    private val _quizPending = MutableStateFlow(false)
    val quizPending: StateFlow<Boolean> = _quizPending.asStateFlow()
    private val _quizDraft = MutableStateFlow<List<String>>(emptyList())
    val quizDraft: StateFlow<List<String>> = _quizDraft.asStateFlow()
    private val _savedSession = MutableStateFlow<StudySession?>(null)
    val savedSession: StateFlow<StudySession?> = _savedSession.asStateFlow()
    private var quizDecided = false
    private var startedAt: Long? = null
    private var completedBlockCount = 0
    private var archive: SessionArchive? = null
    private var archiveReady = true
    private var flowArchiveReady = true
    private val _saveError = MutableStateFlow("")
    val saveError: StateFlow<String> = _saveError.asStateFlow()

    fun attachArchive(store: SessionArchive) {
        if (archive != null) return
        archive = store
        try {
            store.readFlows()?.let { flows ->
                _flows.value = flows
                _selectedFlowId.value = flows.firstOrNull()?.id
                resetTimerForActiveFlow()
            }
        } catch (_: Exception) {
            flowArchiveReady = false
            _saveError.value = "Saved flows could not be read. Existing device data has been preserved."
        }
        try {
            store.read()?.let { (sessions, reflections) ->
                _sessionHistory.value = sessions
                _reflections.value = reflections
            }
        } catch (_: Exception) {
            archiveReady = false
            _saveError.value = "Saved sessions could not be read. Existing device data has been preserved."
        }
    }

    private fun persist(sessions: List<StudySession>, reflections: List<Reflection>): Boolean {
        if (!archiveReady) return false
        return try {
            if (archive?.write(sessions, reflections) == false) error("Storage write failed")
            _saveError.value = ""
            true
        } catch (_: Exception) {
            _saveError.value = "Your session could not be saved on this device. Keep the app open and try saving again."
            false
        }
    }

    private fun persistFlows(flows: List<StudyFlow>): Boolean {
        if (!flowArchiveReady) return false
        return try {
            if (archive?.writeFlows(flows) == false) error("Storage write failed")
            _saveError.value = ""
            true
        } catch (_: Exception) {
            _saveError.value = "Your flow changes could not be saved on this device. Please try again."
            false
        }
    }

    val canSkipBlock: Boolean
        get() {
            val flow = activeFlow ?: return false
            return !_timerCompleted.value && _currentBlockIndex.value < flow.blocks.lastIndex &&
                _elapsedStudySeconds.value + _elapsedBreakSeconds.value + flow.blocks.drop(_currentBlockIndex.value + 1).sumOf { it.durationMinutes * 60 } >= MIN_SESSION_SECONDS
        }

    fun updateStudy(lesson: String, notes: String) {
        if (!_timerCompleted.value && lesson.length <= 120 && notes.length <= 5000)
            _study.value = _study.value.copy(lesson = lesson, notes = notes)
    }

    fun attachMaterial(material: StudyMaterial?): Boolean {
        if (_timerCompleted.value) return false
        if (material != null && (material.name.length > 255 || material.text.length > 50000 || material.text.toByteArray(Charsets.UTF_8).size > MAX_MATERIAL_BYTES || material.text.contains('\u0000') || materialQuiz(material.text).isEmpty())) return false
        _study.value = _study.value.copy(material = material, quizAnswers = null)
        _quizDraft.value = emptyList()
        return true
    }

    fun updateQuizAnswer(index: Int, answer: String) {
        val questions = _study.value.material?.let { materialQuiz(it.text) } ?: return
        if (!_quizPending.value || index !in questions.indices || answer.length > 120) return
        _quizDraft.value = questions.indices.map { if (it == index) answer else _quizDraft.value.getOrElse(it) { "" } }
    }

    fun submitQuiz(skip: Boolean = false): StudySession? {
        if (!_quizPending.value) return _savedSession.value
        val questions = materialQuiz(_study.value.material?.text ?: return null)
        _study.value = _study.value.copy(quizAnswers = if (skip) null else questions.indices.map { _quizDraft.value.getOrElse(it) { "" } })
        quizDecided = true
        _quizPending.value = false
        return finishSession()
    }

    // History and Reflections
    private val defaultSessions = listOf(
        StudySession(
            id = "sess-1",
            flowId = "flow-pomodoro-core",
            flowTitle = "Core Pomodoro Focus",
            subject = "Computer Science",
            startTimeMillis = System.currentTimeMillis() - 86400000L * 2,
            totalMinutes = 55,
            completedBlocks = 4,
            totalBlocks = 4,
            reflectionId = "refl-1"
        ),
        StudySession(
            id = "sess-2",
            flowId = "flow-active-recall-math",
            flowTitle = "Math Active Recall & Drill",
            subject = "Mathematics",
            startTimeMillis = System.currentTimeMillis() - 86400000L,
            totalMinutes = 50,
            completedBlocks = 3,
            totalBlocks = 3,
            reflectionId = "refl-2"
        )
    )

    private val defaultReflections = listOf(
        Reflection(
            id = "refl-1",
            sessionId = "sess-1",
            flowTitle = "Core Pomodoro Focus",
            subject = "Computer Science",
            timestampMillis = System.currentTimeMillis() - 86400000L * 2,
            comprehensionScore = 5,
            fatigueScore = 2,
            notes = "Completed binary tree recursion algorithms. Pomodoro breaks kept focus high."
        ),
        Reflection(
            id = "refl-2",
            sessionId = "sess-2",
            flowTitle = "Math Active Recall & Drill",
            subject = "Mathematics",
            timestampMillis = System.currentTimeMillis() - 86400000L,
            comprehensionScore = 4,
            fatigueScore = 3,
            notes = "Integration by parts self-testing went smoothly. Need a quick recap on trig sub."
        )
    )

    private val _sessionHistory = MutableStateFlow<List<StudySession>>(defaultSessions)
    val sessionHistory: StateFlow<List<StudySession>> = _sessionHistory.asStateFlow()

    private val _reflections = MutableStateFlow<List<Reflection>>(defaultReflections)
    val reflections: StateFlow<List<Reflection>> = _reflections.asStateFlow()

    private val _pendingReflectionSession = MutableStateFlow<StudySession?>(null)
    val pendingReflectionSession: StateFlow<StudySession?> = _pendingReflectionSession.asStateFlow()

    val techniques: List<StudyType> = SampleStudyTypes.list

    private var timerJob: Job? = null

    init {
        resetTimerForActiveFlow()
    }

    fun selectFlow(flowId: String) {
        _selectedFlowId.value = flowId
        resetTimerForActiveFlow()
    }

    fun resetTimerForActiveFlow() {
        timerJob?.cancel()
        _isTimerRunning.value = false
        _currentBlockIndex.value = 0
        _elapsedStudySeconds.value = 0
        _elapsedBreakSeconds.value = 0
        _timerCompleted.value = false
        _study.value = SessionStudy()
        _quizPending.value = false
        _quizDraft.value = emptyList()
        _savedSession.value = null
        quizDecided = false
        startedAt = null
        completedBlockCount = 0

        val currentFlow = activeFlow
        if (currentFlow != null && currentFlow.blocks.isNotEmpty()) {
            _remainingSeconds.value = currentFlow.blocks[0].durationMinutes * 60
        } else {
            _remainingSeconds.value = 25 * 60
        }
    }

    fun startTimer() {
        if (_isTimerRunning.value || _timerCompleted.value || (activeFlow?.totalMinutes ?: 0) < 5) return
        if (startedAt == null) startedAt = System.currentTimeMillis()
        _isTimerRunning.value = true
        _timerCompleted.value = false

        timerJob = viewModelScope.launch {
            while (_isTimerRunning.value && _remainingSeconds.value > 0) {
                delay(1000L)
                advanceTimerBy(1)
            }
        }
    }

    fun pauseTimer() {
        _isTimerRunning.value = false
        timerJob?.cancel()
    }

    fun skipBlock() {
        if (!canSkipBlock) return
        advanceToNextBlockOrFinish()
    }

    internal fun advanceTimerBy(seconds: Int) {
        var remaining = seconds.coerceAtLeast(0)
        val flow = activeFlow ?: return
        while (remaining > 0 && !_timerCompleted.value) {
            val block = flow.blocks.getOrNull(_currentBlockIndex.value) ?: return
            val elapsed = minOf(remaining, _remainingSeconds.value)
            _remainingSeconds.value -= elapsed
            remaining -= elapsed
            if (block.type == BlockType.FOCUS || block.type == BlockType.RECALL) _elapsedStudySeconds.value += elapsed
            else _elapsedBreakSeconds.value += elapsed
            if (_remainingSeconds.value == 0) {
                completedBlockCount += 1
                if (_currentBlockIndex.value < flow.blocks.lastIndex) {
                    _currentBlockIndex.value += 1
                    _remainingSeconds.value = flow.blocks[_currentBlockIndex.value].durationMinutes * 60
                } else {
                    _timerCompleted.value = true
                    finishSession()
                }
            }
        }
    }

    private fun advanceToNextBlockOrFinish() {
        val wasRunning = _isTimerRunning.value
        timerJob?.cancel()
        _isTimerRunning.value = false
        val currentFlow = activeFlow ?: return
        val nextIdx = _currentBlockIndex.value + 1

        if (nextIdx < currentFlow.blocks.size) {
            _currentBlockIndex.value = nextIdx
            _remainingSeconds.value = currentFlow.blocks[nextIdx].durationMinutes * 60
            if (wasRunning) startTimer()
        } else {
            // Session finished!
            _timerCompleted.value = true
            finishSession()
        }
    }

    fun finishSession(): StudySession? {
        _savedSession.value?.let { return it }
        val currentFlow = activeFlow ?: defaultFlows.first()
        val totalSec = _elapsedStudySeconds.value + _elapsedBreakSeconds.value
        if (totalSec < MIN_SESSION_SECONDS) return null
        pauseTimer()
        _timerCompleted.value = true
        if (_study.value.material != null && !quizDecided) {
            _quizPending.value = true
            return null
        }
        val totalMins = totalSec / 60

        val newSession = StudySession(
            id = UUID.randomUUID().toString(),
            flowId = currentFlow.id,
            flowTitle = currentFlow.title,
            subject = currentFlow.subject,
            startTimeMillis = startedAt ?: (System.currentTimeMillis() - totalSec * 1000L),
            totalMinutes = totalMins,
            completedBlocks = completedBlockCount,
            totalBlocks = currentFlow.blocks.size,
            study = _study.value
        )

        val sessions = listOf(newSession) + _sessionHistory.value
        if (!persist(sessions, _reflections.value)) return null
        _sessionHistory.value = sessions
        _pendingReflectionSession.value = newSession
        _savedSession.value = newSession
        return newSession
    }

    fun saveReflection(
        sessionId: String,
        comprehensionScore: Int,
        fatigueScore: Int,
        notes: String
    ): Boolean {
        val session = _sessionHistory.value.find { it.id == sessionId }
        val flowTitle = session?.flowTitle ?: "Study Session"
        val subject = session?.subject ?: "General"

        val reflection = Reflection(
            id = UUID.randomUUID().toString(),
            sessionId = sessionId,
            flowTitle = flowTitle,
            subject = subject,
            timestampMillis = System.currentTimeMillis(),
            comprehensionScore = comprehensionScore,
            fatigueScore = fatigueScore,
            notes = notes
        )

        val reflections = listOf(reflection) + _reflections.value.filter { it.sessionId != sessionId }
        val sessions = _sessionHistory.value.map {
            if (it.id == sessionId) it.copy(reflectionId = reflection.id) else it
        }
        if (!persist(sessions, reflections)) return false
        _reflections.value = reflections
        _sessionHistory.value = sessions

        if (_pendingReflectionSession.value?.id == sessionId) {
            _pendingReflectionSession.value = null
        }
        return true
    }

    fun saveNewFlow(title: String, subject: String, description: String, blocks: List<StudyBlock>): StudyFlow? {
        require(flowValidationError(blocks) == null) { flowValidationError(blocks)!! }
        val newFlow = StudyFlow(
            id = UUID.randomUUID().toString(),
            title = title.ifBlank { "Custom Flow" },
            subject = subject.ifBlank { "General" },
            description = description,
            blocks = blocks
        )
        if (!persistFlows(_flows.value + newFlow)) return null
        _flows.value = _flows.value + newFlow
        selectFlow(newFlow.id)
        return newFlow
    }

    fun updateFlow(flow: StudyFlow): Boolean {
        require(flowValidationError(flow.blocks) == null) { flowValidationError(flow.blocks)!! }
        if (_flows.value.none { it.id == flow.id }) return false
        val flows = _flows.value.map { if (it.id == flow.id) flow else it }
        if (!persistFlows(flows)) return false
        _flows.value = flows
        if (_selectedFlowId.value == flow.id) {
            resetTimerForActiveFlow()
        }
        return true
    }

    fun deleteFlow(flowId: String): Boolean {
        val flows = _flows.value.filter { it.id != flowId }
        if (!persistFlows(flows)) return false
        _flows.value = flows
        if (_selectedFlowId.value == flowId) {
            _selectedFlowId.value = _flows.value.firstOrNull()?.id
            resetTimerForActiveFlow()
        }
        return true
    }

    fun loadTechniqueAsFlow(technique: StudyType): StudyFlow? {
        val newFlow = StudyFlow(
            id = UUID.randomUUID().toString(),
            title = technique.name,
            description = technique.shortSummary,
            subject = "Technique Template",
            blocks = technique.starterBlocks.map { it.copy(id = UUID.randomUUID().toString()) },
            isTemplate = true
        )
        if (!persistFlows(_flows.value + newFlow)) return null
        _flows.value = _flows.value + newFlow
        selectFlow(newFlow.id)
        return newFlow
    }

    fun importCommunityFlow(title: String, subject: String, blocks: List<StudyBlock>): StudyFlow? {
        val imported = StudyFlow(
            id = UUID.randomUUID().toString(),
            title = title,
            subject = subject,
            description = "Imported from Community Hub",
            blocks = blocks
        )
        if (!persistFlows(_flows.value + imported)) return null
        _flows.value = _flows.value + imported
        selectFlow(imported.id)
        return imported
    }
}
