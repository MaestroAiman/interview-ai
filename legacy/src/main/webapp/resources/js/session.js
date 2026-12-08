const data = document.getElementById('session-data').dataset
let currentQuestionId = data.questionId
let questionIndex = parseInt(data.questionIndex) || 1
const totalQuestions = parseInt(data.questionCount)
let timerInterval = null
let timerSeconds = 60
let isRecording = false

// ── Timer ─────────────────────────────────────────────────────────────────
function startTimer() {
    clearInterval(timerInterval)
    timerSeconds = 60
    updateTimerDisplay()
    timerInterval = setInterval(() => {
        timerSeconds--
        updateTimerDisplay()
        if (timerSeconds <= 0) {
            clearInterval(timerInterval)
            submitAnswer()
        }
    }, 1000)
}

function updateTimerDisplay() {
    document.getElementById('timerText').textContent = timerSeconds
    const progress = document.getElementById('timerProgress')
    const circumference = 2 * Math.PI * 45
    const offset = circumference * (1 - timerSeconds / 60)
    progress.style.strokeDasharray = circumference
    progress.style.strokeDashoffset = offset
    progress.style.stroke = timerSeconds > 30 ? '#10B981' :
                             timerSeconds > 10 ? '#F59E0B' : '#F43F5E'
}

// ── Mode-focus question rendering ───────────────────────────────────────────
// chatArea holds only the CURRENT question (no scrolling chat log). Previous
// answered question is summarized separately in #previousQuestionSlot.
function appendAIBubble(text) {
    document.getElementById('chatArea').innerHTML =
        `<div class="question-current-text animate-in">${escapeHtml(text)}</div>`
}

function updatePreviousQuestionSlot(index, text, score) {
    const slot = document.getElementById('previousQuestionSlot')
    if (!slot) return
    document.getElementById('prevQLabel').textContent =
        'QUESTION ' + index + ' · ANSWERED · ' + Number(score || 0).toFixed(1)
    document.getElementById('prevQText').textContent = text
    slot.style.display = ''
}

function showTypingIndicator() {
    const btn = document.getElementById('sendBtn')
    if (btn) btn.classList.add('is-loading')
}

function hideTypingIndicator() {
    const btn = document.getElementById('sendBtn')
    if (btn) btn.classList.remove('is-loading')
}

// ── Answer submission ──────────────────────────────────────────────────────
function submitAnswer() {
    const answerText = document.getElementById('answerInput').value.trim()
    if (!answerText) return

    clearInterval(timerInterval)
    document.getElementById('answerInput').value = ''
    document.getElementById('sendBtn').disabled = true
    showTypingIndicator()

    fetch('/interview-ai/api/session/answer', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
            sessionId: data.sessionId,
            questionId: currentQuestionId,
            answerText: answerText
        })
    })
    .then(r => r.json())
    .then(result => {
        hideTypingIndicator()
        showFeedbackPanel(result.feedback)
        document.getElementById('nextBtn').onclick = () => {
            hideFeedbackPanel()
            if (result.nextQuestion) {
                const answeredText = document.getElementById('chatArea').textContent.trim()
                updatePreviousQuestionSlot(questionIndex, answeredText, result.feedback.overallScore)
                currentQuestionId = result.nextQuestion.id
                questionIndex++
                updateProgress()
                setTimeout(() => {
                    appendAIBubble(result.nextQuestion.content)
                    document.getElementById('sendBtn').disabled = false
                    startTimer()
                }, 500)
            } else {
                setTimeout(() => {
                    window.location.href =
                        '/interview-ai/results.xhtml?sessionId=' + data.sessionId
                }, 1000)
            }
        }
    })
    .catch(err => {
        hideTypingIndicator()
        console.error('Error:', err)
        document.getElementById('sendBtn').disabled = false
    })
}

// ── Feedback panel ─────────────────────────────────────────────────────────
function showFeedbackPanel(feedback) {
    document.getElementById('sessionBody').classList.add('has-feedback')

    const score = feedback.overallScore
    const circumference = 2 * Math.PI * 35
    const fill = document.getElementById('ringFill')
    fill.style.strokeDasharray = circumference
    fill.style.strokeDashoffset = circumference * (1 - score / 10)
    fill.style.stroke = score >= 7 ? '#10B981' : score >= 5 ? '#F59E0B' : '#F43F5E'
    document.getElementById('ringValue').textContent = score.toFixed(1)

    setBar('relevanceBar', 'relevanceVal', feedback.relevanceScore)
    setBar('clarityBar',   'clarityVal',   feedback.clarityScore)
    setBar('sentimentBar', 'sentimentVal', feedback.sentimentScore)

    document.getElementById('feedbackComment').textContent     = feedback.shortComment
    document.getElementById('feedbackImprovements').textContent = feedback.improvements
}

function setBar(barId, valId, score) {
    document.getElementById(barId).style.width = (score * 10) + '%'
    document.getElementById(valId).textContent = score.toFixed(1)
}

function hideFeedbackPanel() {
    document.getElementById('sessionBody').classList.remove('has-feedback')
}

function updateProgress() {
    document.getElementById('qIndex').textContent = questionIndex
    document.getElementById('progressFill').style.width =
        ((questionIndex / totalQuestions) * 100) + '%'
}

// ── Resume: summarize the most recently answered question (mode-focus) ─────
async function restoreSessionHistory(sessionId) {
    try {
        const resp = await fetch('/interview-ai/api/sessions/' + sessionId)
        if (!resp.ok) return
        const state = await resp.json()

        const questions = (state.questions || []).sort((a, b) => a.order - b.order)
        // Use feedbacks as the answered-question marker: the legacy /api/session/answer
        // endpoint only saves Feedback (not Answer) objects. Each Feedback has
        // questionId (for matching) and overallScore.
        const feedbacks = state.feedbacks || []

        let lastAnswered = null
        let lastIndex = 0
        for (const q of questions) {
            const fb = feedbacks.find(f => f.questionId === q.id)
            if (!fb) break   // first question without feedback = resume point
            lastIndex++
            lastAnswered = { q, fb }
        }

        if (lastAnswered) {
            updatePreviousQuestionSlot(lastIndex, lastAnswered.q.content, lastAnswered.fb.overallScore)
        }
    } catch (e) {
        console.warn('Could not restore session history:', e)
    }
}

function escapeHtml(str) {
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
}

// ── Voice recording (Web Speech API) ──────────────────────────────────────
const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition
let recognition = null

function toggleRecording() {
    if (!SpeechRecognition) {
        alert('Voice recognition is not supported in this browser. Use Chrome.')
        return
    }
    if (isRecording) {
        recognition.stop()
        setMicState(false)
    } else {
        if (recognition) {
            recognition.onresult = null
            recognition.onend = null
        }
        recognition = new SpeechRecognition()
        recognition.lang = 'fr-FR'
        recognition.continuous = false
        recognition.interimResults = true
        recognition.onresult = (e) => {
            const transcript = Array.from(e.results)
                .map(r => r[0].transcript).join('')
            document.getElementById('answerInput').value = transcript
        }
        recognition.onend = () => setMicState(false)
        recognition.start()
        setMicState(true)
    }
}

function setMicState(recording) {
    isRecording = recording
    document.getElementById('micIcon').className = recording ? 'bi bi-stop-fill' : 'bi bi-mic-fill'
    document.getElementById('micPulse').style.display = recording ? 'block' : 'none'
    document.getElementById('micBtn').setAttribute('aria-pressed', recording ? 'true' : 'false')
}

// ── Init ───────────────────────────────────────────────────────────────────
document.addEventListener('DOMContentLoaded', async () => {
    updateProgress()   // show correct bar position on resume (no-op for new sessions)
    startTimer()
    document.getElementById('answerInput').addEventListener('keydown', (e) => {
        if (e.key === 'Enter' && e.ctrlKey) submitAnswer()
    })
    if (questionIndex > 1) {
        await restoreSessionHistory(data.sessionId)
    }
})
