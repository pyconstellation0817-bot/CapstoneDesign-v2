package com.example.capstone_design.repository

import android.util.Log
import com.example.capstone_design.model.InitialAssessmentQuestion
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore

object InitialAssessmentRepository {
    private const val TAG = "InitialAssessmentRepo"
    private const val COLLECTION = "initial_assessment"
    private val cache = mutableListOf<InitialAssessmentQuestion>()
    private var loaded = false

    fun load(onComplete: () -> Unit) {
        if (loaded) { onComplete(); return }

        val doFetch = {
            Firebase.firestore.collection(COLLECTION).get()
                .addOnSuccessListener { result ->
                    cache.clear()
                    Log.d(TAG, "총 ${result.size()}개 문서 로드됨")
                    for (doc in result) {
                        val btnCount = (doc.getLong("btn_count") ?: 2).toInt()
                        val options = (1..btnCount).mapNotNull { i ->
                            doc.getString("opt${i}_text")?.takeIf { it.isNotEmpty() }
                        }
                        val optionScores = (1..btnCount).map { i ->
                            (doc.getLong("opt${i}_score") ?: 0L).toInt()
                        }
                        val rawType = (doc.getString("type") ?: "").trim()
                        val q = InitialAssessmentQuestion(
                            id           = doc.getString("id") ?: doc.id,
                            type         = rawType,
                            domain       = doc.getString("domain") ?: "",
                            question     = doc.getString("question") ?: "",
                            options      = options,
                            optionScores = optionScores,
                            answer       = "",
                            score        = 1
                        )
                        Log.d(TAG, "문서: id=${q.id}, type='${q.type}', options=${options}")
                        cache.add(q)
                    }
                    Log.d(TAG, "캐시 완료: ${cache.size}개, 타입: ${cache.map { it.type }.distinct()}")
                    loaded = true
                    onComplete()
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "로드 실패: ${e.message}")
                    onComplete()
                }
        }

        if (Firebase.auth.currentUser == null) {
            Firebase.auth.signInAnonymously()
                .addOnSuccessListener { doFetch() }
                .addOnFailureListener { e ->
                    Log.w(TAG, "익명 로그인 실패, 인증 없이 fetch 시도: ${e.message}")
                    doFetch()
                }
        } else {
            doFetch()
        }
    }

    fun getByType(type: String): List<InitialAssessmentQuestion> {
        val result = cache.filter { it.type.equals(type, ignoreCase = true) }
        if (result.isEmpty())
            Log.w(TAG, "type='$type' 문제 없음. 실제 타입: ${cache.map { it.type }.distinct()}")
        return result
    }

    fun countByType(type: String): Int =
        cache.count { it.type.equals(type, ignoreCase = true) }

    fun getAll(): List<InitialAssessmentQuestion> = cache.toList()

    fun getDistinctTypes(): List<String> = cache.map { it.type }.distinct()
}
