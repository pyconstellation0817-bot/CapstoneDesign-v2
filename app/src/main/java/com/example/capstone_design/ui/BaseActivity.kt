package com.example.capstone_design.ui

import android.graphics.Color
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.example.capstone_design.R
import java.util.Locale

abstract class BaseActivity : AppCompatActivity() {

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private lateinit var soundPool: SoundPool
    private var soundCorrect           = 0
    private var soundWrong             = 0
    private var soundContinuous        = 0
    private var soundLevelup           = 0
    private var soundBadge             = 0
    private var soundResult            = 0
    private var pendingResultSound     = false

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)

        super.onCreate(savedInstanceState)

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.KOREAN
                ttsReady = true
            }
        }

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(attrs).build()
        soundPool.setOnLoadCompleteListener { pool, sampleId, status ->
            if (status == 0 && sampleId == soundResult && pendingResultSound) {
                pendingResultSound = false
                pool.play(soundResult, 1f, 1f, 1, 0, 1f)
            }
        }
        soundCorrect    = soundPool.load(this, R.raw.sound_correct, 1)
        soundWrong      = soundPool.load(this, R.raw.sound_wrong, 1)
        soundContinuous = soundPool.load(this, R.raw.sound_continuous_correct, 1)
        soundLevelup    = soundPool.load(this, R.raw.sound_levelup, 1)
        soundBadge      = soundPool.load(this, R.raw.sound_badge, 1)
        soundResult     = soundPool.load(this, R.raw.sound_result, 1)

        // 기종별 상태바·내비게이션바 영역을 앱이 직접 처리 (edge-to-edge)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = Color.TRANSPARENT

        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars     = true
            isAppearanceLightNavigationBars = true
        }
    }

    override fun onContentChanged() {
        super.onContentChanged()
        val content = findViewById<View>(android.R.id.content) ?: return
        ViewCompat.setOnApplyWindowInsetsListener(content) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
    }

    /**
     * setContentView() 호출 직후에 이 함수를 호출하면
     * 글자 크기 버튼이 자동으로 연결됩니다.
     */
    protected fun setupFontSizeButton() {
        val btn = findViewById<ImageView>(R.id.btnFontSize) ?: return
        applyFontScale(FontSizeManager.getScale(this))
        btn.setOnClickListener {
            FontSizeManager.nextStep(this)
            applyFontScale(FontSizeManager.getScale(this))
        }
    }

    /** Fragment에서 글자 크기 버튼 클릭 시 호출 */
    fun applyCurrentFontScale() {
        applyFontScale(FontSizeManager.getScale(this))
    }

    /**
     * 화면 전체 TextView의 글자 크기에 scale을 적용합니다.
     * 처음 적용 시 원본 크기를 tag에 저장해 두고, 이후에는 tag 기준으로 계산합니다.
     */
    private fun applyFontScale(scale: Float) {
        applyToView(findViewById(android.R.id.content), scale)
    }

    fun vibrate() {
        if (!SettingsFragment.isVibrationEnabled(this)) return
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator.vibrate(VibrationEffect.createOneShot(30, VibrationEffect.DEFAULT_AMPLITUDE))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val v = getSystemService(VIBRATOR_SERVICE) as Vibrator
            v.vibrate(VibrationEffect.createOneShot(30, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            val v = getSystemService(VIBRATOR_SERVICE) as Vibrator
            v.vibrate(30)
        }
    }

    // 정답 — 짧고 경쾌한 진동 1회
    fun vibrateCorrect() {
        if (!SettingsFragment.isVibrationEnabled(this)) return
        doVibrate(longArrayOf(0, 60), intArrayOf(0, 180))
    }

    // 오답 — 짧은 진동 2회 연속
    fun vibrateWrong() {
        if (!SettingsFragment.isVibrationEnabled(this)) return
        doVibrate(longArrayOf(0, 40, 60, 40), intArrayOf(0, 200, 0, 200))
    }

    private fun doVibrate(timings: LongArray, amplitudes: IntArray) {
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val v = getSystemService(VIBRATOR_SERVICE) as Vibrator
            v.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
        } else {
            val v = getSystemService(VIBRATOR_SERVICE) as Vibrator
            @Suppress("DEPRECATION")
            v.vibrate(timings, -1)
        }
    }

    /**
     * 정답/오답 판정 직후 호출 — 연속 5배수이면 연속 효과음만, 아니면 일반 정답/오답 효과음.
     * 레벨업·칭호 획득 시 해당 효과음을 PraiseCardDialog 타이밍(700 ms)에 맞춰 재생.
     */
    fun playAnswerSounds(isCorrect: Boolean, consecutiveCorrect: Int) {
        if (!SettingsFragment.isSoundEnabled(this)) return
        if (isCorrect) {
            if (consecutiveCorrect % 5 == 0 && consecutiveCorrect > 0) {
                soundPool.play(soundContinuous, 1f, 1f, 1, 0, 1f)
            } else {
                soundPool.play(soundCorrect, 1f, 1f, 1, 0, 1f)
            }
        } else {
            soundPool.play(soundWrong, 1f, 1f, 1, 0, 1f)
        }
    }

    fun playAnswerSounds(
        isCorrect: Boolean,
        consecutiveCorrect: Int,
        praiseCards: List<ExpManager.PraiseCard>,
        titleCards: List<ExpManager.PraiseCard>
    ) {
        if (!SettingsFragment.isSoundEnabled(this)) return
        if (isCorrect) {
            if (consecutiveCorrect % 5 == 0 && consecutiveCorrect > 0) {
                soundPool.play(soundContinuous, 1f, 1f, 1, 0, 1f)
            } else {
                soundPool.play(soundCorrect, 1f, 1f, 1, 0, 1f)
            }
        } else {
            soundPool.play(soundWrong, 1f, 1f, 1, 0, 1f)
        }

        val hasLevelUp = praiseCards.any { it.title.startsWith("Lv.") }
        if (hasLevelUp) {
            Handler(Looper.getMainLooper()).postDelayed({
                if (!isFinishing && !isDestroyed) soundPool.play(soundLevelup, 1f, 1f, 1, 0, 1f)
            }, 700)
        }
        if (titleCards.isNotEmpty()) {
            val delay = if (hasLevelUp) 1500L else 700L
            Handler(Looper.getMainLooper()).postDelayed({
                if (!isFinishing && !isDestroyed) soundPool.play(soundBadge, 1f, 1f, 1, 0, 1f)
            }, delay)
        }
    }

    fun playResultSound() {
        if (!SettingsFragment.isSoundEnabled(this)) return
        val streamId = soundPool.play(soundResult, 1f, 1f, 1, 0, 1f)
        if (streamId == 0) pendingResultSound = true  // 아직 로드 안 됨 → 로드 완료 시 재생
    }

    fun speak(text: String) {
        if (!ttsReady) return
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "question")
    }

    fun speakCorrect() {
        if (!ttsReady) return
        tts?.speak("정답이에요", TextToSpeech.QUEUE_FLUSH, null, "correct")
    }

    fun speakWrong() {
        if (!ttsReady) return
        tts?.speak("아쉬워요", TextToSpeech.QUEUE_FLUSH, null, "wrong")
    }

    override fun onDestroy() {
        tts?.shutdown()
        tts = null
        soundPool.release()
        super.onDestroy()
    }

    private fun applyToView(view: View?, scale: Float) {
        if (view == null) return

        if (view is TextView && view.id != R.id.btnFontSize) {
            // 원본 SP 크기를 tag에 저장 (최초 1회)
            val baseSp = view.tag as? Float
                ?: (view.textSize / resources.displayMetrics.scaledDensity)
            if (view.tag == null) view.tag = baseSp

            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, baseSp * scale)
        }

        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                applyToView(view.getChildAt(i), scale)
            }
        }
    }
}
