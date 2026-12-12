package com.example.aistudymentor.model

data class QuizResult(
    val id: String = "",
    val subject: String = "",
    val total: Int = 0,
    val correct: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)
