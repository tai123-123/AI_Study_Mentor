package com.example.aistudymentor.ui.ask

import android.net.Uri
import android.os.Bundle
import android.content.Intent
import android.util.Log
import android.view.View
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.aistudymentor.R
import com.example.aistudymentor.ai.AiRepository
import com.example.aistudymentor.ai.AiStats
import com.example.aistudymentor.data.AuthRepository
import com.example.aistudymentor.data.QuestionRepository
import com.example.aistudymentor.databinding.FragmentAskBinding
import com.example.aistudymentor.model.Question
import com.example.aistudymentor.model.UserProfile
import com.example.aistudymentor.util.Hashing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.text.DateFormat
import java.util.Date

class AskFragment : Fragment(R.layout.fragment_ask) {

    companion object {
        private const val KEY_SELECTED_IMAGE = "selected_image_uri"
    }

    // Trong Fragment phải dùng cặp _binding/binding và xóa ở onDestroyView.
    // View của Fragment bị hủy TRƯỚC chính Fragment — giữ tham chiếu View
    // trong biến thành viên mà không xóa sẽ gây rò rỉ bộ nhớ.
    private var _b: FragmentAskBinding? = null
    private val b get() = _b!!

    private val authRepo = AuthRepository()
    private val aiRepo = AiRepository()
    private var profile: UserProfile = UserProfile()
    private var selectedImage: Uri? = null

    // PHẢI khai báo ở cấp lớp. Đăng ký quá muộn trong vòng đời sẽ làm app tắt
    // với thông báo "attempting to register while current state is RESUMED".
    private val pickImage = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            showSelectedImage(uri)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _b = FragmentAskBinding.bind(view)

        savedInstanceState?.getString(KEY_SELECTED_IMAGE)?.let { saved ->
            showSelectedImage(Uri.parse(saved))

        }

        // Tải hồ sơ một lần để dựng prompt theo cấp học và phong cách
        viewLifecycleOwner.lifecycleScope.launch {
            profile = authRepo.profile() ?: UserProfile()
        }

        b.btnAsk.setOnClickListener { ask() }

        b.btnBack.setOnClickListener {
            val intent = Intent(requireContext(), com.example.aistudymentor.ui.auth.LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            startActivity(intent)
            requireActivity().finish()
        }

        b.btnPickImage.setOnClickListener {
            pickImage.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        b.btnClearImage.setOnClickListener {
            selectedImage = null
            b.imgPreview.setImageDrawable(null)
            b.imgPreview.isVisible = false
            b.btnClearImage.isVisible = false
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        selectedImage?.let { outState.putString(KEY_SELECTED_IMAGE, it.toString()) }
    }

    private fun showSelectedImage(uri: Uri) {
        selectedImage = uri
        b.imgPreview.setImageURI(uri)
        b.imgPreview.isVisible = true
        b.btnClearImage.isVisible = true
    }

    // FE Chat
    private fun ask() {
        val text = b.edtQuestion.text.toString().trim()
        // Khi đã chọn ảnh thì cho phép câu hỏi để trống
        if (selectedImage == null && text.length < 5) {
            b.edtQuestion.error = "Câu hỏi quá ngắn"
            return
        }

        val uid = authRepo.currentUid
        if (uid == null) {
            b.txtStatus.text = "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại."
            return
        }
        val questionRepo = QuestionRepository(uid)

        // Có ảnh thì BỎ QUA bộ nhớ đệm: hai ảnh khác nhau có thể kèm cùng một câu chữ,
        // nên băm theo chữ sẽ trả về đáp án của ảnh cũ — sai.
        val image = selectedImage
        if (image != null) {
            setLoading(true)
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    AiStats.apiCalls++
                    aiRepo.askWithImage(requireContext(), profile, text, image)
                        .onSuccess { answer ->
                            b.txtAnswer.text = answer.full
                            saveWithStatus(
                                questionRepo,
                                Question(
                                    text = text.ifBlank { "(hỏi bằng ảnh)" },
                                    subject = answer.subject,
                                    answer = answer.full,
                                    hash = ""            // không đưa vào bộ đệm
                                )
                            )
                        }
                        .onFailure {
                            b.txtStatus.text = ""
                            b.txtAnswer.text = it.message
                        }
                } finally {
                    b.progress.isVisible = false
                    b.btnAsk.isEnabled = true
                }
            }
            return
        }

        val hash = Hashing.of(text)

        setLoading(true)
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                // 1. Đã hỏi câu này rồi thì lấy lại, không gọi AI
                val cached = try {
                    questionRepo.findByHash(hash)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }

                if (cached != null) {
                    Log.d("AiCost", "CACHE HIT - khong goi API")
                    AiStats.cacheHits++

                    b.txtAnswer.text = cached.answer
                    // Nói cho người dùng biết vì sao câu trả lời hiện ra tức thì.
                    // Im lặng sẽ khiến họ tưởng app hỏng.
                    b.txtStatus.text = "Lấy lại từ câu em đã hỏi ngày " +
                        DateFormat.getDateInstance().format(Date(cached.createdAt))
                    return@launch
                }

                // 2. Chưa có thì mới gọi AI
                Log.d("AiCost", "CACHE MISS - goi API")
                AiStats.apiCalls++

                aiRepo.ask(profile, text)
                    .onSuccess { answer ->
                        b.txtAnswer.text = answer.full
                        saveWithStatus(
                            questionRepo,
                            Question(
                                text = text,
                                subject = answer.subject,
                                answer = answer.full,
                                hash = hash
                            )
                        )
                    }
                    .onFailure {
                        b.txtStatus.text = ""
                        b.txtAnswer.text = it.message
                    }
            } finally {
                b.progress.isVisible = false
                b.btnAsk.isEnabled = true
            }
        }
    }

    private suspend fun saveWithStatus(questionRepo: QuestionRepository, question: Question) {
        try {
            val savedId = withTimeoutOrNull(3000) {
                questionRepo.save(question)
            }
            b.txtStatus.text = if (savedId != null) {
                ""
            } else {
                "Đã hiển thị lời giải, nhưng chưa xác nhận đồng bộ lên máy chủ (đang chờ mạng)."
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            b.txtStatus.text = "Không lưu được vào lịch sử: " + (e.message ?: "Lỗi Firestore")
        }
    }

    private fun setLoading(loading: Boolean) {
        b.progress.isVisible = loading
        b.btnAsk.isEnabled = !loading
        b.txtStatus.text = if (loading) "AI đang suy nghĩ…" else ""
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _b = null          // bắt buộc — nếu quên sẽ rò rỉ bộ nhớ
    }
}
