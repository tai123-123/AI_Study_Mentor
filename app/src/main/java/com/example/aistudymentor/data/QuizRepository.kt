package com.example.aistudymentor.data

import com.example.aistudymentor.model.QuizResult
import com.example.aistudymentor.model.SubjectQuizResult
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class QuizRepository(private val uid: String) {

    private val col = FirebaseFirestore.getInstance()
        .collection("users").document(uid)
        .collection("quizzes")

    suspend fun saveResult(r: QuizResult) {
        val doc = col.document()
        doc.set(r.copy(id = doc.id)).await()
    }

    suspend fun saveSubjectQuizResult(r: SubjectQuizResult): String {
        val doc = col.document()
        doc.set(r.copy(id = doc.id, studentId = uid)).await()
        return doc.id
    }

    suspend fun all(): List<QuizResult> =
        col.get().await().toObjects(QuizResult::class.java)
}
