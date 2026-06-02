package com.example.capstone_design.ui

import android.content.ClipData
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.DragEvent
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.core.view.ViewCompat
import com.example.capstone_design.R
import com.example.capstone_design.model.QuizQuestion
import com.example.capstone_design.repository.QuizRepository

class QuizActivity : BaseActivity() {

    companion object {
        const val KEY_CATEGORY = "category"
        const val KEY_COUNT    = "count"
    }

    private var questions          = listOf<QuizQuestion>()
    private var shuffledOptions    = listOf<String>()
    private var currentIndex       = 0
    private var correctCount       = 0
    private var earnedExp          = 0
    private var consecutiveCorrect = 0
    private var maxConsecutive     = 0
    private var answered           = false
    private var zoneWord: String?  = null
    private var selectedTile: TextView? = null
    private val resultItems        = mutableListOf<QuizResultItem>()

    private lateinit var tvProgress:     TextView
    private lateinit var tvQuestionText: TextView
    private lateinit var progressBar:    ProgressBar
    private lateinit var dropZone1:      FrameLayout
    private lateinit var tvDropHint1:    TextView
    private lateinit var btnClear:       Button
    private lateinit var btnConfirm:     Button
    private lateinit var tile1: TextView
    private lateinit var tile2: TextView
    private lateinit var tile3: TextView
    private lateinit var tile4: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_quiz)

        setupFontSizeButton()
        bindViews()

        findViewById<android.view.View>(R.id.btnTts).setOnClickListener { speak(tvQuestionText.text.toString()) }
        findViewById<View>(R.id.btnBack).setOnClickListener { goHome() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { goHome() }
        })

        QuizRepository.load {
            loadQuestions()
            if (questions.isNotEmpty()) {
                progressBar.max = questions.size
                setupTileClick()
                setupZoneClick()
                setupTileDrag()
                setupButtons()
                showQuestion(0)
            } else {
                Toast.makeText(this, "문제를 불러올 수 없어요.", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    private fun bindViews() {
        tvProgress     = findViewById(R.id.tvProgress)
        tvQuestionText = findViewById(R.id.tvQuestionText)
        progressBar    = findViewById(R.id.progressBar)
        dropZone1      = findViewById(R.id.dropZone1)
        tvDropHint1    = findViewById(R.id.tvDropHint1)
        btnClear       = findViewById(R.id.btnClear)
        btnConfirm     = findViewById(R.id.btnConfirm)
        tile1          = findViewById(R.id.tile1)
        tile2          = findViewById(R.id.tile2)
        tile3          = findViewById(R.id.tile3)
        tile4          = findViewById(R.id.tile4)
    }

    private fun loadQuestions() {
        val category = intent.getStringExtra(KEY_CATEGORY)
        val count    = intent.getIntExtra(KEY_COUNT, 10)
        questions = when {
            category == "전체" || category == null -> QuizRepository.getBalancedSet(count)
            else -> QuizRepository.getByDomain(category, count)
        }
    }

    // ── 문제 표시 ────────────────────────────────────────────────────

    private fun showQuestion(index: Int) {
        answered     = false
        zoneWord     = null
        selectedTile = null

        val q = questions[index]
        shuffledOptions = q.options.shuffled()

        tvProgress.text      = "${index + 1} / ${questions.size}"
        progressBar.progress = index + 1
        tvQuestionText.text  = q.question
        btnConfirm.text      = "정답 확인"

        resetDropZone()
        resetTiles()
    }

    private fun resetDropZone() {
        tvDropHint1.text = "여기에 놓으세요"
        tvDropHint1.textSize = 18f
        tvDropHint1.setTextColor(Color.parseColor("#C0B8AE"))
        tvDropHint1.setTypeface(null, Typeface.NORMAL)
        dropZone1.setBackgroundResource(R.drawable.bg_drop_zone)
    }

    private fun resetTiles() {
        val tiles = listOf(tile1, tile2, tile3, tile4)
        shuffledOptions.forEachIndexed { i, opt ->
            tiles[i].text = opt
            tiles[i].visibility = View.VISIBLE
            tiles[i].setBackgroundResource(R.drawable.bg_word_tile)
            tiles[i].setTextColor(Color.parseColor("#2A2520"))
            tiles[i].alpha = 1f
        }
    }

    // ── 타일 탭 선택 ─────────────────────────────────────────────────

    private fun setupTileClick() {
        listOf(tile1, tile2, tile3, tile4).forEach { tile ->
            tile.setOnClickListener {
                if (answered) return@setOnClickListener
                if (selectedTile == tile) deselectTile() else selectTile(tile)
            }
        }
    }

    private fun selectTile(tile: TextView) {
        deselectTile()
        selectedTile = tile
        tile.setBackgroundColor(Color.parseColor("#FFE082"))
    }

    private fun deselectTile() {
        selectedTile?.setBackgroundResource(R.drawable.bg_word_tile)
        selectedTile = null
    }

    // ── 드롭존 탭 ────────────────────────────────────────────────────

    private fun setupZoneClick() {
        dropZone1.setOnClickListener { handleZoneTap() }
        tvDropHint1.setOnClickListener { handleZoneTap() }
    }

    private fun handleZoneTap() {
        if (answered) return
        if (selectedTile != null) {
            val word = selectedTile!!.text.toString()
            zoneWord?.let { restoreWordToTile(it) }
            placeWordInZone(word)
            selectedTile!!.visibility = View.INVISIBLE
            deselectTile()
        } else if (zoneWord != null) {
            restoreWordToTile(zoneWord!!)
            resetDropZone()
        }
    }

    // ── 드래그 홀드 드롭 ─────────────────────────────────────────────

    private fun setupTileDrag() {
        listOf(tile1, tile2, tile3, tile4).forEach { tile ->
            tile.setOnTouchListener { view, event ->
                if (event.action == android.view.MotionEvent.ACTION_DOWN && !answered) {
                    val clip   = ClipData.newPlainText("tile", (view as TextView).text)
                    val shadow = View.DragShadowBuilder(view)
                    ViewCompat.startDragAndDrop(view, clip, shadow, view, 0)
                    view.alpha = 0.4f
                    true
                } else false
            }
        }

        dropZone1.setOnDragListener { _, event ->
            when (event.action) {
                DragEvent.ACTION_DRAG_ENTERED -> { dropZone1.alpha = 0.7f; true }
                DragEvent.ACTION_DRAG_EXITED  -> { dropZone1.alpha = 1.0f; true }
                DragEvent.ACTION_DROP -> {
                    if (answered) return@setOnDragListener false
                    val draggedTile = event.localState as? TextView
                        ?: return@setOnDragListener false
                    draggedTile.alpha = 1.0f
                    dropZone1.alpha   = 1.0f
                    val word = draggedTile.text.toString()
                    zoneWord?.let { restoreWordToTile(it) }
                    placeWordInZone(word)
                    draggedTile.visibility = View.INVISIBLE
                    selectedTile = null
                    true
                }
                DragEvent.ACTION_DRAG_ENDED -> {
                    (event.localState as? View)?.alpha = 1.0f
                    dropZone1.alpha = 1.0f
                    true
                }
                else -> true
            }
        }
    }

    private fun placeWordInZone(word: String) {
        tvDropHint1.text = word
        tvDropHint1.textSize = 22f
        tvDropHint1.setTextColor(Color.parseColor("#2A2520"))
        tvDropHint1.setTypeface(null, Typeface.BOLD)
        zoneWord = word
    }

    private fun restoreWordToTile(word: String) {
        listOf(tile1, tile2, tile3, tile4)
            .firstOrNull { it.text == word }
            ?.let {
                it.visibility = View.VISIBLE
                it.setBackgroundResource(R.drawable.bg_word_tile)
                it.alpha = 1f
            }
        zoneWord = null
    }

    // ── 버튼 ─────────────────────────────────────────────────────────

    private fun setupButtons() {
        btnClear.setOnClickListener {
            if (answered) return@setOnClickListener
            deselectTile()
            zoneWord?.let { restoreWordToTile(it) }
            resetDropZone()
        }

        btnConfirm.setOnClickListener {
            if (answered) {
                nextQuestion()
                return@setOnClickListener
            }
            if (zoneWord == null) {
                Toast.makeText(this, "답을 먼저 올려놓으세요 😊", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            checkAnswer()
        }
    }

    private fun checkAnswer() {
        answered = true
        val q         = questions[currentIndex]
        val isCorrect = (zoneWord == q.answer)

        resultItems.add(QuizResultItem(q.question, isCorrect))

        if (isCorrect) {
            correctCount++
            earnedExp += 10
            consecutiveCorrect++
            maxConsecutive = maxOf(maxConsecutive, consecutiveCorrect)
            if (consecutiveCorrect == 3 || consecutiveCorrect == 5 || consecutiveCorrect % 7 == 0) {
                showFanfare(consecutiveCorrect)
            }
            dropZone1.setBackgroundColor(Color.parseColor("#EAF5EE"))
            Toast.makeText(this, "정답이에요! 🎉", Toast.LENGTH_SHORT).show()
        } else {
            consecutiveCorrect = 0
            dropZone1.setBackgroundColor(Color.parseColor("#FCECEA"))
            Toast.makeText(this, "아쉬워요. 정답은 「${q.answer}」이에요", Toast.LENGTH_LONG).show()
            listOf(tile1, tile2, tile3, tile4)
                .firstOrNull { it.text == q.answer }
                ?.let {
                    it.visibility = View.VISIBLE
                    it.setBackgroundColor(Color.parseColor("#EAF5EE"))
                    it.setTextColor(Color.parseColor("#1E5C35"))
                }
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

        btnConfirm.text = if (currentIndex < questions.size - 1) "다음 문제" else "결과 보기"
    }

    private fun nextQuestion() {
        currentIndex++
        if (currentIndex < questions.size) showQuestion(currentIndex) else showQuizResult()
    }

    // ── 연속 정답 팡파레 ──────────────────────────────────────────────

    private fun showFanfare(streak: Int) {
        val msg = when {
            streak >= 7 -> "🎊 ${streak}문제\n연속 정답!\n최고예요!"
            streak >= 5 -> "🎉 5문제\n연속 정답!\n훌륭하세요!"
            else        -> "✨ 3문제\n연속 정답!\n대단해요!"
        }

        val bg = GradientDrawable().apply {
            setColor(Color.parseColor("#4A7C59"))
            cornerRadius = 36f
        }

        val popup = TextView(this).apply {
            text      = msg
            textSize  = 22f
            gravity   = Gravity.CENTER
            typeface  = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(64, 48, 64, 48)
            background = bg
            elevation  = 24f
            scaleX     = 0f
            scaleY     = 0f
        }

        val root   = findViewById<FrameLayout>(android.R.id.content)
        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        )
        root.addView(popup, params)

        popup.animate().scaleX(1.1f).scaleY(1.1f).setDuration(200)
            .withEndAction {
                popup.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
            }.start()

        vibrate()

        Handler(Looper.getMainLooper()).postDelayed({
            popup.animate().scaleX(0f).scaleY(0f).alpha(0f).setDuration(250)
                .withEndAction { root.removeView(popup) }
                .start()
        }, 1600)
    }

    // ── 결과 ──────────────────────────────────────────────────────────

    private fun showQuizResult() {
        val category = intent.getStringExtra(KEY_CATEGORY) ?: "전체"
        AchievementManager.checkAndGrant(this, category, correctCount)
        ScoreManager.addQuizScore(this, category, correctCount, questions.size)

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

    private fun goHome() {
        startActivity(
            Intent(this, HomeActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
        finish()
    }
}
