package com.example.capstone_design.ui

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.widget.TextView
import com.example.capstone_design.R

class CognitiveStartActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {



        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cognitive_start)
        setupFontSizeButton()

        val isDebug = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (isDebug) ScoreManager.resetAll(this)

        findViewById<TextView>(R.id.btnStart).setOnClickListener {
            startActivity(
                Intent(this, InitialAssessmentQuizActivity::class.java)
                    .putExtra(InitialAssessmentQuizActivity.KEY_SOURCE, InitialAssessmentQuizActivity.SOURCE_INITIAL)
            )
        }

        findViewById<TextView>(R.id.btnSkip).setOnClickListener {
            ScoreManager.markPreTestDone(this)
            startActivity(Intent(this, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
        }
    }
}