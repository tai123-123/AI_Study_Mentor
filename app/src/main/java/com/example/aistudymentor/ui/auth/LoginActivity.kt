
package com.example.aistudymentor.ui.auth

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.aistudymentor.data.AuthRepository
import com.example.aistudymentor.databinding.ActivityLoginBinding
import com.example.aistudymentor.ui.MainActivity
import com.google.firebase.FirebaseNetworkException
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private lateinit var b: ActivityLoginBinding
    private val repo = AuthRepository()

    companion object {
        private const val PREFS_NAME = "login_prefs"
        private const val KEY_LAST_EMAIL = "last_email"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        b = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(b.root)

        // Điền lại email đã sử dụng lần trước.
        // Không lưu mật khẩu.
        val savedEmail = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .getString(KEY_LAST_EMAIL, "")

        b.edtEmail.setText(savedEmail)

        // Nút đăng nhập
        b.btnLogin.setOnClickListener {
            doLogin()
        }

        // Chuyển sang màn hình đăng ký
        b.txtGoRegister.setOnClickListener {
            startActivity(
                Intent(this, RegisterActivity::class.java)
            )
        }
    }

    private fun doLogin() {
        val email = b.edtEmail.text.toString().trim()
        val password = b.edtPassword.text.toString()

        // Kiểm tra email
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            b.edtEmail.error = "Email không hợp lệ"
            return
        }

        // Kiểm tra mật khẩu
        if (password.isEmpty()) {
            b.edtPassword.error = "Chưa nhập mật khẩu"
            return
        }

        setLoading(true)

        lifecycleScope.launch {
            try {
                // Gọi AuthRepository để đăng nhập
                repo.login(email, password)

                // Chỉ lưu email, không lưu mật khẩu
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                    .edit()
                    .putString(KEY_LAST_EMAIL, email)
                    .apply()

                // Chuyển đến màn hình chính
                goMain()

            } catch (e: Exception) {
                Toast.makeText(
                    this@LoginActivity,
                    friendly(e),
                    Toast.LENGTH_LONG
                ).show()

            } finally {
                setLoading(false)
            }
        }
    }

    private fun goMain() {
        startActivity(
            Intent(this, MainActivity::class.java)
        )
        finish()
    }

    private fun setLoading(loading: Boolean) {
        b.progress.isVisible = loading
        b.btnLogin.isEnabled = !loading
    }

    private fun friendly(e: Throwable): String {
        return when (e) {
            is FirebaseNetworkException ->
                "Không có kết nối mạng"

            else ->
                "Email hoặc mật khẩu không đúng"
        }
    }
}
