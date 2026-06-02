package com.example.capstone_design.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.example.capstone_design.R
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore // 🌟 파이어베이스 데이터베이스 추가
import com.journeyapps.barcodescanner.ScanContract // 🌟 QR 스캐너 추가
import com.journeyapps.barcodescanner.ScanIntentResult
import com.journeyapps.barcodescanner.ScanOptions
import com.kakao.sdk.auth.model.OAuthToken
import com.kakao.sdk.common.model.ClientError
import com.kakao.sdk.common.model.ClientErrorCause
import com.kakao.sdk.user.UserApiClient
import kotlin.jvm.java

class LoginActivity : AppCompatActivity() {

    companion object {
        private const val PREFS_AUTH    = "auth_prefs"
        private const val KEY_LOGGED_IN = "is_logged_in"
        private const val KEY_IS_GUEST  = "is_guest"

        fun isLoggedIn(context: Context): Boolean =
            context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE)
                .getBoolean(KEY_LOGGED_IN, false)

        fun isGuest(context: Context): Boolean =
            context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE)
                .getBoolean(KEY_IS_GUEST, false)

        fun saveLoginState(context: Context, guest: Boolean = false) {
            context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_LOGGED_IN, true)
                .putBoolean(KEY_IS_GUEST, guest)
                .apply()
        }

        fun logout(context: Context) {
            context.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_LOGGED_IN, false)
                .putBoolean(KEY_IS_GUEST, false)
                .apply()
            com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
        }
    }

    private var isPwVisible = false
    private var googleSignInClient: GoogleSignInClient? = null

    // Google 로그인 결과 처리
    private val googleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            firebaseAuthWithGoogle(account.idToken!!)
        } catch (e: ApiException) {
            Toast.makeText(this, "Google 로그인에 실패했어요", Toast.LENGTH_SHORT).show()
        }
    }

    // 🌟 [추가됨] QR 스캐너 결과 처리 런처
    private val qrScanLauncher = registerForActivityResult(ScanContract()) { result: ScanIntentResult ->
        if (result.contents != null) {
            val seniorUid = result.contents
            Toast.makeText(this, "QR 인식 성공! 연동을 시작합니다.", Toast.LENGTH_SHORT).show()
            connectParentAndSenior(seniorUid) // 읽어낸 어르신 UID로 연결 시작
        } else {
            Toast.makeText(this, "연동이 취소되었습니다.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (isLoggedIn(this)) {
            val firebaseUser = FirebaseAuth.getInstance().currentUser

            if (isGuest(this) || firebaseUser != null) {
                // 🌟 [수정됨] 자동 로그인 시 보호자 역할(Role) 확인 후 화면 분기
                val role = getSharedPreferences("AppConfig", Context.MODE_PRIVATE).getString("userRole", "SENIOR")
                if (role == "GUARDIAN") {
                    startActivity(Intent(this, GuardianMainActivity::class.java))
                    finish()
                    return
                }

                goHome()
                return
            }
            logout(this)
        }

        setContentView(R.layout.activity_login)

        setupGoogleSignIn()
        setupViews()
    }

    private fun setupGoogleSignIn() {
        val webClientIdRes = resources.getIdentifier(
            "default_web_client_id", "string", packageName
        )
        if (webClientIdRes != 0) {
            val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(getString(webClientIdRes))
                .requestEmail()
                .build()
            googleSignInClient = GoogleSignIn.getClient(this, gso)
        }
    }

    private fun setupViews() {
        val etEmail    = findViewById<EditText>(R.id.etEmail)
        val etPassword = findViewById<EditText>(R.id.etPassword)

        // 비밀번호 보기/숨기기
        findViewById<TextView>(R.id.btnTogglePw).setOnClickListener {
            isPwVisible = !isPwVisible
            etPassword.transformationMethod =
                if (isPwVisible) HideReturnsTransformationMethod.getInstance()
                else PasswordTransformationMethod.getInstance()
            etPassword.setSelection(etPassword.text.length)
            (it as TextView).text = if (isPwVisible) "숨기기" else "보기"
        }

        // 이메일 로그인
        findViewById<TextView>(R.id.btnLogin).setOnClickListener {
            val email = etEmail.text.toString().trim()
            val pw    = etPassword.text.toString()
            if (email.isEmpty()) { etEmail.error = "이메일을 입력해 주세요"; return@setOnClickListener }
            if (pw.isEmpty())    { etPassword.error = "비밀번호를 입력해 주세요"; return@setOnClickListener }

            FirebaseAuth.getInstance().signInWithEmailAndPassword(email, pw)
                .addOnSuccessListener { authResult ->
                    val uid = authResult.user?.uid
                    val wasGuest = isGuest(this)
                    saveLoginState(this, guest = false)
                    if (uid != null) {
                        syncAndGoHome(uid, wasGuest)
                    } else {
                        goHome()
                    }
                }
                .addOnFailureListener {
                    Toast.makeText(this, "이메일 또는 비밀번호를 확인해 주세요", Toast.LENGTH_SHORT).show()
                }
        }

        // 아이디/비밀번호 찾기, 회원가입, 게스트 시작 등 기존 이벤트
        findViewById<TextView>(R.id.btnFindId).setOnClickListener {
            startActivity(Intent(this, FindAccountActivity::class.java).putExtra(FindAccountActivity.KEY_TAB, FindAccountActivity.TAB_FIND_ID))
        }
        findViewById<TextView>(R.id.btnFindPw).setOnClickListener {
            startActivity(Intent(this, FindAccountActivity::class.java).putExtra(FindAccountActivity.KEY_TAB, FindAccountActivity.TAB_FIND_PW))
        }
        findViewById<TextView>(R.id.btnGoSignUp).setOnClickListener {
            startActivity(Intent(this, SignUpActivity::class.java))
        }
        findViewById<TextView>(R.id.btnGuestLogin).setOnClickListener {
            saveLoginState(this, guest = true)
            goHome()
        }
        findViewById<TextView>(R.id.btnKakaoLogin).setOnClickListener { loginWithKakao() }
        findViewById<TextView>(R.id.btnGoogleLogin).setOnClickListener {
            val client = googleSignInClient
            if (client == null) {
                Toast.makeText(this, "Google 로그인 설정 중이에요", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            client.signOut().addOnCompleteListener {
                googleLauncher.launch(client.signInIntent)
            }
        }

        // 🌟 [추가됨] 보호자 QR 스캔 버튼 로직
        findViewById<TextView>(R.id.btnGuardianQr)?.setOnClickListener {
            val auth = FirebaseAuth.getInstance()
            // 보호자 UID를 생성하기 위해 로그인 안 된 상태면 익명 계정으로 빠르게 진입
            if (auth.currentUser == null) {
                auth.signInAnonymously().addOnSuccessListener {
                    startQRScanner()
                }.addOnFailureListener {
                    Toast.makeText(this, "네트워크 연결을 확인해주세요.", Toast.LENGTH_SHORT).show()
                }
            } else {
                startQRScanner()
            }
        }
    }

    // ── QR 연동 (보호자) ──────────────────────────────────────────────

    // 스마트폰 카메라를 켜서 QR을 인식하는 함수
    private fun startQRScanner() {
        val options = ScanOptions().apply {
            setCaptureActivity(CustomScannerActivity::class.java) // 🌟 세로 스캐너 화면으로 강제 지정 연결!
            setOrientationLocked(true) // 화면 돌아가지 않게 꽉 고정
            setPrompt("스마트폰의 연동 QR 코드를 사각형 안에 맞춰주세요.")
            setBeepEnabled(true)
            setBarcodeImageEnabled(false)
        }
        qrScanLauncher.launch(options)
    }

    // 읽어낸 어르신 UID를 바탕으로 데이터베이스에 연동 정보를 기록하는 함수
    private fun connectParentAndSenior(seniorUid: String) {
        val db = FirebaseFirestore.getInstance()
        val myParentUid = FirebaseAuth.getInstance().currentUser?.uid

        if (myParentUid != null) {
            val connectionData = hashMapOf(
                "guardianUid" to myParentUid,
                "seniorUid" to seniorUid,
                "connectedAt" to System.currentTimeMillis()
            )

            db.collection("connections")
                .document(myParentUid)
                .set(connectionData)
                .addOnSuccessListener {
                    // 내 기기를 '보호자 모드'로 영구 저장 및 로그인 상태 유지 처리
                    val sharedPref = getSharedPreferences("AppConfig", Context.MODE_PRIVATE)
                    sharedPref.edit().putString("userRole", "GUARDIAN").apply()
                    saveLoginState(this, guest = false)

                    Toast.makeText(this, "기기 연동 완료! 🎉", Toast.LENGTH_LONG).show()

                    val intent = Intent(this, GuardianMainActivity::class.java)
                    startActivity(intent)
                    finish()
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "연동 데이터 저장 실패: ${e.message}", Toast.LENGTH_SHORT).show()
                }
        }
    }

    // ── 카카오 로그인 ──────────────────────────────────────────────

    private fun loginWithKakao() {
        val callback: (OAuthToken?, Throwable?) -> Unit = { token, error ->
            if (error != null) {
                Toast.makeText(this, "카카오 로그인에 실패했어요", Toast.LENGTH_SHORT).show()
            } else if (token != null) {
                handleKakaoLoginSuccess()
            }
        }

        if (UserApiClient.instance.isKakaoTalkLoginAvailable(this)) {
            UserApiClient.instance.loginWithKakaoTalk(this) { token, error ->
                if (error != null) {
                    if (error is ClientError && error.reason == ClientErrorCause.Cancelled) return@loginWithKakaoTalk
                    UserApiClient.instance.loginWithKakaoAccount(this, callback = callback)
                } else if (token != null) {
                    handleKakaoLoginSuccess()
                }
            }
        } else {
            UserApiClient.instance.loginWithKakaoAccount(this, callback = callback)
        }
    }

    private fun handleKakaoLoginSuccess() {
        saveLoginState(this, guest = false)
        goHome()
    }

    // ── 구글 로그인 ──────────────────────────────────────────────

    private fun firebaseAuthWithGoogle(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        FirebaseAuth.getInstance().signInWithCredential(credential)
            .addOnSuccessListener { authResult ->
                val uid = authResult.user?.uid
                val wasGuest = isGuest(this)
                saveLoginState(this, guest = false)
                if (uid != null) {
                    syncAndGoHome(uid, wasGuest)
                } else {
                    goHome()
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "로그인 실패: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }

    // ── 동기화 후 홈 이동 ────────────────────────────────────────

    private fun syncAndGoHome(uid: String, wasGuest: Boolean) {
        if (wasGuest) {
            UserSyncManager.mergeUploadToCloud(uid, this) { goHome() }
        } else {
            UserSyncManager.downloadFromCloud(uid, this) { goHome() }
        }
    }

    // ─────────────────────────────────────────────────────────────

    private fun goHome() {
        startActivity(Intent(this, HomeActivity::class.java))
        finish()
    }
}