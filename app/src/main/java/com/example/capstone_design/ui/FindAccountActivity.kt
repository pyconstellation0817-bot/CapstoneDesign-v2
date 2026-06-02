package com.example.capstone_design.ui

import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.capstone_design.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore

class FindAccountActivity : AppCompatActivity() {

    companion object {
        const val KEY_TAB    = "start_tab"
        const val TAB_FIND_ID = 0
        const val TAB_FIND_PW = 1
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_find_account)

        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }

        val tabFindId = findViewById<TextView>(R.id.tabFindId)
        val tabFindPw = findViewById<TextView>(R.id.tabFindPw)
        val sectionId = findViewById<LinearLayout>(R.id.sectionFindId)
        val sectionPw = findViewById<LinearLayout>(R.id.sectionFindPw)

        // 시작 탭 설정
        val startTab = intent.getIntExtra(KEY_TAB, TAB_FIND_ID)
        if (startTab == TAB_FIND_PW) showTab(TAB_FIND_PW, tabFindId, tabFindPw, sectionId, sectionPw)
        else                          showTab(TAB_FIND_ID, tabFindId, tabFindPw, sectionId, sectionPw)

        tabFindId.setOnClickListener { showTab(TAB_FIND_ID, tabFindId, tabFindPw, sectionId, sectionPw) }
        tabFindPw.setOnClickListener { showTab(TAB_FIND_PW, tabFindId, tabFindPw, sectionId, sectionPw) }

        setupFindId()
        setupFindPw()
    }

    private fun showTab(
        tab: Int,
        tabId: TextView, tabPw: TextView,
        sectionId: LinearLayout, sectionPw: LinearLayout
    ) {
        val activeColor   = 0xFF4A7C59.toInt()
        val inactiveColor = 0xFF9A9088.toInt()
        if (tab == TAB_FIND_ID) {
            tabId.setTextColor(activeColor);   tabId.setBackgroundColor(0xFFFFFFFF.toInt())
            tabPw.setTextColor(inactiveColor); tabPw.setBackgroundColor(0xFFFAF8F4.toInt())
            sectionId.visibility = View.VISIBLE
            sectionPw.visibility = View.GONE
        } else {
            tabPw.setTextColor(activeColor);   tabPw.setBackgroundColor(0xFFFFFFFF.toInt())
            tabId.setTextColor(inactiveColor); tabId.setBackgroundColor(0xFFFAF8F4.toInt())
            sectionId.visibility = View.GONE
            sectionPw.visibility = View.VISIBLE
        }
    }

    private fun setupFindId() {
        val etName   = findViewById<EditText>(R.id.etFindIdName)
        val etBirth  = findViewById<EditText>(R.id.etFindIdBirth)
        val result   = findViewById<LinearLayout>(R.id.layoutFindIdResult)
        val tvResult = findViewById<TextView>(R.id.tvFoundId)

        findViewById<TextView>(R.id.btnConfirmFindId).setOnClickListener {
            val name  = etName.text.toString().trim()
            val birth = etBirth.text.toString().trim()
            if (name.isEmpty())      { etName.error  = "이름을 입력해 주세요"; return@setOnClickListener }
            if (birth.length != 8)  { etBirth.error = "생년월일 8자리를 입력해 주세요"; return@setOnClickListener }

            Firebase.firestore.collection("users")
                .whereEqualTo("name", name)
                .whereEqualTo("birth", birth)
                .get()
                .addOnSuccessListener { docs ->
                    if (docs.isEmpty) {
                        result.visibility = View.GONE
                        Toast.makeText(this, "일치하는 회원 정보가 없습니다.", Toast.LENGTH_SHORT).show()
                    } else {
                        val foundEmail = docs.first().getString("email") ?: ""
                        result.visibility = View.VISIBLE
                        tvResult.text = foundEmail
                    }
                }
                .addOnFailureListener {
                    Toast.makeText(this, "조회 중 오류가 발생했어요. 잠시 후 다시 시도해 주세요.", Toast.LENGTH_SHORT).show()
                }
        }
    }

    private fun setupFindPw() {
        val etEmail = findViewById<EditText>(R.id.etFindPwEmail)

        findViewById<TextView>(R.id.btnConfirmFindPw).setOnClickListener {
            val email = etEmail.text.toString().trim()
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                etEmail.error = "올바른 이메일 형식이 아니에요"
                return@setOnClickListener
            }

            Firebase.auth.sendPasswordResetEmail(email)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        Toast.makeText(this,
                            "비밀번호 재설정 이메일을 보냈어요! 메일함을 확인해 주세요.",
                            Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(this,
                            "가입되지 않은 이메일이에요.",
                            Toast.LENGTH_SHORT).show()
                    }
                }
        }
    }
}
