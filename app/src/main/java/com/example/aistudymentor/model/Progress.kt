package com.example.aistudymentor.model

import java.util.Calendar
import java.util.TimeZone

data class Progress(
    val totalQuestions: Int = 0,
    val answeredQuestions: Int = 0,
    val subjectCount: Int = 0,
    val daysActive: Int = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val weeklyCounts: List<Int> = List(7) { 0 }, // 0 = Mon .. 6 = Sun
    val todayDayIndex: Int = 0, // 0 = Mon .. 6 = Sun
    val bySubject: List<Pair<String, Int>> = emptyList(),
    val recentQuestions: List<Question> = emptyList(),
    val quizAccuracy: Int = -1,
    val quizCount: Int = 0,
    val bookmarked: Int = 0
)

object ProgressCalculator {

    fun compute(
        questions: List<Question>,
        quizzes: List<QuizResult>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Progress {
        val validQuestions = questions

        val bySubject = validQuestions
            .groupingBy { it.subject.trim().ifBlank { "Khác" } }
            .eachCount()
            .toList()
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })

        val answeredQuestions = validQuestions.count { it.answer.isNotBlank() }

        val totalAnswered = quizzes.sumOf { it.total.coerceAtLeast(0) }
        val accuracy = if (totalAnswered <= 0) {
            -1
        } else {
            (quizzes.sumOf { it.correct.coerceAtLeast(0) } * 100) / totalAnswered
        }

        // Convert timestamps to local epoch day numbers (days since 1970-01-01 in local TZ)
        val studyDayKeys = validQuestions
            .filter { it.createdAt > 0L }
            .map { toLocalEpochDay(it.createdAt, timeZone) }
            .distinct()
            .sorted()

        val todayKey = toLocalEpochDay(nowMillis, timeZone)
        val (currentStreak, longestStreak) = computeStreaks(studyDayKeys, todayKey)

        // Compute Monday..Sunday counts for the current local week
        val (weekStartMillis, weekEndMillis, todayIndex) = currentWeekBounds(nowMillis, timeZone)
        val weekly = MutableList(7) { 0 }
        validQuestions.forEach { q ->
            if (q.createdAt in weekStartMillis..weekEndMillis) {
                val idx = dayOfWeekMonZero(q.createdAt, timeZone)
                weekly[idx] = weekly[idx] + 1
            }
        }

        val recent = validQuestions
            .sortedByDescending { it.createdAt }
            .take(5)

        return Progress(
            totalQuestions = validQuestions.size,
            answeredQuestions = answeredQuestions,
            subjectCount = bySubject.size,
            daysActive = studyDayKeys.size,
            currentStreak = currentStreak,
            longestStreak = longestStreak,
            weeklyCounts = weekly,
            todayDayIndex = todayIndex,
            bySubject = bySubject,
            recentQuestions = recent,
            quizAccuracy = accuracy,
            quizCount = quizzes.size,
            bookmarked = validQuestions.count { it.bookmarked }
        )
    }

    private fun toLocalEpochDay(millis: Long, timeZone: TimeZone): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        // Normalize calendar date to an exact integer day index via UTC midnight of same Y/M/D
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
        }
        return utc.timeInMillis / (24L * 60 * 60 * 1000)
    }

    private fun dayOfWeekMonZero(millis: Long, timeZone: TimeZone): Int {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = millis }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6
        }
    }

    private fun currentWeekBounds(nowMillis: Long, timeZone: TimeZone): Triple<Long, Long, Int> {
        val todayIdx = dayOfWeekMonZero(nowMillis, timeZone)
        val startCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_MONTH, -todayIdx)
        }
        val endCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = startCal.timeInMillis
            add(Calendar.DAY_OF_MONTH, 6)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return Triple(startCal.timeInMillis, endCal.timeInMillis, todayIdx)
    }

    internal fun computeStreaks(sortedUniqueDays: List<Long>, todayKey: Long): Pair<Int, Int> {
        if (sortedUniqueDays.isEmpty()) return 0 to 0

        var longest = 1
        var run = 1
        for (i in 1 until sortedUniqueDays.size) {
            if (sortedUniqueDays[i] == sortedUniqueDays[i - 1] + 1L) {
                run++
                if (run > longest) longest = run
            } else {
                run = 1
            }
        }

        val lastDay = sortedUniqueDays.last()
        val current = if (lastDay == todayKey || lastDay == todayKey - 1L) {
            var c = 1
            for (i in sortedUniqueDays.lastIndex downTo 1) {
                if (sortedUniqueDays[i] == sortedUniqueDays[i - 1] + 1L) {
                    c++
                } else {
                    break
                }
            }
            c
        } else {
            0
        }

        return current to longest
    }

    fun insights(p: Progress): List<String> {
        if (p.totalQuestions == 0) {
            return listOf("Chưa đủ dữ liệu để phân tích. Hãy đặt câu hỏi ở tab Hỏi bài.")
        }

        val out = mutableListOf<String>()

        p.bySubject.firstOrNull()?.let { (subject, count) ->
            if (count >= 3) {
                out += "Bạn hỏi nhiều nhất về môn $subject ($count câu)."
            } else {
                out += "Môn bạn đang tìm hiểu gần đây là $subject ($count câu)."
            }
        }

        if (p.currentStreak >= 2) {
            out += "Bạn đang duy trì chuỗi học ${p.currentStreak} ngày liên tiếp."
        } else if (p.daysActive >= 3) {
            out += "Bạn đã học trên ${p.daysActive} ngày khác nhau. Hãy giữ thói quen mỗi ngày."
        }

        when {
            p.quizAccuracy < 0 -> out += "Bạn chưa làm bài quiz nào. Thử một bài 5 câu để tự kiểm tra."
            p.quizAccuracy < 50 -> out += "Tỉ lệ đúng quiz hiện là ${p.quizAccuracy}%. Nên xem lại các câu đã đánh dấu trước khi làm tiếp."
            p.quizAccuracy >= 80 -> out += "Tỉ lệ đúng quiz đạt ${p.quizAccuracy}% — rất tốt. Có thể thử chủ đề khó hơn."
            else -> out += "Tỉ lệ đúng quiz đạt ${p.quizAccuracy}% qua ${p.quizCount} bài. Tiếp tục luyện tập để vượt mốc 80%."
        }

        if (p.bookmarked == 0 && p.totalQuestions >= 5) {
            out += "Bạn chưa đánh dấu câu nào. Hãy gắn sao những lời giải hay để ôn lại nhanh."
        }

        return out
    }
}
