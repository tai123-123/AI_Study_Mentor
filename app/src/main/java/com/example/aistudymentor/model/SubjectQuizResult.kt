package com.example.aistudymentor.model

data class SavedQuizQuestion(
    val question: String = "",
    val options: List<String> = emptyList(),
    val answerIndex: Int = 0,
    val explanation: String = "",
    val topic: String = ""
)

data class SubjectQuizResult(
    val id: String = "",
    val studentId: String = "",
    val subject: String = "",
    val total: Int = 0,
    val correct: Int = 0,
    val score: Int = 0,
    val questions: List<SavedQuizQuestion> = emptyList(),
    val studentAnswers: List<Int> = emptyList(),
    val correctAnswers: List<Int> = emptyList(),
    val quizType: String = "subject_quiz",
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long = createdAt
)
