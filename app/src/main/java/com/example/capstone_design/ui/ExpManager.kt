package com.example.capstone_design.ui

import android.content.Context
import com.google.firebase.auth.FirebaseAuth

object ExpManager {

    // 게스트 모드이면 항상 "guest" 고정 — 백그라운드 signInAnonymously 영향 차단
    fun prefsName(context: Context): String =
        if (LoginActivity.isGuest(context)) "exp_prefs_guest"
        else "exp_prefs_${FirebaseAuth.getInstance().currentUser?.uid ?: "guest"}"
    private const val KEY_TOTAL_EXP = "total_exp"
    private const val KEY_ACTIVE_TITLE = "active_title"
    private const val KEY_TOTAL_SOLVED = "total_solved"
    private const val SOLVED_MILESTONE = 5

    // 특별 마일스톤 카드가 있는 레벨 (LEVEL_UP_CARDS에서 커버)
    private val MILESTONE_LEVELS = setOf(10, 20, 40, 60, 80, 100)

    data class PraiseCard(
        val title: String,
        val message: String,
        val emoji: String,
        val expTitle: String? = null
    )

    data class LevelInfo(
        val level: Int,
        val label: String,
        val icon: String,
        val treeStage: Int,
        val currentLevelExp: Int,
        val nextLevelExp: Int
    )

    // LEVEL_THRESHOLDS[i] = 레벨 (i+1)이 되기 위해 필요한 누적 XP
    // index 0 = Lv.1 = 0 XP, index 1 = Lv.2 = 50 XP ...
    val LEVEL_THRESHOLDS: IntArray = run {
        val arr = IntArray(100)
        arr[0] = 0
        for (i in 1 until 100) {
            val lv = i + 1
            val needed = when {
                lv <= 10 -> 50
                lv <= 20 -> 100
                lv <= 40 -> 200
                lv <= 70 -> 350
                lv <= 90 -> 500
                else     -> 700
            }
            arr[i] = arr[i - 1] + needed
        }
        arr
    }

    // 레벨업 마일스톤 카드 (레벨 10 / 20 / 40 / 60 / 80 / 100 도달 시)
    private val LEVEL_UP_CARDS: Map<Int, PraiseCard> by lazy {
        mapOf(
            LEVEL_THRESHOLDS[9]  to PraiseCard("Lv.10 달성!", "첫 번째 목표를 이뤘어요!\n계속 나아가봐요!", "🌰"),
            LEVEL_THRESHOLDS[19] to PraiseCard("Lv.20 달성!", "새싹처럼 쑥쑥 자라고 있어요!\n학습 새싹이 됐어요!", "🌱", "학습 새싹 🌱"),
            LEVEL_THRESHOLDS[39] to PraiseCard("Lv.40 달성!", "꾸준히 학습하셨군요!\n진정한 학습자예요!", "🌿", "꾸준한 학습자 🌿"),
            LEVEL_THRESHOLDS[59] to PraiseCard("Lv.60 달성!", "든든한 나무처럼 성장했어요!\n실력이 탄탄해졌어요!", "🌳", "든든한 나무 🌳"),
            LEVEL_THRESHOLDS[79] to PraiseCard("Lv.80 달성!", "달인의 경지에 가까워졌어요!\n거의 다 왔어요!", "🏅", "달인을 향해 🏅"),
            LEVEL_THRESHOLDS[99] to PraiseCard("Lv.100 달성!", "한국어의 전설이 됐어요!\n당신은 진정한 달인이에요!", "👑", "한국어 달인 🏆")
        )
    }

    // 칭호: XP 누적 기준
    val EXP_TITLES: Map<Int, String> by lazy {
        mapOf(
            LEVEL_THRESHOLDS[4]  to "새싹 어르신 🌻",
            LEVEL_THRESHOLDS[9]  to "씩씩한 어르신 🌷",
            LEVEL_THRESHOLDS[19] to "학습 새싹 🌱",
            LEVEL_THRESHOLDS[39] to "꾸준한 학습자 🌿",
            LEVEL_THRESHOLDS[59] to "든든한 나무 🌳",
            LEVEL_THRESHOLDS[79] to "달인을 향해 🏅",
            LEVEL_THRESHOLDS[99] to "한국어 달인 🏆"
        )
    }

    private val RANDOM_PRAISE_POOL = listOf(
        PraiseCard("잘 하고 있어요!", "꾸준히 하다 보면\n어느새 실력이 쑥쑥 늘어요!", "⭐"),
        PraiseCard("훌륭해요!", "오늘도 열심히 공부하셨네요.\n이 속도로 계속 해봐요!", "🎯"),
        PraiseCard("멋져요!", "한 발짝씩 나아가고 있어요.\n포기하지 마세요!", "💪"),
        PraiseCard("대단해요!", "오늘도 도전하셨군요!\n꾸준함이 실력이 된답니다.", "🌟"),
        PraiseCard("계속 해봐요!", "조금씩 쌓인 실력이\n어느새 큰 나무가 돼요!", "🌱"),
        PraiseCard("좋아요!", "퀴즈를 풀면 풀수록\n한국어가 더 익숙해져요!", "😊"),
        PraiseCard("파이팅!", "오늘의 노력이\n내일의 실력이 됩니다!", "🔥"),
        PraiseCard("경험치 획득!", "경험치가 차곡차곡 쌓이고 있어요!\n계속 도전해보세요!", "🎉"),
        PraiseCard("성장 중!", "매일 조금씩 성장하는\n당신이 멋져요!", "🌿"),
        PraiseCard("도전 완료!", "어렵더라도 포기하지 않으면\n반드시 실력이 늘어요!", "🏅")
    )

    private fun makeLevelUpCard(level: Int): PraiseCard {
        val (emoji, msg) = when {
            level <= 10  -> "🌰" to "한 걸음씩 나아가고 있어요!\n씨앗이 자라고 있답니다."
            level <= 20  -> "🌱" to "새싹처럼 쑥쑥 자라고 있어요!\n꾸준히 해봐요!"
            level <= 40  -> "🌿" to "착실하게 성장하고 있어요!\n진짜 실력이 느껴지네요!"
            level <= 60  -> "🌳" to "나무처럼 든든하게 자랐어요!\n대단해요!"
            level <= 80  -> "🌸" to "꽃처럼 활짝 피어나고 있어요!\n거의 다 왔어요!"
            else         -> "🏅" to "달인의 경지에 가까워지고 있어요!\n계속 해봐요!"
        }
        return PraiseCard("Lv.$level 달성!", msg, emoji)
    }

    fun getLevelForExp(exp: Int): Int {
        var level = 1
        for (i in 1 until 100) {
            if (exp >= LEVEL_THRESHOLDS[i]) level = i + 1 else break
        }
        return level
    }

    fun getLevelInfo(context: Context): LevelInfo {
        val exp  = getTotalExp(context)
        val level = getLevelForExp(exp)
        val idx  = level - 1
        val currentExp = LEVEL_THRESHOLDS[idx]
        val nextExp    = if (level < 100) LEVEL_THRESHOLDS[idx + 1] else Int.MAX_VALUE

        val (label, icon, treeStage) = when {
            level <= 10 -> Triple("씨앗",    "🌰", 1)
            level <= 20 -> Triple("새싹",    "🌱", 1)
            level <= 30 -> Triple("묘목",    "🌿", 2)
            level <= 40 -> Triple("어린나무", "🌿", 2)
            level <= 50 -> Triple("나무",    "🌳", 3)
            level <= 60 -> Triple("큰나무",  "🌳", 3)
            level <= 70 -> Triple("꽃나무",  "🌸", 4)
            level <= 80 -> Triple("만개한꽃", "🌸", 4)
            level <= 90 -> Triple("달인",    "🏅", 4)
            level < 100 -> Triple("고수",    "🏆", 4)
            else        -> Triple("전설",    "👑", 4)
        }

        return LevelInfo(
            level          = level,
            label          = label,
            icon           = icon,
            treeStage      = treeStage,
            currentLevelExp = currentExp,
            nextLevelExp   = nextExp
        )
    }

    fun getLevelProgress(context: Context): Float {
        val exp   = getTotalExp(context)
        val level = getLevelForExp(exp)
        if (level >= 100) return 1f
        val idx  = level - 1
        val from = LEVEL_THRESHOLDS[idx]
        val to   = LEVEL_THRESHOLDS[idx + 1]
        return ((exp - from).toFloat() / (to - from)).coerceIn(0f, 1f)
    }

    fun getExpToNext(context: Context): Int {
        val exp   = getTotalExp(context)
        val level = getLevelForExp(exp)
        if (level >= 100) return 0
        return LEVEL_THRESHOLDS[level] - exp
    }

    // 🌟 정답을 맞혀서 경험치가 올라갈 때 작동하는 함수
    fun addExp(context: Context, amount: Int): List<PraiseCard> {
        val prefs   = context.getSharedPreferences(prefsName(context), Context.MODE_PRIVATE)
        val prevExp = prefs.getInt(KEY_TOTAL_EXP, 0)
        val newExp  = prevExp + amount
        prefs.edit().putInt(KEY_TOTAL_EXP, newExp).apply()

        // 🌟 [추가됨] 퀴즈를 맞혀서 경험치가 오른 즉시, 파이어베이스로 실시간 보고!
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid != null && !LoginActivity.isGuest(context)) {
            UserSyncManager.uploadToCloud(uid, context)
        }

        val result = mutableListOf<PraiseCard>()
        val prevLevel = getLevelForExp(prevExp)
        val newLevel  = getLevelForExp(newExp)

        // 레벨업 마일스톤 → 항상 표시
        LEVEL_UP_CARDS.forEach { (threshold, card) ->
            if (prevExp < threshold && newExp >= threshold) result.add(card)
        }

        // 모든 레벨업 (마일스톤 제외) → 일반 레벨업 카드
        for (lv in (prevLevel + 1)..newLevel) {
            if (lv !in MILESTONE_LEVELS) {
                result.add(makeLevelUpCard(lv))
            }
        }

        // 100 XP 간격마다 50% 확률 랜덤 칭찬 (레벨업 구간 제외)
        val prevBucket = prevExp / 100
        val newBucket  = newExp / 100
        repeat(newBucket - prevBucket) { i ->
            val crossedAt = (prevBucket + i + 1) * 100
            if (!LEVEL_UP_CARDS.containsKey(crossedAt) && Math.random() < 0.5) {
                result.add(RANDOM_PRAISE_POOL.random())
            }
        }

        // 문제 풀이 수 마일스톤 카드도 함께 반환 (퀴즈 중간에 표시되도록)
        result.addAll(addSolvedCount(context, 1))

        return result
    }

    fun addSolvedCount(context: Context, count: Int): List<PraiseCard> {
        val prefs      = context.getSharedPreferences(prefsName(context), Context.MODE_PRIVATE)
        val prevSolved = prefs.getInt(KEY_TOTAL_SOLVED, 0)
        val newSolved  = prevSolved + count
        prefs.edit().putInt(KEY_TOTAL_SOLVED, newSolved).apply()

        val result = mutableListOf<PraiseCard>()
        val prevMilestone = prevSolved / SOLVED_MILESTONE
        val newMilestone  = newSolved / SOLVED_MILESTONE
        repeat(newMilestone - prevMilestone) {
            if (Math.random() < 0.6) result.add(RANDOM_PRAISE_POOL.random())
        }
        return result
    }

    fun getTotalExp(context: Context): Int =
        context.getSharedPreferences(prefsName(context), Context.MODE_PRIVATE).getInt(KEY_TOTAL_EXP, 0)

    fun getLevel(context: Context): Int = getLevelForExp(getTotalExp(context))

    fun getExpTitles(context: Context): List<String> {
        val exp = getTotalExp(context)
        return EXP_TITLES.filter { (threshold, _) -> exp >= threshold }.values.toList()
    }

    fun setActiveTitle(context: Context, title: String) {
        val editor = context.getSharedPreferences(prefsName(context), Context.MODE_PRIVATE).edit()
        if (title.isEmpty()) editor.remove(KEY_ACTIVE_TITLE)
        else editor.putString(KEY_ACTIVE_TITLE, title)
        editor.apply()
    }

    fun getActiveTitle(context: Context): String? {
        val v = context.getSharedPreferences(prefsName(context), Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_TITLE, null)
        return if (v.isNullOrEmpty()) null else v
    }

    fun getAllUnlockedTitles(context: Context): List<String> {
        val result = mutableListOf<String>()
        result.addAll(getExpTitles(context))
        AchievementManager.getAllTitles(context).forEach { (_, title) -> result.add(title) }
        result.addAll(TitleManager.getUnlockedTitles(context))
        return result.distinct()
    }
}