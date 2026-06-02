package com.example.capstone_design.ui

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import com.example.capstone_design.R

class QuizResultActivity : BaseActivity() {

    companion object {
        const val EXTRA_TOTAL        = "total"
        const val EXTRA_CORRECT      = "correct"
        const val EXTRA_EARNED_EXP   = "earnedExp"
        const val EXTRA_RESULT_ITEMS = "resultItems"
        const val EXTRA_MAX_STREAK   = "maxStreak"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_quiz_result)

        val total     = intent.getIntExtra(EXTRA_TOTAL, 0)
        val correct   = intent.getIntExtra(EXTRA_CORRECT, 0)
        val earnedExp = intent.getIntExtra(EXTRA_EARNED_EXP, 0)
        val maxStreak = intent.getIntExtra(EXTRA_MAX_STREAK, 0)

        // 🌟 누락되었던 resultItems 가져오는 코드 복구
        @Suppress("UNCHECKED_CAST")
        val resultItems = (intent.getSerializableExtra(EXTRA_RESULT_ITEMS, ArrayList::class.java)
                as? ArrayList<QuizResultItem>) ?: arrayListOf()

        val myUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
        if (myUid != null && resultItems.isNotEmpty()) {
            val mappedItems = resultItems.map {
                mapOf("question" to it.question, "correct" to it.correct)
            }

            // 현재 시간을 밀리초 단위로 가져옵니다
            val currentTime = System.currentTimeMillis()
            val quizRecord = mapOf(
                "timestamp" to currentTime,
                "items" to mappedItems
            )

            // 'quizHistory'라는 배열에 방금 푼 퀴즈 기록을 누적해서 추가(arrayUnion)합니다
            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                .collection("users").document(myUid)
                .set(
                    mapOf("quizHistory" to com.google.firebase.firestore.FieldValue.arrayUnion(quizRecord)),
                    com.google.firebase.firestore.SetOptions.merge()
                ) // 🌟 닫히지 않았던 괄호 수정 완료
        }

        playResultSound()
        bindStats(total, correct, earnedExp)
        bindTree()
        bindQuestionList(resultItems)

        findViewById<android.widget.Button>(R.id.btn_go_home)
            .setOnClickListener { goHome() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { goHome() }
        })
    }

    private fun bindStats(total: Int, correct: Int, earnedExp: Int) {
        val percent = if (total > 0) correct * 100 / total else 0

        val (emoji, title) = when {
            percent == 100 -> "🏆" to "완벽해요!"
            percent >= 80  -> "🎉" to "정말 잘 하셨어요!"
            percent >= 60  -> "👏" to "잘 하셨어요!"
            percent >= 40  -> "💪" to "수고하셨어요!"
            else           -> "🌱" to "함께해 주셔서 감사해요!"
        }

        findViewById<TextView>(R.id.tv_result_emoji).text   = emoji
        findViewById<TextView>(R.id.tv_result_title).text   = title
        findViewById<TextView>(R.id.tv_result_correct).text = "$correct / $total"
        findViewById<TextView>(R.id.tv_result_exp).text     = "+$earnedExp XP"
    }

    private fun bindTree() {
        val info        = ExpManager.getLevelInfo(this)
        val expProgress = (ExpManager.getLevelProgress(this) * 100).toInt()
        val toNext      = ExpManager.getExpToNext(this)
        val totalExp    = ExpManager.getTotalExp(this)

        findViewById<TextView>(R.id.tv_level_badge).text =
            "Lv.${info.level}  ${info.icon}  ${info.label}"

        val stageLabel = when (info.treeStage) {
            1    -> "씨앗이 싹트고 있어요 🌱"
            2    -> "묘목이 자라고 있어요 🌿"
            3    -> "나무가 튼튼해졌어요 🌳"
            else -> "꽃이 활짝 피었어요 🌸"
        }
        findViewById<TextView>(R.id.tv_stage_label).text = stageLabel

        val treeRes = when (info.treeStage) {
            1    -> R.drawable.ic_tree_stage1
            2    -> R.drawable.ic_tree_stage2
            3    -> R.drawable.ic_tree_stage3
            else -> R.drawable.ic_tree_stage4
        }
        findViewById<ImageView>(R.id.iv_tree).setImageResource(treeRes)

        findViewById<TextView>(R.id.tv_exp_value).text = "$totalExp XP"
        findViewById<TextView>(R.id.tv_exp_next).text  =
            if (info.level >= 100) "최고 레벨 달성! 👑" else "다음까지 ${toNext} XP"
        findViewById<ProgressBar>(R.id.progress_exp).apply {
            max      = 100
            progress = expProgress
        }
    }

    private fun bindQuestionList(items: List<QuizResultItem>) {
        val container = findViewById<LinearLayout>(R.id.layout_question_results)
        container.removeAllViews()

        items.forEachIndexed { index, item ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity     = Gravity.CENTER_VERTICAL
                setPadding(dpToPx(14), dpToPx(12), dpToPx(14), dpToPx(12))
            }

            if (index > 0) {
                val divider = View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dpToPx(1)
                    ).also { it.setMargins(dpToPx(14), 0, dpToPx(14), 0) }
                    setBackgroundColor(Color.parseColor("#F0EBE3"))
                }
                container.addView(divider)
            }

            val tvNum = TextView(this).apply {
                text         = "${index + 1}."
                textSize     = 14f
                setTextColor(Color.parseColor("#9A9088"))
                layoutParams = LinearLayout.LayoutParams(
                    dpToPx(30), LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }

            val tvQuestion = TextView(this).apply {
                text      = item.question
                textSize  = 15f
                setTextColor(Color.parseColor("#2A2520"))
                maxLines  = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
                ).also { it.setMargins(dpToPx(6), 0, dpToPx(8), 0) }
            }

            val tvBadge = TextView(this).apply {
                val (label, bg, fg) = if (item.correct)
                    Triple("✓ 정답", "#E8F5E9", "#2E7D32")
                else
                    Triple("✗ 오답", "#FFEBEE", "#C62828")
                text      = label
                textSize  = 13f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor(fg))
                setBackgroundColor(Color.parseColor(bg))
                setPadding(dpToPx(8), dpToPx(4), dpToPx(8), dpToPx(4))
            }

            row.addView(tvNum)
            row.addView(tvQuestion)
            row.addView(tvBadge)
            container.addView(row)
        }
    }

    private fun dpToPx(dp: Int): Int =
        (dp * resources.displayMetrics.density).toInt()

    private fun goHome() {
        startActivity(
            Intent(this, HomeActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
        finish()
    }
}