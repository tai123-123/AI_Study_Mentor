package com.example.aistudymentor.ui.auth

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.example.aistudymentor.data.AuthRepository
import com.example.aistudymentor.databinding.ActivityRegisterBinding
import com.example.aistudymentor.util.PasswordRules
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import kotlinx.coroutines.launch

class RegisterActivity : AppCompatActivity() {

    private lateinit var b: ActivityRegisterBinding
    private val repo = AuthRepository()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(b.root)

        // Cập nhật thanh độ mạnh ngay khi người dùng gõ
        b.edtPassword.doAfterTextChanged { text ->
            val p = text?.toString().orEmpty()
            b.barStrength.progress = PasswordRules.strength(p)
            b.txtStrength.text = PasswordRules.problemWith(p) ?: "Mật khẩu đạt yêu cầu"
        }

        b.btnRegister.setOnClickListener { doRegister() }
    }

    private fun doRegister() {
        val email = b.edtEmail.text.toString().trim()
        val password = b.edtPassword.text.toString()
        val confirm = b.edtConfirm.text.toString()

        // Kiểm tra tại chỗ TRƯỚC, chưa gọi mạng — nhanh hơn và không tốn lượt
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            b.edtEmail.error = "Email không hợp lệ"
            return
        }
        PasswordRules.problemWith(password)?.let {
            b.edtPassword.error = it
            return
        }
        if (password != confirm) {
            b.edtConfirm.error = "Hai mật khẩu không khớp"
            return
        }

        setLoading(true)
        lifecycleScope.launch {
            repo.register(email, password)
                .onSuccess {
                    startActivity(Intent(this@RegisterActivity, OnboardingActivity::class.java))
                    finish()
                }
                .onFailure {
                    Toast.makeText(this@RegisterActivity, friendly(it), Toast.LENGTH_LONG).show()
                }
            setLoading(false)
        }
    }

    // Khóa nút trong lúc gọi mạng — nếu không, bấm hai lần sẽ tạo hai yêu cầu
    private fun setLoading(loading: Boolean) {
        b.progress.isVisible = loading
        b.btnRegister.isEnabled = !loading
    }

    private fun friendly(e: Throwable): String = when (e) {
        is FirebaseAuthUserCollisionException -> "Email này đã được đăng ký"
        is FirebaseAuthWeakPasswordException -> "Mật khẩu quá yếu"
        is FirebaseNetworkException -> "Không có kết nối mạng"
        else -> "Đăng ký thất bại: " + (e.message ?: "")
    }
}
