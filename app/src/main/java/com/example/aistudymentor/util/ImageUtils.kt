package com.example.aistudymentor.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream

object ImageUtils {

    // Đọc ảnh, thu cạnh dài về tối đa maxDim, nén JPEG.
    // Hàm này chạm đĩa nên BẮT BUỘC gọi trong Dispatchers.IO.
    fun readScaledJpeg(context: Context, uri: Uri, maxDim: Int = 1024): ByteArray {

        val original = context.contentResolver.openInputStream(uri).use { input ->
            BitmapFactory.decodeStream(input)
        } ?: throw IllegalArgumentException("Không đọc được ảnh")

        val longest = maxOf(original.width, original.height)

        val scaled = if (longest <= maxDim) original else {
            val ratio = maxDim.toFloat() / longest
            Bitmap.createScaledBitmap(
                original,
                (original.width * ratio).toInt(),
                (original.height * ratio).toInt(),
                true
            )
        }

        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)

        if (scaled !== original) scaled.recycle()
        original.recycle()

        return out.toByteArray()
    }

    // NO_WRAP rất quan trọng: mặc định Android chèn ký tự xuống dòng
    // vào chuỗi Base64, làm JSON gửi đi bị hỏng.
    fun toBase64(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.NO_WRAP)
}
