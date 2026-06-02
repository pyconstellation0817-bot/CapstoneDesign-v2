package com.example.capstone_design.repository

import android.util.Log
import com.example.capstone_design.model.FocusGame
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore

object FocusGameRepository {
    private const val TAG = "FocusGameRepo"
    private const val COLLECTION = "quizzes"
    private val cache = mutableListOf<FocusGame>()
    private var loaded = false

    fun load(onComplete: () -> Unit) {
        if (loaded && cache.isNotEmpty()) { onComplete(); return }

        val doFetch = {
            Firebase.firestore.collection(COLLECTION)
                .whereEqualTo("type", "number")
                .get()
                .addOnSuccessListener { result ->
                    cache.clear()
                    result.forEachIndexed { idx, doc ->
                        val base = when (val raw = doc.get("options")) {
                            is String -> raw.trim()
                            is Long   -> String.format("%02d", raw.toInt())
                            is List<*> -> (raw.firstOrNull() as? String)?.trim() ?: ""
                            else      -> ""
                        }
                        val target = doc.getString("answer") ?: ""
                        if (target.isEmpty()) return@forEachIndexed
                        cache.add(
                            FocusGame(
                                id         = idx,
                                base       = base,
                                target     = target,
                                gridSize   = (doc.getLong("gridsize") ?: 4).toInt(),
                                difficulty = (doc.getLong("difficulty") ?: 1).toInt(),
                                score      = (doc.getLong("reward_exp") ?: 10).toInt()
                            )
                        )
                    }
                    Log.d(TAG, "로드 완료: ${cache.size}문제")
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
                .addOnFailureListener {
                    Log.w(TAG, "익명 로그인 실패, 인증 없이 시도")
                    doFetch()
                }
        } else {
            doFetch()
        }
    }

    fun getAll(): List<FocusGame> = cache.toList()
}
