package com.example.aistudymentor.ui.quiz

import android.content.Intent
import android.os.Bundle
import android.widget.RadioButton
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.aistudymentor.R
import com.example.aistudymentor.data.AuthRepository
import com.example.aistudymentor.data.QuestionRepository
import com.example.aistudymentor.databinding.ActivitySubjectSelectBinding
import com.example.aistudymentor.model.Subjects
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class SubjectSelectActivity : AppCompatActivity() {

    private lateinit var b: ActivitySubjectSelectBinding
    private val authRepo = AuthRepository()

    private var selectedSubject: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivitySubjectSelectBinding.inflate(layoutInflater)
        setContentView(b.root)

        title = getString(R.string.subject_select_title)

        buildSubjectRadioButtons()

        b.btnStartQuiz.setOnClickListener { onStartClicked() }
        b.btnBackToSelect.setOnClickListener { resetToSelection() }
        b.btnGoAsk.setOnClickListener { goToAskScreen() }
    }

    private fun buildSubjectRadioButtons() {
        b.rgSubjects.removeAllViews()
        Subjects.ALL.forEachIndexed { index, name ->
            b.rgSubjects.addView(RadioButton(this).apply {
                text = name
                id = index
                textSize = 16f
                setPadding(8, 14, 8, 14)
            })
        }
        b.rgSubjects.setOnCheckedChangeListener { _, checkedId ->
            selectedSubject = Subjects.ALL.getOrNull(checkedId)
        }
    }

    // FE Quiz
    private fun onStartClicked() {
        val subject = selectedSubject
        if (subject == null) {
            Toast.makeText(
                this,
                getString(R.string.subject_select_none),
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val uid = authRepo.currentUid
        if (uid == null) {
            Toast.makeText(
                this,
                "Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại.",
                Toast.LENGTH_LONG
            ).show()
            finish()
            return
        }

        setLoading(true)
        lifecycleScope.launch {
            try {
                val subjectHistory = QuestionRepository(uid).forSubject(subject)
                setLoading(false)

                when {
                    subjectHistory.isEmpty() -> {
                        showInsufficientHistory()
                    }
                    subjectHistory.size < MIN_FULL_HISTORY_COUNT -> {
                        showLimitedHistoryDialog(subject, subjectHistory.size)
                    }
                    else -> {
                        launchQuiz(
                            subject = subject,
                            isLimitedHistory = false,
                            historyCount = subjectHistory.size
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setLoading(false)
                Toast.makeText(
                    this@SubjectSelectActivity,
                    "Không tải được lịch sử học tập: " + (e.message ?: "Lỗi Firestore"),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun showLimitedHistoryDialog(subject: String, count: Int) {
        AlertDialog.Builder(this)
            .setTitle("Lịch sử môn $subject còn ít")
            .setMessage(
                "Bạn mới có $count câu hỏi ở môn $subject. Lịch sử còn ít nên chưa đủ để cá nhân hóa sâu toàn bộ 5 câu.\n\n" +
                    "Bạn có thể đặt thêm câu hỏi ở tab Hỏi bài, hoặc tiếp tục tạo 5 câu ôn tập mở rộng từ $count câu hiện có (không dùng dữ liệu môn khác)."
            )
            .setPositiveButton("Tiếp tục tạo quiz") { _, _ ->
                launchQuiz(
                    subject = subject,
                    isLimitedHistory = true,
                    historyCount = count
                )
            }
            .setNeutralButton("Đặt thêm câu hỏi") { _, _ ->
                goToAskScreen()
            }
            .setNegativeButton("Chọn môn khác", null)
            .show()
    }

    private fun showInsufficientHistory() {
        b.layoutInsufficient.isVisible = true
        b.btnStartQuiz.isVisible = false
        setSubjectsEnabled(false)
    }

    private fun resetToSelection() {
        b.layoutInsufficient.isVisible = false
        b.btnStartQuiz.isVisible = true
        setSubjectsEnabled(true)
        b.rgSubjects.clearCheck()
        selectedSubject = null
    }

    private fun setSubjectsEnabled(enabled: Boolean) {
        b.rgSubjects.isEnabled = enabled
        b.rgSubjects.children.forEach { it.isEnabled = enabled }
    }

    private fun launchQuiz(subject: String, isLimitedHistory: Boolean, historyCount: Int) {
        startActivity(
            Intent(this, SubjectQuizActivity::class.java)
                .putExtra(SubjectQuizActivity.EXTRA_SUBJECT, subject)
                .putExtra(SubjectQuizActivity.EXTRA_LIMITED_HISTORY, isLimitedHistory)
                .putExtra(SubjectQuizActivity.EXTRA_HISTORY_COUNT, historyCount)
        )
        finish()
    }

    private fun goToAskScreen() {
        setResult(RESULT_GO_ASK)
        finish()
    }

    private fun setLoading(loading: Boolean) {
        b.progress.isVisible = loading
        b.btnStartQuiz.isEnabled = !loading
        setSubjectsEnabled(!loading && !b.layoutInsufficient.isVisible)
    }

    companion object {
        const val RESULT_GO_ASK = 1001
        private const val MIN_FULL_HISTORY_COUNT = 3
    }
}
