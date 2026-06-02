package com.example.capstone_design.repository

import android.util.Log
import com.example.capstone_design.model.ProverbContent
import com.example.capstone_design.model.ProverbItem
import com.example.capstone_design.model.ProverbMode
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore

class ProverbRepository private constructor() {

    private val questions = mutableListOf<ProverbItem>()

    companion object {
        private const val TAG = "ProverbRepository"
        private const val COLLECTION = "proverb_data"

        @Volatile
        private var instance: ProverbRepository? = null

        fun getInstance(): ProverbRepository {
            return instance ?: synchronized(this) {
                instance ?: ProverbRepository().also { instance = it }
            }
        }
    }

    fun load(onComplete: (List<ProverbItem>) -> Unit) {
        if (questions.isNotEmpty()) {
            onComplete(questions.toList())
            return
        }

        val doFetch = {
            Firebase.firestore.collection(COLLECTION).get()
                .addOnSuccessListener { result ->
                    questions.clear()
                    for (doc in result) {
                        try {
                            val contentMap = doc.get("content") as? Map<*, *>
                            val content = ProverbContent(
                                term = contentMap?.get("term") as? String ?: "",
                                meaning = contentMap?.get("meaning") as? String ?: ""
                            )

                            @Suppress("UNCHECKED_CAST")
                            val modesRaw = doc.get("modes") as? List<Map<*, *>> ?: emptyList()
                            val modes = modesRaw.map { m ->
                                val answerRaw = m["answer"]
                                val answerText = if (answerRaw is String) answerRaw else ""
                                val answerIndex = if (answerRaw is Long) (answerRaw - 1).toInt() else -1

                                @Suppress("UNCHECKED_CAST")
                                ProverbMode(
                                    type = m["type"] as? String ?: "",
                                    question = m["question"] as? String ?: "",
                                    answerText = answerText,
                                    answerIndex = answerIndex,
                                    options = (m["options"] as? List<String>) ?: emptyList(),
                                    imageOptions = (m["imageOptions"] as? List<String>) ?: emptyList()
                                )
                            }

                            questions.add(ProverbItem(
                                id = doc.getString("id") ?: doc.id,
                                domain = doc.getString("domain") ?: "",
                                content = content,
                                modes = modes,
                                difficulty = (doc.getLong("difficulty") ?: 1).toInt(),
                                rewardExp = (doc.getLong("reward_exp") ?: 10).toInt()
                            ))
                        } catch (e: Exception) {
                            Log.e(TAG, "문서 파싱 실패 [${doc.id}]: ${e.message}")
                        }
                    }
                    Log.d(TAG, "속담 로드 완료: ${questions.size}개")
                    onComplete(questions.toList())
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "속담 로드 실패: ${e.message}")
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

    fun getAll(): List<ProverbItem> = questions.toList()
}
