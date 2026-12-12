package com.example.aistudymentor.util

object PasswordRules {

    // Trả về null nếu hợp lệ, ngược lại trả câu báo lỗi cụ thể.
    fun problemWith(p: String): String? = when {
        p.length < 8 -> "Mật khẩu cần ít nhất 8 ký tự"
        p.none { it.isDigit() } -> "Cần ít nhất 1 chữ số"
        p.none { it.isUpperCase() } -> "Cần ít nhất 1 chữ in hoa"
        p.none { it.isLowerCase() } -> "Cần ít nhất 1 chữ thường"
        p.none { !it.isLetterOrDigit() } -> "Cần ít nhất 1 ký tự đặc biệt"
        else -> null
    }

    // 0..4 — dùng để tô thanh chỉ báo độ mạnh
    fun strength(p: String): Int {
        var s = 0
        if (p.length >= 8) s++
        if (p.length >= 12) s++
        if (p.any { it.isDigit() } && p.any { it.isLetter() }) s++
        if (p.any { !it.isLetterOrDigit() }) s++
        return s
    }
}
