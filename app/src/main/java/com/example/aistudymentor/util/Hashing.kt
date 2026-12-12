package com.example.aistudymentor.util

import java.security.MessageDigest
import java.text.Normalizer

object Hashing {

    // Bỏ dấu tiếng Việt, bỏ dấu câu, gộp khoảng trắng, chuyển chữ thường.
    // "Giải Phương Trình 2x+5=13 ạ!" -> "giai phuong trinh 2x+5=13 a"
    fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")      // xóa các dấu thanh đã tách ra
            .replace('đ', 'd')
            .replace('Đ', 'D')
            .lowercase()
            .replace(Regex("[^a-z0-9+\\-*/=^(). ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    // Băm SHA-256 chuỗi đã chuẩn hóa -> dùng làm khóa cho bộ nhớ đệm
    fun of(s: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(normalize(s).toByteArray())
            .joinToString("") { "%02x".format(it) }
}
