package com.example.capstone_design.repository

import android.util.Log
import com.example.capstone_design.model.LanguageQuizQuestion
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import com.google.firebase.storage.storage

object LanguageQuizRepository {

    private const val TAG = "LanguageQuizRepo"
    private const val COLLECTION = "언어능력"

    private val questions = mutableListOf<LanguageQuizQuestion>()

    fun load(onComplete: (List<LanguageQuizQuestion>) -> Unit) {
        if (questions.isNotEmpty()) {
            onComplete(questions)
            return
        }

        Firebase.firestore.collection(COLLECTION).get()
            .addOnSuccessListener { result ->
                questions.clear()
                for (doc in result) {
                    @Suppress("UNCHECKED_CAST")
                    val q = LanguageQuizQuestion(
                        id = doc.getLong("id") ?: 0,
                        category = doc.getString("category") ?: "언어능력",
                        question = doc.getString("question") ?: "",
                        options = (doc.get("options") as? List<String>) ?: emptyList(),
                        answer = doc.getString("answer") ?: "",
                        score = (doc.getLong("score") ?: 10).toInt(),
                        difficulty = (doc.getLong("difficulty") ?: 1).toInt()
                    )
                    questions.add(q)
                }
                Log.d(TAG, "언어능력 로드 완료: ${questions.size}문제")
                onComplete(questions)
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "언어능력 로드 실패: ${e.message}")
                onComplete(emptyList())
            }
    }

    fun getImageUrl(fileName: String, onResult: (String?) -> Unit) {
        Firebase.storage.reference.child(fileName).downloadUrl
            .addOnSuccessListener { uri -> onResult(uri.toString()) }
            .addOnFailureListener { e ->
                Log.e(TAG, "이미지 URL 실패 [$fileName]: ${e.message}")
                onResult(null)
            }
    }

    fun getAll(): List<LanguageQuizQuestion> = questions.toList()
}
