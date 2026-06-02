package com.example.capstone_design.ui

import android.content.ClipData
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.DragEvent
import android.view.MotionEvent
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import com.bumptech.glide.Glide
import com.example.capstone_design.R
import com.example.capstone_design.model.InitialAssessmentQuestion
import com.example.capstone_design.repository.InitialAssessmentRepository
import com.example.capstone_design.repository.QuizzesRepository
import com.google.firebase.ktx.Firebase
import com.google.firebase.storage.ktx.storage

class InitialAssessmentQuizActivity : BaseActivity() {

    companion object {
        const val KEY_TYPE   = "quiz_type"
        const val KEY_SOURCE = "source"
        const val SOURCE_INITIAL = "initial_assessment"
        const val SOURCE_QUIZZES = "quizzes"
        const val SOURCE_RANDOM  = "random"
    }

    private lateinit var type: String
    private lateinit var source: String
    private lateinit var questions: List<InitialAssessmentQuestion>
    private var currentIndex = 0
    private var totalScore         = 0
    private var correctCount       = 0
    private var consecutiveCorrect = 0
    private var maxConsecutive     = 0
    private val resultItems        = mutableListOf<QuizResultItem>()

    // ALL 모드: depression/cognitive 분리 집계
    private var cogScore = 0; private var cogMax = 0
    private var depScore = 0; private var depMax = 0

    // 일반 퀴즈 모드: domain별 점수 누적
    private val domainCorrect = mutableMapOf<String, Int>()
    private val domainTotal   = mutableMapOf<String, Int>()

    private lateinit var tvTitle: TextView
    private lateinit var tvProgress: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvQuestion: TextView

    private lateinit var sectionOX: LinearLayout
    private lateinit var sectionImage: LinearLayout
    private lateinit var sectionNumber: LinearLayout
    private lateinit var sectionDrag: LinearLayout
    private lateinit var sectionDepression: LinearLayout
    private lateinit var sectionJipJung: LinearLayout
    private lateinit var sectionDragChoice: LinearLayout

    // 숫자 찾기 (JipJung) 상태
    private lateinit var tvJipJungTarget: TextView
    private lateinit var jipJungGrid: LinearLayout
    private lateinit var btnJipJungConfirm: Button
    private var jipJungSelectedCell: TextView? = null
    private var jipJungSelectedValue: String? = null

    // 순서 맞추기 (DragChoice) 상태
    private lateinit var dragChoiceSlots: LinearLayout
    private lateinit var dragChoiceOptions: LinearLayout
    private lateinit var btnDragChoiceClear: Button
    private lateinit var btnDragChoiceConfirm: Button
    private val dragChoiceUserOrder = mutableListOf<String>()
    private val dragChoiceOptionViews = mutableListOf<TextView>()
    private val dragChoiceSlotViews = mutableListOf<TextView>()

    private lateinit var btnO: LinearLayout
    private lateinit var btnX: LinearLayout

    private val imgOpts = arrayOfNulls<ImageButton>(4)
    private val numOpts = arrayOfNulls<TextView>(4)

    private lateinit var dragDropZone: FrameLayout
    private lateinit var tvDragDropHint: TextView
    private lateinit var btnDragClear: Button
    private lateinit var btnDragConfirm: Button
    private val dragTiles = arrayOfNulls<TextView>(4)
    private var dragZoneWord: String? = null
    private var dragSelectedTile: TextView? = null
    private var currentDragQuestion: InitialAssessmentQuestion? = null
    private var dragAnswered = false

    private val depOpts = arrayOfNulls<Button>(4)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_initial_assessment)
        setupFontSizeButton()

        type   = intent.getStringExtra(KEY_TYPE)   ?: "ALL"
        source = intent.getStringExtra(KEY_SOURCE) ?: SOURCE_INITIAL
        bindViews()
        tvTitle.text = when {
            source == SOURCE_RANDOM -> "랜덤 종합 시험"
            type == "ALL"           -> "인지 기능 검사"
            else                    -> typeToTitle(type)
        }

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }

        loadQuestions { loaded ->
            questions = when {
                source == SOURCE_RANDOM  -> loaded.shuffled().take(30)
                source == SOURCE_QUIZZES -> loaded.shuffled().take(15)
                else                     -> loaded.shuffled()
            }
            if (questions.isEmpty()) {
                AlertDialog.Builder(this)
                    .setTitle("문제 없음")
                    .setMessage(
                        "Firebase에 있는 type 목록:\n" +
                                InitialAssessmentRepository.getDistinctTypes()
                                    .ifEmpty { listOf("(없음)") }.joinToString("\n")
                    )
                    .setPositiveButton("확인") { _, _ -> finish() }
                    .show()
            } else {
                showQuestion(0)
            }
        }
    }

    private fun bindViews() {
        tvTitle           = findViewById(R.id.tvTitle)
        tvProgress        = findViewById(R.id.tvProgress)
        progressBar       = findViewById(R.id.progressBar)
        tvQuestion        = findViewById(R.id.tvQuestion)
        findViewById<android.view.View>(R.id.btnTts).setOnClickListener { speak(tvQuestion.text.toString()) }
        sectionOX         = findViewById(R.id.sectionOX)
        sectionImage      = findViewById(R.id.sectionImage)
        sectionNumber     = findViewById(R.id.sectionNumber)
        sectionDrag       = findViewById(R.id.sectionDrag)
        sectionDepression = findViewById(R.id.sectionDepression)
        sectionJipJung    = findViewById(R.id.sectionJipJung)
        sectionDragChoice = findViewById(R.id.sectionDragChoice)

        tvJipJungTarget   = findViewById(R.id.tvJipJungTarget)
        jipJungGrid       = findViewById(R.id.jipJungGrid)
        btnJipJungConfirm = findViewById(R.id.btnJipJungConfirm)

        dragChoiceSlots   = findViewById(R.id.dragChoiceSlots)
        dragChoiceOptions = findViewById(R.id.dragChoiceOptions)
        btnDragChoiceClear   = findViewById(R.id.btnDragChoiceClear)
        btnDragChoiceConfirm = findViewById(R.id.btnDragChoiceConfirm)

        btnO = findViewById(R.id.btnO)
        btnX = findViewById(R.id.btnX)

        imgOpts[0] = findViewById(R.id.imgOpt0)
        imgOpts[1] = findViewById(R.id.imgOpt1)
        imgOpts[2] = findViewById(R.id.imgOpt2)
        imgOpts[3] = findViewById(R.id.imgOpt3)

        numOpts[0] = findViewById(R.id.numOpt0)
        numOpts[1] = findViewById(R.id.numOpt1)
        numOpts[2] = findViewById(R.id.numOpt2)
        numOpts[3] = findViewById(R.id.numOpt3)

        depOpts[0] = findViewById(R.id.depOpt0)
        depOpts[1] = findViewById(R.id.depOpt1)
        depOpts[2] = findViewById(R.id.depOpt2)
        depOpts[3] = findViewById(R.id.depOpt3)

        dragDropZone   = findViewById(R.id.dragDropZone)
        tvDragDropHint = findViewById(R.id.tvDragDropHint)
        btnDragClear   = findViewById(R.id.btnDragClear)
        btnDragConfirm = findViewById(R.id.btnDragConfirm)
        dragTiles[0]   = findViewById(R.id.dragTile1)
        dragTiles[1]   = findViewById(R.id.dragTile2)
        dragTiles[2]   = findViewById(R.id.dragTile3)
        dragTiles[3]   = findViewById(R.id.dragTile4)
    }

    private fun showQuestion(index: Int) {
        currentIndex = index
        val q = questions[index]

        progressBar.progress = ((index + 1) * 100) / questions.size
        tvProgress.text      = "${index + 1} / ${questions.size}"
        tvQuestion.text      = q.question

        dragZoneWord        = null
        dragSelectedTile    = null
        currentDragQuestion = null
        dragAnswered        = false

        listOf(sectionOX, sectionImage, sectionNumber, sectionDrag, sectionDepression, sectionJipJung, sectionDragChoice)
            .forEach { it.visibility = View.GONE }

        when (q.type.lowercase()) {
            "ox"                   -> setupOX(q)
            "image"                -> setupImage(q)
            "number"               -> setupJipJung(q)
            "drag"                 -> setupDrag(q)
            "depression",
            "cognitive"            -> setupDepression(q)
            "dragchoice"           -> setupDragChoice(q)
        }
    }

    // ── OX ───────────────────────────────────────────────────────────

    private fun setupOX(q: InitialAssessmentQuestion) {
        sectionOX.visibility = View.VISIBLE
        btnO.setOnClickListener { checkAnswer("O", q) }
        btnX.setOnClickListener { checkAnswer("X", q) }
    }

    // ── Image ─────────────────────────────────────────────────────────

    private fun setupImage(q: InitialAssessmentQuestion) {
        sectionImage.visibility = View.VISIBLE
        val storageRef = Firebase.storage("gs://capstone08-87a5d.firebasestorage.app").reference

        q.options.forEachIndexed { i, filename ->
            val btn = imgOpts[i] ?: return@forEachIndexed
            btn.visibility = View.VISIBLE
            storageRef.child(filename).downloadUrl
                .addOnSuccessListener { uri ->
                    Glide.with(this)
                        .load(uri)
                        .override(400, 400)
                        .fitCenter()
                        .into(btn)
                }
            btn.setOnClickListener { checkImageAnswer(filename, q) }
        }
        for (i in q.options.size..3) imgOpts[i]?.visibility = View.INVISIBLE

        // 셀을 정사각형으로
        sectionImage.post {
            val density = resources.displayMetrics.density
            val cellWidth = (sectionImage.width -
                    (16 * 2 * density).toInt() -
                    (4 * 2 * density).toInt()) / 2
            for (rowIdx in 0..1) {
                val row = sectionImage.getChildAt(rowIdx) as? LinearLayout ?: continue
                val lp = row.layoutParams
                lp.height = cellWidth
                row.layoutParams = lp
            }
        }
    }

    private fun checkImageAnswer(userAnswer: String, q: InitialAssessmentQuestion) {
        imgOpts.forEach { it?.isEnabled = false }

        val isCorrect = userAnswer.trim().equals(q.answer.trim(), ignoreCase = true)
        if (isCorrect) {
            totalScore += q.score
            correctCount++
            consecutiveCorrect++
            maxConsecutive = maxOf(maxConsecutive, consecutiveCorrect)
        } else {
            consecutiveCorrect = 0
        }
        resultItems.add(QuizResultItem(q.question, isCorrect))
        val domain = q.domain.ifEmpty { typeToDomain(q.type) ?: "" }
        recordDomainScore(domain, if (isCorrect) q.score else 0, q.score)
        if (isCorrect) { vibrateCorrect() } else { vibrateWrong() }

        val praiseCards = if (isCorrect) ExpManager.addExp(this, q.score) else emptyList()
        val titleCards  = TitleManager.recordAnswer(this, isCorrect, consecutiveCorrect)
            .map { ExpManager.PraiseCard("칭호 획득!", "「$it」\n칭호를 얻었어요!", "🏅", it) }
        val allCards = praiseCards + titleCards
        playAnswerSounds(isCorrect, consecutiveCorrect, praiseCards, titleCards)
        if (allCards.isNotEmpty()) {
            Handler(Looper.getMainLooper()).postDelayed({
                if (!isFinishing && !isDestroyed) PraiseCardDialog.showAll(this, allCards)
            }, 700)
        }

        // 🌟 [수정됨] 딱딱한 기본 팝업 대신 앱 색상에 맞춘 커스텀 팝업 띄우기
        val msg = if (isCorrect) "정답이에요!" else "틀렸어요.\n정답은 다른 그림이에요."
        showCustomQuizDialog(isCorrect, msg) {
            imgOpts.forEach { it?.isEnabled = true }
            nextQuestion()
        }
    }

    // 🌟 [추가됨] 앱의 따뜻한 분위기에 맞춘 둥글고 예쁜 커스텀 팝업창
    private fun showCustomQuizDialog(isCorrect: Boolean, message: String, onNext: () -> Unit) {
        val dialog = android.app.Dialog(this)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        // 흰색 둥근 배경
        val cardView = androidx.cardview.widget.CardView(this).apply {
            radius = dpToPx(24).toFloat()
            cardElevation = dpToPx(8).toFloat()
            setCardBackgroundColor(Color.parseColor("#FFFFFF"))
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER
            setPadding(dpToPx(32), dpToPx(32), dpToPx(32), dpToPx(32))
        }

        val tvTitle = TextView(this).apply {
            text = if (isCorrect) "맞았어요! 🎉" else "아쉬워요 😢"
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            // 맞으면 진한 초록색, 틀리면 진한 빨간색
            setTextColor(Color.parseColor(if (isCorrect) "#2E7D32" else "#C62828"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dpToPx(16) }
        }

        val tvMessage = TextView(this).apply {
            text = message
            textSize = 18f
            setTextColor(Color.parseColor("#5A5450"))
            gravity = android.view.Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dpToPx(32) }
        }

        // 앱의 상징색(#4A7C59)을 사용한 크고 둥근 버튼
        val tvNextBtn = TextView(this).apply {
            text = if (currentIndex < questions.size - 1) "다음 문제" else "결과 보기"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = android.view.Gravity.CENTER
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.parseColor("#4A7C59"))
                cornerRadius = dpToPx(16).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dpToPx(56)
            )
            setOnClickListener {
                dialog.dismiss()
                onNext()
            }
        }

        container.addView(tvTitle)
        container.addView(tvMessage)
        container.addView(tvNextBtn)
        cardView.addView(container)
        dialog.setContentView(cardView)

        // 화면 너비의 85% 크기로 넉넉하게 설정
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.85).toInt(),
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialog.show()
    }

    // ── Number ────────────────────────────────────────────────────────

    private fun setupNumber(q: InitialAssessmentQuestion) {
        sectionNumber.visibility = View.VISIBLE
        q.options.forEachIndexed { i, opt ->
            val btn = numOpts[i] ?: return@forEachIndexed
            btn.visibility = View.VISIBLE
            btn.text = opt
            btn.setOnClickListener { checkAnswer(opt, q) }
        }
        for (i in q.options.size..3) numOpts[i]?.visibility = View.INVISIBLE
    }

    // ── DRAG ────────────────────────────────────────────────────────

    private fun setupDrag(q: InitialAssessmentQuestion) {
        sectionDrag.visibility = View.VISIBLE
        currentDragQuestion = q

        resetDragDropZone()
        btnDragConfirm.text = "정답 확인"
        btnDragConfirm.isEnabled = false

        val shuffled = q.options.shuffled()
        dragTiles.forEachIndexed { i, tile ->
            tile ?: return@forEachIndexed
            if (i < shuffled.size) {
                tile.text = shuffled[i]
                tile.visibility = View.VISIBLE
                tile.setBackgroundResource(R.drawable.bg_word_tile)
                tile.setTextColor(Color.parseColor("#2A2520"))
                tile.alpha = 1f
            } else {
                tile.visibility = View.GONE
            }
        }

        dragTiles.forEach { tile ->
            tile?.setOnTouchListener(object : View.OnTouchListener {
                var startX = 0f
                var startY = 0f
                var isDragging = false
                val touchSlop = 15f

                override fun onTouch(view: View, event: MotionEvent): Boolean {
                    if (dragAnswered) return false

                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            startX = event.x
                            startY = event.y
                            isDragging = false
                            return true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = Math.abs(event.x - startX)
                            val dy = Math.abs(event.y - startY)

                            if (!isDragging && (dx > touchSlop || dy > touchSlop)) {
                                isDragging = true
                                val clip = ClipData.newPlainText("tile", (view as TextView).text)
                                val shadow = View.DragShadowBuilder(view)
                                ViewCompat.startDragAndDrop(view, clip, shadow, view, 0)
                                view.alpha = 0.4f
                            }
                            return true
                        }
                        MotionEvent.ACTION_UP -> {
                            if (!isDragging) {
                                applyWordToDropZone(view as TextView)
                            }
                            return true
                        }
                        MotionEvent.ACTION_CANCEL -> {
                            return true
                        }
                    }
                    return false
                }
            })
        }

        dragDropZone.setOnDragListener { _, event ->
            when (event.action) {
                DragEvent.ACTION_DRAG_ENTERED -> { dragDropZone.alpha = 0.7f; true }
                DragEvent.ACTION_DRAG_EXITED  -> { dragDropZone.alpha = 1.0f; true }
                DragEvent.ACTION_DROP -> {
                    val draggedTile = event.localState as? TextView
                        ?: return@setOnDragListener false
                    draggedTile.alpha = 1.0f
                    dragDropZone.alpha = 1.0f

                    applyWordToDropZone(draggedTile)
                    true
                }
                DragEvent.ACTION_DRAG_ENDED -> {
                    (event.localState as? View)?.alpha = 1.0f
                    dragDropZone.alpha = 1.0f
                    true
                }
                else -> true
            }
        }

        dragDropZone.setOnClickListener {
            if (!dragAnswered && dragZoneWord != null) {
                dragZoneWord?.let { restoreDragWord(it) }
                resetDragDropZone()
                btnDragConfirm.isEnabled = false
            }
        }

        btnDragClear.setOnClickListener {
            if (!dragAnswered) {
                dragZoneWord?.let { restoreDragWord(it) }
                resetDragDropZone()
                btnDragConfirm.isEnabled = false
            }
        }

        btnDragConfirm.setOnClickListener {
            if (!dragAnswered) {
                val word = dragZoneWord ?: run {
                    Toast.makeText(this, "답을 먼저 선택하거나 끌어다 놓으세요 😊", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                confirmDragAnswer(word, currentDragQuestion!!)
            } else {
                nextQuestion()
            }
        }
    }

    private fun applyWordToDropZone(tile: TextView) {
        val word = tile.text.toString()

        dragZoneWord?.let { restoreDragWord(it) }

        placeDragWord(word)
        tile.visibility = View.INVISIBLE

        dragSelectedTile = null
        btnDragConfirm.isEnabled = true
    }

    private fun confirmDragAnswer(word: String, q: InitialAssessmentQuestion) {
        dragAnswered = true
        val isCorrect = word.trim().equals(q.answer.trim(), ignoreCase = true)

        if (isCorrect) {
            totalScore += q.score
            correctCount++
            consecutiveCorrect++
            maxConsecutive = maxOf(maxConsecutive, consecutiveCorrect)
            dragDropZone.setBackgroundColor(Color.parseColor("#EAF5EE"))
            tvDragDropHint.text = "정답이에요! 🎉"
            tvDragDropHint.setTextColor(Color.parseColor("#2E7D32"))
            tvDragDropHint.setTypeface(null, Typeface.BOLD)
        } else {
            consecutiveCorrect = 0
            dragDropZone.setBackgroundColor(Color.parseColor("#FCECEA"))
            tvDragDropHint.text = "아쉬워요. 정답은 「${q.answer}」"
            tvDragDropHint.setTextColor(Color.parseColor("#C62828"))
            tvDragDropHint.setTypeface(null, Typeface.BOLD)
            dragTiles.firstOrNull { it?.text == q.answer }?.let { tile ->
                tile.visibility = View.VISIBLE
                tile.alpha = 1f
                tile.setBackgroundColor(Color.parseColor("#EAF5EE"))
                tile.setTextColor(Color.parseColor("#1E5C35"))
            }
        }

        resultItems.add(QuizResultItem(q.question, isCorrect))
        val domain = q.domain.ifEmpty { typeToDomain(q.type) ?: "" }
        recordDomainScore(domain, if (isCorrect) q.score else 0, q.score)

        dragTiles.forEach { it?.setOnTouchListener(null) }
        btnDragClear.isEnabled = false
        if (isCorrect) { vibrateCorrect() } else { vibrateWrong() }

        val praiseCards = if (isCorrect) ExpManager.addExp(this, q.score) else emptyList()
        val titleCards  = TitleManager.recordAnswer(this, isCorrect, consecutiveCorrect)
            .map { ExpManager.PraiseCard("칭호 획득!", "「$it」\n칭호를 얻었어요!", "🏅", it) }
        val allCards = praiseCards + titleCards
        playAnswerSounds(isCorrect, consecutiveCorrect, praiseCards, titleCards)
        if (allCards.isNotEmpty()) {
            Handler(Looper.getMainLooper()).postDelayed({
                if (!isFinishing && !isDestroyed) PraiseCardDialog.showAll(this, allCards)
            }, 700)
        }

        btnDragConfirm.text = if (currentIndex < questions.size - 1) "다음 문제" else "결과 보기"
        btnDragConfirm.isEnabled = true
    }

    private fun resetDragDropZone() {
        tvDragDropHint.text = "여기에 놓으세요"
        tvDragDropHint.textSize = 18f
        tvDragDropHint.setTextColor(Color.parseColor("#C0B8AE"))
        tvDragDropHint.setTypeface(null, Typeface.NORMAL)
        dragDropZone.setBackgroundResource(R.drawable.bg_drop_zone)
    }

    private fun placeDragWord(word: String) {
        tvDragDropHint.text = word
        tvDragDropHint.textSize = 22f
        tvDragDropHint.setTextColor(Color.parseColor("#2A2520"))
        tvDragDropHint.setTypeface(null, Typeface.BOLD)
        dragZoneWord = word
    }

    private fun restoreDragWord(word: String) {
        dragTiles.firstOrNull { it?.text == word }?.let {
            it.visibility = View.VISIBLE
            it.setBackgroundResource(R.drawable.bg_word_tile)
            it.alpha = 1f
        }
        dragZoneWord = null
    }

    // ── Depression ────────────────────────────────────────────────────

    private fun setupDepression(q: InitialAssessmentQuestion) {
        sectionDepression.visibility = View.VISIBLE
        q.options.forEachIndexed { i, opt ->
            val btn = depOpts[i] ?: return@forEachIndexed
            btn.visibility = View.VISIBLE
            btn.text = opt
            btn.setOnClickListener {
                val pts    = q.optionScores.getOrElse(i) { i }
                val maxPts = q.optionScores.maxOrNull() ?: (q.options.size - 1)
                totalScore += pts
                if (q.type == "depression") {
                    depScore += pts; depMax += maxPts
                } else {
                    cogScore += pts; cogMax += maxPts
                }
                nextQuestion()
            }
        }
        for (i in q.options.size..3) depOpts[i]?.visibility = View.GONE
    }

    // ── 숫자 찾기 ────────────────────────────────────────────────────

    private fun setupJipJung(q: InitialAssessmentQuestion) {
        sectionJipJung.visibility = View.VISIBLE
        tvJipJungTarget.text = q.answer
        jipJungSelectedCell = null
        jipJungSelectedValue = null
        btnJipJungConfirm.isEnabled = false
        btnJipJungConfirm.text = "정답 확인"
        buildJipJungGrid(q.answer, 4)
        btnJipJungConfirm.setOnClickListener { checkJipJungAnswer(q) }
    }

    private fun buildJipJungGrid(target: String, gridSize: Int) {
        jipJungGrid.removeAllViews()
        val n = target.toIntOrNull() ?: 0
        val fill = String.format("%02d", if (n > 50) n - 11 else n + 11)
        val items = MutableList(gridSize * gridSize) { fill }
        items[(0 until items.size).random()] = target
        val margin = dpToPx(3)
        items.chunked(gridSize).forEach { row ->
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            }
            row.forEach { item ->
                val cell = TextView(this).apply {
                    text = item; textSize = 20f
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    gravity = android.view.Gravity.CENTER
                    setTextColor(android.graphics.Color.parseColor("#1A1814"))
                    setBackgroundResource(R.drawable.bg_grid_cell_normal)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                        .apply { setMargins(margin, margin, margin, margin) }
                    setOnClickListener { onJipJungCellTapped(this, item) }
                }
                rowLayout.addView(cell)
            }
            jipJungGrid.addView(rowLayout)
        }
    }

    private fun onJipJungCellTapped(cell: TextView, value: String) {
        if (jipJungSelectedCell == cell) {
            cell.setBackgroundResource(R.drawable.bg_grid_cell_normal)
            cell.setTextColor(android.graphics.Color.parseColor("#1A1814"))
            jipJungSelectedCell = null; jipJungSelectedValue = null
            btnJipJungConfirm.isEnabled = false
            return
        }
        jipJungSelectedCell?.setBackgroundResource(R.drawable.bg_grid_cell_normal)
        jipJungSelectedCell?.setTextColor(android.graphics.Color.parseColor("#1A1814"))
        cell.setBackgroundResource(R.drawable.bg_grid_cell_selected)
        cell.setTextColor(android.graphics.Color.parseColor("#2A2520"))
        jipJungSelectedCell = cell; jipJungSelectedValue = value
        btnJipJungConfirm.isEnabled = true
    }

    private fun checkJipJungAnswer(q: InitialAssessmentQuestion) {
        val isCorrect = jipJungSelectedValue == q.answer
        if (isCorrect) {
            correctCount++; totalScore += q.score
            consecutiveCorrect++; maxConsecutive = maxOf(maxConsecutive, consecutiveCorrect)
            jipJungSelectedCell?.setBackgroundColor(android.graphics.Color.parseColor("#3D9A60"))
            jipJungSelectedCell?.setTextColor(android.graphics.Color.WHITE)
            vibrateCorrect()
        } else {
            consecutiveCorrect = 0
            jipJungSelectedCell?.setBackgroundColor(android.graphics.Color.parseColor("#D9534F"))
            jipJungSelectedCell?.setTextColor(android.graphics.Color.WHITE)
            for (i in 0 until jipJungGrid.childCount) {
                val row = jipJungGrid.getChildAt(i) as? LinearLayout ?: continue
                for (j in 0 until row.childCount) {
                    val c = row.getChildAt(j) as? TextView ?: continue
                    if (c.text == q.answer) { c.setBackgroundColor(android.graphics.Color.parseColor("#EAF5EE")); c.setTextColor(android.graphics.Color.parseColor("#1E5C35")) }
                }
            }
            vibrateWrong()
        }
        resultItems.add(QuizResultItem("숫자 ${q.answer} 찾기", isCorrect))
        recordDomainScore("집중력", if (isCorrect) q.score else 0, q.score)
        val praiseCards = if (isCorrect) ExpManager.addExp(this, q.score) else emptyList()
        val titleCards  = TitleManager.recordAnswer(this, isCorrect, consecutiveCorrect)
            .map { ExpManager.PraiseCard("칭호 획득!", "「$it」\n칭호를 얻었어요!", "🏅", it) }
        playAnswerSounds(isCorrect, consecutiveCorrect, praiseCards, titleCards)
        if ((praiseCards + titleCards).isNotEmpty())
            Handler(Looper.getMainLooper()).postDelayed({ if (!isFinishing && !isDestroyed) PraiseCardDialog.showAll(this, praiseCards + titleCards) }, 700)
        btnJipJungConfirm.text = if (currentIndex < questions.size - 1) "다음 문제" else "결과 보기"
        btnJipJungConfirm.isEnabled = true
        btnJipJungConfirm.setOnClickListener { nextQuestion() }
    }

    // ── 순서 맞추기 ──────────────────────────────────────────────────

    private fun setupDragChoice(q: InitialAssessmentQuestion) {
        sectionDragChoice.visibility = View.VISIBLE
        dragChoiceUserOrder.clear(); dragChoiceOptionViews.clear(); dragChoiceSlotViews.clear()
        dragChoiceSlots.removeAllViews(); dragChoiceOptions.removeAllViews()
        btnDragChoiceConfirm.isEnabled = false
        btnDragChoiceConfirm.text = "정답 확인"

        repeat(q.options.size) {
            val slot = TextView(this).apply {
                text = "   "; textSize = 15f; gravity = android.view.Gravity.CENTER
                setBackgroundResource(R.drawable.bg_drop_zone)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dpToPx(44))
                    .apply { setMargins(0, 0, 0, dpToPx(4)) }
            }
            dragChoiceSlotViews.add(slot); dragChoiceSlots.addView(slot)
        }
        q.options.shuffled().forEach { opt ->
            val tile = TextView(this).apply {
                text = opt; textSize = 15f; typeface = android.graphics.Typeface.DEFAULT_BOLD
                gravity = android.view.Gravity.CENTER
                setBackgroundResource(R.drawable.bg_word_tile)
                setTextColor(android.graphics.Color.parseColor("#2A2520"))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dpToPx(46))
                    .apply { setMargins(0, 0, 0, dpToPx(4)) }
                setOnClickListener { onDragChoiceOptionTapped(this, opt) }
            }
            dragChoiceOptionViews.add(tile); dragChoiceOptions.addView(tile)
        }
        btnDragChoiceClear.setOnClickListener { resetDragChoice() }
        btnDragChoiceConfirm.setOnClickListener { checkDragChoiceAnswer(q) }
    }

    private fun onDragChoiceOptionTapped(view: TextView, option: String) {
        if (!view.isClickable) return
        val idx = dragChoiceUserOrder.size
        if (idx >= dragChoiceSlotViews.size) return
        dragChoiceUserOrder.add(option)
        view.alpha = 0.3f; view.isClickable = false
        dragChoiceSlotViews[idx].text = option
        dragChoiceSlotViews[idx].setTextColor(android.graphics.Color.parseColor("#2A2520"))
        if (dragChoiceUserOrder.size == dragChoiceSlotViews.size) btnDragChoiceConfirm.isEnabled = true
    }

    private fun resetDragChoice() {
        dragChoiceUserOrder.clear()
        dragChoiceOptionViews.forEach { it.alpha = 1f; it.isClickable = true }
        dragChoiceSlotViews.forEach { it.text = "   " }
        btnDragChoiceConfirm.isEnabled = false
    }

    private fun checkDragChoiceAnswer(q: InitialAssessmentQuestion) {
        val isCorrect = dragChoiceUserOrder == q.options
        dragChoiceOptionViews.forEach { it.isClickable = false }
        btnDragChoiceClear.isEnabled = false
        if (isCorrect) {
            correctCount++; totalScore += q.score
            consecutiveCorrect++; maxConsecutive = maxOf(maxConsecutive, consecutiveCorrect)
            dragChoiceSlotViews.forEach { it.setBackgroundColor(android.graphics.Color.parseColor("#EAF5EE")); it.setTextColor(android.graphics.Color.parseColor("#1E5C35")) }
            vibrateCorrect()
        } else {
            consecutiveCorrect = 0
            dragChoiceSlotViews.forEachIndexed { i, slot ->
                val ok = dragChoiceUserOrder.getOrNull(i) == q.options.getOrNull(i)
                slot.setBackgroundColor(android.graphics.Color.parseColor(if (ok) "#EAF5EE" else "#FCECEA"))
                slot.setTextColor(android.graphics.Color.parseColor(if (ok) "#1E5C35" else "#C62828"))
            }
            vibrateWrong()
        }
        resultItems.add(QuizResultItem(q.question, isCorrect))
        recordDomainScore("기억력", if (isCorrect) q.score else 0, q.score)
        val praiseCards = if (isCorrect) ExpManager.addExp(this, q.score) else emptyList()
        val titleCards  = TitleManager.recordAnswer(this, isCorrect, consecutiveCorrect)
            .map { ExpManager.PraiseCard("칭호 획득!", "「$it」\n칭호를 얻었어요!", "🏅", it) }
        playAnswerSounds(isCorrect, consecutiveCorrect, praiseCards, titleCards)
        if ((praiseCards + titleCards).isNotEmpty())
            Handler(Looper.getMainLooper()).postDelayed({ if (!isFinishing && !isDestroyed) PraiseCardDialog.showAll(this, praiseCards + titleCards) }, 700)
        btnDragChoiceConfirm.text = if (currentIndex < questions.size - 1) "다음 문제" else "결과 보기"
        btnDragChoiceConfirm.isEnabled = true
        btnDragChoiceConfirm.setOnClickListener { nextQuestion() }
    }

    private fun dpToPx(dp: Int) = (dp * resources.displayMetrics.density).toInt()

    // ── 정답 처리 ────────────────────────────────────────────────────

    private fun checkAnswer(userAnswer: String, q: InitialAssessmentQuestion) {
        val isCorrect = userAnswer.trim().equals(q.answer.trim(), ignoreCase = true)
        if (isCorrect) {
            totalScore += q.score
            correctCount++
            consecutiveCorrect++
            maxConsecutive = maxOf(maxConsecutive, consecutiveCorrect)
        } else {
            consecutiveCorrect = 0
        }
        resultItems.add(QuizResultItem(q.question, isCorrect))
        val domain = q.domain.ifEmpty { typeToDomain(q.type) ?: "" }
        recordDomainScore(domain, if (isCorrect) q.score else 0, q.score)
        if (isCorrect) { vibrateCorrect() } else { vibrateWrong() }

        val praiseCards = if (isCorrect) ExpManager.addExp(this, q.score) else emptyList()
        val titleCards  = TitleManager.recordAnswer(this, isCorrect, consecutiveCorrect)
            .map { ExpManager.PraiseCard("칭호 획득!", "「$it」\n칭호를 얻었어요!", "🏅", it) }
        val allCards = praiseCards + titleCards
        playAnswerSounds(isCorrect, consecutiveCorrect, praiseCards, titleCards)
        if (allCards.isNotEmpty()) {
            Handler(Looper.getMainLooper()).postDelayed({
                if (!isFinishing && !isDestroyed) PraiseCardDialog.showAll(this, allCards)
            }, 700)
        }
        nextQuestion()
    }

    private fun recordDomainScore(domain: String, correct: Int, total: Int) {
        if (domain.isEmpty()) return
        domainCorrect[domain] = (domainCorrect[domain] ?: 0) + correct
        domainTotal[domain]   = (domainTotal[domain]   ?: 0) + total
    }

    private fun nextQuestion() {
        if (currentIndex + 1 < questions.size) {
            showQuestion(currentIndex + 1)
            return
        }
        when {
            type == "ALL" -> {
                saveResult()
                AlertDialog.Builder(this)
                    .setTitle("검사 완료")
                    .setMessage("모든 검사가 완료되었습니다!")
                    .setPositiveButton("결과 보기") { _, _ ->
                        startActivity(Intent(this, CognitiveResultActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        })
                    }
                    .setCancelable(false)
                    .show()
            }
            source == SOURCE_RANDOM -> {
                ScoreManager.addQuizScore(this, "랜덤 종합", correctCount, questions.size)
                startActivity(Intent(this, QuizResultActivity::class.java).apply {
                    putExtra(QuizResultActivity.EXTRA_TOTAL, questions.size)
                    putExtra(QuizResultActivity.EXTRA_CORRECT, correctCount)
                    putExtra(QuizResultActivity.EXTRA_EARNED_EXP, correctCount * 10)
                    putExtra(QuizResultActivity.EXTRA_RESULT_ITEMS, ArrayList(resultItems))
                    putExtra(QuizResultActivity.EXTRA_MAX_STREAK, maxConsecutive)
                })
                finish()
            }
            source == SOURCE_QUIZZES && type != "depression" -> {
                val domain = typeToDomain(type)
                if (domain != null) ScoreManager.addQuizScore(this, domain, correctCount, questions.size)
                startActivity(Intent(this, QuizResultActivity::class.java).apply {
                    putExtra(QuizResultActivity.EXTRA_TOTAL, questions.size)
                    putExtra(QuizResultActivity.EXTRA_CORRECT, correctCount)
                    putExtra(QuizResultActivity.EXTRA_EARNED_EXP, correctCount * 10)
                    putExtra(QuizResultActivity.EXTRA_RESULT_ITEMS, ArrayList(resultItems))
                    putExtra(QuizResultActivity.EXTRA_MAX_STREAK, maxConsecutive)
                })
                finish()
            }
            else -> {
                saveResult()
                val max = if (type == "depression") questions.size * 3
                else questions.sumOf { it.score }
                AlertDialog.Builder(this)
                    .setTitle("완료")
                    .setMessage("점수: $totalScore / $max")
                    .setPositiveButton("확인") { _, _ -> finish() }
                    .setCancelable(false)
                    .show()
            }
        }
    }

    private fun saveResult() {
        if (type == "ALL") {
            ScoreManager.saveScreeningResult(this, cogScore, cogMax, depScore, depMax)
            ScoreManager.markPreTestDone(this)
        } else {
            val domain = typeToDomain(type) ?: return
            val max = if (type == "depression") questions.size * 3
            else questions.sumOf { it.score }
            ScoreManager.saveScore(this, domain, totalScore, max)
            if (source == SOURCE_INITIAL) ScoreManager.markPreTestDone(this)
        }
    }

    private fun loadQuestions(onLoaded: (List<InitialAssessmentQuestion>) -> Unit) {
        when {
            type == "ALL" ->
                InitialAssessmentRepository.load { onLoaded(InitialAssessmentRepository.getAll()) }
            source == SOURCE_INITIAL ->
                InitialAssessmentRepository.load { onLoaded(InitialAssessmentRepository.getByType(type)) }
            source == SOURCE_RANDOM ->
                QuizzesRepository.load { onLoaded(QuizzesRepository.getAll()) }
            else ->
                QuizzesRepository.load { onLoaded(QuizzesRepository.getByType(type)) }
        }
    }

    private fun typeToDomain(t: String) = when (t) {
        "DRAG"   -> "언어 능력"
        "image"  -> "시공간 및 구성 능력"
        "number" -> "주의력 및 계산"
        "OX"     -> "지남력"
        else     -> null
    }

    private fun typeToTitle(t: String) = when (t) {
        "DRAG"       -> "드래그 퀴즈"
        "image"      -> "이미지 선택"
        "number"     -> "숫자 퀴즈"
        "OX"         -> "OX 퀴즈"
        "depression" -> "우울 검사"
        else         -> "검사"
    }
}