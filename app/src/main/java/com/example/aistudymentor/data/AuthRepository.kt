package com.example.aistudymentor.data

import com.example.aistudymentor.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class AuthRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    val currentUid: String? get() = auth.currentUser?.uid

    suspend fun register(email: String, password: String): Result<String> = try {
        val result = auth.createUserWithEmailAndPassword(email, password).await()
        val uid = result.user!!.uid

        // Tạo hồ sơ ngay để mọi màn hình sau luôn có dữ liệu để đọc
        db.collection("users").document(uid)
            .set(UserProfile(uid = uid, email = email))
            .await()

        Result.success(uid)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun login(email: String, password: String): Result<String> = try {
        val result = auth.signInWithEmailAndPassword(email, password).await()
        Result.success(result.user!!.uid)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun saveOnboarding(level: String, subjects: List<String>, style: String): Result<Unit> = try {
        val uid = currentUid ?: throw IllegalStateException("Chưa đăng nhập")
        db.collection("users").document(uid)
            .update(mapOf("level" to level, "subjects" to subjects, "style" to style))
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun profile(): UserProfile? = try {
        val uid = currentUid ?: return null
        db.collection("users").document(uid).get().await()
            .toObject(UserProfile::class.java)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    fun logout() = auth.signOut()}