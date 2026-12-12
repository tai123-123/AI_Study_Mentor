package com.example.aistudymentor.model

data class Question(
    val id: String = "",
    val text: String = "",
    val subject: String = "Khác",
    val answer: String = "",
    val imageUrl: String? = null,
    val hash: String = "",
    val bookmarked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
