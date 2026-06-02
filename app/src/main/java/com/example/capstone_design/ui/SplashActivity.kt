package com.example.capstone_design.ui

import android.animation.ObjectAnimator
import android.animation.AnimatorSet
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.example.capstone_design.R
import com.google.firebase.auth.FirebaseAuth

class SplashActivity : AppCompatActivity() {

    private val SPLASH_DURATION = 2400L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        val ivTree  = findViewById<ImageView>(R.id.ivSplashTree)
        val tvTitle = findViewById<TextView>(R.id.tvSplashTitle)
        val tvSub   = findViewById<TextView>(R.id.tvSplashSub)
        val dot1    = findViewById<View>(R.id.dot1)
        val dot2    = findViewById<View>(R.id.dot2)
        val dot3    = findViewById<View>(R.id.dot3)

        // 점 배경 설정
        listOf(dot1, dot2, dot3).forEach { dot ->
            dot.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#4A7C59"))
                cornerRadius = 999f
            }
            dot.alpha = 0.25f
        }

        // 초기 상태
        ivTree.scaleX  = 0.55f
        ivTree.scaleY  = 0.55f
        ivTree.alpha   = 0f
        tvTitle.alpha  = 0f
        tvSub.alpha    = 0f

        // ── 나무 성장 애니메이션 ───────────────────────────────────
        val treeScaleX = ObjectAnimator.ofFloat(ivTree, "scaleX", 0.55f, 1.08f, 1f)
        val treeScaleY = ObjectAnimator.ofFloat(ivTree, "scaleY", 0.55f, 1.08f, 1f)
        val treeAlpha  = ObjectAnimator.ofFloat(ivTree, "alpha",  0f,    1f)
        AnimatorSet().apply {
            playTogether(treeScaleX, treeScaleY, treeAlpha)
            duration = 750
            interpolator = DecelerateInterpolator()
            start()
        }

        // ── 제목 페이드인 ─────────────────────────────────────────
        tvTitle.animate()
            .alpha(1f)
            .setStartDelay(450)
            .setDuration(550)
            .setInterpolator(DecelerateInterpolator())
            .start()

        // ── 서브타이틀 페이드인 ───────────────────────────────────
        tvSub.animate()
            .alpha(1f)
            .setStartDelay(700)
            .setDuration(550)
            .setInterpolator(DecelerateInterpolator())
            .start()

        // ── 로딩 점 순차 깜빡임 ───────────────────────────────────
        animateDots(dot1, dot2, dot3)

        // ── 화면 전환 ─────────────────────────────────────────────
        Handler(Looper.getMainLooper()).postDelayed({
            navigateNext()
        }, SPLASH_DURATION)
    }

    private fun animateDots(vararg dots: View) {
        val handler = Handler(Looper.getMainLooper())
        var step = 0
        val runnable = object : Runnable {
            override fun run() {
                if (isFinishing || isDestroyed) return
                val active = step % dots.size
                dots.forEachIndexed { i, dot ->
                    dot.animate()
                        .alpha(if (i == active) 1f else 0.25f)
                        .setDuration(250)
                        .start()
                }
                step++
                handler.postDelayed(this, 450)
            }
        }
        handler.postDelayed(runnable, 900)
    }

    private fun navigateNext() {
        val destination = if (LoginActivity.isLoggedIn(this)) {
            val firebaseUser = FirebaseAuth.getInstance().currentUser
            if (LoginActivity.isGuest(this) || firebaseUser != null) {
                HomeActivity::class.java
            } else {
                LoginActivity::class.java
            }
        } else {
            LoginActivity::class.java
        }

        startActivity(Intent(this, destination))
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }
}
