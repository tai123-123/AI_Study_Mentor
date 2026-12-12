package com.example.aistudymentor.ui.quiz

import android.os.Bundle
import android.widget.RadioButton
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.aistudymentor.R
import com.example.aistudymentor.ai.AiRepository
import com.example.aistudymentor.data.AuthRepository
import com.example.aistudymentor.data.QuestionRepository
import com.example.aistudymentor.data.QuizRepository
import com.example.aistudymentor.databinding.ActivityQuizBinding
import com.example.aistudymentor.model.QuizItem
import com.example.aistudymentor.model.QuizResult
import com.example.aistudymentor.model.QuizSet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class QuizActivity : AppCompatActivity() {

    private lateinit var b: ActivityQuizBinding
    private val authRepo = AuthRepository()
    private val aiRepo = AiRepository()

    private var quiz: QuizSet = QuizSet()
    private var subject = "Toán"
    private var index = 0
    private var correct = 0
    private var answered = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityQuizBinding.inflate(layoutInflater)
        setContentView(b.root)

        subject = intent.getStringExtra("subject") ?: "Toán"
        title = "Quiz " + subject

        b.btnNext.setOnClickListener { next() }

        loadQuiz()
    }

    private fun loadQuiz() {
        val uid = authRepo.currentUid
        if (uid == null) {
            Toast.makeText(this, "Chưa đăng nhập.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        b.progress.isVisible = true
        lifecycleScope.launch {
            try {
                // Lấy vài câu gần đây cùng môn để AI ra đề sát với thứ học sinh đang học
                val recent = QuestionRepository(uid).recent(20)
                    .filter { it.subject == subject }
                    .take(5)
                    .map { it.text }

                if (recent.isEmpty()) {
                    b.progress.isVisible = false
                    Toast.makeText(
                        this@QuizActivity,
                        "Chưa có câu hỏi nào môn này. Hãy hỏi vài câu trước.",
                        Toast.LENGTH_LONG
                    ).show()
                    finish()
                    return@launch
                }

                aiRepo.generateQuiz(subject, recent)
                    .onSuccess {
                        quiz = it
                        b.progress.isVisible = false
                        showQuestion()
                    }
                    .onFailure {
                        b.progress.isVisible = false
                        Toast.makeText(this@QuizActivity, it.message, Toast.LENGTH_LONG).show()
                        finish()
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                b.progress.isVisible = false
                Toast.makeText(
                    this@QuizActivity,
                    "Không tải được lịch sử câu hỏi: " + (e.message ?: "Lỗi Firestore"),
                    Toast.LENGTH_LONG
                ).show()
                finish()
            }
        }
    }

    private fun showQuestion() {
        val item = quiz.questions[index]
        answered = false

        b.txtProgress.text = "Câu " + (index + 1) + " / " + quiz.questions.size
        b.txtQuestion.text = item.question
        b.txtFeedback.isVisible = false
        b.btnNext.isVisible = false

        b.radioGroup.setOnCheckedChangeListener(null)   // gỡ listener cũ trước khi dựng lại
        b.radioGroup.removeAllViews()

        item.options.forEachIndexed { i, option ->
            b.radioGroup.addView(RadioButton(this).apply {
                text = option
                id = i
                textSize = 16f
                setPadding(8, 14, 8, 14)
            })
        }

        b.radioGroup.setOnCheckedChangeListener { _, checkedId ->
            // Chặn đổi đáp án sau khi đã chấm, nếu không điểm sẽ cộng nhiều lần
            if (answered) return@setOnCheckedChangeListener
            answered = true
            check(item, checkedId)
        }
    }

    private fun check(item: QuizItem, chosen: Int) {
        val isRight = chosen == item.answerIndex
        if (isRight) correct++

        // Phản hồi ngay — đúng yêu cầu "Instant feedback after each attempt"
        b.txtFeedback.isVisible = true
        b.txtFeedback.text = if (isRight)
            "Chính xác. " + item.explanation
        else
            "Chưa đúng. Đáp án là: " + item.options[item.answerIndex] +
                "\n" + item.explanation

        b.txtFeedback.setBackgroundColor(
            ContextCompat.getColor(this, if (isRight) R.color.right_bg else R.color.wrong_bg)
        )
        b.btnNext.isVisible = true
        b.btnNext.text = if (index == quiz.questions.size - 1) "Xem kết quả" else "Câu tiếp theo"
    }

    private fun next() {
        if (index < quiz.questions.size - 1) {
            index++
            showQuestion()
        } else {
            finishQuiz()
        }
    }

    private fun finishQuiz() {
        val uid = authRepo.currentUid ?: return
        val total = quiz.questions.size
        val result = QuizResult(subject = subject, total = total, correct = correct)
        saveAndShowResult(uid, result)
    }

    private fun saveAndShowResult(uid: String, result: QuizResult) {
        val percent = result.correct * 100 / result.total
        val summary = "Đúng ${result.correct} / ${result.total} ($percent%)"

        b.btnNext.isEnabled = false
        b.progress.isVisible = true

        lifecycleScope.launch {
            var synced = false
            var errorMessage: String? = null

            try {
                synced = withTimeoutOrNull(3000) {
                    QuizRepository(uid).saveResult(result)
                    true
                } == true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message ?: "Lỗi Firestore"
            } finally {
                b.progress.isVisible = false
                b.btnNext.isEnabled = true
            }

            val detail = when {
                errorMessage != null -> "$summary\n\nKhông lưu được kết quả: $errorMessage"
                synced -> "$summary\n\nKết quả đã được lưu."
                else -> "$summary\n\nChưa xác nhận lưu lên máy chủ (đang chờ kết nối mạng để đồng bộ)."
            }

            val dialog = AlertDialog.Builder(this@QuizActivity)
                .setTitle("Kết quả")
                .setMessage(detail)
                .setPositiveButton("Đóng") { _, _ -> finish() }
                .setCancelable(false)

            if (!synced) {
                dialog.setNeutralButton("Thử lưu lại") { _, _ ->
                    saveAndShowResult(uid, result)
                }
            }

            dialog.show()
        }
    }
}
