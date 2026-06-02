package com.example.capstone_design.ui

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.example.capstone_design.R

class TitlesBottomSheet : BottomSheetDialogFragment() {

    private lateinit var content: LinearLayout

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        val dp = ctx.resources.displayMetrics.density

        val scroll = ScrollView(ctx).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((20 * dp).toInt(), (20 * dp).toInt(), (20 * dp).toInt(), (32 * dp).toInt())
        }

        buildContent()
        scroll.addView(content)
        return scroll
    }

    private fun buildContent() {
        val ctx = requireContext()
        val dp = ctx.resources.displayMetrics.density
        content.removeAllViews()

        val unlocked = TitleManager.getUnlockedTitles(ctx)
        val activeTitle = ExpManager.getActiveTitle(ctx)
        val solved  = TitleManager.getTotalSolved(ctx)
        val correct = TitleManager.getTotalCorrect(ctx)
        val streak  = TitleManager.getMaxStreak(ctx)

        content.addView(TextView(ctx).apply {
            text = "🏅 나의 칭호"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#2A2520"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, (6 * dp).toInt())
        })

        content.addView(TextView(ctx).apply {
            text = if (!activeTitle.isNullOrEmpty()) "현재 착용: $activeTitle" else "착용 중인 칭호가 없어요"
            textSize = 14f
            setTextColor(if (!activeTitle.isNullOrEmpty()) Color.parseColor("#2E7D32") else Color.parseColor("#9A9088"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, (18 * dp).toInt())
        })

        buildSection("📖 풀이 횟수", TitleManager.SOLVED_TITLES,  unlocked, activeTitle, solved)
        buildSection("⭐ 정답 횟수", TitleManager.CORRECT_TITLES, unlocked, activeTitle, correct)
        buildSection("🔥 연속 정답", TitleManager.STREAK_TITLES,  unlocked, activeTitle, streak)
    }

    private fun buildSection(
        label: String,
        defs: List<TitleManager.TitleDef>,
        unlocked: List<String>,
        activeTitle: String?,
        currentValue: Int
    ) {
        val ctx = requireContext()
        val dp = ctx.resources.displayMetrics.density

        content.addView(TextView(ctx).apply {
            text = label
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#4A7C59"))
            setPadding(0, (12 * dp).toInt(), 0, (8 * dp).toInt())
        })

        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_streak_card)
            setPadding((14 * dp).toInt(), (6 * dp).toInt(), (14 * dp).toInt(), (6 * dp).toInt())
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = (4 * dp).toInt() }
        }

        defs.forEachIndexed { idx, def ->
            val isUnlocked = def.title in unlocked
            val isActive   = def.title == activeTitle

            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = (58 * dp).toInt()
                setPadding(0, (6 * dp).toInt(), 0, (6 * dp).toInt())
                alpha = if (isUnlocked) 1.0f else 0.38f
                if (isUnlocked) {
                    isClickable = true
                    isFocusable  = true
                    TypedValue().also {
                        ctx.theme.resolveAttribute(android.R.attr.selectableItemBackground, it, true)
                        setBackgroundResource(it.resourceId)
                    }
                    setOnClickListener { onTitleTapped(def.title) }
                }
            }

            row.addView(TextView(ctx).apply {
                text = if (isUnlocked) "🏅" else "🔒"
                textSize = 22f
                setPadding(0, 0, (12 * dp).toInt(), 0)
            })

            val col = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(ctx).apply {
                text = def.title
                textSize = 15f
                typeface = if (isActive) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(when {
                    isActive   -> Color.parseColor("#2E7D32")
                    isUnlocked -> Color.parseColor("#2A2520")
                    else       -> Color.parseColor("#A0A0A0")
                })
            })
            if (!isUnlocked) {
                val remaining = (def.threshold - currentValue).coerceAtLeast(0)
                col.addView(TextView(ctx).apply {
                    text = "${def.hint}  ·  ${remaining}개 남음"
                    textSize = 12f
                    setTextColor(Color.parseColor("#B0A898"))
                    setPadding(0, (2 * dp).toInt(), 0, 0)
                })
            }
            row.addView(col)

            if (isUnlocked) {
                row.addView(TextView(ctx).apply {
                    text = if (isActive) "✓ 착용 중" else "착용하기"
                    textSize = 13f
                    setTextColor(if (isActive) Color.parseColor("#2E7D32") else Color.parseColor("#9A9088"))
                    setPadding((8 * dp).toInt(), 0, 0, 0)
                })
            }

            card.addView(row)

            if (idx < defs.size - 1) {
                card.addView(View(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, 1
                    )
                    setBackgroundColor(Color.parseColor("#F0EDE8"))
                })
            }
        }
        content.addView(card)
    }

    private fun onTitleTapped(title: String) {
        val ctx = requireContext()
        val current = ExpManager.getActiveTitle(ctx)
        ExpManager.setActiveTitle(ctx, if (title == current) "" else title)
        buildContent()
    }
}
