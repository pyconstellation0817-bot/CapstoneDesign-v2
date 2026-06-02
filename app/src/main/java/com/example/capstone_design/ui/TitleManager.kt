package com.example.capstone_design.ui

import android.content.Context
import com.google.firebase.auth.FirebaseAuth

object TitleManager {

    // 게스트 모드이면 항상 "guest" 고정 — 백그라운드 signInAnonymously 영향 차단
    private fun prefsName(context: Context): String =
        if (LoginActivity.isGuest(context)) "title_prefs_guest"
        else "title_prefs_${FirebaseAuth.getInstance().currentUser?.uid ?: "guest"}"
    private const val KEY_TOTAL_SOLVED  = "total_solved"
    private const val KEY_TOTAL_CORRECT = "total_correct"
    private const val KEY_MAX_STREAK    = "max_streak"
    private const val KEY_UNLOCKED      = "unlocked_titles"
    private const val KEY_EXAM_COUNT      = "exam_count"
    private const val KEY_EXAM_BEST_SCORE = "exam_best_score"

    data class TitleDef(val title: String, val hint: String, val threshold: Int)

    val SOLVED_TITLES = listOf(
        TitleDef("첫걸음 🌻",        "문제 1회 풀기",     1),
        TitleDef("용감한 시작 🌷",   "문제 5회 풀기",     5),
        TitleDef("첫 도전자 🌱",     "문제 10회 풀기",   10),
        TitleDef("성실한 학습자 📚", "문제 50회 풀기",   50),
        TitleDef("퀴즈 마니아 🎯",   "문제 100회 풀기", 100),
        TitleDef("지식 탐험가 🔍",   "문제 300회 풀기", 300),
        TitleDef("퀴즈 고수 🏅",     "문제 500회 풀기", 500)
    )

    val CORRECT_TITLES = listOf(
        TitleDef("첫 정답의 기쁨 🎉", "정답 1개",    1),
        TitleDef("슬기로운 어르신 🌼", "정답 5개",    5),
        TitleDef("첫 정답 ⭐",         "정답 10개",  10),
        TitleDef("실력자 💪",          "정답 50개",  50),
        TitleDef("정답 명인 🎖️",      "정답 100개", 100),
        TitleDef("퀴즈 달인 🏆",       "정답 300개", 300)
    )

    val EXAM_TITLES = listOf(
        TitleDef("시험 도전자 📝",  "속담 종합 시험 첫 도전",    0),
        TitleDef("속담 합격자 ✅",  "종합 시험 20개 이상 정답", 20),
        TitleDef("속담 우등생 🌟",  "종합 시험 25개 이상 정답", 25),
        TitleDef("속담 만점왕 👑",  "종합 시험 30개 모두 정답", 30)
    )

    val STREAK_TITLES = listOf(
        TitleDef("두 번 연속 ✨",  "2개 연속 정답",   2),
        TitleDef("연속 도전자 🔥", "3개 연속 정답",   3),
        TitleDef("연속 정답왕 ⚡", "5개 연속 정답",   5),
        TitleDef("퀴즈 전설 👑",   "10개 연속 정답", 10)
    )

    /** 문제 1개를 풀 때마다 호출. 새로 잠금 해제된 칭호 목록 반환 */
    fun recordAnswer(context: Context, isCorrect: Boolean, currentStreak: Int): List<String> {
        val prefs = context.getSharedPreferences(prefsName(context), Context.MODE_PRIVATE)
        val prevSolved  = prefs.getInt(KEY_TOTAL_SOLVED,  0)
        val prevCorrect = prefs.getInt(KEY_TOTAL_CORRECT, 0)
        val prevStreak  = prefs.getInt(KEY_MAX_STREAK,    0)

        val newSolved  = prevSolved  + 1
        val newCorrect = if (isCorrect) prevCorrect + 1 else prevCorrect
        val newStreak  = maxOf(prevStreak, currentStreak)

        prefs.edit()
            .putInt(KEY_TOTAL_SOLVED,  newSolved)
            .putInt(KEY_TOTAL_CORRECT, newCorrect)
            .putInt(KEY_MAX_STREAK,    newStreak)
            .apply()

        val newTitles = mutableListOf<String>()
        SOLVED_TITLES.forEach  { if (prevSolved  < it.threshold && newSolved  >= it.threshold) newTitles.add(it.title) }
        CORRECT_TITLES.forEach { if (prevCorrect < it.threshold && newCorrect >= it.threshold) newTitles.add(it.title) }
        STREAK_TITLES.forEach  { if (prevStreak  < it.threshold && newStreak  >= it.threshold) newTitles.add(it.title) }

        if (newTitles.isNotEmpty()) {
            val current = prefs.getStringSet(KEY_UNLOCKED, mutableSetOf())?.toMutableSet() ?: mutableSetOf()
            current.addAll(newTitles)
            prefs.edit().putStringSet(KEY_UNLOCKED, current).apply()
        }
        return newTitles
    }

    /** 퀴즈 완료 시 호출. 새로 잠금 해제된 칭호 목록 반환 */
    fun recordQuizResult(context: Context, correct: Int, total: Int, maxStreak: Int): List<String> {
        val prefs = context.getSharedPreferences(prefsName(context), Context.MODE_PRIVATE)

        val prevSolved  = prefs.getInt(KEY_TOTAL_SOLVED,  0)
        val prevCorrect = prefs.getInt(KEY_TOTAL_CORRECT, 0)
        val prevStreak  = prefs.getInt(KEY_MAX_STREAK,    0)

        val newSolved  = prevSolved  + total
        val newCorrect = prevCorrect + correct
        val newStreak  = maxOf(prevStreak, maxStreak)

        prefs.edit()
            .putInt(KEY_TOTAL_SOLVED,  newSolved)
            .putInt(KEY_TOTAL_CORRECT, newCorrect)
            .putInt(KEY_MAX_STREAK,    newStreak)
            .apply()

        val newTitles = mutableListOf<String>()
        SOLVED_TITLES.forEach  { if (prevSolved  < it.threshold && newSolved  >= it.threshold) newTitles.add(it.title) }
        CORRECT_TITLES.forEach { if (prevCorrect < it.threshold && newCorrect >= it.threshold) newTitles.add(it.title) }
        STREAK_TITLES.forEach  { if (prevStreak  < it.threshold && newStreak  >= it.threshold) newTitles.add(it.title) }

        if (newTitles.isNotEmpty()) {
            val current = prefs.getStringSet(KEY_UNLOCKED, mutableSetOf())?.toMutableSet() ?: mutableSetOf()
            current.addAll(newTitles)
            prefs.edit().putStringSet(KEY_UNLOCKED, current).apply()
        }

        return newTitles
    }

    /** 속담 종합 시험 완료 시 호출. 새로 잠금 해제된 칭호 목록 반환 */
    fun recordExamResult(context: Context, correct: Int): List<String> {
        val prefs         = context.getSharedPreferences(prefsName(context), Context.MODE_PRIVATE)
        val prevCount     = prefs.getInt(KEY_EXAM_COUNT, 0)
        val prevBestScore = prefs.getInt(KEY_EXAM_BEST_SCORE, 0)
        val newCount      = prevCount + 1
        val newBestScore  = maxOf(prevBestScore, correct)

        prefs.edit()
            .putInt(KEY_EXAM_COUNT,      newCount)
            .putInt(KEY_EXAM_BEST_SCORE, newBestScore)
            .apply()

        val unlocked  = prefs.getStringSet(KEY_UNLOCKED, mutableSetOf())?.toMutableSet() ?: mutableSetOf()
        val newTitles = mutableListOf<String>()

        if (prevCount == 0) newTitles.add("시험 도전자 📝")
        listOf(20 to "속담 합격자 ✅", 25 to "속담 우등생 🌟", 30 to "속담 만점왕 👑").forEach { (threshold, title) ->
            if (prevBestScore < threshold && newBestScore >= threshold) newTitles.add(title)
        }

        val fresh = newTitles.filter { it !in unlocked }
        if (fresh.isNotEmpty()) {
            unlocked.addAll(fresh)
            prefs.edit().putStringSet(KEY_UNLOCKED, unlocked).apply()
        }
        return fresh
    }

    fun getUnlockedTitles(context: Context): List<String> =
        context.getSharedPreferences(prefsName(context), Context.MODE_PRIVATE)
            .getStringSet(KEY_UNLOCKED, emptySet())?.toList() ?: emptyList()

    fun getTotalSolved(context: Context): Int =
        context.getSharedPreferences(prefsName(context), Context.MODE_PRIVATE).getInt(KEY_TOTAL_SOLVED, 0)

    fun getTotalCorrect(context: Context): Int =
        context.getSharedPreferences(prefsName(context), Context.MODE_PRIVATE).getInt(KEY_TOTAL_CORRECT, 0)

    fun getMaxStreak(context: Context): Int =
        context.getSharedPreferences(prefsName(context), Context.MODE_PRIVATE).getInt(KEY_MAX_STREAK, 0)

    /** 다음 잠금 해제될 칭호와 남은 수 (없으면 null) */
    fun getNextTitle(context: Context): Pair<TitleDef, Int>? {
        val solved  = getTotalSolved(context)
        val correct = getTotalCorrect(context)
        val streak  = getMaxStreak(context)
        val unlocked = getUnlockedTitles(context)

        val candidates = mutableListOf<Pair<TitleDef, Int>>()
        SOLVED_TITLES.firstOrNull  { it.title !in unlocked }?.let { candidates.add(it to (it.threshold - solved).coerceAtLeast(0)) }
        CORRECT_TITLES.firstOrNull { it.title !in unlocked }?.let { candidates.add(it to (it.threshold - correct).coerceAtLeast(0)) }
        STREAK_TITLES.firstOrNull  { it.title !in unlocked }?.let { candidates.add(it to (it.threshold - streak).coerceAtLeast(0)) }

        return candidates.minByOrNull { it.second }
    }
}
