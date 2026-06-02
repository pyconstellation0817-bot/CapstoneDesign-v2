package com.example.capstone_design.ui

import android.content.Context

object ScoreManager {

    private const val PREFS = "cognitive_scores"

    val DOMAINS = listOf(
        "언어 능력", "지남력", "기억력", "주의력 및 계산", "시공간 및 구성 능력"
    )

    // ── 인지진단 점수 (덮어쓰기, 초기 진단 전용) ─────────────────────
    fun saveScore(context: Context, domain: String, correct: Int, total: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt("${domain}_correct", correct)
            .putInt("${domain}_total", total)
            .apply()
    }

    fun getScore(context: Context, domain: String): Pair<Int, Int> {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Pair(p.getInt("${domain}_correct", 0), p.getInt("${domain}_total", 0))
    }

    // ── 일반 퀴즈 점수 (누적, 홈 카테고리 6개 전용) ──────────────────
    /**
     * 카테고리 퀴즈 완료 시 호출. 기존 점수에 더해서 누적 저장.
     * 퀴즈 액티비티 showResult() 마지막에 아래 한 줄 추가하면 됨:
     *   ScoreManager.addQuizScore(this, domain, correctCount, questions.size)
     */
    fun addQuizScore(context: Context, domain: String, correct: Int, total: Int) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val prevCorrect = p.getInt("quiz_${domain}_correct", 0)
        val prevTotal   = p.getInt("quiz_${domain}_total",   0)
        p.edit()
            .putInt("quiz_${domain}_correct", prevCorrect + correct)
            .putInt("quiz_${domain}_total",   prevTotal   + total)
            .apply()
    }

    fun getQuizScore(context: Context, domain: String): Pair<Int, Int> {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Pair(
            p.getInt("quiz_${domain}_correct", 0),
            p.getInt("quiz_${domain}_total",   0)
        )
    }

    fun hasCompletedAll(context: Context): Boolean {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return DOMAINS.all { p.getInt("${it}_total", 0) > 0 }
    }

    fun isPreTestDone(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("pre_test_done", false)

    fun markPreTestDone(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("pre_test_done", true).apply()
    }

    fun getWeakDomains(context: Context, threshold: Float = 0.6f): List<String> {
        return DOMAINS.filter { domain ->
            val (correct, total) = getScore(context, domain)
            total > 0 && correct.toFloat() / total < threshold
        }
    }

    /** 일반 퀴즈 점수만 초기화 (인지진단 점수·완료 여부는 유지) */
    fun resetQuizScores(context: Context) {
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        DOMAINS.forEach { domain ->
            editor.remove("quiz_${domain}_correct")
            editor.remove("quiz_${domain}_total")
        }
        editor.apply()
    }

    fun resetAll(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    // ── 초기 진단 스크리닝 결과 (depression + cognitive 설문 기반) ──────

    fun saveScreeningResult(
        context: Context,
        cogScore: Int, cogMax: Int,
        depScore: Int, depMax: Int
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt("screening_cog_score", cogScore)
            .putInt("screening_cog_max",   cogMax.coerceAtLeast(1))
            .putInt("screening_dep_score", depScore)
            .putInt("screening_dep_max",   depMax.coerceAtLeast(1))
            .apply()
    }

    fun getCognitiveRatio(context: Context): Float {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val s = p.getInt("screening_cog_score", 0)
        val m = p.getInt("screening_cog_max",   1)
        return s.toFloat() / m
    }

    fun getDepressionRatio(context: Context): Float {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val s = p.getInt("screening_dep_score", 0)
        val m = p.getInt("screening_dep_max",   1)
        return s.toFloat() / m
    }

    /**
     * 홈 화면 배지와 결과 화면 추천 카드에 표시할 카테고리 키 반환.
     * 키: "proverb", "idiom", "jipjung", "picture", "write"
     */
    fun getRecommendedCategories(context: Context): Set<String> {
        val cog = getCognitiveRatio(context)
        val dep = getDepressionRatio(context)
        val result = mutableSetOf<String>()

        if (cog > 0.25f) result.addAll(listOf("proverb", "idiom", "jipjung"))
        if (cog > 0.50f) result.add("write")
        if (dep > 0.25f) result.addAll(listOf("picture", "ox"))

        // 모든 점수가 낮아도 기본 추천 1개
        if (result.isEmpty()) result.add("write")

        return result
    }
}
