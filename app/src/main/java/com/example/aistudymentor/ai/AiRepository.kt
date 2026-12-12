package com.example.aistudymentor.ai

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.aistudymentor.BuildConfig
import com.example.aistudymentor.model.Question
import com.example.aistudymentor.model.QuizSet
import com.example.aistudymentor.model.UserProfile
import com.example.aistudymentor.network.AiClient
import com.example.aistudymentor.network.Content
import com.example.aistudymentor.network.GeminiRequest
import com.example.aistudymentor.network.GeminiResponse
import com.example.aistudymentor.network.GenerationConfig
import com.example.aistudymentor.network.InlineData
import com.example.aistudymentor.network.Part
import com.example.aistudymentor.util.ImageUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import retrofit2.Response
import java.io.IOException

class AiRepository {

    private fun hasValidKey(): Boolean {
        val key = BuildConfig.GEMINI_API_KEY.trim()
        return key.isNotEmpty() && key != "YOUR_API_KEY"
    }

    suspend fun ask(profile: UserProfile, question: String): Result<AiAnswer> =
        withContext(Dispatchers.IO) {
            if (!hasValidKey()) {
                return@withContext Result.failure(
                    AiException("Chưa cấu hình GEMINI_API_KEY trong local.properties.")
                )
            }
            try {
                val body = GeminiRequest(
                    contents = listOf(
                        Content(
                            parts = listOf(
                                Part(text = PromptBuilder.forQuestion(profile, question))
                            )
                        )
                    ),
                    generationConfig = GenerationConfig()
                )

                val res = executeWithRetry {
                    AiClient.api.generate(
                        model = AiClient.MODEL,
                        apiKey = BuildConfig.GEMINI_API_KEY,
                        body = body
                    )
                }

                handleResponse(res)

            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                Log.e("GeminiDebug", "IOException: ${e.message}")
                // Không có mạng, DNS hỏng, hoặc quá thời gian chờ
                Result.failure(AiException("Mất kết nối mạng. Kiểm tra wifi rồi thử lại."))
            } catch (e: Exception) {
                Log.e("GeminiDebug", "Exception: ${e.message}")
                Result.failure(AiException("Lỗi không xác định: " + (e.message ?: "")))
            }
        }

    suspend fun askWithImage(
        context: Context,
        profile: UserProfile,
        question: String,
        imageUri: Uri
    ): Result<AiAnswer> = withContext(Dispatchers.IO) {
        if (!hasValidKey()) {
            return@withContext Result.failure(
                AiException("Chưa cấu hình GEMINI_API_KEY trong local.properties.")
            )
        }
        try {
            val bytes = ImageUtils.readScaledJpeg(context, imageUri)
            Log.d("AiCost", "Anh sau khi nen: " + bytes.size / 1024 + " KB")

            val promptText = PromptBuilder.forQuestion(
                profile,
                question.ifBlank { "Hãy đọc đề bài trong ảnh và giải giúp mình." }
            )

            val body = GeminiRequest(
                contents = listOf(
                    Content(
                        parts = listOf(
                            Part(text = promptText),
                            Part(
                                inlineData = InlineData(
                                    mimeType = "image/jpeg",
                                    data = ImageUtils.toBase64(bytes)
                                )
                            )
                        )
                    )
                ),
                generationConfig = GenerationConfig()
            )

            val res = executeWithRetry {
                AiClient.api.generate(AiClient.MODEL, BuildConfig.GEMINI_API_KEY, body)
            }
            handleResponse(res)

        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Result.failure(AiException("Mất kết nối mạng. Kiểm tra wifi rồi thử lại."))
        } catch (e: Exception) {
            Result.failure(AiException("Lỗi xử lý ảnh: " + (e.message ?: "")))
        }
    }

    suspend fun generateQuiz(subject: String, recent: List<String>): Result<QuizSet> =
        withContext(Dispatchers.IO) {
            if (!hasValidKey()) {
                return@withContext Result.failure(
                    AiException("Chưa cấu hình GEMINI_API_KEY trong local.properties.")
                )
            }
            try {
                val body = GeminiRequest(
                    contents = listOf(
                        Content(
                            parts = listOf(
                                Part(text = PromptBuilder.forQuiz(subject, recent))
                            )
                        )
                    ),
                    // temperature cao hơn một chút để 5 câu không quá giống nhau
                    generationConfig = GenerationConfig(temperature = 0.7f, maxOutputTokens = 2048)
                )

                val res = executeWithRetry {
                    AiClient.api.generate(AiClient.MODEL, BuildConfig.GEMINI_API_KEY, body)
                }

                if (!res.isSuccessful) {
                    return@withContext Result.failure(AiException("Lỗi HTTP " + res.code()))
                }

                val text = res.body()?.candidates?.firstOrNull()
                    ?.content?.parts?.firstOrNull()?.text

                if (text.isNullOrBlank()) Result.failure(AiException("AI không tạo được quiz."))
                else QuizParser.parse(text)

            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                Result.failure(AiException("Mất kết nối mạng."))
            } catch (e: Exception) {
                Result.failure(AiException("Lỗi: " + (e.message ?: "")))
            }
        }

    suspend fun generatePersonalizedSubjectQuiz(
        subject: String,
        profile: UserProfile,
        historyQuestions: List<Question>,
        isLimitedHistory: Boolean
    ): Result<QuizSet> = withContext(Dispatchers.IO) {
        if (!hasValidKey()) {
            return@withContext Result.failure(
                AiException("Chưa cấu hình GEMINI_API_KEY trong local.properties.")
            )
        }
        if (historyQuestions.isEmpty()) {
            return@withContext Result.failure(
                AiException("Bạn chưa có đủ lịch sử học tập ở môn này để tạo quiz cá nhân hóa.")
            )
        }
        try {
            val body = GeminiRequest(
                contents = listOf(
                    Content(
                        parts = listOf(
                            Part(
                                text = PromptBuilder.forPersonalizedSubjectQuiz(
                                    subject = subject,
                                    profile = profile,
                                    historyQuestions = historyQuestions,
                                    isLimitedHistory = isLimitedHistory
                                )
                            )
                        )
                    )
                ),
                generationConfig = GenerationConfig(
                    temperature = 0.6f,
                    maxOutputTokens = 4096,
                    responseMimeType = "application/json"
                )
            )

            val res = executeWithRetry {
                AiClient.api.generate(AiClient.MODEL, BuildConfig.GEMINI_API_KEY, body)
            }

            if (!res.isSuccessful) {
                val errBody = try { res.errorBody()?.string() } catch (_: Exception) { null }
                Log.e("GeminiDebug", "PersonalizedQuiz HTTP ${res.code()}: $errBody")
                return@withContext Result.failure(AiException(httpMessage(res.code())))
            }

            val candidate = res.body()?.candidates?.firstOrNull()
            val text = candidate?.content?.parts?.firstOrNull()?.text

            if (text.isNullOrBlank()) {
                val reason = candidate?.finishReason
                return@withContext Result.failure(
                    AiException(
                        "AI không tạo được quiz" +
                            (if (reason != null) " ($reason)" else "") +
                            ". Vui lòng thử lại."
                    )
                )
            }

            QuizParser.parsePersonalizedSubjectQuiz(text)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Log.e("GeminiDebug", "PersonalizedQuiz IOException: ${e.message}")
            Result.failure(AiException("Mất kết nối mạng. Kiểm tra wifi/4G rồi thử lại."))
        } catch (e: Exception) {
            Log.e("GeminiDebug", "PersonalizedQuiz Exception: ${e.message}")
            Result.failure(AiException("Lỗi tạo quiz: " + (e.message ?: "Không xác định")))
        }
    }

    // Tách riêng để bước 42 (hỏi bằng ảnh) dùng lại được, không phải chép đôi.
    internal fun handleResponse(res: Response<GeminiResponse>): Result<AiAnswer> {

        if (!res.isSuccessful) {
            val errBody = try { res.errorBody()?.string() } catch (_: Exception) { null }
            Log.e("GeminiDebug", "HTTP Status: ${res.code()}, Error Body: $errBody")
            return Result.failure(AiException(httpMessage(res.code())))
        }

        val text = res.body()
            ?.candidates?.firstOrNull()
            ?.content?.parts?.firstOrNull()
            ?.text

        // Trường hợp dễ quên: HTTP 200 nhưng KHÔNG có nội dung.
        // Thường do bộ lọc nội dung chặn, hoặc maxOutputTokens quá nhỏ.
        if (text.isNullOrBlank()) {
            val reason = res.body()?.candidates?.firstOrNull()?.finishReason
            return Result.failure(
                AiException(
                    "AI không trả lời được câu này" +
                        (if (reason != null) " ($reason)" else "") +
                        ". Thử diễn đạt lại."
                )
            )
        }

        return Result.success(parse(text))
    }

    private fun httpMessage(code: Int): String = when (code) {
        400 -> "Yêu cầu không hợp lệ"
        401, 403 -> "Khóa API sai hoặc chưa được cấp quyền"
        404 -> "Không tìm thấy model. Kiểm tra lại hằng số MODEL."
        429 -> "Đã vượt hạn mức gọi AI. Chờ một lát rồi thử lại."
        in 500..599 -> "Máy chủ AI đang lỗi. Thử lại sau."
        else -> "Lỗi HTTP " + code
    }

    private suspend fun executeWithRetry(
        block: suspend () -> Response<GeminiResponse>
    ): Response<GeminiResponse> {
        val delays = listOf(2000L, 4000L)
        var attempt = 1
        val maxAttempts = 3

        while (true) {
            val response = block()
            if (response.code() == 503 && attempt < maxAttempts) {
                val delayTime = delays[attempt - 1]
                Log.w("GeminiDebug", "HTTP 503 Retry attempt $attempt/$maxAttempts after ${delayTime}ms")
                delay(delayTime)
                attempt++
            } else {
                return response
            }
        }
    }

    // Tách bố cục cố định đã dặn trong prompt thành các trường riêng
    private fun parse(raw: String): AiAnswer {

        fun section(tag: String): String =
            Regex(tag + """:\s*(.*?)(?=\n[A-ZÀ-Ỹ ]{3,}:|$)""", RegexOption.DOT_MATCHES_ALL)
                .find(raw)?.groupValues?.getOrNull(1)?.trim().orEmpty()

        return AiAnswer(
            subject = section("MÔN").ifBlank { "Khác" },
            difficulty = section("ĐỘ KHÓ"),
            full = raw.trim()
        )
    }
}
