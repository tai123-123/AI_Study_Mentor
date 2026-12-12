package com.example.aistudymentor.data

import com.example.aistudymentor.model.Progress
import com.example.aistudymentor.model.ProgressCalculator
import com.example.aistudymentor.model.Question
import com.example.aistudymentor.model.QuizResult
import com.example.aistudymentor.model.UserProfile
import kotlinx.coroutines.CancellationException

data class DashboardData(
    val profile: UserProfile? = null,
    val progress: Progress = Progress(),
    val questions: List<Question> = emptyList(),
    val quizzes: List<QuizResult> = emptyList()
)

class DashboardRepository(
    private val authRepository: AuthRepository = AuthRepository(),
    private val questionRepoFactory: ((String) -> QuestionRepository)? = null,
    private val quizRepoFactory: ((String) -> QuizRepository)? = null,
    private val fetchQuestionsOverride: (suspend (String) -> List<Question>)? = null,
    private val fetchQuizzesOverride: (suspend (String) -> List<QuizResult>)? = null,
    private val fetchProfileOverride: (suspend () -> UserProfile?)? = null
) {

    suspend fun getDashboardData(): Result<DashboardData> {
        val uid = authRepository.currentUid
            ?: return Result.failure(IllegalStateException("Chưa đăng nhập"))
        return getDashboardData(uid)
    }

    suspend fun getDashboardData(uid: String): Result<DashboardData> {
        if (uid.isBlank()) {
            return Result.failure(IllegalStateException("Chưa đăng nhập"))
        }

        val profile: UserProfile? = try {
            if (fetchProfileOverride != null) {
                fetchProfileOverride.invoke()
            } else {
                authRepository.profile()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

        val questions: List<Question> = try {
            if (fetchQuestionsOverride != null) {
                fetchQuestionsOverride.invoke(uid)
            } else if (questionRepoFactory != null) {
                questionRepoFactory.invoke(uid).recent()
            } else {
                QuestionRepository(uid).recent()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return Result.failure(e)
        }

        val quizzes: List<QuizResult> = try {
            if (fetchQuizzesOverride != null) {
                fetchQuizzesOverride.invoke(uid)
            } else if (quizRepoFactory != null) {
                quizRepoFactory.invoke(uid).all()
            } else {
                QuizRepository(uid).all()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return Result.failure(e)
        }

        val progress = ProgressCalculator.compute(questions, quizzes)

        return Result.success(
            DashboardData(
                profile = profile,
                progress = progress,
                questions = questions,
                quizzes = quizzes
            )
        )
    }

    suspend fun loadDashboard(uid: String? = authRepository.currentUid): Result<DashboardData> {
        val currentUid = uid ?: return Result.failure(IllegalStateException("Chưa đăng nhập"))
        return getDashboardData(currentUid)
    }

    suspend fun load(uid: String): Result<DashboardData> = getDashboardData(uid)

    suspend fun loadProgress(uid: String? = authRepository.currentUid): Result<Progress> {
        val currentUid = uid ?: return Result.failure(IllegalStateException("Chưa đăng nhập"))
        return getDashboardData(currentUid).map { it.progress }
    }
}
