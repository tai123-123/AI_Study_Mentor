package com.example.aistudymentor.network

// ===== Thân yêu cầu gửi đi =====

data class GeminiRequest(
    val contents: List<Content>,
    val generationConfig: GenerationConfig? = null
)

data class Content(val parts: List<Part>)

// Một Part chứa HOẶC chữ, HOẶC ảnh. Phần ảnh dùng từ bước 42.
data class Part(
    val text: String? = null,
    val inlineData: InlineData? = null
)

data class InlineData(
    val mimeType: String,
    val data: String          // ảnh đã mã hóa Base64
)

data class GenerationConfig(
    val temperature: Float = 0.3f,      // thấp = trả lời ổn định, ít bịa
    val maxOutputTokens: Int = 2048,
    val responseMimeType: String? = null
)

// ===== Thân phản hồi nhận về =====
// Chỉ khai báo những trường ta thực sự dùng.
// Gson bỏ qua mọi trường thừa, nên khi Google thêm trường mới app không vỡ.

data class GeminiResponse(val candidates: List<Candidate>? = null)

data class Candidate(
    val content: Content? = null,
    val finishReason: String? = null
)
