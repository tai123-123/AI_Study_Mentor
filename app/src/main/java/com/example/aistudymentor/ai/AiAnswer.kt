package com.example.aistudymentor.ai

data class AiAnswer(
    val subject: String,
    val difficulty: String,
    val full: String
)

// Lớp lỗi riêng để phân biệt lỗi của ta với lỗi hệ thống
class AiException(message: String) : Exception(message)
