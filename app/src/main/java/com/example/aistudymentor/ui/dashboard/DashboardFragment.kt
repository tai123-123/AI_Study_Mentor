package com.example.aistudymentor.ui.dashboard

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.aistudymentor.R
import com.example.aistudymentor.ai.AiStats
import com.example.aistudymentor.data.AuthRepository
import com.example.aistudymentor.data.DashboardData
import com.example.aistudymentor.data.DashboardRepository
import com.example.aistudymentor.databinding.FragmentDashboardBinding
import com.example.aistudymentor.databinding.ItemSubjectStatBinding
import com.example.aistudymentor.model.Progress
import com.example.aistudymentor.model.ProgressCalculator
import com.example.aistudymentor.model.Question
import com.example.aistudymentor.model.UserProfile
import com.example.aistudymentor.ui.quiz.QuizActivity
import com.example.aistudymentor.ui.quiz.SubjectSelectActivity
import com.google.android.material.bottomnavigation.BottomNavigationView
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class DashboardFragment : Fragment(R.layout.fragment_dashboard) {

    private var _b: FragmentDashboardBinding? = null
    private val b get() = _b!!

    private val authRepo = AuthRepository()
    private val dashboardRepo = DashboardRepository(authRepo)
    private lateinit var recentAdapter: RecentActivityAdapter

    private var topSubject: String? = null
    private var loadJob: Job? = null

    private val subjectSelectLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == SubjectSelectActivity.RESULT_GO_ASK) {
            navigateToTab(R.id.askFragment)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _b = FragmentDashboardBinding.bind(view)

        recentAdapter = RecentActivityAdapter { q -> showRecentDetail(q) }
        b.recyclerRecent.layoutManager = LinearLayoutManager(requireContext())
        b.recyclerRecent.adapter = recentAdapter

        b.btnRetry.setOnClickListener { load() }

        b.btnStartAsking.setOnClickListener { navigateToTab(R.id.askFragment) }

        b.btnViewAllHistory.setOnClickListener { navigateToTab(R.id.historyFragment) }

        b.btnQuiz.setOnClickListener {
            val subject = topSubject
            if (subject == null) {
                Toast.makeText(
                    requireContext(),
                    "Hãy hỏi vài câu trước đã.",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                startActivity(
                    Intent(requireContext(), QuizActivity::class.java)
                        .putExtra("subject", subject)
                )
            }
        }

        b.btnQuizBySubject.setOnClickListener {
            subjectSelectLauncher.launch(
                Intent(requireContext(), SubjectSelectActivity::class.java)
            )
        }
    }

    override fun onResume() {
        super.onResume()
        if (_b != null) load()
    }

    private fun load() {
        val uid = authRepo.currentUid
        if (uid == null) {
            showError("Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại.")
            return
        }

        loadJob?.cancel()
        showLoading()

        loadJob = viewLifecycleOwner.lifecycleScope.launch {
            dashboardRepo.load(uid)
                .onSuccess { data ->
                    if (_b == null) return@onSuccess
                    renderData(data)
                }
                .onFailure { err ->
                    if (_b == null) return@onFailure
                    showError(err.message ?: "Không thể kết nối tới cơ sở dữ liệu.")
                }
        }
    }

    private fun showLoading() {
        b.layoutLoading.isVisible = true
        b.layoutError.isVisible = false
        b.layoutEmpty.isVisible = false
        b.scrollContent.isVisible = false
    }

    private fun showError(detail: String) {
        b.layoutLoading.isVisible = false
        b.layoutError.isVisible = true
        b.layoutEmpty.isVisible = false
        b.scrollContent.isVisible = false
        b.txtErrorDetail.text = detail
    }

    private fun renderData(data: DashboardData) {
        val p = data.progress
        val profile = data.profile

        b.layoutLoading.isVisible = false
        b.layoutError.isVisible = false

        if (p.totalQuestions == 0) {
            b.layoutEmpty.isVisible = true
            b.scrollContent.isVisible = false
            val greeting = buildGreeting(profile)
            b.txtEmptyGreeting.isVisible = greeting != null
            b.txtEmptyGreeting.text = greeting.orEmpty()
            return
        }

        b.layoutEmpty.isVisible = false
        b.scrollContent.isVisible = true

        topSubject = p.bySubject.firstOrNull()?.first

        renderHeader(profile)
        renderOverviewCards(p)
        renderWeeklyChart(p)
        renderSubjectStats(p)
        renderPerformance(p)
        recentAdapter.submitList(p.recentQuestions)
    }

    private fun renderHeader(profile: UserProfile?) {
        val greeting = buildGreeting(profile)
        b.txtGreeting.isVisible = greeting != null
        b.txtGreeting.text = greeting.orEmpty()
        b.txtCurrentDate.text = formatVietnameseDate(Calendar.getInstance())
    }

    private fun buildGreeting(profile: UserProfile?): String? {
        if (profile == null) return null
        val namePart = profile.email.substringBefore('@').trim()
        val levelPart = profile.level.trim()
        return when {
            namePart.isNotBlank() && levelPart.isNotBlank() ->
                "Xin chào, $namePart · $levelPart"
            namePart.isNotBlank() ->
                "Xin chào, $namePart"
            levelPart.isNotBlank() ->
                "Trình độ: $levelPart"
            else -> null
        }
    }

    private fun formatVietnameseDate(cal: Calendar): String {
        val dayName = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "Thứ Hai"
            Calendar.TUESDAY -> "Thứ Ba"
            Calendar.WEDNESDAY -> "Thứ Tư"
            Calendar.THURSDAY -> "Thứ Năm"
            Calendar.FRIDAY -> "Thứ Sáu"
            Calendar.SATURDAY -> "Thứ Bảy"
            else -> "Chủ Nhật"
        }
        val dateStr = SimpleDateFormat("dd/MM/yyyy", Locale("vi", "VN")).format(cal.time)
        return "Hôm nay · $dayName, $dateStr"
    }

    private fun renderOverviewCards(p: Progress) {
        b.txtTotalQuestions.text = p.totalQuestions.toString()
        b.txtAnsweredQuestions.text = p.answeredQuestions.toString()
        b.txtSubjectCount.text = p.subjectCount.toString()
        b.txtDaysActive.text = p.daysActive.toString()
    }

    private fun renderWeeklyChart(p: Progress) {
        val weekTotal = p.weeklyCounts.sum()
        b.txtWeekTotal.text = "Tuần này: $weekTotal câu"
        b.weeklyChart.setData(p.weeklyCounts, p.todayDayIndex)
        b.txtWeekEmpty.isVisible = weekTotal == 0
    }

    private fun renderSubjectStats(p: Progress) {
        b.subjectStatsContainer.removeAllViews()
        val maxCount = p.bySubject.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
        val total = p.totalQuestions.coerceAtLeast(1)

        p.bySubject.forEach { (subject, count) ->
            val row = ItemSubjectStatBinding.inflate(layoutInflater, b.subjectStatsContainer, false)
            val sharePercent = (count * 100) / total
            val barProgress = ((count * 100f) / maxCount).toInt().coerceIn(4, 100)

            row.txtSubjectName.text = subject
            row.txtSubjectCount.text = "$count câu ($sharePercent%)"
            row.progressSubject.progress = barProgress
            row.progressSubject.contentDescription = "$subject: $count câu, chiếm $sharePercent phần trăm"

            b.subjectStatsContainer.addView(row.root)
        }
    }

    private fun renderPerformance(p: Progress) {
        b.txtCurrentStreak.text = "${p.currentStreak} ngày"
        b.txtLongestStreak.text = "${p.longestStreak} ngày"

        val topSubjText = p.bySubject.firstOrNull()?.let { "${it.first} (${it.second} câu)" } ?: "Chưa có"
        val latestTimeText = p.recentQuestions.firstOrNull()?.let {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("vi", "VN")).format(Date(it.createdAt))
        } ?: "Chưa có"

        b.txtPerfSummary.text = buildString {
            append("• Đã giải đáp: ${p.answeredQuestions}/${p.totalQuestions} câu hỏi\n")
            append("• Môn hỏi nhiều nhất: $topSubjText\n")
            append("• Đã đánh dấu ôn tập: ${p.bookmarked} câu\n")
            append("• Hoạt động gần nhất: $latestTimeText")
        }

        b.txtAccuracy.text = if (p.quizAccuracy < 0 || p.quizCount == 0) {
            "Tự kiểm tra (Quiz): Chưa có dữ liệu quiz"
        } else {
            "Tỉ lệ đúng quiz: ${p.quizAccuracy}% (${p.quizCount} bài đã làm)"
        }

        b.txtSaving.isVisible = AiStats.total > 0
        if (AiStats.total > 0) {
            b.txtSaving.text =
                "Phiên này đã tiết kiệm ${AiStats.savedPercent}% lượt gọi AI (${AiStats.cacheHits}/${AiStats.total})"
        }

        b.insightContainer.removeAllViews()
        val inkColor = ContextCompat.getColor(requireContext(), R.color.ink)
        ProgressCalculator.insights(p).forEach { line ->
            b.insightContainer.addView(
                TextView(requireContext()).apply {
                    text = "• $line"
                    textSize = 13.5f
                    setTextColor(inkColor)
                    setPadding(0, dp(3), 0, dp(3))
                }
            )
        }
    }

    private fun showRecentDetail(q: Question) {
        val dateLabel = SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale("vi", "VN"))
            .format(Date(q.createdAt))
        val questionText = q.text.trim().ifBlank { getString(R.string.recent_image_fallback) }
        val answerText = q.answer.trim().ifBlank { "(Chưa có lời giải được lưu)" }

        val message = buildString {
            append("Ngày: ")
            append(dateLabel)
            append("\n\nCâu hỏi:\n")
            append(questionText)
            if (!q.imageUrl.isNullOrBlank()) {
                append("\n\n[Có ảnh bài tập đã lưu]")
            }
            append("\n\nLời giải:\n")
            append(answerText)
        }

        AlertDialog.Builder(requireContext())
            .setTitle(q.subject.trim().ifBlank { "Chi tiết bài học" })
            .setMessage(message)
            .setPositiveButton("Đóng", null)
            .setNeutralButton("Mở trong Lịch sử") { _, _ ->
                if (q.id.isNotBlank()) {
                    parentFragmentManager.setFragmentResult(
                        RESULT_OPEN_QUESTION,
                        bundleOf(ARG_QUESTION_ID to q.id)
                    )
                }
                navigateToTab(R.id.historyFragment)
            }
            .show()
    }

    private fun navigateToTab(destinationId: Int) {
        val bottomNav = activity?.findViewById<BottomNavigationView>(R.id.bottomNav)
        if (bottomNav != null && bottomNav.selectedItemId != destinationId) {
            bottomNav.selectedItemId = destinationId
        } else {
            runCatching { findNavController().navigate(destinationId) }
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onDestroyView() {
        loadJob?.cancel()
        loadJob = null
        super.onDestroyView()
        _b = null
    }

    companion object {
        private const val RESULT_OPEN_QUESTION = "open_history_question"
        private const val ARG_QUESTION_ID = "question_id"
    }
}
