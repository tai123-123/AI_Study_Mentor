package com.example.aistudymentor.model

data class QuizSet(val questions: List<QuizItem> = emptyList())

data class QuizItem(
    val question: String = "",
    val options: List<String> = emptyList(),
    val answerIndex: Int = 0,
    val explanation: String = "",
    val topic: String = ""
)
