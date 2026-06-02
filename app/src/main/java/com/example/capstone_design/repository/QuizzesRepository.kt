package com.example.capstone_design.repository

import android.util.Log
import com.example.capstone_design.model.InitialAssessmentQuestion
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore

object QuizzesRepository {

    private const val TAG = "QuizzesRepo"
    private const val COLLECTION = "quizzes"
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
                        Log.d(TAG, "필드 목록: ${doc.data?.keys}")
                        val options: List<String> = when (val raw = doc.get("options")) {
                            is List<*> -> raw.filterIsInstance<String>()
                            is String  -> raw.split(",").map { it.trim() }
                            else       -> emptyList()
                        }
                        val score = when (val v = doc.get("reward_exp")) {
                            is Long   -> v.toInt()
                            is String -> v.toIntOrNull() ?: 1
                            else      -> 1
                        }
                        val rawType = (doc.getString("type") ?: "").trim()
                        val q = InitialAssessmentQuestion(
                            id       = doc.getString("id") ?: doc.id,
                            type     = rawType,
                            domain   = doc.getString("domain") ?: "",
                            question = doc.getString("question") ?: "",
                            options  = options,
                            answer   = doc.getString("answer") ?: "",
                            score    = score
                        )
                        Log.d(TAG, "문서: id=${q.id}, type='${q.type}'")
                        if (q.type.isNotEmpty()) cache.add(q)
                    }
                    Log.d(TAG, "캐시 완료: ${cache.size}개, 실제 타입 목록: ${cache.map { it.type }.distinct()}")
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

    fun getDistinctTypes(): List<String> = cache.map { it.type }.distinct()

    fun getAll(): List<InitialAssessmentQuestion> = cache.toList()
}
