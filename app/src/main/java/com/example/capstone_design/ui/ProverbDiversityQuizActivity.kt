package com.example.capstone_design.ui

import android.content.ClipData
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.DragEvent
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import com.example.capstone_design.R
import com.example.capstone_design.model.ProverbMode
import com.example.capstone_design.repository.ProverbRepository

class ProverbDiversityQuizActivity : BaseActivity() {

    private data class Entry(val mode: ProverbMode, val term: String)

    private var entries       = listOf<Entry>()
    private var currentIndex       = 0
    private var correctCount       = 0
    private var earnedExp          = 0
    private var consecutiveCorrect = 0
    private var answered           = false
    private var zoneWord: String? = null
    private var zoneTileIndex = -1
    private var selectedTile: TextView? = null
    private val resultItems   = mutableListOf<QuizResultItem>()

    private lateinit var tvProgress:    TextView
    private lateinit var tvQuestionText: TextView
    private lateinit var tvFormatTag:   TextView
    private lateinit var progressBar:   ProgressBar
    private lateinit var dropZone1:     FrameLayout
    private lateinit var tvDropHint1:   TextView
    private lateinit var btnClear:      Button
    private lateinit var btnConfirm:    Button
    private val tiles = arrayOfNulls<TextView>(4)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_proverb_diversity_quiz)
        setupFontSizeButton()
        bindViews()

        btnClear.setOnClickListener   { if (!answered) clearZone() }
        btnConfirm.setOnClickListener { onConfirmClick() }
        findViewById<android.view.View>(R.id.btnTts).setOnClickListener { speak(tvQuestionText.text.toString()) }
        findViewById<View>(R.id.btnBack).setOnClickListener { confirmExit() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { confirmExit() }
        })

        ProverbRepository.getInstance().load { items ->
            entries = items.flatMap { item ->
                item.modes.map { mode -> Entry(mode, item.content.term) }
            }.shuffled()
            if (entries.isEmpty()) {
                Toast.makeText(this, "문제를 불러올 수 없어요.", Toast.LENGTH_SHORT).show()
                finish()
                return@load
            }
            progressBar.max = entries.size
            setupTileDrag()
            showEntry(0)
        }
    }

    private fun bindViews() {
        tvProgress     = findViewById(R.id.tvProgress)
        tvQuestionText = findViewById(R.id.tvQuestionText)
        tvFormatTag    = findViewById(R.id.tvFormatTag)
        progressBar    = findViewById(R.id.progressBar)
        dropZone1      = findViewById(R.id.dropZone1)
        tvDropHint1    = findViewById(R.id.tvDropHint1)
        btnClear       = findViewById(R.id.btnClear)
        btnConfirm     = findViewById(R.id.btnConfirm)
        tiles[0] = findViewById(R.id.tile1)
        tiles[1] = findViewById(R.id.tile2)
        tiles[2] = findViewById(R.id.tile3)
        tiles[3] = findViewById(R.id.tile4)

        tiles.forEachIndexed { i, tile ->
            tile?.setOnClickListener { if (!answered) onTileClick(i) }
        }
        dropZone1.setOnClickListener   { if (!answered) onZoneTap() }
        tvDropHint1.setOnClickListener { if (!answered) onZoneTap() }
    }

    private fun setupTileDrag() {
        tiles.forEachIndexed { i, tile ->
            tile?.setOnLongClickListener { v ->
                if (answered) return@setOnLongClickListener false
                val clip   = ClipData.newPlainText("tile", (v as TextView).text)
                val shadow = View.DragShadowBuilder(v)
                ViewCompat.startDragAndDrop(v, clip, shadow, i, 0)
                v.alpha = 0.4f
                true
            }
        }

        dropZone1.setOnDragListener { _, event ->
            when (event.action) {
                DragEvent.ACTION_DRAG_ENTERED -> { dropZone1.alpha = 0.7f; true }
                DragEvent.ACTION_DRAG_EXITED  -> { dropZone1.alpha = 1f;   true }
                DragEvent.ACTION_DROP -> {
                    if (answered) return@setOnDragListener false
                    val idx  = event.localState as? Int ?: return@setOnDragListener false
                    val tile = tiles[idx] ?: return@setOnDragListener false
                    tile.alpha = 1f
                    dropZone1.alpha = 1f
                    zoneWord?.let { restoreWordToTile(it) }
                    placeInZone(tile.text.toString(), idx)
                    tile.visibility = View.INVISIBLE
                    selectedTile = null
                    true
                }
                DragEvent.ACTION_DRAG_ENDED -> {
                    (event.localState as? Int)?.let { tiles[it]?.alpha = 1f }
                    dropZone1.alpha = 1f
                    true
                }
                else -> true
            }
        }
    }

    private fun showEntry(index: Int) {
        currentIndex  = index
        answered      = false
        zoneWord      = null
        zoneTileIndex = -1
        selectedTile  = null

        val (mode, _) = entries[index]
        tvProgress.text = "${index + 1} / ${entries.size}"
        progressBar.progress = index + 1
        tvQuestionText.text  = mode.question
        btnConfirm.text      = "정답 확인"
        btnConfirm.isEnabled = false

        tvFormatTag.text = when (mode.type) {
            "속담_빈칸채우기" -> "빈칸 채우기"
            "그림맞추기"     -> "그림 맞추기"
            else             -> "사지선다"
        }

        resetDropZone()
        resetTiles(mode)
    }

    private fun resetDropZone() {
        tvDropHint1.text = "여기에 놓으세요"
        tvDropHint1.textSize = 16f
        tvDropHint1.setTextColor(Color.parseColor("#C0B8AE"))
        tvDropHint1.setTypeface(null, Typeface.NORMAL)
        dropZone1.setBackgroundResource(R.drawable.bg_drop_zone)
    }

    private fun resetTiles(mode: ProverbMode) {
        val options = when {
            mode.options.isNotEmpty()      -> mode.options
            mode.imageOptions.isNotEmpty() -> mode.imageOptions.mapIndexed { i, _ -> "사진 ${i + 1}" }
            else                            -> listOf("①", "②", "③", "④")
        }
        options.forEachIndexed { i, text ->
            tiles[i]?.apply {
                this.text = text
                visibility = View.VISIBLE
                setBackgroundResource(R.drawable.bg_word_tile)
                setTextColor(Color.parseColor("#2A2520"))
                alpha = 1f
            }
        }
        for (i in options.size until 4) tiles[i]?.visibility = View.GONE
    }

    private fun onTileClick(index: Int) {
        val tile = tiles[index] ?: return
        if (tile.visibility != View.VISIBLE) return

        if (selectedTile == tile) {
            tile.setBackgroundResource(R.drawable.bg_word_tile)
            selectedTile = null
        } else {
            selectedTile?.setBackgroundResource(R.drawable.bg_word_tile)
            selectedTile = tile
            tile.setBackgroundColor(Color.parseColor("#FFE082"))
        }
    }

    private fun onZoneTap() {
        if (selectedTile != null) {
            val tileIdx = tiles.indexOfFirst { it == selectedTile }
            zoneWord?.let { restoreWordToTile(it) }
            placeInZone(selectedTile!!.text.toString(), tileIdx)
            selectedTile!!.visibility = View.INVISIBLE
            selectedTile?.setBackgroundResource(R.drawable.bg_word_tile)
            selectedTile = null
        } else if (zoneWord != null) {
            restoreWordToTile(zoneWord!!)
            resetDropZone()
            btnConfirm.isEnabled = false
        }
    }

    private fun placeInZone(word: String, tileIdx: Int) {
        tvDropHint1.text = word
        tvDropHint1.textSize = 20f
        tvDropHint1.setTextColor(Color.parseColor("#2A2520"))
        tvDropHint1.setTypeface(null, Typeface.BOLD)
        zoneWord      = word
        zoneTileIndex = tileIdx
        btnConfirm.isEnabled = true
    }

    private fun restoreWordToTile(word: String) {
        tiles.firstOrNull { it?.text == word }?.apply {
            visibility = View.VISIBLE
            setBackgroundResource(R.drawable.bg_word_tile)
            alpha = 1f
        }
        zoneWord      = null
        zoneTileIndex = -1
    }

    private fun clearZone() {
        selectedTile?.setBackgroundResource(R.drawable.bg_word_tile)
        selectedTile = null
        zoneWord?.let { restoreWordToTile(it) }
        resetDropZone()
        btnConfirm.isEnabled = false
    }

    private fun onConfirmClick() {
        if (!answered) {
            if (zoneWord == null) {
                Toast.makeText(this, "보기를 먼저 골라주세요 😊", Toast.LENGTH_SHORT).show()
                return
            }
            checkAnswer()
        } else {
            nextEntry()
        }
    }

    private fun checkAnswer() {
        answered = true
        val mode = entries[currentIndex].mode

        val isCorrect = when (mode.type) {
            "그림맞추기" -> zoneTileIndex == mode.answerIndex
            else         -> zoneWord == mode.answerText
        }
        if (isCorrect) {
            correctCount++
            earnedExp += 10
            consecutiveCorrect++
        } else {
            consecutiveCorrect = 0
        }
        resultItems.add(QuizResultItem(mode.question, isCorrect))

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

        if (isCorrect) {
            dropZone1.setBackgroundColor(Color.parseColor("#EAF5EE"))
            Toast.makeText(this, "정답이에요! 🎉", Toast.LENGTH_SHORT).show()
        } else {
            dropZone1.setBackgroundColor(Color.parseColor("#FCECEA"))
            val correctText = when (mode.type) {
                "그림맞추기" -> tiles.getOrNull(mode.answerIndex)?.text?.toString() ?: ""
                else         -> mode.answerText
            }
            Toast.makeText(this, "아쉬워요. 정답은 「${correctText}」이에요", Toast.LENGTH_LONG).show()
            val correctIdx = if (mode.type == "그림맞추기") mode.answerIndex
                             else tiles.indexOfFirst { it?.text == mode.answerText }
            tiles.getOrNull(correctIdx)?.apply {
                visibility = View.VISIBLE
                setBackgroundColor(Color.parseColor("#EAF5EE"))
                setTextColor(Color.parseColor("#1E5C35"))
            }
        }

        btnConfirm.text     = if (currentIndex < entries.size - 1) "다음 문제" else "결과 보기"
        btnConfirm.isEnabled = true
    }

    private fun nextEntry() {
        val next = currentIndex + 1
        if (next < entries.size) {
            showEntry(next)
        } else {
            startActivity(
                android.content.Intent(this, QuizResultActivity::class.java).apply {
                    putExtra(QuizResultActivity.EXTRA_TOTAL, entries.size)
                    putExtra(QuizResultActivity.EXTRA_CORRECT, correctCount)
                    putExtra(QuizResultActivity.EXTRA_EARNED_EXP, earnedExp)
                    putExtra(QuizResultActivity.EXTRA_RESULT_ITEMS, ArrayList(resultItems))
                }
            )
            finish()
        }
    }

    private fun confirmExit() {
        if (currentIndex == 0 && !answered) { finish(); return }
        AlertDialog.Builder(this)
            .setMessage("퀴즈를 종료할까요? 지금까지 푼 문제의 경험치는 저장돼요.")
            .setPositiveButton("종료") { _, _ -> finish() }
            .setNegativeButton("계속하기", null)
            .show()
    }
}
