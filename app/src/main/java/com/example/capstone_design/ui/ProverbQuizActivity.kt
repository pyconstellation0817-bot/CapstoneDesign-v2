package com.example.capstone_design.ui

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import com.example.capstone_design.R
import com.example.capstone_design.model.QuizQuestion
import com.example.capstone_design.repository.QuizRepository
import android.content.ClipData
import android.view.DragEvent
import android.view.MotionEvent
import androidx.core.view.ViewCompat

class ProverbQuizActivity : BaseActivity() {

    companion object {
        const val KEY_DOMAIN = "domain"
        const val KEY_COGNITIVE_MODE = "cognitive_mode"

        private const val DOMAIN_LANGUAGE = "언어 능력"
        private const val DOMAIN_ORIENTATION = "지남력"
        private const val DOMAIN_MEMORY = "기억력"
        private const val DOMAIN_ATTENTION = "주의력 및 계산"
        private const val DOMAIN_SPATIAL = "시공간 및 구성 능력"
    }

    // 도메인별 테마 색상
    private data class DomainTheme(
        val primaryHex: String,
        val lightHex: String,
        val headerHex: String,
        val instruction: String
    )

    private val themes = mapOf(
        DOMAIN_LANGUAGE    to DomainTheme("#E8A020", "#FFF6E0", "#F5F0E6",
            "빈칸에 알맞은 말을 골라 올려놓으세요"),
        DOMAIN_ORIENTATION to DomainTheme("#4A7C59", "#EAF3EC", "#E8F2EB",
            "알맞은 답을 골라 올려놓으세요"),
        DOMAIN_MEMORY      to DomainTheme("#3A7AB8", "#E3EEF8", "#E3EEF8",
            "알맞은 답을 골라 올려놓으세요"),
        DOMAIN_ATTENTION   to DomainTheme("#7B5EAE", "#F0EBF8", "#EDE8F5",
            "알맞은 답을 골라 올려놓으세요"),
        DOMAIN_SPATIAL     to DomainTheme("#C0563C", "#FAE8E3", "#F8E6E0",
            "알맞은 답을 골라 올려놓으세요"),
        "전체"             to DomainTheme("#1A7A8A", "#E0F4F7", "#D0EEF3",
            "빈칸에 알맞은 말을 골라 올려놓으세요")
    )

    private var isExamMode = false
    private var questions = listOf<QuizQuestion>()
    private var currentIndex = 0
    private var correctCount = 0
    private var earnedExp = 0
    private var answered = false
    private var consecutiveCorrect = 0
    private var maxConsecutive = 0
    private var zoneWord: String? = null
    private var selectedTile: TextView? = null
    private val resultItems = mutableListOf<QuizResultItem>()

    private lateinit var layoutHeader: LinearLayout
    private lateinit var tvTitle: TextView
    private lateinit var tvProgress: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvFormatTag: TextView
    private lateinit var tvQuestionDesc: TextView
    private lateinit var tvQuestionText: TextView
    private lateinit var dropZone1: FrameLayout
    private lateinit var tvDropHint1: TextView
    private lateinit var tile1: TextView
    private lateinit var tile2: TextView
    private lateinit var tile3: TextView
    private lateinit var tile4: TextView
    private lateinit var btnClear: Button
    private lateinit var btnConfirm: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_quiz_proverb)

        setupFontSizeButton()
        bindViews()

        findViewById<android.view.View>(R.id.btnTts).setOnClickListener { speak(tvQuestionText.text.toString()) }
        findViewById<View>(R.id.btnBack).setOnClickListener { confirmExit() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { confirmExit() }
        })

        QuizRepository.load {
            loadQuestions()
            if (questions.isEmpty()) {
                Toast.makeText(this, "문제를 불러올 수 없어요.", Toast.LENGTH_SHORT).show()
                finish()
                return@load
            }
            progressBar.max = questions.size
            setupTileClick()
            setupZoneClick()
            setupTileDrag()
            setupButtons()
            showQuestion(0)
        }
    }

    private fun bindViews() {
        layoutHeader  = findViewById(R.id.layoutHeader)
        tvTitle       = findViewById(R.id.tvTitle)
        tvProgress    = findViewById(R.id.tvProgress)
        progressBar   = findViewById(R.id.progressBar)
        tvFormatTag   = findViewById(R.id.tvFormatTag)
        tvQuestionDesc = findViewById(R.id.tvQuestionDesc)
        tvQuestionText = findViewById(R.id.tvQuestionText)
        dropZone1     = findViewById(R.id.dropZone1)
        tvDropHint1   = findViewById(R.id.tvDropHint1)
        tile1         = findViewById(R.id.tile1)
        tile2         = findViewById(R.id.tile2)
        tile3         = findViewById(R.id.tile3)
        tile4         = findViewById(R.id.tile4)
        btnClear      = findViewById(R.id.btnClear)
        btnConfirm    = findViewById(R.id.btnConfirm)
    }

    private fun loadQuestions() {
        val domain = intent.getStringExtra(KEY_DOMAIN)
        isExamMode = (domain == null || domain == "전체")
        questions = if (!isExamMode) {
            QuizRepository.getByDomain(domain!!)
        } else {
            QuizRepository.getAll().take(30)
        }
    }

    // ── 문제 표시 ────────────────────────────────────────────────────

    private fun showQuestion(index: Int) {
        answered = false
        zoneWord = null
        selectedTile = null

        val q = questions[index]
        applyTheme(if (isExamMode) "전체" else q.domain)
        if (isExamMode) tvTitle.text = "종합 속담 시험"

        tvProgress.text = "${index + 1} / ${questions.size}"
        progressBar.progress = index + 1

        // 언어 능력은 [ ]를 시각적으로 강조
        tvQuestionText.text = if (q.hasBlanks) {
            q.question.replace("[ ]", "【  　  】")
        } else {
            q.question
        }

        resetDropZone()
        resetTiles(q.options)
        btnConfirm.text = "정답 확인"
    }

    private fun applyTheme(domain: String) {
        val theme = themes[domain] ?: themes[DOMAIN_LANGUAGE]!!
        val primary = Color.parseColor(theme.primaryHex)
        val light   = Color.parseColor(theme.lightHex)

        layoutHeader.setBackgroundColor(Color.parseColor(theme.headerHex))
        tvTitle.text = domain
        progressBar.progressTintList = ColorStateList.valueOf(primary)
        tvProgress.setTextColor(primary)
        tvProgress.backgroundTintList = ColorStateList.valueOf(light)
        tvFormatTag.setTextColor(primary)
        tvFormatTag.backgroundTintList = ColorStateList.valueOf(light)
        btnConfirm.backgroundTintList = ColorStateList.valueOf(primary)
        tvQuestionDesc.text = theme.instruction
    }

    private fun resetDropZone() {
        tvDropHint1.text = "여기에 놓으세요"
        tvDropHint1.textSize = 16f
        tvDropHint1.setTextColor(Color.parseColor("#C0B8AE"))
        tvDropHint1.setTypeface(null, Typeface.NORMAL)
        dropZone1.setBackgroundResource(R.drawable.bg_drop_zone)
    }

    private fun resetTiles(options: List<String>) {
        val tiles = listOf(tile1, tile2, tile3, tile4)
        options.forEachIndexed { i, opt ->
            tiles[i].text = opt
            tiles[i].visibility = View.VISIBLE
            tiles[i].setBackgroundResource(R.drawable.bg_word_tile)
            tiles[i].setTextColor(Color.parseColor("#2A2520"))
        }
    }

    // ── 타일 선택 ────────────────────────────────────────────────────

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
    private fun setupTileDrag() {
        listOf(tile1, tile2, tile3, tile4).forEach { tile ->
            tile.setOnTouchListener { view, event ->
                if (event.action == MotionEvent.ACTION_DOWN && !answered) {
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
                DragEvent.ACTION_DRAG_ENTERED -> {
                    dropZone1.alpha = 0.7f
                    true
                }
                DragEvent.ACTION_DRAG_EXITED -> {
                    dropZone1.alpha = 1.0f
                    true
                }
                DragEvent.ACTION_DROP -> {
                    if (answered) return@setOnDragListener false
                    val draggedTile = event.localState as? TextView
                        ?: return@setOnDragListener false
                    draggedTile.alpha = 1.0f
                    dropZone1.alpha = 1.0f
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

    private fun handleZoneTap() {
        if (answered) return

        if (selectedTile != null) {
            val word = selectedTile!!.text.toString()
            zoneWord?.let { restoreWordToTile(it) }   // 기존 단어 반환
            placeWordInZone(word)
            selectedTile!!.visibility = View.INVISIBLE
            deselectTile()
        } else if (zoneWord != null) {
            restoreWordToTile(zoneWord!!)
            resetDropZone()
        }
    }

    private fun placeWordInZone(word: String) {
        tvDropHint1.text = word
        tvDropHint1.textSize = 20f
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
                moveToNext()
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
        val q = questions[currentIndex]
        val isCorrect = (zoneWord == q.answer)
        if (isCorrect) {
            correctCount++
            earnedExp += q.rewardExp
            consecutiveCorrect++
            maxConsecutive = maxOf(maxConsecutive, consecutiveCorrect)
        } else {
            consecutiveCorrect = 0
        }
        resultItems.add(QuizResultItem(q.question, isCorrect))

        val praiseCards = if (isCorrect) ExpManager.addExp(this, q.rewardExp) else emptyList()
        val titleCards  = TitleManager.recordAnswer(this, isCorrect, consecutiveCorrect)
            .map { ExpManager.PraiseCard("칭호 획득!", "「$it」\n칭호를 얻었어요!", "🏅", it) }
        val allCards = praiseCards + titleCards
        playAnswerSounds(isCorrect, consecutiveCorrect, praiseCards, titleCards)
        if (allCards.isNotEmpty()) {
            Handler(Looper.getMainLooper()).postDelayed({
                if (!isFinishing && !isDestroyed) PraiseCardDialog.showAll(this, allCards)
            }, 700)
        }

        if (isCorrect) {
            dropZone1.setBackgroundColor(Color.parseColor("#EAF5EE"))
            Toast.makeText(this, "정답이에요! 🎉", Toast.LENGTH_SHORT).show()
        } else {
            dropZone1.setBackgroundColor(Color.parseColor("#FCECEA"))
            Toast.makeText(this, "아쉬워요. 정답은 「${q.answer}」이에요", Toast.LENGTH_LONG).show()
            // 정답 타일 강조 표시
            listOf(tile1, tile2, tile3, tile4)
                .firstOrNull { it.text == q.answer }
                ?.let {
                    it.visibility = View.VISIBLE
                    it.setBackgroundColor(Color.parseColor("#EAF5EE"))
                    it.setTextColor(Color.parseColor("#1E5C35"))
                }
        }

        btnConfirm.text = if (currentIndex < questions.size - 1) "다음 문제" else "결과 보기"
    }

    private fun moveToNext() {
        currentIndex++
        if (currentIndex < questions.size) {
            showQuestion(currentIndex)
        } else {
            showResult()
        }
    }

    private fun showResult() {
        if (intent.getBooleanExtra(KEY_COGNITIVE_MODE, false)) {
            val domain = intent.getStringExtra(KEY_DOMAIN) ?: ""
            ScoreManager.saveScore(this, domain, correctCount, questions.size)
            AlertDialog.Builder(this)
                .setTitle("영역 완료! 🎉")
                .setMessage("${questions.size}문제 중 ${correctCount}개 맞혔어요")
                .setPositiveButton("돌아가기") { _, _ -> finish() }
                .setCancelable(false)
                .show()
        } else {
            val scoreDomain = if (isExamMode) "언어 능력" else intent.getStringExtra(KEY_DOMAIN) ?: "언어 능력"
            ScoreManager.addQuizScore(this, scoreDomain, correctCount, questions.size)
            AchievementManager.checkAndGrant(this, scoreDomain, correctCount)

            val resultIntent = android.content.Intent(this, QuizResultActivity::class.java).apply {
                putExtra(QuizResultActivity.EXTRA_TOTAL, questions.size)
                putExtra(QuizResultActivity.EXTRA_CORRECT, correctCount)
                putExtra(QuizResultActivity.EXTRA_EARNED_EXP, earnedExp)
                putExtra(QuizResultActivity.EXTRA_RESULT_ITEMS, ArrayList(resultItems))
                putExtra(QuizResultActivity.EXTRA_MAX_STREAK, maxConsecutive)
            }

            if (isExamMode) {
                val examCards = TitleManager.recordExamResult(this, correctCount)
                    .map { ExpManager.PraiseCard("칭호 획득!", "「$it」\n칭호를 얻었어요!", "🏅", it) }
                if (examCards.isNotEmpty()) {
                    PraiseCardDialog.showAll(this, examCards) {
                        startActivity(resultIntent)
                        finish()
                    }
                } else {
                    startActivity(resultIntent)
                    finish()
                }
            } else {
                startActivity(resultIntent)
                finish()
            }
        }
    }


    private fun confirmExit() {
        if (currentIndex == 0 && !answered) {
            goHome()
            return
        }
        AlertDialog.Builder(this)
            .setMessage("퀴즈를 종료할까요? 지금까지 푼 문제의 경험치는 저장돼요.")
            .setPositiveButton("종료") { _, _ -> goHome() }
            .setNegativeButton("계속하기", null)
            .show()
    }

    private fun goHome() {
        if (intent.getBooleanExtra(KEY_COGNITIVE_MODE, false)) {
            finish()
            return
        }
        val intent = Intent(this, HomeActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        startActivity(intent)
        finish()
    }
}
