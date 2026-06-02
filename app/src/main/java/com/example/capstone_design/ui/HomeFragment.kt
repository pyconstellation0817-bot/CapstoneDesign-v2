package com.example.capstone_design.ui

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import com.example.capstone_design.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import android.content.Context

class HomeFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_home, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<TextView>(R.id.btnSettings)?.setOnClickListener {
            (activity as? HomeActivity)?.navigateToPage(2)
        }
        view.findViewById<TextView>(R.id.btnTitles)?.setOnClickListener {
            TitlesBottomSheet().show(parentFragmentManager, "titles")
        }

        view.findViewById<android.widget.ImageView>(R.id.btnFontSize)?.setOnClickListener {
            FontSizeManager.nextStep(requireContext())
            (activity as? BaseActivity)?.applyCurrentFontScale()
        }

        view.findViewById<View>(R.id.cardProverb).setOnClickListener {
            startAssessment("DRAG")
        }
        view.findViewById<View>(R.id.cardIdiom).setOnClickListener {
            startAssessment("image")
        }
        view.findViewById<View>(R.id.cardJipJung).setOnClickListener {
            startActivity(Intent(requireContext(), JipJungQuizActivity::class.java))
        }
        view.findViewById<View>(R.id.cardPicture).setOnClickListener {
            startAssessment("OX")
        }
        view.findViewById<View>(R.id.cardOx).setOnClickListener {
            startActivity(Intent(requireContext(), DragChoiceQuizActivity::class.java))
        }
        view.findViewById<View>(R.id.cardWrite).setOnClickListener {
            startActivity(
                Intent(requireContext(), InitialAssessmentQuizActivity::class.java)
                    .putExtra(InitialAssessmentQuizActivity.KEY_TYPE, "RANDOM")
                    .putExtra(InitialAssessmentQuizActivity.KEY_SOURCE, InitialAssessmentQuizActivity.SOURCE_RANDOM)
            )
        }

        view.findViewById<TextView>(R.id.btnExit).setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setMessage("앱을 종료할까요?")
                .setPositiveButton("종료") { _, _ -> requireActivity().finishAffinity() }
                .setNegativeButton("취소", null)
                .show()
        }

        // 보호자 연동 QR 코드 보여주기 버튼 로직
        view.findViewById<View>(R.id.btnShowQr)?.setOnClickListener {
            val currentUser = Firebase.auth.currentUser

            if (currentUser != null) {
                // 정상 로그인된 유저라면 내 UID로 QR 생성 팝업 띄우기
                showQrDialog(currentUser.uid)
            } else {
                // 게스트(로그인 없이 시작) 모드인 경우
                android.widget.Toast.makeText(
                    requireContext(),
                    "게스트 모드에서는 연동할 수 없습니다. 정식 회원가입 후 로그인해 주세요.",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }

        updateExpCard()
    }

    override fun onResume() {
        super.onResume()
        StreakManager.checkIn(requireContext())
        updateStreakCard()
        updateExpCard()
        applyRecommendBadges()

        // 로그인 계정이면 퀴즈 완료 후 돌아올 때마다 클라우드에 저장
        val uid = Firebase.auth.currentUser?.uid
        if (uid != null && !LoginActivity.isGuest(requireContext())) {
            UserSyncManager.uploadToCloud(uid, requireContext())
        }
    }

    private fun updateExpCard() {
        val ctx      = requireContext()
        val info     = ExpManager.getLevelInfo(ctx)
        val exp      = ExpManager.getTotalExp(ctx)
        val progress = (ExpManager.getLevelProgress(ctx) * 100).toInt()
        val toNext   = ExpManager.getExpToNext(ctx)

        view?.findViewById<TextView>(R.id.tvHomeLevelLabel)?.text =
            "Lv.${info.level} ${info.icon} ${info.label}"
        view?.findViewById<TextView>(R.id.tvHomeExpText)?.text =
            if (info.level >= 100) "${exp} XP  👑" else "${exp} XP  ·  다음까지 ${toNext} XP"

        // 프로그레스 바가 스르륵 차오르는 애니메이션 로직
        view?.findViewById<ProgressBar>(R.id.homeProgressExp)?.apply {
            max = 100
            android.animation.ObjectAnimator.ofInt(this, "progress", 0, progress).apply {
                duration = 1000
                interpolator = android.view.animation.DecelerateInterpolator()
                start()
            }
        }

        val activeTitle = ExpManager.getActiveTitle(ctx)
        val nickname    = ctx.getSharedPreferences("user_prefs", android.content.Context.MODE_PRIVATE)
            .getString("nickname", "") ?: ""
        val tvActiveTitle = view?.findViewById<TextView>(R.id.tvHomeActiveTitle)

        val displayText = buildString {
            if (!activeTitle.isNullOrEmpty()) append("🏅 $activeTitle")
            if (nickname.isNotEmpty()) {
                if (isNotEmpty()) append("  ·  ")
                append("$nickname 님")
            }
        }
        if (displayText.isNotEmpty()) {
            tvActiveTitle?.text = displayText
            tvActiveTitle?.visibility = View.VISIBLE
        } else {
            tvActiveTitle?.visibility = View.GONE
        }

        // 헤더 서브타이틀에도 닉네임 반영
        view?.findViewById<TextView>(R.id.tvAppSub)?.text =
            if (nickname.isNotEmpty()) "$nickname 님, 오늘도 함께해요" else "오늘도 함께해요"
    }

    private fun updateStreakCard() {
        val streak = StreakManager.getStreak(requireContext())
        val tvStreakDays = view?.findViewById<TextView>(R.id.tvStreakDays)
        val tvStreakTitle = view?.findViewById<TextView>(R.id.tvStreakTitle)
        val tvStreakSub = view?.findViewById<TextView>(R.id.tvStreakSub)

        // 🌟 기존 텍스트 라벨들은 숨기기
        tvStreakDays?.visibility = View.GONE
        tvStreakTitle?.visibility = View.GONE
        tvStreakSub?.visibility = View.GONE

        // 🌟 달력을 그릴 부모 레이아웃 찾기 (tvStreakDays가 속한 레이아웃)
        val parentLayout = tvStreakDays?.parent as? LinearLayout
        if (parentLayout != null) {
            // 이전에 그려진 달력이 있다면 지우기 (화면이 겹치는 현상 방지)
            val viewsToRemove = mutableListOf<View>()
            for (i in 0 until parentLayout.childCount) {
                val child = parentLayout.getChildAt(i)
                if (child.id != R.id.tvStreakDays && child.id != R.id.tvStreakTitle && child.id != R.id.tvStreakSub) {
                    viewsToRemove.add(child)
                }
            }
            viewsToRemove.forEach { parentLayout.removeView(it) }

            // 레이아웃 중앙 정렬 설정
            parentLayout.orientation = LinearLayout.VERTICAL
            parentLayout.gravity = Gravity.CENTER
            val padding = dpToPx(16)
            parentLayout.setPadding(padding, padding, padding, padding)

            // 1. "🔥 연속 N일 학습 중!" 타이틀 그리기
            val tvHeader = TextView(requireContext()).apply {
                text = "🔥 연속 ${streak}일 학습 중!"
                textSize = 18f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#E65100"))
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, dpToPx(8))
            }
            parentLayout.addView(tvHeader)

            // 2. 캘린더 그리기 로직 호출
            drawMonthlyAttendanceCalendar(parentLayout)
        }
    }

    // 🌟 [추가됨] 어르신 홈 화면용 달력(캘린더) 그리기 함수
    private fun drawMonthlyAttendanceCalendar(container: LinearLayout) {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.KOREAN)
        val attendedDates = mutableSetOf<String>()

        // 1. 파이어베이스가 아닌, 어르신 폰의 '로컬' 출석 기록을 사용합니다.
        // 어르신 폰은 StreakManager에 마지막 출석 날짜와 연속 출석일이 저장되어 있습니다.
        val streak = StreakManager.getStreak(requireContext())
        val streakPrefs = requireContext().getSharedPreferences("streak_prefs", Context.MODE_PRIVATE)
        val lastDateStr = streakPrefs.getString("last_date", "") ?: ""

        if (streak > 0 && lastDateStr.isNotEmpty()) {
            try {
                val lastDate = sdf.parse(lastDateStr)
                if (lastDate != null) {
                    val streakCal = Calendar.getInstance()
                    streakCal.time = lastDate
                    // 마지막 출석일부터 연속 출석일(streak)만큼 거꾸로 거슬러 올라가며 날짜 저장
                    for (i in 0 until streak) {
                        attendedDates.add(sdf.format(streakCal.time))
                        streakCal.add(Calendar.DAY_OF_YEAR, -1)
                    }
                }
            } catch (e: Exception) {}
        }

        val currentCal = Calendar.getInstance()
        val currentYear = currentCal.get(Calendar.YEAR)
        val currentMonth = currentCal.get(Calendar.MONTH)

        // [ 2026년 6월 출석부 ] 타이틀
        val tvMonthTitle = TextView(requireContext()).apply {
            text = "${currentYear}년 ${currentMonth + 1}월 출석부"
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#4A7C59")) // 앱 메인 색상
            gravity = Gravity.CENTER
            setPadding(0, dpToPx(8), 0, dpToPx(12))
        }
        container.addView(tvMonthTitle)

        // 요일 헤더
        val daysRow = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val daysLabel = arrayOf("일", "월", "화", "수", "목", "금", "토")
        val colors = arrayOf("#D32F2F", "#5A5450", "#5A5450", "#5A5450", "#5A5450", "#5A5450", "#1976D2")

        for (i in 0 until 7) {
            val tvDay = TextView(requireContext()).apply {
                text = daysLabel[i]
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor(colors[i]))
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            daysRow.addView(tvDay)
        }
        container.addView(daysRow)

        // 캘린더 날짜 계산
        val monthCal = Calendar.getInstance()
        monthCal.set(currentYear, currentMonth, 1)
        val firstDayOfWeek = monthCal.get(Calendar.DAY_OF_WEEK) - 1
        val maxDays = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)

        // 달력 그리기 (6줄 x 7칸)
        var currentDay = 1
        for (row in 0 until 6) {
            val weekRow = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dpToPx(8)
                }
            }

            for (col in 0 until 7) {
                val dayCell = LinearLayout(requireContext()).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(0, dpToPx(50), 1f).apply {
                        setMargins(dpToPx(2), 0, dpToPx(2), 0)
                    }
                }

                if ((row == 0 && col < firstDayOfWeek) || currentDay > maxDays) {
                    // 빈 칸
                    weekRow.addView(dayCell)
                } else {
                    val dateStr = String.format("%04d-%02d-%02d", currentYear, currentMonth + 1, currentDay)
                    val isAttended = attendedDates.contains(dateStr)

                    val tvDate = TextView(requireContext()).apply {
                        text = currentDay.toString()
                        textSize = 14f
                        gravity = Gravity.CENTER
                        setTextColor(Color.parseColor(if (col == 0) "#D32F2F" else if (col == 6) "#1976D2" else "#2A2520"))
                    }

                    val tvStamp = TextView(requireContext()).apply {
                        text = if (isAttended) "🌱" else "" // 새싹 도장!
                        textSize = 16f
                        gravity = Gravity.CENTER
                    }

                    if (isAttended) {
                        dayCell.background = android.graphics.drawable.GradientDrawable().apply {
                            setColor(Color.parseColor("#E8F5E9"))
                            cornerRadius = dpToPx(8).toFloat()
                        }
                        tvDate.typeface = Typeface.DEFAULT_BOLD
                        tvDate.setTextColor(Color.parseColor("#2E7D32"))
                    }

                    dayCell.addView(tvDate)
                    dayCell.addView(tvStamp)

                    weekRow.addView(dayCell)
                    currentDay++
                }
            }
            container.addView(weekRow)
            if (currentDay > maxDays) break
        }
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }

    private fun applyRecommendBadges() {
        if (!ScoreManager.isPreTestDone(requireContext())) return
        val recommended = ScoreManager.getRecommendedCategories(requireContext())
        val map = mapOf(
            "proverb"  to R.id.badgeProverb,
            "idiom"    to R.id.badgeIdiom,
            "jipjung"  to R.id.badgeJipJung,
            "picture"  to R.id.badgePicture,
            "ox"       to R.id.badgeOx,
            "write"    to R.id.badgeWrite
        )
        map.forEach { (key, badgeId) ->
            view?.findViewById<TextView>(badgeId)?.visibility =
                if (key in recommended) View.VISIBLE else View.GONE
        }
    }

    private fun startAssessment(type: String) {
        startActivity(
            Intent(requireContext(), InitialAssessmentQuizActivity::class.java)
                .putExtra(InitialAssessmentQuizActivity.KEY_TYPE, type)
                .putExtra(InitialAssessmentQuizActivity.KEY_SOURCE,
                    InitialAssessmentQuizActivity.SOURCE_QUIZZES)
        )
    }

    private fun showQrDialog(uid: String) {
        try {
            val barcodeEncoder = com.journeyapps.barcodescanner.BarcodeEncoder()
            val bitmap = barcodeEncoder.encodeBitmap(
                uid,
                com.google.zxing.BarcodeFormat.QR_CODE,
                600,
                600
            )

            val imageView = android.widget.ImageView(requireContext()).apply {
                setImageBitmap(bitmap)
                setPadding(40, 40, 40, 40)
            }

            AlertDialog.Builder(requireContext())
                .setTitle("내 기기 연동 QR코드")
                .setMessage("보호자 스마트폰의 앱 카메라로\n아래 QR코드를 스캔해 주세요.")
                .setView(imageView)
                .setPositiveButton("닫기") { dialog, _ ->
                    dialog.dismiss()
                }
                .show()

        } catch (e: Exception) {
            android.widget.Toast.makeText(
                requireContext(),
                "QR 코드 생성에 실패했습니다.",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }
}