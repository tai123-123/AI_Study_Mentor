package com.example.aistudymentor.model

data class UserProfile(
    val uid: String = "",
    val email: String = "",
    val level: String = "Trung học phổ thông",
    val subjects: List<String> = emptyList(),
    val style: String = "Từng bước",
    val xp: Long = 0,
    val createdAt: Long = System.currentTimeMillis()
)
