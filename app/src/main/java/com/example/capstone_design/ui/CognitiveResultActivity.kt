package com.example.capstone_design.ui

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.widget.AppCompatButton
import com.example.capstone_design.R

class CognitiveResultActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cognitive_result)
        setupFontSizeButton()
        setupStatusCards()
        buildRecommendCards()

        findViewById<AppCompatButton>(R.id.btnGoHome).setOnClickListener {
            startActivity(Intent(this, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
        }
    }

    private fun setupStatusCards() {
        val cogRatio = ScoreManager.getCognitiveRatio(this)
        val depRatio = ScoreManager.getDepressionRatio(this)

        val (cogText, cogColor) = when {
            cogRatio < 0.35f -> "양호해요 👍" to Color.parseColor("#4A7C59")
            cogRatio < 0.60f -> "조금 주의하세요 💡" to Color.parseColor("#E8A020")
            else             -> "관심이 필요해요 🧠" to Color.parseColor("#C0563C")
        }
        applyStatusBar(R.id.progressCognitive, R.id.tvCognitiveStatus,
            (cogRatio * 100).toInt().coerceIn(0, 100), cogText, cogColor)

        val (depText, depColor) = when {
            depRatio < 0.35f -> "좋아요 😊" to Color.parseColor("#4A7C59")
            depRatio < 0.65f -> "가끔 힘드실 수 있어요 💙" to Color.parseColor("#3A7AB8")
            else             -> "마음 건강을 챙겨보세요 🌱" to Color.parseColor("#7B5EAE")
        }
        applyStatusBar(R.id.progressDepression, R.id.tvDepressionStatus,
            (depRatio * 100).toInt().coerceIn(0, 100), depText, depColor)
    }

    private fun applyStatusBar(pbId: Int, tvId: Int, progress: Int, text: String, color: Int) {
        findViewById<ProgressBar>(pbId).apply {
            this.progress = progress
            progressTintList = ColorStateList.valueOf(color)
        }
        findViewById<TextView>(tvId).apply {
            this.text = text
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                setColor(color)
                cornerRadius = 20f * resources.displayMetrics.density
            }
        }
    }

    private fun buildRecommendCards() {
        val container = findViewById<LinearLayout>(R.id.layoutRecommendCards)
        val categories = ScoreManager.getRecommendedCategories(this)

        data class CardInfo(val emoji: String, val name: String, val desc: String,
                            val makeIntent: () -> Intent)

        val allCards: Map<String, CardInfo> = linkedMapOf(
            "proverb" to CardInfo("📝", "단어 맞추기",
                "단어를 끌어서 제자리에 맞춰보는 문제예요") {
                Intent(this, InitialAssessmentQuizActivity::class.java)
                    .putExtra(InitialAssessmentQuizActivity.KEY_TYPE, "DRAG")
                    .putExtra(InitialAssessmentQuizActivity.KEY_SOURCE,
                        InitialAssessmentQuizActivity.SOURCE_QUIZZES)
            },
            "idiom" to CardInfo("🖼️", "그림 고르기",
                "그림을 보고 알맞은 것을 고르는 문제예요") {
                Intent(this, InitialAssessmentQuizActivity::class.java)
                    .putExtra(InitialAssessmentQuizActivity.KEY_TYPE, "image")
                    .putExtra(InitialAssessmentQuizActivity.KEY_SOURCE,
                        InitialAssessmentQuizActivity.SOURCE_QUIZZES)
            },
            "jipjung" to CardInfo("🔢", "숫자 찾기",
                "화면에서 숫자를 집중해서 찾는 문제예요") {
                Intent(this, JipJungQuizActivity::class.java)
            },
            "write" to CardInfo("📖", "속담 퀴즈",
                "속담을 완성하는 퀴즈예요") {
                Intent(this, ProverbQuizActivity::class.java)
                    .putExtra(ProverbQuizActivity.KEY_DOMAIN, "전체")
            },
            "picture" to CardInfo("⭕", "OX 퀴즈",
                "맞는지 틀린지 골라보는 문제예요") {
                Intent(this, InitialAssessmentQuizActivity::class.java)
                    .putExtra(InitialAssessmentQuizActivity.KEY_TYPE, "OX")
                    .putExtra(InitialAssessmentQuizActivity.KEY_SOURCE,
                        InitialAssessmentQuizActivity.SOURCE_QUIZZES)
            },
            "ox" to CardInfo("💙", "기분 체크",
                "OX로 오늘 기분을 가볍게 체크해봐요") {
                Intent(this, InitialAssessmentQuizActivity::class.java)
                    .putExtra(InitialAssessmentQuizActivity.KEY_TYPE, "OX")
                    .putExtra(InitialAssessmentQuizActivity.KEY_SOURCE,
                        InitialAssessmentQuizActivity.SOURCE_QUIZZES)
            }
        )

        val dp = resources.displayMetrics.density

        for (key in allCards.keys) {
            if (key !in categories) continue
            val info = allCards[key] ?: continue

            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_question_card)
                val vPad = (14 * dp).toInt()
                val hPad = (16 * dp).toInt()
                setPadding(hPad, vPad, hPad, vPad)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).also { it.bottomMargin = (10 * dp).toInt() }
                isClickable = true
                isFocusable = true
                setOnClickListener { startActivity(info.makeIntent()) }
            }

            val tvEmoji = TextView(this).apply {
                text = info.emoji
                textSize = 28f
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams((48 * dp).toInt(),
                    LinearLayout.LayoutParams.WRAP_CONTENT)
            }

            val textBlock = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    .also { it.marginStart = (12 * dp).toInt() }
            }

            textBlock.addView(TextView(this).apply {
                text = info.name
                textSize = 16f
                setTextColor(Color.parseColor("#2A2520"))
                setTypeface(null, Typeface.BOLD)
            })
            textBlock.addView(TextView(this).apply {
                text = info.desc
                textSize = 13f
                setTextColor(Color.parseColor("#9A9088"))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).also { it.topMargin = (2 * dp).toInt() }
            })

            val tvArrow = TextView(this).apply {
                text = "›"
                textSize = 22f
                setTextColor(Color.parseColor("#9A9088"))
                gravity = Gravity.CENTER
            }

            card.addView(tvEmoji)
            card.addView(textBlock)
            card.addView(tvArrow)
            container.addView(card)
        }
    }
}
