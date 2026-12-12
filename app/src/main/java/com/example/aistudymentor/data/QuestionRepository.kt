package com.example.aistudymentor.data

import com.example.aistudymentor.model.Question
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

// BE Chat
class QuestionRepository(private val uid: String) {

    private val col = FirebaseFirestore.getInstance()
        .collection("users").document(uid)
        .collection("questions")

    suspend fun save(q: Question): String {
        val doc = col.document()              // Firestore tự sinh id
        doc.set(q.copy(id = doc.id)).await()
        return doc.id
    }

    // Giới hạn 100 là có chủ ý: Firestore tính tiền theo số document đọc.
    // Bản sau nên phân trang — ghi điều này vào phần đề xuất cải tiến.
    suspend fun recent(limit: Long = 100): List<Question> =
        col.orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limit).get().await()
            .toObjects(Question::class.java)

    suspend fun setBookmark(id: String, value: Boolean) {
        col.document(id).update("bookmarked", value).await()
    }

    // Dùng cho bộ nhớ đệm ở bước 39
    suspend fun findByHash(hash: String): Question? =
        col.whereEqualTo("hash", hash).limit(1).get().await()
            .toObjects(Question::class.java).firstOrNull()

    // BE Quiz
    suspend fun forSubject(subject: String, fetchLimit: Long = 200): List<Question> {
        val target = normalizeSubject(subject)
        return col.orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(fetchLimit)
            .get()
            .await()
            .toObjects(Question::class.java)
            .filter { q ->
                normalizeSubject(q.subject) == target && isUsableQuestion(q)
            }
    }

    companion object {
        private const val OFF_TOPIC_MARKER = "Mình chỉ hỗ trợ các câu hỏi học tập"
        private const val IMAGE_PLACEHOLDER = "(hỏi bằng ảnh)"

        internal fun isUsableQuestion(q: Question): Boolean {
            if (q.answer.contains(OFF_TOPIC_MARKER, ignoreCase = true)) return false
            val textTrimmed = q.text.trim()
            if (textTrimmed.isEmpty()) return q.answer.isNotBlank()
            if (textTrimmed == IMAGE_PLACEHOLDER) return q.answer.isNotBlank()
            return true
        }

        internal fun normalizeSubject(raw: String): String {
            val cleaned = raw.trim()
                .trimEnd('.', ':', ',', ';')
                .removePrefix("Môn ")
                .removePrefix("môn ")
                .trim()
            return when (cleaned.lowercase()) {
                "toán", "toán học" -> "Toán"
                "lý", "lí", "vật lý", "vật lí" -> "Lý"
                "hóa", "hoá", "hóa học", "hoá học" -> "Hóa"
                "sinh", "sinh học" -> "Sinh"
                "lập trình", "tin học", "công nghệ thông tin", "cntt" -> "Lập trình"
                "lịch sử", "sử" -> "Lịch sử"
                "ngoại ngữ", "tiếng anh", "anh văn", "english" -> "Ngoại ngữ"
                else -> cleaned
            }
        }
    }
}
