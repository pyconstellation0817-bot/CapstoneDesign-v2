package com.example.capstone_design.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SwitchCompat
import androidx.fragment.app.Fragment
import com.example.capstone_design.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class SettingsFragment : Fragment() {

    companion object {
        private const val PREFS_SETTINGS  = "app_settings"
        private const val KEY_VIBRATION   = "vibration_enabled"
        private const val KEY_SOUND       = "sound_enabled"

        fun isVibrationEnabled(context: Context): Boolean =
            context.getSharedPreferences(PREFS_SETTINGS, Context.MODE_PRIVATE)
                .getBoolean(KEY_VIBRATION, true)

        fun isSoundEnabled(context: Context): Boolean =
            context.getSharedPreferences(PREFS_SETTINGS, Context.MODE_PRIVATE)
                .getBoolean(KEY_SOUND, true)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_settings, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupAccountSection(view)
        setupExpSection(view)
        setupAchievementsSection(view)
        setupDisplaySection(view)
        setupMiscSection(view)
    }

    // ── 계정 관리 ─────────────────────────────────────────────
    private fun setupAccountSection(view: View) {
        val isGuest     = LoginActivity.isGuest(requireContext())
        val firebaseUser = Firebase.auth.currentUser

        val tvName    = view.findViewById<TextView>(R.id.tvUserName)
        val tvEmail   = view.findViewById<TextView>(R.id.tvUserEmail)
        val tvBadge   = view.findViewById<TextView>(R.id.tvAccountBadge)
        val rowLogin  = view.findViewById<View>(R.id.rowLogin)
        val rowSignUp = view.findViewById<View>(R.id.rowSignUp)
        val divider   = view.findViewById<View>(R.id.dividerSignUp)
        val rowLogout = view.findViewById<View>(R.id.rowLogout)

        if (isGuest) {
            // 게스트 상태: 이름/이메일 안내 + 로그인·회원가입 버튼 노출
            tvName.text  = "게스트 모드"
            tvEmail.text = "로그인하면 학습 데이터가 저장돼요 ☁️"
            tvBadge.text = "게스트"
            tvBadge.setTextColor(0xFF9A9088.toInt())

            rowLogin.visibility  = View.VISIBLE
            divider.visibility   = View.VISIBLE
            rowSignUp.visibility = View.VISIBLE
            rowLogout.visibility = View.GONE

            rowLogin.setOnClickListener  { goTo(LoginActivity::class.java) }
            rowSignUp.setOnClickListener { goTo(SignUpActivity::class.java) }

        } else {
            // 로그인 상태: 닉네임(없으면 이메일 앞부분) + 로그아웃 버튼 노출
            val email    = firebaseUser?.email
            val nickname = requireContext()
                .getSharedPreferences("user_prefs", android.content.Context.MODE_PRIVATE)
                .getString("nickname", "") ?: ""
            tvName.text  = if (nickname.isNotEmpty()) nickname else (email?.substringBefore("@") ?: "사용자")
            tvEmail.text = email ?: ""
            tvBadge.text = "로그인됨"
            tvBadge.setTextColor(0xFF4A7C59.toInt())

            rowLogin.visibility  = View.GONE
            divider.visibility   = View.GONE
            rowSignUp.visibility = View.GONE
            rowLogout.visibility = View.VISIBLE

            rowLogout.setOnClickListener {
                AlertDialog.Builder(requireContext())
                    .setTitle("로그아웃")
                    .setMessage("로그아웃 하시겠어요?")
                    .setPositiveButton("로그아웃") { _, _ ->
                        Firebase.auth.signOut()
                        LoginActivity.logout(requireContext())
                        goTo(LoginActivity::class.java)
                    }
                    .setNegativeButton("취소", null)
                    .show()
            }
        }
    }

    private fun <T> goTo(cls: Class<T>) {
        LoginActivity.logout(requireContext())
        startActivity(
            Intent(requireContext(), cls)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
    }

    // ── 나의 성장 (EXP) ───────────────────────────────────────
    private fun setupExpSection(view: View) {
        val ctx  = requireContext()
        val info = ExpManager.getLevelInfo(ctx)
        val exp  = ExpManager.getTotalExp(ctx)
        val prog = (ExpManager.getLevelProgress(ctx) * 100).toInt()
        val toNext = ExpManager.getExpToNext(ctx)

        val activeTitle = ExpManager.getActiveTitle(ctx)
        val levelText = if (activeTitle != null)
            "Lv.${info.level}  ${info.icon} ${info.label}  ·  $activeTitle"
        else
            "Lv.${info.level}  ${info.icon} ${info.label}"
        view.findViewById<TextView>(R.id.tvExpLevel)?.text = levelText

        view.findViewById<TextView>(R.id.tvExpTotal)?.text = "$exp XP"

        view.findViewById<ProgressBar>(R.id.progressExpBar)?.apply {
            max      = 100
            progress = prog
        }

        view.findViewById<TextView>(R.id.tvExpNextLabel)?.text =
            if (info.level >= 100) "최고 레벨 달성! 👑"
            else "다음 레벨까지 ${toNext} XP"

        view.findViewById<TextView>(R.id.tvCurrentActiveTitle)?.text =
            activeTitle ?: "칭호 없음"
    }

    // ── 나의 칭호 ─────────────────────────────────────────────
    private fun setupAchievementsSection(view: View) {
        val ctx       = requireContext()
        val container = view.findViewById<ViewGroup>(R.id.layoutAchievements)
        container.removeAllViews()

        val allTitles   = ExpManager.getAllUnlockedTitles(ctx)
        val activeTitle = ExpManager.getActiveTitle(ctx)

        if (allTitles.isEmpty()) {
            val tv = TextView(ctx).apply {
                text     = "아직 칭호가 없어요.\n퀴즈를 풀어보세요! 🌱"
                textSize = 15f
                setTextColor(0xFF9A9088.toInt())
                gravity  = android.view.Gravity.CENTER
                setPadding(20, 24, 20, 24)
            }
            container.addView(tv)
            return
        }

        val dp = resources.displayMetrics.density

        allTitles.forEachIndexed { index, title ->
            val isActive = (title == activeTitle)

            val row = android.widget.LinearLayout(ctx).apply {
                orientation   = android.widget.LinearLayout.HORIZONTAL
                gravity       = android.view.Gravity.CENTER_VERTICAL
                minimumHeight = (56 * dp).toInt()
                setPadding((20 * dp).toInt(), 0, (20 * dp).toInt(), 0)
                isClickable = true
                isFocusable  = true
                android.util.TypedValue().also {
                    ctx.theme.resolveAttribute(android.R.attr.selectableItemBackground, it, true)
                    setBackgroundResource(it.resourceId)
                }
                setOnClickListener { selectTitle(ctx, title, view) }
            }

            val tvTitle = TextView(ctx).apply {
                text     = title
                textSize = 16f
                setTextColor(if (isActive) 0xFF2E7D32.toInt() else 0xFF2A2520.toInt())
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                layoutParams = android.widget.LinearLayout.LayoutParams(
                    0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f
                )
            }

            val tvCheck = TextView(ctx).apply {
                text     = if (isActive) "✓ 착용 중" else "착용하기"
                textSize = 13f
                setTextColor(if (isActive) 0xFF2E7D32.toInt() else 0xFF9A9088.toInt())
            }

            row.addView(tvTitle)
            row.addView(tvCheck)
            container.addView(row)

            if (index < allTitles.size - 1) {
                container.addView(View(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
                    setBackgroundColor(0xFFF0EDE8.toInt())
                })
            }
        }
    }

    private fun selectTitle(ctx: android.content.Context, title: String, view: View) {
        val current = ExpManager.getActiveTitle(ctx)
        if (title == current) {
            // 이미 착용 중이면 해제
            ExpManager.setActiveTitle(ctx, "")
        } else {
            ExpManager.setActiveTitle(ctx, title)
        }
        // UI 갱신
        setupAchievementsSection(view)
        setupExpSection(view)
    }

    // ── 화면 설정 ─────────────────────────────────────────────
    private fun setupDisplaySection(view: View) {
        val switchVibration = view.findViewById<SwitchCompat>(R.id.switchVibration)
        switchVibration.isChecked = isVibrationEnabled(requireContext())
        switchVibration.setOnCheckedChangeListener { _, isChecked ->
            requireContext()
                .getSharedPreferences(PREFS_SETTINGS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_VIBRATION, isChecked)
                .apply()
        }

        val switchSound = view.findViewById<SwitchCompat>(R.id.switchSound)
        switchSound.isChecked = isSoundEnabled(requireContext())
        switchSound.setOnCheckedChangeListener { _, isChecked ->
            requireContext()
                .getSharedPreferences(PREFS_SETTINGS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_SOUND, isChecked)
                .apply()
        }

        // 글자 크기 버튼 3단계
        val btnSmall  = view.findViewById<TextView>(R.id.btnFontSmall)
        val btnMedium = view.findViewById<TextView>(R.id.btnFontMedium)
        val btnLarge  = view.findViewById<TextView>(R.id.btnFontLarge)

        refreshFontHighlight(btnSmall, btnMedium, btnLarge)

        btnSmall.setOnClickListener {
            FontSizeManager.setStep(requireContext(), FontSizeManager.STEP_SMALL)
            (activity as? BaseActivity)?.applyCurrentFontScale()
            refreshFontHighlight(btnSmall, btnMedium, btnLarge)
        }
        btnMedium.setOnClickListener {
            FontSizeManager.setStep(requireContext(), FontSizeManager.STEP_MEDIUM)
            (activity as? BaseActivity)?.applyCurrentFontScale()
            refreshFontHighlight(btnSmall, btnMedium, btnLarge)
        }
        btnLarge.setOnClickListener {
            FontSizeManager.setStep(requireContext(), FontSizeManager.STEP_LARGE)
            (activity as? BaseActivity)?.applyCurrentFontScale()
            refreshFontHighlight(btnSmall, btnMedium, btnLarge)
        }
    }

    private fun refreshFontHighlight(
        btnSmall: TextView,
        btnMedium: TextView,
        btnLarge: TextView
    ) {
        val current = FontSizeManager.getCurrentStep(requireContext())
        val active  = 0xFF4A7C59.toInt()
        val inactive = 0xFF9A9088.toInt()
        btnSmall.setTextColor( if (current == FontSizeManager.STEP_SMALL)  active else inactive)
        btnMedium.setTextColor(if (current == FontSizeManager.STEP_MEDIUM) active else inactive)
        btnLarge.setTextColor( if (current == FontSizeManager.STEP_LARGE)  active else inactive)
    }

    // ── 기타 ─────────────────────────────────────────────────
    private fun setupMiscSection(view: View) {
        val versionName = try {
            requireContext().packageManager
                .getPackageInfo(requireContext().packageName, 0).versionName
        } catch (e: Exception) { "1.0.0" }
        view.findViewById<TextView>(R.id.tvAppVersion).text = versionName
    }

    override fun onResume() {
        super.onResume()
        view?.let { v ->
            setupAccountSection(v)
            setupExpSection(v)
            setupAchievementsSection(v)
        }
    }
}
