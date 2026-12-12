package com.example.aistudymentor.ai

import com.example.aistudymentor.model.QuizItem
import com.example.aistudymentor.model.QuizSet
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser

object QuizParser {

    private val OPTION_PREFIX_REGEX = Regex("^[A-Da-d][.):\\-]\\s+")

    fun parse(raw: String): Result<QuizSet> = try {

        // 1. Model rất hay bọc JSON trong ```json ... ``` dù đã dặn là không.
        //    Cắt lấy đoạn từ dấu { đầu tiên tới dấu } cuối cùng.
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) throw IllegalArgumentException("Không tìm thấy JSON")

        val set = Gson().fromJson(raw.substring(start, end + 1), QuizSet::class.java)

        // 2. Kiểm tra dữ liệu TRƯỚC khi tin. AI có thể trả answerIndex = 7,
        //    hoặc 3 lựa chọn thay vì 4. Không lọc là app tắt ngay trước mặt người chấm.
        val valid = set.questions.filter {
            it.question.isNotBlank() &&
                it.options.size == 4 &&
                it.answerIndex in 0..3
        }

        if (valid.isEmpty()) Result.failure(AiException("AI trả về quiz không hợp lệ. Thử lại."))
        else Result.success(QuizSet(valid))

    } catch (e: Exception) {
        Result.failure(AiException("Không đọc được dữ liệu quiz. Thử lại."))
    }

    fun parsePersonalizedSubjectQuiz(raw: String): Result<QuizSet> {
        return try {
            val start = raw.indexOf('{')
            val end = raw.lastIndexOf('}')
            if (start < 0 || end <= start) {
                return Result.failure(AiException("AI trả về dữ liệu không phải JSON hợp lệ. Vui lòng thử lại."))
            }

            val jsonText = raw.substring(start, end + 1)
            val root = JsonParser.parseString(jsonText)
            if (!root.isJsonObject) {
                return Result.failure(AiException("Cấu trúc dữ liệu quiz từ AI không hợp lệ. Vui lòng thử lại."))
            }

            val questionsEl = root.asJsonObject.get("questions")
            if (questionsEl == null || !questionsEl.isJsonArray) {
                return Result.failure(AiException("AI không trả về danh sách câu hỏi hợp lệ. Vui lòng thử lại."))
            }

            val valid = mutableListOf<QuizItem>()
            val seenQuestions = mutableSetOf<String>()

            for (element in questionsEl.asJsonArray) {
                if (!element.isJsonObject) continue
                val obj = element.asJsonObject
                val item = parseStrictItem(obj) ?: continue
                val normQ = item.question.trim().lowercase()
                if (seenQuestions.add(normQ)) {
                    valid.add(item)
                }
                if (valid.size == 5) break
            }

            if (valid.size < 5) {
                Result.failure(
                    AiException("AI chỉ tạo được ${valid.size}/5 câu hỏi đạt chuẩn. Vui lòng thử lại.")
                )
            } else {
                Result.success(QuizSet(valid))
            }
        } catch (_: Exception) {
            Result.failure(AiException("Không thể phân tích dữ liệu quiz từ AI. Vui lòng thử lại."))
        }
    }

    private fun parseStrictItem(obj: JsonObject): QuizItem? {
        // Từ chối nếu phát hiện trường đa đáp án có hơn 1 đáp án đúng
        val multiAnswers = obj.get("correctAnswers") ?: obj.get("answerIndices")
        if (multiAnswers != null && multiAnswers.isJsonArray && multiAnswers.asJsonArray.size() != 1) {
            return null
        }

        val question = obj.get("question")?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
        if (question.isBlank()) return null

        val optionsEl = obj.get("options")?.takeIf { it.isJsonArray }?.asJsonArray ?: return null
        if (optionsEl.size() != 4) return null

        val rawOptions = optionsEl.mapNotNull { el ->
            el.takeIf { it.isJsonPrimitive }?.asString?.trim()
        }
        if (rawOptions.size != 4 || rawOptions.any { it.isBlank() }) return null

        val cleanedOptions = if (rawOptions.all { OPTION_PREFIX_REGEX.containsMatchIn(it) }) {
            rawOptions.map { it.replaceFirst(OPTION_PREFIX_REGEX, "").trim() }
        } else {
            rawOptions
        }
        if (cleanedOptions.any { it.isBlank() }) return null
        if (cleanedOptions.map { it.lowercase() }.distinct().size != 4) return null

        val answerEl = obj.get("answerIndex") ?: return null
        if (!answerEl.isJsonPrimitive || !answerEl.asJsonPrimitive.isNumber) return null
        val answerDouble = answerEl.asDouble
        val answerIndex = answerDouble.toInt()
        if (answerDouble != answerIndex.toDouble() || answerIndex !in 0..3) return null

        val explanation = obj.get("explanation")?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
        if (explanation.isBlank()) return null

        val topic = obj.get("topic")?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
            .ifBlank { "Kiến thức trọng tâm" }

        return QuizItem(
            question = question,
            options = cleanedOptions,
            answerIndex = answerIndex,
            explanation = explanation,
            topic = topic
        )
    }
}
