package com.example.capstone_design.ui

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object StreakManager {

    private const val PREFS       = "streak_prefs"
    private const val KEY_STREAK  = "streak_days"
    private const val KEY_LAST    = "last_date"   // "yyyy-MM-dd"

    private val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    private fun today(): String = fmt.format(Calendar.getInstance().time)

    private fun yesterday(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return fmt.format(cal.time)
    }

    /**
     * 앱을 열 때(HomeFragment.onResume) 호출.
     * - 오늘 첫 접속 → 어제 접속했으면 streak+1, 못했으면 1로 리셋
     * - 오늘 이미 접속한 적 있으면 아무것도 안 함
     */
    fun checkIn(context: Context) {
        val prefs    = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val lastDate = prefs.getString(KEY_LAST, null)
        val today    = today()

        if (lastDate == today) return   // 오늘 이미 체크인 완료

        val current = prefs.getInt(KEY_STREAK, 0)
        val newStreak = if (lastDate == yesterday()) current + 1 else 1

        prefs.edit()
            .putInt(KEY_STREAK, newStreak)
            .putString(KEY_LAST, today)
            .apply()
    }

    /** 현재 streak 일수 반환. 마지막 접속이 어제나 오늘이 아니면 0 반환(미접속 상태). */
    fun getStreak(context: Context): Int {
        val prefs    = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val lastDate = prefs.getString(KEY_LAST, null) ?: return 0
        if (lastDate != today() && lastDate != yesterday()) return 0
        return prefs.getInt(KEY_STREAK, 0)
    }

    /** 오늘 이미 체크인했는지 여부 */
    fun isCheckedInToday(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LAST, null) == today()
    }
}
