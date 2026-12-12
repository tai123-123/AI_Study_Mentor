package com.example.aistudymentor.ui.quiz

import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.aistudymentor.R
import com.example.aistudymentor.data.AuthRepository
import com.example.aistudymentor.data.QuizRepository
import com.example.aistudymentor.databinding.ActivitySubjectQuizResultBinding
import com.example.aistudymentor.databinding.ItemSubjectQuizReviewBinding
import com.example.aistudymentor.model.SubjectQuizResult
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class SubjectQuizResultActivity : AppCompatActivity() {

    private lateinit var b: ActivitySubjectQuizResultBinding
    private val authRepo = AuthRepository()
    private val gson = Gson()

    private lateinit var result: SubjectQuizResult
    private var savedToFirestore = false
    private var isSaving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivitySubjectQuizResultBinding.inflate(layoutInflater)
        setContentView(b.root)

        savedToFirestore = savedInstanceState?.getBoolean(STATE_SAVED, false) ?: false

        val json = intent.getStringExtra(EXTRA_RESULT_JSON)
        val parsed = runCatching {
            if (json.isNullOrBlank()) null
            else gson.fromJson(json, SubjectQuizResult::class.java)
        }.getOrNull()

        if (parsed == null || parsed.questions.isEmpty()) {
            Toast.makeText(this, "Không tìm thấy dữ liệu kết quả bài quiz.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        result = parsed
        title = getString(R.string.subject_quiz_result_title) + " · " + result.subject

        renderSummary()
        renderTopicsToReview()
        renderDetailedReview()

        b.btnRetrySave.setOnClickListener { saveResult() }
        b.btnAnotherQuiz.setOnClickListener {
            startActivity(Intent(this, SubjectSelectActivity::class.java))
            finish()
        }
        b.btnFinishResult.setOnClickListener { finish() }

        if (savedToFirestore) {
            showSaveSuccess()
        } else {
            saveResult()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_SAVED, savedToFirestore)
    }

    private fun renderSummary() {
        val incorrect = (result.total - result.correct).coerceAtLeast(0)
        b.txtResultSubject.text = "Môn: ${result.subject}"
        b.txtScore.text = "${result.score} / 100 điểm"
        b.txtSummaryCounts.text = "Đúng ${result.correct}/${result.total} câu · Sai $incorrect câu"
    }

    private fun renderTopicsToReview() {
        b.layoutReviewTopics.removeAllViews()
        val missedTopics = result.questions
            .filterIndexed { i, _ ->
                result.studentAnswers.getOrNull(i) != result.correctAnswers.getOrNull(i)
            }
            .map { it.topic.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        if (missedTopics.isEmpty()) {
            b.layoutReviewTopics.addView(TextView(this).apply {
                text = getString(R.string.subject_quiz_perfect_topics)
                textSize = 14f
                setTextColor(ContextCompat.getColor(this@SubjectQuizResultActivity, R.color.teal))
            })
        } else {
            val inkColor = ContextCompat.getColor(this, R.color.ink)
            missedTopics.forEach { topic ->
                b.layoutReviewTopics.addView(TextView(this).apply {
                    text = "• $topic"
                    textSize = 14f
                    setTextColor(inkColor)
                    setPadding(0, dp(3), 0, dp(3))
                })
            }
        }
    }

    private fun renderDetailedReview() {
        b.layoutReviewItems.removeAllViews()
        val labels = listOf("A", "B", "C", "D")

        val tealColor = ContextCompat.getColor(this, R.color.teal)
        val rightBg = ContextCompat.getColor(this, R.color.right_bg)
        val wrongBg = ContextCompat.getColor(this, R.color.wrong_bg)
        val warnInk = ContextCompat.getColor(this, R.color.warn_ink)
        val inkColor = ContextCompat.getColor(this, R.color.ink)

        result.questions.forEachIndexed { i, q ->
            val row = ItemSubjectQuizReviewBinding.inflate(layoutInflater, b.layoutReviewItems, false)
            val chosenIdx = result.studentAnswers.getOrNull(i) ?: -1
            val correctIdx = result.correctAnswers.getOrNull(i) ?: q.answerIndex
            val isRight = chosenIdx == correctIdx

            row.txtReviewIndex.text = "Câu ${i + 1}"
            row.txtReviewStatus.text = if (isRight) "Đúng (+20đ)" else "Chưa đúng"
            row.txtReviewStatus.setBackgroundColor(if (isRight) rightBg else wrongBg)
            row.txtReviewStatus.setTextColor(if (isRight) tealColor else warnInk)

            row.txtReviewTopic.text = "Chủ đề: ${q.topic.ifBlank { result.subject }}"
            row.txtReviewQuestion.text = q.question

            val chosenText = if (chosenIdx in q.options.indices) {
                "${labels[chosenIdx]}. ${q.options[chosenIdx]}"
            } else {
                "Chưa chọn"
            }
            row.txtStudentAnswer.text = "Bạn chọn: $chosenText"
            row.txtStudentAnswer.setBackgroundColor(if (isRight) rightBg else wrongBg)
            row.txtStudentAnswer.setTextColor(if (isRight) tealColor else inkColor)

            val correctText = if (correctIdx in q.options.indices) {
                "${labels[correctIdx]}. ${q.options[correctIdx]}"
            } else {
                "Không xác định"
            }
            row.txtCorrectAnswer.text = "Đáp án đúng: $correctText"
            row.txtExplanation.text = "Giải thích: ${q.explanation}"

            b.layoutReviewItems.addView(row.root)
        }
    }

    private fun saveResult() {
        if (isSaving || savedToFirestore) return
        val uid = authRepo.currentUid
        if (uid == null) {
            showSaveFailure("Không xác định được tài khoản học sinh để lưu kết quả.")
            return
        }

        isSaving = true
        b.txtSaveStatus.text = getString(R.string.subject_quiz_saving)
        b.txtSaveStatus.setTextColor(ContextCompat.getColor(this, R.color.muted))
        b.layoutSaveStatus.setBackgroundColor(ContextCompat.getColor(this, R.color.surface_subtle))
        b.btnRetrySave.isVisible = false

        lifecycleScope.launch {
            var errorMessage: String? = null
            var synced = false

            try {
                val docId = withTimeoutOrNull(SAVE_TIMEOUT_MS) {
                    QuizRepository(uid).saveSubjectQuizResult(result)
                }
                synced = !docId.isNullOrBlank()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message ?: "Lỗi Firestore"
            } finally {
                isSaving = false
            }

            if (synced) {
                savedToFirestore = true
                showSaveSuccess()
            } else {
                val detail = if (errorMessage != null) {
                    "${getString(R.string.subject_quiz_save_failed)} ($errorMessage)"
                } else {
                    getString(R.string.subject_quiz_save_failed)
                }
                showSaveFailure(detail)
            }
        }
    }

    private fun showSaveSuccess() {
        b.txtSaveStatus.text = getString(R.string.subject_quiz_saved)
        b.txtSaveStatus.setTextColor(ContextCompat.getColor(this, R.color.teal))
        b.layoutSaveStatus.setBackgroundColor(ContextCompat.getColor(this, R.color.right_bg))
        b.btnRetrySave.isVisible = false
    }

    private fun showSaveFailure(message: String) {
        b.txtSaveStatus.text = message
        b.txtSaveStatus.setTextColor(ContextCompat.getColor(this, R.color.warn_ink))
        b.layoutSaveStatus.setBackgroundColor(ContextCompat.getColor(this, R.color.wrong_bg))
        b.btnRetrySave.isVisible = true
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_RESULT_JSON = "extra_result_json"
        private const val STATE_SAVED = "state_saved"
        private const val SAVE_TIMEOUT_MS = 5000L
    }
}
