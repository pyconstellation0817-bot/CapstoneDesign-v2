package com.example.capstone_design.ui

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.viewpager2.widget.ViewPager2
import com.example.capstone_design.R
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore

class HomeActivity : BaseActivity() {

    private lateinit var viewPager: ViewPager2

    companion object {
        // 디버그 모드에서 앱 실행 시 1회만 검사 화면 표시 (프로세스 재시작 시 초기화)
        private var debugCognitiveShown = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val isDebug = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val shouldShow = if (isDebug) !debugCognitiveShown else !ScoreManager.isPreTestDone(this)
        if (shouldShow) {
            if (isDebug) debugCognitiveShown = true
            startActivity(Intent(this, CognitiveStartActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_home)
        checkFirestoreStructure()

        viewPager = findViewById(R.id.viewPager)
        viewPager.adapter = MainPagerAdapter(this)

        // 저장된 글자 크기 즉시 적용 (페이지 전환 시에도)
        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                applyCurrentFontScale()
            }
        })


        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (viewPager.currentItem != 0) {
                    viewPager.currentItem = 0
                } else {
                    AlertDialog.Builder(this@HomeActivity)
                        .setMessage("앱을 종료할까요?")
                        .setPositiveButton("종료") { _, _ -> finish() }
                        .setNegativeButton("취소", null)
                        .show()
                }
            }
        })
    }

    fun navigateToPage(page: Int) {
        viewPager.currentItem = page
    }

    private fun checkFirestoreStructure() {
        val db = Firebase.firestore
        val candidates = listOf(
            "questions", "quiz", "proverb", "idiom", "native", "ox", "picture", "write",
            "proverb_questions", "idiom_questions", "native_questions",
            "ox_questions", "picture_questions", "write_questions",
            "집중문제", "언어능력", "언어 능력", "language", "attention", "memory"
        )
        Log.d("DBStructure", "=== Firestore 연결 테스트 시작 ===")

        // 연결 자체가 되는지 먼저 확인
        db.collection(candidates[0]).limit(1).get()
            .addOnSuccessListener {
                Log.d("DBStructure", "✅ Firebase 연결 성공")
                Toast.makeText(this, "Firebase 연결 성공", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Log.e("DBStructure", "🚫 Firebase 연결 실패: ${e.message}")
                Toast.makeText(this, "Firebase 연결 실패: ${e.message}", Toast.LENGTH_LONG).show()
            }

        // 컬렉션별 데이터 탐색
        candidates.forEach { colName ->
            db.collection(colName).limit(1).get()
                .addOnSuccessListener { result ->
                    if (!result.isEmpty) {
                        val doc = result.documents[0]
                        Log.d("DBStructure", "✅ 컬렉션 발견: [$colName]")
                        Log.d("DBStructure", "   필드: ${doc.data?.keys}")
                        Log.d("DBStructure", "   샘플: ${doc.data}")
                    } else {
                        Log.d("DBStructure", "⬜ 비어있음: [$colName]")
                    }
                }
                .addOnFailureListener { e ->
                    Log.e("DBStructure", "🚫 오류 [$colName]: ${e.message}")
                }
        }

        // 최상위 컬렉션 목록 전체 조회
        db.collection("언어능력").get()
            .addOnSuccessListener { result ->
                Log.d("DBStructure", "언어능력 전체 문서 수: ${result.size()}")
                result.documents.take(2).forEach { doc ->
                    Log.d("DBStructure", "  문서ID: ${doc.id}, 필드: ${doc.data?.keys}")
                }
            }
    }
}
