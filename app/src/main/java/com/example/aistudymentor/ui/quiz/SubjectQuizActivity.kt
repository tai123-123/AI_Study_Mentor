package com.example.aistudymentor.ui.quiz

import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.aistudymentor.R
import com.example.aistudymentor.ai.AiRepository
import com.example.aistudymentor.data.AuthRepository
import com.example.aistudymentor.data.QuestionRepository
import com.example.aistudymentor.databinding.ActivitySubjectQuizBinding
import com.example.aistudymentor.model.QuizItem
import com.example.aistudymentor.model.QuizSet
import com.example.aistudymentor.model.SavedQuizQuestion
import com.example.aistudymentor.model.SubjectQuizResult
import com.example.aistudymentor.model.UserProfile
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class SubjectQuizActivity : AppCompatActivity() {

    private lateinit var b: ActivitySubjectQuizBinding
    private val authRepo = AuthRepository()
    private val aiRepo = AiRepository()
    private val gson = Gson()

    private var subject: String = ""
    private var isLimitedHistory: Boolean = false
    private var historyCount: Int = 0

    private var questions: List<QuizItem> = emptyList()
    private var selectedAnswers: IntArray = IntArray(QUIZ_SIZE) { -1 }
    private var currentIndex: Int = 0
    private var loadJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivitySubjectQuizBinding.inflate(layoutInflater)
        setContentView(b.root)

        if (savedInstanceState != null) {
            subject = savedInstanceState.getString(STATE_SUBJECT).orEmpty()
            isLimitedHistory = savedInstanceState.getBoolean(STATE_LIMITED, false)
            historyCount = savedInstanceState.getInt(STATE_HISTORY_COUNT, 0)
            currentIndex = savedInstanceState.getInt(STATE_INDEX, 0)
            selectedAnswers = savedInstanceState.getIntArray(STATE_ANSWERS)
                ?.takeIf { it.size == QUIZ_SIZE }
                ?: IntArray(QUIZ_SIZE) { -1 }

            val savedJson = savedInstanceState.getString(STATE_QUESTIONS_JSON)
            if (!savedJson.isNullOrBlank()) {
                questions = runCatching {
                    gson.fromJson(savedJson, QuizSet::class.java)?.questions.orEmpty()
                }.getOrDefault(emptyList())
            }
        } else {
            subject = intent.getStringExtra(EXTRA_SUBJECT).orEmpty()
            isLimitedHistory = intent.getBooleanExtra(EXTRA_LIMITED_HISTORY, false)
            historyCount = intent.getIntExtra(EXTRA_HISTORY_COUNT, 0)
        }

        if (subject.isBlank()) {
            showError("Không xác định được môn học đã chọn. Vui lòng chọn lại.")
            return
        }

        title = getString(R.string.subject_quiz_title) + " · " + subject

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (questions.size == QUIZ_SIZE && b.layoutQuiz.isVisible) {
                    confirmExitQuiz()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })

        b.btnRetryQuiz.setOnClickListener { loadQuiz() }
        b.btnBackSelectError.setOnClickListener { openSubjectSelect() }
        b.btnPrev.setOnClickListener {
            if (currentIndex > 0) {
                currentIndex--
                renderQuestion()
            }
        }
        b.btnNext.setOnClickListener { onNextOrSubmit() }

        if (questions.size == QUIZ_SIZE) {
            showQuizContent()
        } else {
            loadQuiz()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_SUBJECT, subject)
        outState.putBoolean(STATE_LIMITED, isLimitedHistory)
        outState.putInt(STATE_HISTORY_COUNT, historyCount)
        outState.putInt(STATE_INDEX, currentIndex)
        outState.putIntArray(STATE_ANSWERS, selectedAnswers)
        if (questions.size == QUIZ_SIZE) {
            outState.putString(STATE_QUESTIONS_JSON, gson.toJson(QuizSet(questions)))
        }
    }

    private fun loadQuiz() {
        val uid = authRepo.currentUid
        if (uid == null) {
            showError("Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.")
            return
        }

        if (!isNetworkAvailable()) {
            showError("Không có kết nối mạng. Vui lòng bật Wifi hoặc dữ liệu di động rồi thử lại.")
            return
        }

        loadJob?.cancel()
        showLoading()

        loadJob = lifecycleScope.launch {
            try {
                val history = QuestionRepository(uid).forSubject(subject)
                if (history.isEmpty()) {
                    showError(getString(R.string.subject_select_insufficient))
                    return@launch
                }

                historyCount = history.size
                isLimitedHistory = isLimitedHistory || history.size < 3
                val profile = authRepo.profile() ?: UserProfile()

                aiRepo.generatePersonalizedSubjectQuiz(
                    subject = subject,
                    profile = profile,
                    historyQuestions = history,
                    isLimitedHistory = isLimitedHistory
                ).onSuccess { quizSet ->
                    if (quizSet.questions.size != QUIZ_SIZE) {
                        showError("AI trả về số lượng câu hỏi không hợp lệ. Vui lòng thử lại.")
                    } else {
                        questions = quizSet.questions
                        selectedAnswers = IntArray(QUIZ_SIZE) { -1 }
                        currentIndex = 0
                        showQuizContent()
                    }
                }.onFailure { err ->
                    showError(err.message ?: "Không thể tạo bài quiz. Vui lòng thử lại.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError("Không tải được lịch sử học tập: " + (e.message ?: "Lỗi Firestore"))
            }
        }
    }

    private fun showLoading() {
        b.layoutLoading.isVisible = true
        b.layoutError.isVisible = false
        b.layoutQuiz.isVisible = false
    }

    private fun showError(message: String) {
        b.layoutLoading.isVisible = false
        b.layoutError.isVisible = true
        b.layoutQuiz.isVisible = false
        b.txtErrorDetail.text = message
    }

    private fun showQuizContent() {
        b.layoutLoading.isVisible = false
        b.layoutError.isVisible = false
        b.layoutQuiz.isVisible = true

        b.txtSubjectBadge.text = subject
        b.txtLimitedNotice.isVisible = isLimitedHistory
        if (isLimitedHistory) {
            b.txtLimitedNotice.text = getString(R.string.subject_quiz_limited_notice, historyCount)
        }

        renderQuestion()
    }

    private fun renderQuestion() {
        val item = questions[currentIndex]
        val total = questions.size

        b.txtProgress.text = "Câu ${currentIndex + 1} / $total"
        val answeredCount = selectedAnswers.count { it in 0..3 }
        b.txtAnsweredCount.text = "Đã chọn $answeredCount/$total"
        b.progressBar.max = total
        b.progressBar.progress = currentIndex + 1

        b.txtTopic.text = "Chủ đề: ${item.topic}"
        b.txtQuestion.text = item.question

        b.rgOptions.setOnCheckedChangeListener(null)
        b.rgOptions.removeAllViews()

        val labels = listOf("A", "B", "C", "D")
        item.options.forEachIndexed { idx, optionText ->
            val rb = RadioButton(this).apply {
                id = idx
                text = "${labels[idx]}. $optionText"
                textSize = 15.5f
                setTextColor(ContextCompat.getColor(this@SubjectQuizActivity, R.color.ink))
                setPadding(dp(8), dp(12), dp(8), dp(12))
            }
            b.rgOptions.addView(rb)
        }

        val savedChoice = selectedAnswers[currentIndex]
        if (savedChoice in 0..3) {
            b.rgOptions.check(savedChoice)
        }

        b.rgOptions.setOnCheckedChangeListener { _, checkedId ->
            if (checkedId in 0..3) {
                selectedAnswers[currentIndex] = checkedId
                b.txtAnsweredCount.text =
                    "Đã chọn ${selectedAnswers.count { it in 0..3 }}/${questions.size}"
                renderStepIndicators()
            }
        }

        b.btnPrev.isEnabled = currentIndex > 0
        b.btnNext.text = if (currentIndex == questions.lastIndex) {
            getString(R.string.subject_quiz_submit)
        } else {
            getString(R.string.subject_quiz_next)
        }

        renderStepIndicators()
    }

    private fun renderStepIndicators() {
        b.layoutStepIndicators.removeAllViews()
        val brandColor = ContextCompat.getColor(this, R.color.brand)
        val tealColor = ContextCompat.getColor(this, R.color.teal)
        val tealSoft = ContextCompat.getColor(this, R.color.teal_soft)
        val subtleBg = ContextCompat.getColor(this, R.color.surface_subtle)
        val mutedColor = ContextCompat.getColor(this, R.color.muted)
        val whiteColor = ContextCompat.getColor(this, R.color.white)

        for (i in questions.indices) {
            val isCurrent = i == currentIndex
            val isAnswered = selectedAnswers[i] in 0..3

            val bgColor = when {
                isCurrent -> brandColor
                isAnswered -> tealSoft
                else -> subtleBg
            }
            val textColor = when {
                isCurrent -> whiteColor
                isAnswered -> tealColor
                else -> mutedColor
            }

            val pill = TextView(this).apply {
                text = "${i + 1}"
                gravity = Gravity.CENTER
                textSize = 13f
                setTypeface(null, if (isCurrent || isAnswered) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(textColor)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(bgColor)
                }
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                    marginStart = dp(5)
                    marginEnd = dp(5)
                }
                contentDescription = "Câu ${i + 1}"
                setOnClickListener {
                    currentIndex = i
                    renderQuestion()
                }
            }
            b.layoutStepIndicators.addView(pill)
        }
    }

    private fun onNextOrSubmit() {
        if (currentIndex < questions.lastIndex) {
            currentIndex++
            renderQuestion()
            return
        }

        val unanswered = selectedAnswers.indices.filter { selectedAnswers[it] !in 0..3 }
        if (unanswered.isNotEmpty()) {
            val missingLabels = unanswered.joinToString(", ") { "Câu ${it + 1}" }
            AlertDialog.Builder(this)
                .setTitle("Chưa hoàn thành bài quiz")
                .setMessage(
                    "Bạn còn câu hỏi chưa trả lời: $missingLabels.\n\nVui lòng chọn đáp án cho cả 5 câu trước khi nộp bài."
                )
                .setPositiveButton("Đi tới câu ${unanswered.first() + 1}") { _, _ ->
                    currentIndex = unanswered.first()
                    renderQuestion()
                }
                .setNegativeButton("Đóng", null)
                .show()
            return
        }

        AlertDialog.Builder(this)
            .setTitle("Xác nhận nộp bài")
            .setMessage("Bạn đã trả lời đủ 5/5 câu hỏi môn $subject. Bạn muốn nộp bài ngay bây giờ chứ?")
            .setPositiveButton("Nộp bài") { _, _ -> submitQuiz() }
            .setNegativeButton("Xem lại", null)
            .show()
    }

    private fun submitQuiz() {
        val uid = authRepo.currentUid
        if (uid == null) {
            showError("Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.")
            return
        }

        val correctCount = questions.indices.count { i ->
            selectedAnswers[i] == questions[i].answerIndex
        }
        val score = correctCount * 20
        val now = System.currentTimeMillis()

        val result = SubjectQuizResult(
            studentId = uid,
            subject = subject,
            total = questions.size,
            correct = correctCount,
            score = score,
            questions = questions.map {
                SavedQuizQuestion(
                    question = it.question,
                    options = it.options,
                    answerIndex = it.answerIndex,
                    explanation = it.explanation,
                    topic = it.topic
                )
            },
            studentAnswers = selectedAnswers.toList(),
            correctAnswers = questions.map { it.answerIndex },
            createdAt = now,
            completedAt = now
        )

        startActivity(
            Intent(this, SubjectQuizResultActivity::class.java)
                .putExtra(SubjectQuizResultActivity.EXTRA_RESULT_JSON, gson.toJson(result))
        )
        finish()
    }

    private fun confirmExitQuiz() {
        AlertDialog.Builder(this)
            .setTitle("Thoát bài quiz?")
            .setMessage("Bài làm hiện tại chưa được nộp và sẽ không được lưu. Bạn có muốn thoát không?")
            .setPositiveButton("Thoát") { _, _ -> finish() }
            .setNegativeButton("Tiếp tục làm", null)
            .show()
    }

    private fun openSubjectSelect() {
        startActivity(Intent(this, SubjectSelectActivity::class.java))
        finish()
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        loadJob?.cancel()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_SUBJECT = "extra_subject"
        const val EXTRA_LIMITED_HISTORY = "extra_limited_history"
        const val EXTRA_HISTORY_COUNT = "extra_history_count"

        private const val QUIZ_SIZE = 5
        private const val STATE_SUBJECT = "state_subject"
        private const val STATE_LIMITED = "state_limited"
        private const val STATE_HISTORY_COUNT = "state_history_count"
        private const val STATE_INDEX = "state_index"
        private const val STATE_ANSWERS = "state_answers"
        private const val STATE_QUESTIONS_JSON = "state_questions_json"
    }
}
