package com.example.capstone_design.ui

import android.animation.ObjectAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.capstone_design.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class GuardianMainActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private var seniorDataListener: ListenerRegistration? = null

    private var quizHistoryList: List<Map<String, Any>>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_guardian_main)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        val tvSeniorInfo = findViewById<TextView>(R.id.tvSeniorInfo)
        val btnLogout = findViewById<TextView>(R.id.btnLogout)

        val myUid = auth.currentUser?.uid
        if (myUid == null) {
            Toast.makeText(this, "로그인 정보가 없습니다.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        db.collection("connections").document(myUid)
            .addSnapshotListener { document, e ->
                if (e != null) {
                    tvSeniorInfo.text = "연동 정보를 불러오는 데 실패했습니다."
                    return@addSnapshotListener
                }

                if (document != null && document.exists()) {
                    val seniorUid = document.getString("seniorUid") ?: ""
                    tvSeniorInfo.text = "어르신 기기와 실시간 연동 중입니다."
                    listenToSeniorData(seniorUid)
                } else {
                    tvSeniorInfo.text = "아직 연동된 어르신 기기가 없습니다."
                    seniorDataListener?.remove()
                    resetDashboardViews()
                }
            }

        btnLogout.text = "앱 종료하기"
        btnLogout.setOnClickListener { finishAffinity() }

        btnLogout.setOnLongClickListener {
            val sharedPref = getSharedPreferences("AppConfig", Context.MODE_PRIVATE)
            sharedPref.edit().remove("userRole").apply()
            db.collection("connections").document(myUid).delete()
            LoginActivity.logout(this)
            Toast.makeText(this, "보호자 연동이 해제되었습니다.", Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
            finish()
            true
        }
    }

    private fun listenToSeniorData(seniorUid: String) {
        val tvLevel = findViewById<TextView>(R.id.tvGuardianLevel)
        val tvExp = findViewById<TextView>(R.id.tvGuardianExp)
        val progressExp = findViewById<ProgressBar>(R.id.progressGuardianExp)
        val tvStreak = findViewById<TextView>(R.id.tvGuardianStreak)
        val tvActivity1 = findViewById<TextView>(R.id.tvActivity1)

        seniorDataListener?.remove()

        seniorDataListener = db.collection("users").document(seniorUid)
            .addSnapshotListener { snapshot, e ->
                if (e != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener

                val progressMap = snapshot.get("progress") as? Map<String, Any>
                val totalExp = (progressMap?.get("totalExp") as? Number)?.toLong() ?: 0L
                val streak = (progressMap?.get("streakDays") as? Number)?.toLong() ?: 0L

                @Suppress("UNCHECKED_CAST")
                val rawHistory = snapshot.get("quizHistory") as? List<Map<String, Any>>

                quizHistoryList = rawHistory?.sortedByDescending {
                    (it["timestamp"] as? Number)?.toLong() ?: 0L
                }

                val (level, currentProgressPercent) = calculateRealLevelAndProgress(totalExp)

                tvLevel.text = "Lv.$level"
                tvExp.text = "${totalExp} XP"

                ObjectAnimator.ofInt(progressExp, "progress", progressExp.progress, currentProgressPercent).apply {
                    duration = 1000
                    interpolator = DecelerateInterpolator()
                    start()
                }

                // 🌟 한 달짜리 캘린더 생성기 호출!
                drawMonthlyAttendanceCalendar(tvStreak, streak, progressMap)

                if (!quizHistoryList.isNullOrEmpty()) {
                    tvActivity1.text = "📅 날짜별 퀴즈 학습 기록 보기👆"
                    tvActivity1.setTextColor(Color.parseColor("#2E7D32"))
                    tvActivity1.setTypeface(null, Typeface.BOLD)
                    tvActivity1.setOnClickListener { showQuizHistoryPopup() }
                } else {
                    val activeTitle = progressMap?.get("activeTitle") as? String
                    if (!activeTitle.isNullOrEmpty()) {
                        tvActivity1.text = "현재 장착 칭호: $activeTitle"
                    } else {
                        tvActivity1.text = "오늘도 열심히 학습하고 계십니다!"
                    }
                    tvActivity1.setTextColor(Color.parseColor("#5A5450"))
                    tvActivity1.setTypeface(null, Typeface.NORMAL)
                    tvActivity1.setOnClickListener(null)
                }
                tvActivity1.visibility = View.VISIBLE
            }
    }

    // 🌟 [최종 UI 진화] 이번 달 캘린더를 그려서 새싹 도장을 찍어주는 마법의 함수!
    private fun drawMonthlyAttendanceCalendar(tvStreak: TextView, streak: Long, progressMap: Map<String, Any>?) {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.KOREAN)
        val attendedDates = mutableSetOf<String>()

        quizHistoryList?.forEach { session ->
            val ts = (session["timestamp"] as? Number)?.toLong() ?: 0L
            if (ts > 0) attendedDates.add(sdf.format(Date(ts)))
        }

        val streakLastDateStr = progressMap?.get("streakLastDate") as? String ?: ""
        if (streak > 0 && streakLastDateStr.isNotEmpty()) {
            try {
                val lastDate = sdf.parse(streakLastDateStr)
                if (lastDate != null) {
                    val streakCal = Calendar.getInstance()
                    streakCal.time = lastDate
                    for (i in 0 until streak.toInt()) {
                        attendedDates.add(sdf.format(streakCal.time))
                        streakCal.add(Calendar.DAY_OF_YEAR, -1)
                    }
                }
            } catch (e: Exception) {}
        }

        // 기존 텍스트는 간결하게 타이틀로만 씁니다
        tvStreak.text = "🔥 연속 ${streak}일 학습 중!"
        tvStreak.textSize = 18f
        tvStreak.setTypeface(null, Typeface.BOLD)
        tvStreak.setTextColor(Color.parseColor("#E65100"))
        tvStreak.gravity = Gravity.CENTER

        val parent = tvStreak.parent as? ViewGroup
        if (parent is LinearLayout) {
            parent.orientation = LinearLayout.VERTICAL
            parent.gravity = Gravity.CENTER

            // 기존에 있던 라벨이나 이전 캘린더 초기화
            val viewsToRemove = mutableListOf<View>()
            for (i in 0 until parent.childCount) {
                val child = parent.getChildAt(i)
                if (child.id != R.id.tvGuardianStreak) {
                    viewsToRemove.add(child)
                }
            }
            viewsToRemove.forEach { parent.removeView(it) }
            parent.setPadding(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(16))

            // 🌟 캘린더를 담을 거대한 상자(LinearLayout) 생성
            val calendarContainer = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dpToPx(16)
                }
            }

            val currentCal = Calendar.getInstance()
            val currentYear = currentCal.get(Calendar.YEAR)
            val currentMonth = currentCal.get(Calendar.MONTH)

            // 1. [ 2026년 6월 출석부 ] 타이틀
            val tvMonthTitle = TextView(this).apply {
                text = "${currentYear}년 ${currentMonth + 1}월 출석부"
                textSize = 17f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#4A7C59"))
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, dpToPx(12))
            }
            calendarContainer.addView(tvMonthTitle)

            // 2. [ 일 월 화 수 목 금 토 ] 요일 헤더
            val daysRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            val daysLabel = arrayOf("일", "월", "화", "수", "목", "금", "토")
            val colors = arrayOf("#D32F2F", "#5A5450", "#5A5450", "#5A5450", "#5A5450", "#5A5450", "#1976D2")

            for (i in 0 until 7) {
                val tvDay = TextView(this).apply {
                    text = daysLabel[i]
                    textSize = 14f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.parseColor(colors[i]))
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                daysRow.addView(tvDay)
            }
            calendarContainer.addView(daysRow)

            // 3. 캘린더 날짜 계산 (1일이 무슨 요일인지, 이번 달은 며칠까지 있는지)
            val monthCal = Calendar.getInstance()
            monthCal.set(currentYear, currentMonth, 1)
            val firstDayOfWeek = monthCal.get(Calendar.DAY_OF_WEEK) - 1 // 0=일요일, 6=토요일
            val maxDays = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)

            // 4. 캘린더 그리기 (6줄 x 7칸)
            var currentDay = 1
            for (row in 0 until 6) {
                val weekRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = dpToPx(8)
                    }
                }

                for (col in 0 until 7) {
                    // 하루하루가 들어갈 네모 박스
                    val dayCell = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        layoutParams = LinearLayout.LayoutParams(0, dpToPx(50), 1f).apply {
                            setMargins(dpToPx(2), 0, dpToPx(2), 0)
                        }
                    }

                    if ((row == 0 && col < firstDayOfWeek) || currentDay > maxDays) {
                        // 빈 칸 처리
                        weekRow.addView(dayCell)
                    } else {
                        val dateStr = String.format("%04d-%02d-%02d", currentYear, currentMonth + 1, currentDay)
                        val isAttended = attendedDates.contains(dateStr)

                        val tvDate = TextView(this).apply {
                            text = currentDay.toString()
                            textSize = 14f
                            gravity = Gravity.CENTER
                            // 일요일은 빨간색, 토요일은 파란색, 평일은 짙은 회색
                            setTextColor(Color.parseColor(if (col == 0) "#D32F2F" else if (col == 6) "#1976D2" else "#2A2520"))
                        }

                        val tvStamp = TextView(this).apply {
                            text = if (isAttended) "🌱" else "" // 출석했으면 새싹!
                            textSize = 16f
                            gravity = Gravity.CENTER
                        }

                        // 출석한 날짜 배경을 예쁜 연두색 둥근 네모로 강조
                        if (isAttended) {
                            dayCell.background = android.graphics.drawable.GradientDrawable().apply {
                                setColor(Color.parseColor("#E8F5E9"))
                                cornerRadius = dpToPx(8).toFloat()
                            }
                            tvDate.typeface = Typeface.DEFAULT_BOLD
                            tvDate.setTextColor(Color.parseColor("#2E7D32")) // 진한 녹색 텍스트
                        }

                        dayCell.addView(tvDate)
                        dayCell.addView(tvStamp)

                        weekRow.addView(dayCell)
                        currentDay++
                    }
                }
                calendarContainer.addView(weekRow)
                if (currentDay > maxDays) break // 이번 달 날짜가 끝나면 반복 종료
            }

            // 다 그려진 캘린더를 화면에 부착!
            parent.addView(calendarContainer)
        }
    }

    private fun showQuizHistoryPopup() {
        val historyItems = quizHistoryList ?: return

        val dialog = android.app.Dialog(this)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))

        val mainCard = androidx.cardview.widget.CardView(this).apply {
            radius = dpToPx(24).toFloat()
            cardElevation = dpToPx(8).toFloat()
            setCardBackgroundColor(Color.parseColor("#F2F5F3"))
        }

        val mainContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpToPx(20), dpToPx(24), dpToPx(20), dpToPx(24))
        }

        val tvTitle = TextView(this).apply {
            text = "어르신 학습 기록 📝"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#2A2520"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dpToPx(16))
        }
        mainContainer.addView(tvTitle)

        val scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dpToPx(450)
            )
        }

        val listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val dateFormat = SimpleDateFormat("yyyy년 M월 d일 (E) a h:mm", Locale.KOREAN)

        historyItems.forEach { session ->
            val timestamp = (session["timestamp"] as? Number)?.toLong() ?: 0L
            val dateString = dateFormat.format(Date(timestamp))
            @Suppress("UNCHECKED_CAST")
            val questions = session["items"] as? List<Map<String, Any>> ?: emptyList()

            val sessionCard = androidx.cardview.widget.CardView(this).apply {
                radius = dpToPx(16).toFloat()
                cardElevation = dpToPx(2).toFloat()
                setCardBackgroundColor(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(0, 0, 0, dpToPx(16))
                }
            }

            val sessionContainer = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(16))
            }

            val tvDateHeader = TextView(this).apply {
                text = "🕒 $dateString"
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#4A7C59"))
                setPadding(0, 0, 0, dpToPx(8))
            }
            sessionContainer.addView(tvDateHeader)

            val headerDivider = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(1)).apply {
                    bottomMargin = dpToPx(8)
                }
                setBackgroundColor(Color.parseColor("#EEEEEE"))
            }
            sessionContainer.addView(headerDivider)

            questions.forEachIndexed { index, item ->
                val questionText = item["question"] as? String ?: "문제 내용 없음"
                val isCorrect = item["correct"] as? Boolean ?: false

                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dpToPx(8), 0, dpToPx(8))
                }

                val tvNum = TextView(this).apply {
                    text = "${index + 1}."
                    textSize = 14f
                    setTextColor(Color.parseColor("#9A9088"))
                    layoutParams = LinearLayout.LayoutParams(dpToPx(24), ViewGroup.LayoutParams.WRAP_CONTENT)
                }

                val tvQuestion = TextView(this).apply {
                    text = questionText
                    textSize = 14f
                    setTextColor(Color.parseColor("#2A2520"))
                    maxLines = 2
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        setMargins(dpToPx(4), 0, dpToPx(8), 0)
                    }
                }

                val tvBadge = TextView(this).apply {
                    val (label, bg, fg) = if (isCorrect) Triple("✓", "#E8F5E9", "#2E7D32") else Triple("✗", "#FFEBEE", "#C62828")
                    text = label
                    textSize = 13f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor(fg))
                    setBackgroundColor(Color.parseColor(bg))
                    setPadding(dpToPx(10), dpToPx(4), dpToPx(10), dpToPx(4))
                }

                row.addView(tvNum)
                row.addView(tvQuestion)
                row.addView(tvBadge)
                sessionContainer.addView(row)

                if (index < questions.size - 1) {
                    val qDivider = View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(1))
                        setBackgroundColor(Color.parseColor("#F9F9F9"))
                    }
                    sessionContainer.addView(qDivider)
                }
            }

            sessionCard.addView(sessionContainer)
            listContainer.addView(sessionCard)
        }

        scrollView.addView(listContainer)
        mainContainer.addView(scrollView)

        val btnClose = TextView(this).apply {
            text = "닫기"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.parseColor("#4A7C59"))
                cornerRadius = dpToPx(12).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(48)).apply {
                topMargin = dpToPx(16)
            }
            setOnClickListener { dialog.dismiss() }
        }
        mainContainer.addView(btnClose)

        mainCard.addView(mainContainer)
        dialog.setContentView(mainCard)

        dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.9).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
        dialog.show()
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    private fun calculateRealLevelAndProgress(exp: Long): Pair<Int, Int> {
        val thresholds = IntArray(100)
        thresholds[0] = 0
        for (i in 1 until 100) {
            val lv = i + 1
            val needed = when {
                lv <= 10 -> 50; lv <= 20 -> 100; lv <= 40 -> 200
                lv <= 70 -> 350; lv <= 90 -> 500; else -> 700
            }
            thresholds[i] = thresholds[i - 1] + needed
        }

        var level = 1
        for (i in 1 until 100) {
            if (exp >= thresholds[i]) level = i + 1 else break
        }

        val progressPercent = if (level >= 100) 100 else {
            val idx = level - 1
            val from = thresholds[idx]
            val to = thresholds[idx + 1]
            (((exp - from).toFloat() / (to - from).toFloat()) * 100).toInt().coerceIn(0, 100)
        }
        return Pair(level, progressPercent)
    }

    private fun resetDashboardViews() {
        findViewById<TextView>(R.id.tvGuardianLevel).text = "Lv.1"
        findViewById<TextView>(R.id.tvGuardianExp).text = "0 XP"
        findViewById<ProgressBar>(R.id.progressGuardianExp).progress = 0
        findViewById<TextView>(R.id.tvGuardianStreak).text = "0일"
        findViewById<TextView>(R.id.tvActivity1).text = "- 연동이 필요합니다."
    }

    override fun onDestroy() {
        super.onDestroy()
        seniorDataListener?.remove()
    }
}