package com.example.aistudymentor.ai

import com.example.aistudymentor.model.Question
import com.example.aistudymentor.model.UserProfile

object PromptBuilder {

    fun forQuestion(profile: UserProfile, question: String): String = """
        Bạn là gia sư cho học sinh ${profile.level}.
        Phong cách giải thích mong muốn: ${profile.style}.
        Dùng từ ngữ phù hợp với cấp học này, tránh thuật ngữ không cần thiết.

        Trả lời theo đúng bố cục sau, giữ nguyên các tiêu đề viết hoa:

        MÔN: (một trong: Toán, Lý, Hóa, Sinh, Lập trình, Lịch sử, Ngoại ngữ, Khác)
        ĐỘ KHÓ: (Dễ hoặc Trung bình hoặc Khó)
        TRẢ LỜI:
        (câu trả lời chính, rõ ràng)
        CÁC BƯỚC:
        (nếu là bài tập cần tính toán thì trình bày từng bước và nêu công thức dùng;
         nếu không phải bài tập thì ghi: không áp dụng)
        Ý CHÍNH CẦN NHỚ:
        (2 đến 3 gạch đầu dòng)
        LỖI THƯỜNG GẶP:
        (1 đến 2 gạch đầu dòng về lỗi học sinh hay mắc ở dạng bài này)

        Nếu câu hỏi không thuộc phạm vi học tập, chỉ trả lời hai dòng:
        MÔN: Khác
        TRẢ LỜI: Mình chỉ hỗ trợ các câu hỏi học tập.

        Câu hỏi của học sinh:
        $question
    """.trimIndent()

    fun forQuiz(subject: String, recentQuestions: List<String>): String = """
        Dựa trên các câu hỏi gần đây của học sinh về môn $subject:
        ${recentQuestions.joinToString("\n") { "- " + it }}

        Hãy tạo 5 câu trắc nghiệm ôn tập cùng chủ đề, mỗi câu đúng 4 lựa chọn.

        CHỈ trả về JSON hợp lệ theo đúng cấu trúc dưới đây.
        Không kèm lời dẫn, không kèm dấu backtick, không kèm bất kỳ chữ nào khác.

        {"questions":[{"question":"nội dung","options":["A","B","C","D"],f
         "answerIndex":0,"explanation":"giải thích ngắn"}]}
    """.trimIndent()

    fun forPersonalizedSubjectQuiz(
        subject: String,
        profile: UserProfile,
        historyQuestions: List<Question>,
        isLimitedHistory: Boolean
    ): String {
        val prioritized = (historyQuestions.filter { it.bookmarked } + historyQuestions.filter { !it.bookmarked })
            .distinctBy { it.id.ifBlank { it.text + it.createdAt } }
            .take(12)

        val historyLines = prioritized.mapIndexed { idx, q ->
            val rawText = q.text.trim()
            val answerSnippet = q.answer
                .lineSequence()
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .take(4)
                .joinToString(" ")
                .take(220)

            val questionDesc = if (rawText == "(hỏi bằng ảnh)" || rawText.isBlank()) {
                "Bài tập qua ảnh — nội dung giải: $answerSnippet"
            } else if (answerSnippet.isNotBlank()) {
                "$rawText (Tóm tắt ý chính đã học: $answerSnippet)"
            } else {
                rawText
            }
            val bookmarkTag = if (q.bookmarked) " [Đã đánh dấu ôn tập]" else ""
            "${idx + 1}. $questionDesc$bookmarkTag"
        }

        val repeatedCounts = historyQuestions
            .map { it.text.trim().lowercase() }
            .filter { it.isNotBlank() && it != "(hỏi bằng ảnh)" }
            .groupingBy { it }
            .eachCount()
            .filter { it.value > 1 }

        val repeatedNote = if (repeatedCounts.isNotEmpty()) {
            "\nCác câu/chủ đề học sinh đã hỏi lặp lại nhiều lần: " +
                repeatedCounts.entries.joinToString("; ") { "${it.key} (${it.value} lần)" }
        } else {
            ""
        }

        val scopeNote = if (isLimitedHistory) {
            "Lưu ý: Lịch sử môn $subject hiện còn ít (${historyQuestions.size} câu). Chỉ khai thác đúng các khái niệm từ lịch sử trên và kiến thức cốt lõi trực tiếp liên quan trong môn $subject, KHÔNG dùng kiến thức môn khác và KHÔNG bịa thêm lịch sử."
        } else {
            "Phân tích các chủ đề, khái niệm trọng tâm, mảng kiến thức lặp lại hoặc đã đánh dấu để thiết kế bài kiểm tra cá nhân hóa."
        }

        return """
            Bạn là gia sư AI môn $subject cho học sinh cấp độ: ${profile.level} (phong cách giải thích: ${profile.style}).

            Dưới đây là lịch sử câu hỏi thực tế của học sinh ở môn $subject:
            ${historyLines.joinToString("\n")}
            $repeatedNote

            $scopeNote

            YÊU CẦU BẮT BUỘC:
            1. Tạo CHÍNH XÁC 5 câu hỏi trắc nghiệm mới, gốc, KHÔNG sao chép nguyên văn câu hỏi cũ của học sinh.
            2. Tất cả 5 câu phải thuộc môn $subject, phù hợp trình độ ${profile.level}, kiểm tra mức độ hiểu bản chất và vận dụng thực tế dựa trên các khái niệm học sinh đã hỏi.
            3. Không lặp lại câu hỏi giống nhau trong cùng bộ 5 câu. Diễn đạt rõ ràng, không mơ hồ.
            4. Mỗi câu có đúng 4 phương án trả lời phân biệt, hợp lý, chỉ có DUY NHẤT 1 đáp án đúng hoàn toàn.
            5. Không viết tiền tố "A.", "B.", "C.", "D." ở đầu mỗi phần tử trong mảng options.
            6. Mỗi câu phải có "explanation" giải thích rõ vì sao đáp án đó đúng, và "topic" nêu ngắn gọn tên chủ đề/khái niệm cần nắm.

            CHỈ trả về một JSON object hợp lệ đúng cấu trúc sau, không kèm markdown hay chữ thừa:
            {
              "questions": [
                {
                  "question": "Nội dung câu hỏi",
                  "options": ["Phương án 1", "Phương án 2", "Phương án 3", "Phương án 4"],
                  "answerIndex": 0,
                  "explanation": "Giải thích chi tiết vì sao đáp án đúng",
                  "topic": "Tên chủ đề/khái niệm"
                }
              ]
            }
        """.trimIndent()
    }
}
