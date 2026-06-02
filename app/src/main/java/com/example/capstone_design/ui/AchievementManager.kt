package com.example.capstone_design.ui

import android.content.Context

object AchievementManager {

    private const val PREFS = "achievements"

    private data class DomainConfig(val titles: List<String>, val thresholds: List<Int>)

    private val CONFIG = mapOf(
        "언어 능력"          to DomainConfig(listOf("언어 새싹 🌱", "언어 탐험가 🔍", "언어 달인 🏆"), listOf(10, 30, 50)),
        "지남력"             to DomainConfig(listOf("지남력 새싹 🌱", "지남력 탐험가 🔍", "지남력 달인 🏆"), listOf(10, 30, 50)),
        "기억력"             to DomainConfig(listOf("기억 새싹 🌱", "기억 탐험가 🔍", "기억 달인 🏆"), listOf(10, 30, 50)),
        "주의력 및 계산"      to DomainConfig(listOf("계산 새싹 🌱", "계산 탐험가 🔍", "계산 달인 🏆"), listOf(10, 30, 50)),
        "시공간 및 구성 능력"  to DomainConfig(listOf("공간 새싹 🌱", "공간 탐험가 🔍", "공간 달인 🏆"), listOf(10, 30, 50)),
        "전체"               to DomainConfig(listOf("탐구 새싹 🌱", "탐구 탐험가 🔍", "탐구 달인 🏆"), listOf(15, 40, 70))
    )

    /** 퀴즈 완료 시 호출. 새로 획득한 칭호가 있으면 반환, 없으면 null */
    fun checkAndGrant(context: Context, domain: String, newCorrect: Int): String? {
        val config = CONFIG[domain] ?: return null
        val prefs  = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        val total     = prefs.getInt("${domain}_correct", 0) + newCorrect
        val prevLevel = prefs.getInt("${domain}_level", 0)

        var newLevel = prevLevel
        config.thresholds.forEachIndexed { i, threshold ->
            if (total >= threshold) newLevel = i + 1
        }

        prefs.edit().putInt("${domain}_correct", total).apply()

        return if (newLevel > prevLevel) {
            prefs.edit().putInt("${domain}_level", newLevel).apply()
            config.titles[newLevel - 1]
        } else null
    }

    /** 현재 보유 칭호: (도메인 이름, 칭호) 목록 */
    fun getAllTitles(context: Context): List<Pair<String, String>> {
        return CONFIG.mapNotNull { (domain, config) ->
            val level = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt("${domain}_level", 0)
            if (level > 0) domain to config.titles[level - 1] else null
        }
    }

    /** 해당 도메인의 다음 칭호까지 남은 정답 수. 최고 칭호면 null */
    fun getNextGoal(context: Context, domain: String): Pair<String, Int>? {
        val config = CONFIG[domain] ?: return null
        val prefs  = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val total  = prefs.getInt("${domain}_correct", 0)
        val level  = prefs.getInt("${domain}_level", 0)
        if (level >= config.thresholds.size) return null
        val remaining = config.thresholds[level] - total
        return config.titles[level] to remaining
    }
}
