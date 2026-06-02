package com.example.capstone_design.ui

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AlertDialog
import com.example.capstone_design.R
import com.example.capstone_design.model.InitialAssessmentQuestion
import com.example.capstone_design.repository.QuizzesRepository

class DragChoiceQuizActivity : BaseActivity() {

    private lateinit var tvQuestion: TextView
    private lateinit var tvProgress: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var layoutSlots: LinearLayout
    private lateinit var layoutOptions: LinearLayout
    private lateinit var btnConfirm: Button
    private lateinit var layoutResultFeedback: android.view.View
    private lateinit var tvFeedbackText: TextView

    private lateinit var questions: List<InitialAssessmentQuestion>
    private var currentIndex       = 0
    private var correctCount       = 0
    private var consecutiveCorrect = 0
    private var questionAnswered   = false
    private val shuffledOptions    = mutableListOf<String>()
    private val userOrder          = mutableListOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_drag_choice_quiz)
        setupFontSizeButton()

        tvQuestion           = findViewById(R.id.tvQuestion)
        tvProgress           = findViewById(R.id.tvProgress)
        progressBar          = findViewById(R.id.progressBar)
        layoutSlots          = findViewById(R.id.layoutSlots)
        layoutOptions        = findViewById(R.id.layoutOptions)
        btnConfirm           = findViewById(R.id.btnConfirm)
        layoutResultFeedback = findViewById(R.id.layoutResultFeedback)
        tvFeedbackText       = findViewById(R.id.tvFeedbackText)

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }
        btnConfirm.setOnClickListener {
            if (!questionAnswered) confirmAnswer()
            else { currentIndex++; showQuestion() }
        }
        findViewById<android.view.View>(R.id.btnTts).setOnClickListener { speak(tvQuestion.text.toString()) }

        QuizzesRepository.load { runOnUiThread { loadQuestions() } }
    }

    private fun loadQuestions() {
        val all = QuizzesRepository.getByType("DRAGCHOICE")
        if (all.isEmpty()) {
            Toast.makeText(this, "문제를 불러오지 못했어요.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        questions = all.shuffled().take(15)
        showQuestion()
    }

    private fun showQuestion() {
        if (currentIndex >= questions.size) { showFinalResult(); return }

        val q = questions[currentIndex]
        tvProgress.text = "${currentIndex + 1} / ${questions.size}"
        progressBar.max = questions.size
        progressBar.progress = currentIndex + 1
        tvQuestion.text = q.question

        shuffledOptions.clear()
        shuffledOptions.addAll(q.options.shuffled())
        userOrder.clear()
        questionAnswered = false

        layoutResultFeedback.visibility = android.view.View.GONE
        btnConfirm.text      = "확인"
        btnConfirm.isEnabled = false

        renderSlots(q.options.size)
        renderOptions()
    }

    private fun renderSlots(count: Int) {
        layoutSlots.removeAllViews()
        val dp = resources.displayMetrics.density
        repeat(count) { i ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (8 * dp).toInt() }
            }

            val tvNum = TextView(this).apply {
                text = "${i + 1}"
                textSize = 18f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#4A7C59"))
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    (36 * dp).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }

            val tvSlot = TextView(this).apply {
                tag = "slot_$i"
                text = "탭해서 여기에 배치하세요"
                textSize = 16f
                setTextColor(Color.parseColor("#B0A898"))
                gravity = Gravity.CENTER
                setPadding((12 * dp).toInt(), (14 * dp).toInt(), (12 * dp).toInt(), (14 * dp).toInt())
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                background = emptySlotBg()
                setOnClickListener { removeSlot(i) }
            }

            row.addView(tvNum)
            row.addView(tvSlot)
            layoutSlots.addView(row)
        }
    }

    private fun renderOptions() {
        layoutOptions.removeAllViews()
        val dp = resources.displayMetrics.density
        shuffledOptions.forEachIndexed { idx, text ->
            val btn = TextView(this).apply {
                tag = "opt_$idx"
                this.text = text
                textSize = 17f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#2A2520"))
                gravity = Gravity.CENTER
                setPadding((16 * dp).toInt(), (16 * dp).toInt(), (16 * dp).toInt(), (16 * dp).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (8 * dp).toInt() }
                background = optionBg(active = true)
                isClickable = true
                isFocusable = true
                setOnClickListener { selectOption(text, this) }
            }
            layoutOptions.addView(btn)
        }
    }

    private fun selectOption(text: String, view: TextView) {
        if (userOrder.contains(text)) return
        userOrder.add(text)

        val slotIdx = userOrder.size - 1
        val row = layoutSlots.getChildAt(slotIdx) as? LinearLayout ?: return
        val slotTv = row.getChildAt(1) as? TextView ?: return
        slotTv.text = text
        slotTv.setTextColor(Color.parseColor("#2A2520"))
        slotTv.background = filledSlotBg()

        view.alpha = 0.35f
        view.isClickable = false

        if (userOrder.size == shuffledOptions.size) btnConfirm.isEnabled = true
    }

    private fun removeSlot(slotIdx: Int) {
        if (slotIdx >= userOrder.size) return
        val removed = userOrder.removeAt(slotIdx)

        for (i in 0 until layoutOptions.childCount) {
            val v = layoutOptions.getChildAt(i) as? TextView ?: continue
            if (v.text == removed) { v.alpha = 1f; v.isClickable = true; break }
        }
        refreshSlots()
        btnConfirm.isEnabled = false
    }

    private fun refreshSlots() {
        val dp = resources.displayMetrics.density
        for (i in 0 until layoutSlots.childCount) {
            val row = layoutSlots.getChildAt(i) as? LinearLayout ?: continue
            val slotTv = row.getChildAt(1) as? TextView ?: continue
            if (i < userOrder.size) {
                slotTv.text = userOrder[i]
                slotTv.setTextColor(Color.parseColor("#2A2520"))
                slotTv.background = filledSlotBg()
            } else {
                slotTv.text = "탭해서 여기에 배치하세요"
                slotTv.setTextColor(Color.parseColor("#B0A898"))
                slotTv.background = emptySlotBg()
            }
        }
    }

    private fun confirmAnswer() {
        val correct = questions[currentIndex].options
        val isCorrect = userOrder == correct
        if (isCorrect) {
            correctCount++
            consecutiveCorrect++
            vibrateCorrect()
        } else {
            consecutiveCorrect = 0
            vibrateWrong()
        }

        val praiseCards = if (isCorrect) ExpManager.addExp(this, 10) else emptyList()
        val titleCards  = TitleManager.recordAnswer(this, isCorrect, consecutiveCorrect)
            .map { ExpManager.PraiseCard("칭호 획득!", "「$it」\n칭호를 얻었어요!", "🏅", it) }
        val allCards = praiseCards + titleCards
        playAnswerSounds(isCorrect, consecutiveCorrect, praiseCards, titleCards)
        if (allCards.isNotEmpty()) {
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                if (!isFinishing && !isDestroyed) PraiseCardDialog.showAll(this, allCards)
            }, 700)
        }

        val dp = resources.displayMetrics.density
        for (i in 0 until layoutSlots.childCount) {
            val row = layoutSlots.getChildAt(i) as? LinearLayout ?: continue
            val slotTv = row.getChildAt(1) as? TextView ?: continue
            val ok = i < userOrder.size && i < correct.size && userOrder[i] == correct[i]
            slotTv.background = GradientDrawable().apply {
                setColor(if (ok) Color.parseColor("#E8F5EC") else Color.parseColor("#FDECEA"))
                cornerRadius = 12 * dp
                setStroke((2 * dp).toInt(), if (ok) Color.parseColor("#4A7C59") else Color.parseColor("#C05050"))
            }
        }

        if (isCorrect) {
            tvFeedbackText.text = "정답이에요! 🎉"
            tvFeedbackText.setTextColor(Color.parseColor("#1A5A2A"))
            layoutResultFeedback.setBackgroundResource(R.drawable.bg_result_correct)
        } else {
            tvFeedbackText.text = "아쉬워요. 다시 도전해봐요!"
            tvFeedbackText.setTextColor(Color.parseColor("#C62828"))
            layoutResultFeedback.setBackgroundResource(R.drawable.bg_result_wrong)
        }
        layoutResultFeedback.visibility = android.view.View.VISIBLE
        questionAnswered = true
        btnConfirm.text      = if (currentIndex < questions.size - 1) "다음 문제" else "결과 보기"
        btnConfirm.isEnabled = true
    }

    private fun showFinalResult() {
        val total = questions.size
        ScoreManager.addQuizScore(this, "언어 능력", correctCount, total)
        AlertDialog.Builder(this)
            .setTitle("결과")
            .setMessage("${total}문제 중 ${correctCount}개 맞히셨어요!\n수고하셨어요 😊")
            .setPositiveButton("홈으로") { _, _ ->
                startActivity(Intent(this, HomeActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP
                })
                finish()
            }
            .setCancelable(false)
            .show()
    }

    // ── 배경 헬퍼 ─────────────────────────────────────────────
    private fun emptySlotBg(): GradientDrawable {
        val dp = resources.displayMetrics.density
        return GradientDrawable().apply {
            setColor(Color.parseColor("#F5F0E8"))
            cornerRadius = 12 * dp
            setStroke((1 * dp).toInt(), Color.parseColor("#DDD8D0"))
        }
    }

    private fun filledSlotBg(): GradientDrawable {
        val dp = resources.displayMetrics.density
        return GradientDrawable().apply {
            setColor(Color.parseColor("#E8F5EC"))
            cornerRadius = 12 * dp
            setStroke((1 * dp).toInt(), Color.parseColor("#4A7C59"))
        }
    }

    private fun optionBg(active: Boolean): GradientDrawable {
        val dp = resources.displayMetrics.density
        return GradientDrawable().apply {
            setColor(if (active) Color.WHITE else Color.parseColor("#F0EDE8"))
            cornerRadius = 14 * dp
            setStroke((2 * dp).toInt(), Color.parseColor("#4A7C59"))
        }
    }
}
