package com.example.capstone_design.ui

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import com.example.capstone_design.R
import com.example.capstone_design.model.FocusGame
import com.example.capstone_design.repository.FocusGameRepository

class JipJungQuizActivity : BaseActivity() {

    private lateinit var tvTarget:           TextView
    private lateinit var tvProgress:         TextView
    private lateinit var progressBar:        ProgressBar
    private lateinit var gridNumbers:        LinearLayout
    private lateinit var layoutResultFeedback: android.view.View
    private lateinit var tvFeedbackText:     TextView
    private lateinit var btnConfirm:         Button

    private var questions: List<FocusGame> = emptyList()
    private var currentIndex       = 0
    private var correctCount       = 0
    private var earnedExp          = 0
    private var consecutiveCorrect = 0
    private var maxConsecutive     = 0
    private var answered           = false
    private var selectedCell: TextView? = null
    private var selectedValue: String?  = null
    private val resultItems        = mutableListOf<QuizResultItem>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_quiz_jipjung)
        setupFontSizeButton()

        tvTarget             = findViewById(R.id.tvTarget)
        tvProgress           = findViewById(R.id.tvProgress)
        progressBar          = findViewById(R.id.progressBar)
        gridNumbers          = findViewById(R.id.gridNumbers)
        layoutResultFeedback = findViewById(R.id.layoutResultFeedback)
        tvFeedbackText       = findViewById(R.id.tvFeedbackText)
        btnConfirm           = findViewById(R.id.btnConfirm)

        findViewById<android.view.View>(R.id.btnBack).setOnClickListener { goHome() }
        findViewById<android.view.View>(R.id.btnTts).setOnClickListener { speak("${tvTarget.text}을 찾아보세요") }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { goHome() }
        })

        btnConfirm.setOnClickListener {
            if (!answered) confirmAnswer()
            else           nextQuestion()
        }

        FocusGameRepository.load {
            questions = FocusGameRepository.getAll().shuffled().take(15)
            if (questions.isNotEmpty()) {
                showQuestion(0)
            } else {
                Toast.makeText(this, "문제를 불러올 수 없어요.", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    private fun showQuestion(index: Int) {
        answered      = false
        selectedCell  = null
        selectedValue = null

        layoutResultFeedback.visibility = android.view.View.GONE
        btnConfirm.text      = "정답 확인"
        btnConfirm.isEnabled = false

        val q = questions[index]
        tvProgress.text      = "${index + 1} / ${questions.size}"
        progressBar.progress = (index + 1) * 100 / questions.size
        tvTarget.text        = q.target

        buildGrid(q.target, q.base, q.gridSize)
    }

    // ── 그리드 생성 (TextView 셀 사용) ──────────────────────────────────

    private fun buildGrid(target: String, base: String, gridSize: Int) {
        gridNumbers.removeAllViews()
        val items    = generateDistractors(target, base, gridSize)
        val cellTextSize = when {
            gridSize <= 4 -> 20f
            gridSize == 5 -> 16f
            else          -> 13f
        }
        val margin = if (gridSize <= 4) dpToPx(4) else dpToPx(2)

        items.chunked(gridSize).forEach { row ->
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
                )
            }
            row.forEach { item ->
                val cell = TextView(this).apply {
                    text      = item
                    textSize  = cellTextSize
                    typeface  = Typeface.DEFAULT_BOLD
                    gravity   = Gravity.CENTER
                    setTextColor(Color.parseColor("#1A1814"))
                    setBackgroundResource(R.drawable.bg_grid_cell_normal)
                    layoutParams = LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.MATCH_PARENT, 1f
                    ).apply { setMargins(margin, margin, margin, margin) }
                    setOnClickListener { if (!answered) onCellTapped(this, item) }
                }
                rowLayout.addView(cell)
            }
            gridNumbers.addView(rowLayout)
        }
    }

    private fun onCellTapped(cell: TextView, value: String) {
        // 이미 선택된 셀을 다시 탭 → 선택 해제
        if (selectedCell == cell) {
            cell.setBackgroundResource(R.drawable.bg_grid_cell_normal)
            cell.setTextColor(Color.parseColor("#1A1814"))
            selectedCell  = null
            selectedValue = null
            btnConfirm.isEnabled = false
            return
        }
        // 기존 선택 해제
        selectedCell?.setBackgroundResource(R.drawable.bg_grid_cell_normal)
        selectedCell?.setTextColor(Color.parseColor("#1A1814"))

        // 새 셀 선택
        cell.setBackgroundResource(R.drawable.bg_grid_cell_selected)
        cell.setTextColor(Color.parseColor("#2A2520"))
        selectedCell  = cell
        selectedValue = value
        btnConfirm.isEnabled = true
    }

    // ── 정답 확인 ────────────────────────────────────────────────────────

    private fun confirmAnswer() {
        if (selectedValue == null) {
            Toast.makeText(this, "숫자를 먼저 선택하세요 😊", Toast.LENGTH_SHORT).show()
            return
        }

        answered = true
        val target    = questions[currentIndex].target
        val isCorrect = (selectedValue == target)

        resultItems.add(QuizResultItem("숫자 $target 찾기", isCorrect))

        if (isCorrect) {
            correctCount++
            earnedExp += 10
            consecutiveCorrect++
            maxConsecutive = maxOf(maxConsecutive, consecutiveCorrect)
            selectedCell?.setBackgroundColor(Color.parseColor("#3D9A60"))
            selectedCell?.setTextColor(Color.WHITE)
            tvFeedbackText.text = "정답이에요! 🎉"
            layoutResultFeedback.setBackgroundResource(R.drawable.bg_result_correct)
            vibrateCorrect()
        } else {
            consecutiveCorrect = 0
            selectedCell?.setBackgroundColor(Color.parseColor("#D9534F"))
            selectedCell?.setTextColor(Color.WHITE)
            highlightCorrectCell(target)
            tvFeedbackText.text = "아쉬워요. 정답은 「$target」이에요"
            layoutResultFeedback.setBackgroundResource(R.drawable.bg_result_wrong)
            vibrateWrong()
        }

        val praiseCards = if (isCorrect) ExpManager.addExp(this, 10) else emptyList()
        val titleCards  = TitleManager.recordAnswer(this, isCorrect, consecutiveCorrect)
            .map { ExpManager.PraiseCard("칭호 획득!", "「$it」\n칭호를 얻었어요!", "🏅", it) }
        val allCards = praiseCards + titleCards
        playAnswerSounds(isCorrect, consecutiveCorrect, praiseCards, titleCards)
        if (allCards.isNotEmpty()) {
            Handler(Looper.getMainLooper()).postDelayed({
                if (!isFinishing && !isDestroyed) PraiseCardDialog.showAll(this, allCards)
            }, 700)
        }

        layoutResultFeedback.visibility = android.view.View.VISIBLE
        btnConfirm.text      = if (currentIndex < questions.size - 1) "다음 문제" else "결과 보기"
        btnConfirm.isEnabled = true
    }

    private fun highlightCorrectCell(target: String) {
        for (i in 0 until gridNumbers.childCount) {
            val row = gridNumbers.getChildAt(i) as? LinearLayout ?: continue
            for (j in 0 until row.childCount) {
                val cell = row.getChildAt(j) as? TextView ?: continue
                if (cell.text == target) {
                    cell.setBackgroundColor(Color.parseColor("#EAF5EE"))
                    cell.setTextColor(Color.parseColor("#1E5C35"))
                    return
                }
            }
        }
    }

    private fun nextQuestion() {
        currentIndex++
        if (currentIndex < questions.size) showQuestion(currentIndex)
        else showResult()
    }

    private fun showResult() {
        startActivity(
            android.content.Intent(this, QuizResultActivity::class.java).apply {
                putExtra(QuizResultActivity.EXTRA_TOTAL, questions.size)
                putExtra(QuizResultActivity.EXTRA_CORRECT, correctCount)
                putExtra(QuizResultActivity.EXTRA_EARNED_EXP, earnedExp)
                putExtra(QuizResultActivity.EXTRA_RESULT_ITEMS, ArrayList(resultItems))
                putExtra(QuizResultActivity.EXTRA_MAX_STREAK, maxConsecutive)
            }
        )
        finish()
    }

    // ── 보조 ─────────────────────────────────────────────────────────────

    private fun generateDistractors(target: String, base: String, gridSize: Int): List<String> {
        val count = gridSize * gridSize
        val fill = when {
            base.isNotEmpty() && base != target -> base
            target.toIntOrNull() != null -> {
                val n = target.toInt().let { if (it > 50) it - 11 else it + 11 }
                String.format("%02d", n)
            }
            else -> {
                val c = target.firstOrNull()?.code ?: 0xAC00
                val adj = if (c > 0xAC00) c - 1 else c + 1
                String(charArrayOf(adj.toChar()))
            }
        }
        val items = MutableList(count) { fill }
        items[(0 until count).random()] = target
        return items
    }

    private fun dpToPx(dp: Int): Int =
        (dp * resources.displayMetrics.density).toInt()

    private fun goHome() {
        startActivity(Intent(this, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        })
        finish()
    }
}
