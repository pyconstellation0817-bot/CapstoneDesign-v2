package com.example.capstone_design.ui

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import com.bumptech.glide.Glide
import com.example.capstone_design.R
import com.example.capstone_design.model.LanguageQuizQuestion
import com.example.capstone_design.repository.LanguageQuizRepository

class PictureQuizActivity : BaseActivity() {

    private lateinit var tvQuestionText: TextView
    private lateinit var tvProgress: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var btnConfirm: android.widget.Button
    private lateinit var btnClear: android.widget.Button

    private val choiceLayouts = mutableListOf<LinearLayout>()
    private val choiceImages = mutableListOf<ImageView>()
    private val choiceLabels = mutableListOf<TextView>()

    private var questions: List<LanguageQuizQuestion> = emptyList()
    private var currentIndex       = 0
    private var correctCount       = 0
    private var earnedExp          = 0
    private var consecutiveCorrect = 0
    private var selectedOption: String? = null
    private val resultItems  = mutableListOf<QuizResultItem>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activty_quiz_picture)
        setupFontSizeButton()

        tvQuestionText = findViewById(R.id.tvQuestionText)
        tvProgress = findViewById(R.id.tvProgress)
        progressBar = findViewById(R.id.progressBar)
        btnConfirm = findViewById(R.id.btnConfirm)
        btnClear = findViewById(R.id.btnClear)
        findViewById<android.view.View>(R.id.btnTts).setOnClickListener { speak(tvQuestionText.text.toString()) }

        choiceLayouts.addAll(listOf(
            findViewById(R.id.imgChoice1),
            findViewById(R.id.imgChoice2),
            findViewById(R.id.imgChoice3),
            findViewById(R.id.imgChoice4)
        ))
        choiceImages.addAll(listOf(
            findViewById(R.id.ivChoice1),
            findViewById(R.id.ivChoice2),
            findViewById(R.id.ivChoice3),
            findViewById(R.id.ivChoice4)
        ))
        choiceLabels.addAll(listOf(
            findViewById(R.id.tvImgLabel1),
            findViewById(R.id.tvImgLabel2),
            findViewById(R.id.tvImgLabel3),
            findViewById(R.id.tvImgLabel4)
        ))

        val numbers = listOf("①", "②", "③", "④")
        choiceLabels.forEachIndexed { i, tv -> tv.text = numbers[i] }

        // 선택지 항상 보이도록 기본 배경 설정
        choiceLayouts.forEach { it.setBackgroundResource(R.drawable.bg_img_choice) }

        findViewById<View>(R.id.btnBack).setOnClickListener { goHome() }

        btnClear.setOnClickListener { clearSelection() }
        btnConfirm.setOnClickListener { confirmAnswer() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { goHome() }
        })

        LanguageQuizRepository.load { loaded ->
            questions = loaded.shuffled()
            if (questions.isNotEmpty()) showQuestion(currentIndex)
        }
    }

    private fun showQuestion(index: Int) {
        selectedOption = null
        clearSelection()
        btnConfirm.isEnabled = false

        val q = questions[index]
        tvProgress.text = "${index + 1} / ${questions.size}"
        progressBar.progress = ((index + 1) * 100 / questions.size)
        tvQuestionText.text = q.question

        q.options.forEachIndexed { i, fileName ->
            if (i >= choiceLayouts.size) return@forEachIndexed
            choiceLayouts[i].setBackgroundResource(R.drawable.bg_img_choice)
            choiceLayouts[i].setOnClickListener { onOptionSelected(i, fileName) }

            LanguageQuizRepository.getImageUrl(fileName) { url ->
                if (url != null) {
                    Glide.with(this)
                        .load(url)
                        .placeholder(R.drawable.ic_img_choice_sun)
                        .error(R.drawable.ic_img_choice_sun)
                        .into(choiceImages[i])
                } else {
                    choiceImages[i].setImageResource(R.drawable.ic_img_choice_sun)
                }
            }
        }
    }

    private fun onOptionSelected(index: Int, fileName: String) {
        selectedOption = fileName
        choiceLayouts.forEachIndexed { i, layout ->
            layout.setBackgroundResource(
                if (i == index) R.drawable.bg_img_choice_selected
                else R.drawable.bg_img_choice
            )
        }
        btnConfirm.isEnabled = true
    }

    private fun confirmAnswer() {
        val q = questions[currentIndex]
        val isCorrect = selectedOption == q.answer
        if (isCorrect) {
            correctCount++
            earnedExp += 10
            consecutiveCorrect++
        } else {
            consecutiveCorrect = 0
        }
        resultItems.add(QuizResultItem(q.question, isCorrect))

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

        choiceLayouts.forEachIndexed { i, layout ->
            if (q.options.getOrNull(i) == q.answer) {
                layout.setBackgroundResource(R.drawable.bg_img_choice_correct)
            } else if (q.options.getOrNull(i) == selectedOption && !isCorrect) {
                layout.setBackgroundResource(R.drawable.bg_img_choice_wrong)
            }
        }

        btnConfirm.text = "다음 문제"
        btnConfirm.setOnClickListener { nextQuestion() }
    }

    private fun clearSelection() {
        selectedOption = null
        choiceLayouts.forEach { it.setBackgroundResource(R.drawable.bg_img_choice) }
        btnConfirm.isEnabled = false
        btnConfirm.text = "정답확인"
        btnConfirm.setOnClickListener { confirmAnswer() }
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
            }
        )
        finish()
    }

    private fun goHome() {
        val intent = Intent(this, HomeActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        startActivity(intent)
        finish()
    }
}
