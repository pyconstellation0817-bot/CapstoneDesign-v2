package com.example.capstone_design.ui

import android.app.ProgressDialog
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.capstone_design.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore

class SignUpActivity : AppCompatActivity() {

    private var isPwVisible        = false
    private var isPwConfirmVisible = false
    private var isEmailChecked     = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_signup)

        val etName            = findViewById<EditText>(R.id.etName)
        val etNickname        = findViewById<EditText>(R.id.etNickname)
        val etEmail           = findViewById<EditText>(R.id.etSignUpEmail)
        val etPw              = findViewById<EditText>(R.id.etSignUpPassword)
        val etPwConfirm       = findViewById<EditText>(R.id.etSignUpPasswordConfirm)
        val etBirth           = findViewById<EditText>(R.id.etBirthDate)
        val tvEmailStatus     = findViewById<TextView>(R.id.tvEmailStatus)
        val tvPwStatus        = findViewById<TextView>(R.id.tvPasswordStatus)
        val tvPwConfirmStatus = findViewById<TextView>(R.id.tvPasswordConfirmStatus)

        // 뒤로가기
        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }

        // 이메일 입력 변경 시 중복확인 초기화
        etEmail.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                if (isEmailChecked) {
                    isEmailChecked = false
                    tvEmailStatus.text = ""
                }
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        // 이메일 중복 확인
        findViewById<TextView>(R.id.btnCheckEmail).setOnClickListener {
            val email = etEmail.text.toString().trim()
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                tvEmailStatus.text = "올바른 이메일 형식이 아니에요"
                tvEmailStatus.setTextColor(0xFFC05050.toInt())
                isEmailChecked = false
                return@setOnClickListener
            }
            @Suppress("DEPRECATION")
            Firebase.auth.fetchSignInMethodsForEmail(email)
                .addOnSuccessListener { result ->
                    if (result.signInMethods?.isNotEmpty() == true) {
                        tvEmailStatus.text = "이미 사용 중인 이메일이에요"
                        tvEmailStatus.setTextColor(0xFFC05050.toInt())
                        isEmailChecked = false
                    } else {
                        tvEmailStatus.text = "사용 가능한 이메일이에요"
                        tvEmailStatus.setTextColor(0xFF4A7C59.toInt())
                        isEmailChecked = true
                    }
                }
                .addOnFailureListener {
                    tvEmailStatus.text = "이메일 확인 중 오류가 발생했어요"
                    tvEmailStatus.setTextColor(0xFFC05050.toInt())
                    isEmailChecked = false
                }
        }

        // 비밀번호 보기 토글
        findViewById<TextView>(R.id.btnToggleSignUpPw).setOnClickListener {
            isPwVisible = !isPwVisible
            etPw.transformationMethod =
                if (isPwVisible) HideReturnsTransformationMethod.getInstance()
                else PasswordTransformationMethod.getInstance()
            etPw.setSelection(etPw.text.length)
            (it as TextView).text = if (isPwVisible) "숨기기" else "보기"
        }
        findViewById<TextView>(R.id.btnToggleSignUpPwConfirm).setOnClickListener {
            isPwConfirmVisible = !isPwConfirmVisible
            etPwConfirm.transformationMethod =
                if (isPwConfirmVisible) HideReturnsTransformationMethod.getInstance()
                else PasswordTransformationMethod.getInstance()
            etPwConfirm.setSelection(etPwConfirm.text.length)
            (it as TextView).text = if (isPwConfirmVisible) "숨기기" else "보기"
        }

        // 비밀번호 유효성 실시간 확인
        etPw.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val pw = s.toString()
                when {
                    pw.length < 8 -> {
                        tvPwStatus.text = "8자 이상 입력해 주세요"
                        tvPwStatus.setTextColor(0xFFC05050.toInt())
                    }
                    !pw.any { it.isLetter() } || !pw.any { it.isDigit() } -> {
                        tvPwStatus.text = "영문과 숫자를 함께 사용해 주세요"
                        tvPwStatus.setTextColor(0xFFE07A2B.toInt())
                    }
                    else -> {
                        tvPwStatus.text = "사용 가능한 비밀번호예요"
                        tvPwStatus.setTextColor(0xFF4A7C59.toInt())
                    }
                }
                checkPwConfirm(etPw.text.toString(), etPwConfirm.text.toString(), tvPwConfirmStatus)
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        etPwConfirm.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                checkPwConfirm(etPw.text.toString(), s.toString(), tvPwConfirmStatus)
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        // 가입하기 버튼
        findViewById<TextView>(R.id.btnSignUp).setOnClickListener {
            val name     = etName.text.toString().trim()
            val nickname = etNickname.text.toString().trim()
            val email    = etEmail.text.toString().trim()
            val pw       = etPw.text.toString()
            val pwC      = etPwConfirm.text.toString()
            val birth    = etBirth.text.toString().trim()

            if (name.isEmpty())         { etName.error     = "이름을 입력해 주세요"; return@setOnClickListener }
            if (nickname.length < 2)    { etNickname.error = "닉네임을 2자 이상 입력해 주세요"; return@setOnClickListener }
            if (email.isEmpty())        { etEmail.error    = "이메일을 입력해 주세요"; return@setOnClickListener }
            if (!isEmailChecked)   {
                Toast.makeText(this, "이메일 중복 확인을 해주세요", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (pw.length < 8)     { etPw.error    = "비밀번호를 8자 이상 입력해 주세요"; return@setOnClickListener }
            if (pw != pwC)         { etPwConfirm.error = "비밀번호가 일치하지 않아요"; return@setOnClickListener }
            if (birth.length != 8) { etBirth.error = "생년월일 8자리를 입력해 주세요"; return@setOnClickListener }

            @Suppress("DEPRECATION")
            val progress = ProgressDialog(this).apply {
                setMessage("가입 중이에요…"); setCancelable(false); show()
            }

            Firebase.auth.createUserWithEmailAndPassword(email, pw)
                .addOnSuccessListener { authResult ->
                    val uid = authResult.user?.uid ?: run { progress.dismiss(); return@addOnSuccessListener }
                    val wasGuest = LoginActivity.isGuest(this)

                    val userData = hashMapOf(
                        "name"     to name,
                        "nickname" to nickname,
                        "email"    to email,
                        "birth"    to birth
                    )
                    // 닉네임 로컬 저장
                    getSharedPreferences("user_prefs", android.content.Context.MODE_PRIVATE)
                        .edit().putString("nickname", nickname).apply()

                    Firebase.firestore.collection("users").document(uid)
                        .set(userData, com.google.firebase.firestore.SetOptions.merge())
                        .addOnSuccessListener {
                            val goToLogin = {
                                progress.dismiss()
                                com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
                                Toast.makeText(this, "회원가입이 완료되었어요. 로그인해 주세요.", Toast.LENGTH_SHORT).show()
                                startActivity(Intent(this, LoginActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                                })
                            }
                            if (wasGuest) {
                                UserSyncManager.mergeUploadToCloud(uid, this) { goToLogin() }
                            } else {
                                UserSyncManager.uploadToCloud(uid, this) { goToLogin() }
                            }
                        }
                        .addOnFailureListener {
                            progress.dismiss()
                            Toast.makeText(this, "회원 정보 저장 중 오류가 발생했어요.", Toast.LENGTH_SHORT).show()
                        }
                }
                .addOnFailureListener { e ->
                    progress.dismiss()
                    val msg = when {
                        e.message?.contains("email address is already in use") == true ->
                            "이미 사용 중인 이메일이에요"
                        e.message?.contains("badly formatted") == true ->
                            "올바른 이메일 형식이 아니에요"
                        else -> "회원가입에 실패했어요. 다시 시도해 주세요."
                    }
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                }
        }
    }

    private fun checkPwConfirm(pw: String, confirm: String, tv: TextView) {
        if (confirm.isEmpty()) { tv.text = ""; return }
        if (pw == confirm) {
            tv.text = "비밀번호가 일치해요"
            tv.setTextColor(0xFF4A7C59.toInt())
        } else {
            tv.text = "비밀번호가 일치하지 않아요"
            tv.setTextColor(0xFFC05050.toInt())
        }
    }
}
