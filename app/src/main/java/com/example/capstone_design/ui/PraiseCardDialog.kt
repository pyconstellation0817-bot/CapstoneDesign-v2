package com.example.capstone_design.ui

import android.animation.ObjectAnimator
import android.app.Dialog
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.Button
import android.widget.TextView
import com.example.capstone_design.R

object PraiseCardDialog {

    fun show(context: Context, card: ExpManager.PraiseCard, onDismiss: (() -> Unit)? = null) {
        val dialog = Dialog(context, android.R.style.Theme_Translucent_NoTitleBar)
        val view = LayoutInflater.from(context).inflate(R.layout.dialog_praise_card, null)

        view.findViewById<TextView>(R.id.tv_praise_emoji).text   = card.emoji
        view.findViewById<TextView>(R.id.tv_praise_title).text   = card.title
        view.findViewById<TextView>(R.id.tv_praise_message).text = card.message
        val tvNewTitle = view.findViewById<TextView>(R.id.tv_praise_new_title)
        if (card.expTitle != null) {
            tvNewTitle.visibility = View.VISIBLE
            tvNewTitle.text = "「${card.expTitle}」 칭호 획득!"
        } else {
            tvNewTitle.visibility = View.GONE
        }

        dialog.setContentView(view)
        dialog.setCancelable(true)

        // 팝업 등장 애니메이션
        view.scaleX = 0.6f
        view.scaleY = 0.6f
        view.alpha  = 0f
        view.animate()
            .scaleX(1f).scaleY(1f).alpha(1f)
            .setDuration(400)
            .setInterpolator(OvershootInterpolator(1.2f))
            .start()

        // 이모지 바운스
        val emojiView = view.findViewById<TextView>(R.id.tv_praise_emoji)
        val bounce = ObjectAnimator.ofFloat(emojiView, "translationY", 0f, -18f, 0f).apply {
            duration    = 700
            repeatCount = 3
            interpolator = OvershootInterpolator(1.5f)
        }
        bounce.startDelay = 300
        bounce.start()

        view.findViewById<Button>(R.id.btn_praise_ok).setOnClickListener {
            dialog.dismiss()
        }

        dialog.setOnDismissListener { onDismiss?.invoke() }
        dialog.show()

        // 다이얼로그 크기 조정
        dialog.window?.setLayout(
            (context.resources.displayMetrics.widthPixels * 0.88).toInt(),
            android.view.WindowManager.LayoutParams.WRAP_CONTENT
        )
        dialog.window?.setGravity(android.view.Gravity.CENTER)
    }

    /** 퀴즈 완료 후 카드들을 순서대로 표시. 모두 닫히면 onComplete 호출 */
    fun showAll(context: Context, cards: List<ExpManager.PraiseCard>, onComplete: (() -> Unit)? = null) {
        if (cards.isEmpty()) { onComplete?.invoke(); return }
        val queue = ArrayDeque(cards)
        fun showNext() {
            val card = queue.removeFirstOrNull() ?: run { onComplete?.invoke(); return }
            show(context, card) { showNext() }
        }
        showNext()
    }
}
