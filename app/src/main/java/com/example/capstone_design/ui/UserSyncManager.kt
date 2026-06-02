package com.example.capstone_design.ui

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore

/**
 * 로컬 SharedPreferences ↔ Firestore users/{uid}/progress 동기화.
 *
 * - uploadToCloud       : 현재 UID 로컬 → 클라우드
 * - downloadFromCloud   : 클라우드 → 현재 UID 로컬
 * - mergeUploadToCloud  : 게스트 로컬 + 클라우드를 max 병합 → 현재 UID 로컬 + 클라우드 저장 후 게스트 데이터 삭제
 */
object UserSyncManager {
    private const val TAG = "UserSyncManager"

    // ── prefs 이름 (ExpManager · TitleManager와 동일한 규칙) ─────────
    private fun expPrefsName(uid: String)   = "exp_prefs_$uid"
    private fun titlePrefsName(uid: String) = "title_prefs_$uid"

    // 게스트용 prefs 이름 (isGuest 기반 — signInAnonymously UID 무시)
    private fun guestExpPrefsName()   = "exp_prefs_guest"
    private fun guestTitlePrefsName() = "title_prefs_guest"

    // ── 로컬 → 클라우드 ─────────────────────────────────────────────
    fun uploadToCloud(uid: String, context: Context, onDone: (() -> Unit)? = null) {
        val data = buildProgressMap(context, uid)
        Firebase.firestore.collection("users").document(uid)
            .set(mapOf("progress" to data), SetOptions.merge())
            .addOnSuccessListener { onDone?.invoke() }
            .addOnFailureListener { e ->
                Log.e(TAG, "upload 실패: ${e.message}")
                onDone?.invoke()
            }
    }

    // ── 클라우드 → 로컬 ─────────────────────────────────────────────
    fun downloadFromCloud(uid: String, context: Context, onDone: (() -> Unit)? = null) {
        Firebase.firestore.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                @Suppress("UNCHECKED_CAST")
                val progress = doc.get("progress") as? Map<String, Any>
                if (progress != null) applyToLocal(progress, context, uid)
                onDone?.invoke()
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "download 실패: ${e.message}")
                onDone?.invoke()
            }
    }

    // ── 게스트 → 계정 병합 업로드 ────────────────────────────────────
    fun mergeUploadToCloud(uid: String, context: Context, onDone: (() -> Unit)? = null) {
        // 게스트("guest") prefs에서 로컬 데이터 읽기
        val guestData = buildProgressMap(context, "guest")

        Firebase.firestore.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                @Suppress("UNCHECKED_CAST")
                val cloud  = doc.get("progress") as? Map<String, Any> ?: emptyMap()
                val merged = mergeProgress(guestData, cloud)

                Firebase.firestore.collection("users").document(uid)
                    .set(mapOf("progress" to merged), SetOptions.merge())
                    .addOnSuccessListener {
                        // 병합 결과를 계정 UID prefs에 저장
                        applyToLocal(merged, context, uid)
                        // 게스트 데이터 삭제
                        clearGuestData(context)
                        onDone?.invoke()
                    }
                    .addOnFailureListener { e ->
                        Log.e(TAG, "merge 업로드 실패: ${e.message}")
                        onDone?.invoke()
                    }
            }
            .addOnFailureListener {
                // 클라우드 조회 실패 → 게스트 데이터를 그대로 업로드
                val data = buildProgressMap(context, "guest")
                Firebase.firestore.collection("users").document(uid)
                    .set(mapOf("progress" to data), SetOptions.merge())
                    .addOnSuccessListener {
                        applyToLocal(data, context, uid)
                        clearGuestData(context)
                        onDone?.invoke()
                    }
                    .addOnFailureListener { e ->
                        Log.e(TAG, "fallback 업로드 실패: ${e.message}")
                        onDone?.invoke()
                    }
            }
    }

    // ── 게스트 prefs 초기화 ─────────────────────────────────────────
    private fun clearGuestData(context: Context) {
        context.getSharedPreferences(guestExpPrefsName(),   Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences(guestTitlePrefsName(), Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences("streak_prefs",        Context.MODE_PRIVATE).edit().clear().apply()
    }

    // ── uid에 해당하는 로컬 데이터를 Map으로 수집 ──────────────────
    private fun buildProgressMap(context: Context, uid: String): Map<String, Any> {
        val isGuest = uid == "guest"
        val expPrefs    = context.getSharedPreferences(
            if (isGuest) guestExpPrefsName() else expPrefsName(uid), Context.MODE_PRIVATE)
        val titlePrefs  = context.getSharedPreferences(
            if (isGuest) guestTitlePrefsName() else titlePrefsName(uid), Context.MODE_PRIVATE)
        val streakPrefs = context.getSharedPreferences("streak_prefs",     Context.MODE_PRIVATE)
        val cogPrefs    = context.getSharedPreferences("cognitive_scores",  Context.MODE_PRIVATE)

        val quizDomains: Map<String, Map<String, Int>> = ScoreManager.DOMAINS.associate { domain ->
            val (correct, total) = ScoreManager.getQuizScore(context, domain)
            domain to mapOf("correct" to correct, "total" to total)
        }

        val nickname = context.getSharedPreferences("user_prefs", Context.MODE_PRIVATE)
            .getString("nickname", "") ?: ""

        return mapOf(
            "nickname"          to nickname,
            "totalExp"          to expPrefs.getInt("total_exp",      0),
            "activeTitle"       to (expPrefs.getString("active_title", "") ?: ""),
            "expTotalSolved"    to expPrefs.getInt("total_solved",    0),
            "streakDays"        to streakPrefs.getInt("streak_days",  0),
            "streakLastDate"    to (streakPrefs.getString("last_date", "") ?: ""),
            "preTestDone"       to cogPrefs.getBoolean("pre_test_done", false),
            "screeningCogScore" to cogPrefs.getInt("screening_cog_score", 0),
            "screeningCogMax"   to cogPrefs.getInt("screening_cog_max",   1),
            "screeningDepScore" to cogPrefs.getInt("screening_dep_score", 0),
            "screeningDepMax"   to cogPrefs.getInt("screening_dep_max",   1),
            "titleTotalSolved"  to titlePrefs.getInt("total_solved",  0),
            "titleTotalCorrect" to titlePrefs.getInt("total_correct", 0),
            "titleMaxStreak"    to titlePrefs.getInt("max_streak",    0),
            "titleUnlocked"     to (titlePrefs.getStringSet("unlocked_titles", emptySet())?.toList() ?: emptyList<String>()),
            "quizDomains"       to quizDomains
        )
    }

    // ── 두 progress Map을 병합 (각 수치의 max값 채택) ────────────────
    private fun mergeProgress(
        local: Map<String, Any>,
        cloud: Map<String, Any>
    ): Map<String, Any> {
        fun int(map: Map<String, Any>, key: String) = (map[key] as? Number)?.toInt() ?: 0
        fun bool(map: Map<String, Any>, key: String) = map[key] as? Boolean ?: false
        fun strings(map: Map<String, Any>, key: String) =
            (map[key] as? List<*>)?.filterIsInstance<String>() ?: emptyList()

        val lStreak = int(local, "streakDays"); val cStreak = int(cloud, "streakDays")
        val (mergedStreak, mergedLastDate) =
            if (lStreak >= cStreak) lStreak to (local["streakLastDate"] as? String ?: "")
            else                    cStreak to (cloud["streakLastDate"] as? String ?: "")

        val localDone = bool(local, "preTestDone"); val cloudDone = bool(cloud, "preTestDone")
        val cogScore = if (cloudDone && !localDone) int(cloud, "screeningCogScore") else int(local, "screeningCogScore")
        val cogMax   = if (cloudDone && !localDone) int(cloud, "screeningCogMax")   else int(local, "screeningCogMax").coerceAtLeast(1)
        val depScore = if (cloudDone && !localDone) int(cloud, "screeningDepScore") else int(local, "screeningDepScore")
        val depMax   = if (cloudDone && !localDone) int(cloud, "screeningDepMax")   else int(local, "screeningDepMax").coerceAtLeast(1)

        @Suppress("UNCHECKED_CAST")
        val lDomains = local["quizDomains"]  as? Map<String, Any> ?: emptyMap()
        @Suppress("UNCHECKED_CAST")
        val cDomains = cloud["quizDomains"]  as? Map<String, Any> ?: emptyMap()
        val mergedDomains = ScoreManager.DOMAINS.associate { domain ->
            @Suppress("UNCHECKED_CAST")
            val l = (lDomains[domain] as? Map<String, Any>) ?: emptyMap()
            @Suppress("UNCHECKED_CAST")
            val c = (cDomains[domain] as? Map<String, Any>) ?: emptyMap()
            domain to mapOf(
                "correct" to maxOf(int(l, "correct"), int(c, "correct")),
                "total"   to maxOf(int(l, "total"),   int(c, "total"))
            )
        }

        return mapOf(
            "nickname"          to ((local["nickname"] as? String).takeIf { !it.isNullOrEmpty() }
                                    ?: (cloud["nickname"] as? String) ?: ""),
            "totalExp"          to maxOf(int(local, "totalExp"),          int(cloud, "totalExp")),
            "activeTitle"       to (local["activeTitle"] as? String       ?: cloud["activeTitle"] as? String ?: ""),
            "expTotalSolved"    to maxOf(int(local, "expTotalSolved"),     int(cloud, "expTotalSolved")),
            "streakDays"        to mergedStreak,
            "streakLastDate"    to mergedLastDate,
            "preTestDone"       to (localDone || cloudDone),
            "screeningCogScore" to cogScore,
            "screeningCogMax"   to cogMax,
            "screeningDepScore" to depScore,
            "screeningDepMax"   to depMax,
            "titleTotalSolved"  to maxOf(int(local, "titleTotalSolved"),  int(cloud, "titleTotalSolved")),
            "titleTotalCorrect" to maxOf(int(local, "titleTotalCorrect"), int(cloud, "titleTotalCorrect")),
            "titleMaxStreak"    to maxOf(int(local, "titleMaxStreak"),    int(cloud, "titleMaxStreak")),
            "titleUnlocked"     to (strings(local, "titleUnlocked") + strings(cloud, "titleUnlocked")).distinct(),
            "quizDomains"       to mergedDomains
        )
    }

    // ── 클라우드 데이터를 uid prefs에 반영 ──────────────────────────
    @Suppress("UNCHECKED_CAST")
    private fun applyToLocal(progress: Map<String, Any>, context: Context, uid: String) {
        fun int(key: String)  = (progress[key] as? Number)?.toInt() ?: 0
        fun str(key: String)  = progress[key] as? String ?: ""
        fun bool(key: String) = progress[key] as? Boolean ?: false

        val nickname = str("nickname")
        if (nickname.isNotEmpty()) {
            context.getSharedPreferences("user_prefs", Context.MODE_PRIVATE).edit()
                .putString("nickname", nickname).apply()
        }

        val isGuest = uid == "guest"
        context.getSharedPreferences(
            if (isGuest) guestExpPrefsName() else expPrefsName(uid), Context.MODE_PRIVATE).edit().apply {
            putInt("total_exp",    int("totalExp"))
            putInt("total_solved", int("expTotalSolved"))
            val title = str("activeTitle")
            if (title.isEmpty()) remove("active_title") else putString("active_title", title)
        }.apply()

        context.getSharedPreferences("streak_prefs", Context.MODE_PRIVATE).edit().apply {
            putInt("streak_days", int("streakDays"))
            putString("last_date", str("streakLastDate"))
        }.apply()

        context.getSharedPreferences("cognitive_scores", Context.MODE_PRIVATE).edit().apply {
            putBoolean("pre_test_done",       bool("preTestDone"))
            putInt("screening_cog_score", int("screeningCogScore"))
            putInt("screening_cog_max",   int("screeningCogMax").coerceAtLeast(1))
            putInt("screening_dep_score", int("screeningDepScore"))
            putInt("screening_dep_max",   int("screeningDepMax").coerceAtLeast(1))

            val quizDomains = progress["quizDomains"] as? Map<String, Any> ?: emptyMap()
            ScoreManager.DOMAINS.forEach { domain ->
                val d = quizDomains[domain] as? Map<String, Any> ?: emptyMap()
                putInt("quiz_${domain}_correct", (d["correct"] as? Number)?.toInt() ?: 0)
                putInt("quiz_${domain}_total",   (d["total"]   as? Number)?.toInt() ?: 0)
            }
        }.apply()

        val unlocked = (progress["titleUnlocked"] as? List<*>)
            ?.filterIsInstance<String>()?.toSet() ?: emptySet()
        context.getSharedPreferences(
            if (isGuest) guestTitlePrefsName() else titlePrefsName(uid), Context.MODE_PRIVATE).edit().apply {
            putInt("total_solved",  int("titleTotalSolved"))
            putInt("total_correct", int("titleTotalCorrect"))
            putInt("max_streak",    int("titleMaxStreak"))
            putStringSet("unlocked_titles", unlocked)
        }.apply()
    }
}
