package com.example.aistudymentor.network

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface AiApi {

    @POST("v1beta/models/{model}:generateContent")
    suspend fun generate(
        @Path("model") model: String,
        @Query("key") apiKey: String,
        @Body body: GeminiRequest
    ): Response<GeminiResponse>
}

object AiClient {

    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    // Tên model có thể đổi theo thời gian.
    // Nếu API trả về 404 "model not found", tra tên hiện hành rồi sửa ĐÚNG dòng này.
    const val MODEL = "gemini-3.1-flash-lite"

    private val logging = HttpLoggingInterceptor().apply {
        // BASIC chứ KHÔNG phải BODY: mức BODY in cả URL kèm khóa API vào Logcat,
        // mà Logcat thường bị chụp màn hình đưa vào báo cáo.
        level = HttpLoggingInterceptor.Level.BASIC
    }

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)   // AI trả lời chậm hơn API thường rất nhiều
        .addInterceptor(logging)
        .build()

    val api: AiApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(http)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AiApi::class.java)
    }
}
