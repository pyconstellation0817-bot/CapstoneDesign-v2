package com.example.capstone_design.ui

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.graphics.drawable.Animatable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.capstone_design.R

class AchievementFragment : Fragment() {

    private val stageDrawables = listOf(
        R.drawable.avd_tree_stage1,
        R.drawable.avd_tree_stage2,
        R.drawable.avd_tree_stage3,
        R.drawable.avd_tree_stage4
    )

    private val stageLabels = listOf(
        "씨앗이 싹텄어요",
        "줄기가 자라났어요",
        "가지가 뻗었어요",
        "완전히 자란 나무"
    )

    private val stageTitles = listOf(
        "첫 걸음을 내디뎠어요! 🌰",
        "새싹이 됐어요! 🌱",
        "묘목으로 성장! 🌿",
        "나무가 됐어요! 🌳"
    )

    private val stageMessages = listOf(
        "퀴즈를 풀면 경험치를 얻어요.\n계속 도전해 보세요!",
        "100XP 달성! 꾸준히 하다 보면\n나무가 자란답니다!",
        "300XP 달성! 열심히 공부하고 있어요.\n조금만 더요!",
        "600XP 달성! 나무가 무럭무럭 자랐어요!\n달인을 향해 달려가세요 🏆"
    )

    private var swayAnimator: AnimatorSet? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.activity_achievement, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val ivTree          = view.findViewById<ImageView>(R.id.iv_tree)
        val tvTitle         = view.findViewById<TextView>(R.id.tv_achievement_title)
        val tvStageLabel    = view.findViewById<TextView>(R.id.tv_stage_label)
        val tvEncouragement = view.findViewById<TextView>(R.id.tv_encouragement)
        val tvLevelBadge    = view.findViewById<TextView>(R.id.tv_level_badge)
        val tvExpValue      = view.findViewById<TextView>(R.id.tv_exp_value)
        val tvExpNext       = view.findViewById<TextView>(R.id.tv_exp_next)
        val progressExp     = view.findViewById<ProgressBar>(R.id.progress_exp)
        val tvActiveTitle   = view.findViewById<TextView>(R.id.tv_active_title)
        val dots = listOf(
            view.findViewById<View>(R.id.dot1),
            view.findViewById<View>(R.id.dot2),
            view.findViewById<View>(R.id.dot3),
            view.findViewById<View>(R.id.dot4)
        )

        refreshUi(view, ivTree, tvTitle, tvStageLabel, tvEncouragement,
            tvLevelBadge, tvExpValue, tvExpNext, progressExp, tvActiveTitle, dots)
    }

    private fun refreshUi(
        view: View,
        ivTree: ImageView,
        tvTitle: TextView,
        tvStageLabel: TextView,
        tvEncouragement: TextView,
        tvLevelBadge: TextView,
        tvExpValue: TextView,
        tvExpNext: TextView,
        progressExp: ProgressBar,
        tvActiveTitle: TextView,
        dots: List<View>
    ) {
        val ctx      = requireContext()
        val info     = ExpManager.getLevelInfo(ctx)
        val totalExp = ExpManager.getTotalExp(ctx)
        val progress = ExpManager.getLevelProgress(ctx)
        val toNext   = ExpManager.getExpToNext(ctx)
        val stage    = info.treeStage.coerceIn(1, 4)
        val idx      = stage - 1

        // 레벨 배지
        tvLevelBadge.text = "Lv.${info.level}  ${info.icon} ${info.label}"

        // 활성 칭호
        val activeTitle = ExpManager.getActiveTitle(ctx)
        if (activeTitle != null) {
            tvActiveTitle.text = activeTitle
            tvActiveTitle.visibility = View.VISIBLE
        } else {
            tvActiveTitle.visibility = View.GONE
        }

        // EXP 바
        tvExpValue.text = "${totalExp} XP"
        if (info.level >= 100) {
            tvExpNext.text  = "최고 레벨 달성! 👑"
            progressExp.progress = 100
        } else {
            tvExpNext.text  = "다음까지 ${toNext} XP"
            animateProgress(progressExp, (progress * 100).toInt())
        }

        // 텍스트
        tvTitle.text         = stageTitles[idx]
        tvStageLabel.text    = stageLabels[idx]
        tvEncouragement.text = stageMessages[idx]

        // 단계 점
        dots.forEachIndexed { i, dot ->
            dot.setBackgroundResource(
                if (i < stage) R.drawable.bg_stage_dot_active
                else           R.drawable.bg_stage_dot_inactive
            )
        }

        // 나무 애니메이션
        stopSwayAnimation()
        ivTree.setImageResource(stageDrawables[idx])
        val drawable = ivTree.drawable
        if (drawable is Animatable) {
            drawable.start()
        }

        // 성장 완료 후 흔들림 루프 시작
        ivTree.postDelayed({ startSwayAnimation(ivTree, stage) }, 1400)
    }

    /** 경험치 바 부드럽게 채우기 */
    private fun animateProgress(bar: ProgressBar, target: Int) {
        val animator = ValueAnimator.ofInt(0, target)
        animator.duration = 900
        animator.interpolator = AccelerateDecelerateInterpolator()
        animator.addUpdateListener { bar.progress = it.animatedValue as Int }
        animator.start()
    }

    /** 단계에 따라 나무 흔들림 루프 시작 */
    private fun startSwayAnimation(ivTree: ImageView, stage: Int) {
        if (!isAdded) return
        stopSwayAnimation()

        val duration = 2200L
        val angle = when (stage) {
            1 -> 1.5f
            2 -> 2.0f
            3 -> 2.5f
            else -> 3.0f
        }

        val sway = ObjectAnimator.ofFloat(ivTree, "rotation", -angle, angle).apply {
            this.duration = duration
            repeatCount   = ValueAnimator.INFINITE
            repeatMode    = ValueAnimator.REVERSE
            interpolator  = AccelerateDecelerateInterpolator()
        }

        // 단계 4에서는 미세한 스케일 맥박도 추가
        if (stage >= 4) {
            val pulse = ObjectAnimator.ofFloat(ivTree, "scaleX", 1f, 1.025f, 1f).apply {
                this.duration = 2800L
                repeatCount   = ValueAnimator.INFINITE
                interpolator  = AccelerateDecelerateInterpolator()
            }
            val pulseY = ObjectAnimator.ofFloat(ivTree, "scaleY", 1f, 1.025f, 1f).apply {
                this.duration = 2800L
                repeatCount   = ValueAnimator.INFINITE
                interpolator  = AccelerateDecelerateInterpolator()
            }
            swayAnimator = AnimatorSet().apply {
                playTogether(sway, pulse, pulseY)
                start()
            }
        } else {
            swayAnimator = AnimatorSet().apply {
                play(sway)
                start()
            }
        }
    }

    private fun stopSwayAnimation() {
        swayAnimator?.cancel()
        swayAnimator = null
    }

    override fun onResume() {
        super.onResume()
        // 화면에 돌아올 때 최신 exp 반영
        view?.let { v ->
            val ivTree          = v.findViewById<ImageView>(R.id.iv_tree) ?: return
            val tvTitle         = v.findViewById<TextView>(R.id.tv_achievement_title) ?: return
            val tvStageLabel    = v.findViewById<TextView>(R.id.tv_stage_label) ?: return
            val tvEncouragement = v.findViewById<TextView>(R.id.tv_encouragement) ?: return
            val tvLevelBadge    = v.findViewById<TextView>(R.id.tv_level_badge) ?: return
            val tvExpValue      = v.findViewById<TextView>(R.id.tv_exp_value) ?: return
            val tvExpNext       = v.findViewById<TextView>(R.id.tv_exp_next) ?: return
            val progressExp     = v.findViewById<ProgressBar>(R.id.progress_exp) ?: return
            val tvActiveTitle   = v.findViewById<TextView>(R.id.tv_active_title) ?: return
            val dots = listOf(
                v.findViewById<View>(R.id.dot1),
                v.findViewById<View>(R.id.dot2),
                v.findViewById<View>(R.id.dot3),
                v.findViewById<View>(R.id.dot4)
            )
            refreshUi(v, ivTree, tvTitle, tvStageLabel, tvEncouragement,
                tvLevelBadge, tvExpValue, tvExpNext, progressExp, tvActiveTitle, dots)
        }
    }

    override fun onPause() {
        super.onPause()
        stopSwayAnimation()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        stopSwayAnimation()
    }
}
