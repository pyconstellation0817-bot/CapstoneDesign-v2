package com.example.capstone_design.repository

import android.util.Log
import com.example.capstone_design.model.QuizQuestion
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore

object QuizRepository {

    private const val TAG = "QuizRepository"
    private const val COLLECTION = "quiz_data"

    private val allQuestions = mutableListOf<QuizQuestion>()
    private val byDomain = mutableMapOf<String, MutableList<QuizQuestion>>()

    fun clearCache() {
        allQuestions.clear()
        byDomain.clear()
    }

    fun load(onComplete: (List<QuizQuestion>) -> Unit) {
        if (allQuestions.isNotEmpty()) {
            onComplete(allQuestions.toList())
            return
        }

        val doFetch = {
            Firebase.firestore.collection(COLLECTION).get()
                .addOnSuccessListener { result ->
                    allQuestions.clear()
                    byDomain.clear()
                    for (doc in result) {
                        @Suppress("UNCHECKED_CAST")
                        val q = QuizQuestion(
                            id = doc.getString("id") ?: doc.id,
                            domain = doc.getString("domain") ?: "",
                            question = doc.getString("question") ?: "",
                            options = (doc.get("options") as? List<String>) ?: emptyList(),
                            answer = doc.getString("answer") ?: "",
                            difficulty = (doc.getLong("difficulty") ?: 1).toInt(),
                            rewardExp = (doc.getLong("reward_exp") ?: 10).toInt()
                        )
                        allQuestions.add(q)
                        byDomain.getOrPut(q.domain) { mutableListOf() }.add(q)
                    }
                    Log.d(TAG, "로드 완료: ${allQuestions.size}문제, 도메인: ${byDomain.keys}")
                    onComplete(allQuestions.toList())
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "로드 실패: ${e.message}")
                    onComplete(emptyList())
                }
        }

        if (Firebase.auth.currentUser == null) {
            Firebase.auth.signInAnonymously()
                .addOnSuccessListener { doFetch() }
                .addOnFailureListener { e ->
                    Log.e(TAG, "익명 로그인 실패: ${e.message}")
                    onComplete(emptyList())
                }
        } else {
            doFetch()
        }
    }

    fun getByDomain(domain: String, count: Int = Int.MAX_VALUE): List<QuizQuestion> {
        val pool = byDomain[domain] ?: return emptyList()
        return pool.shuffled().take(count)
    }

    fun getBalancedSet(count: Int): List<QuizQuestion> {
        if (byDomain.isEmpty()) return emptyList()
        val perDomain = (count / byDomain.size).coerceAtLeast(1)
        return byDomain.values
            .flatMap { it.shuffled().take(perDomain) }
            .shuffled()
            .take(count)
    }

    fun getAll(): List<QuizQuestion> = allQuestions.shuffled()
    fun getTotalCount() = allQuestions.size
    fun getDomains(): List<String> = byDomain.keys.toList()
}
