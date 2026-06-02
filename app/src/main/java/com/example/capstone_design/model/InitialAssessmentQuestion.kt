package com.example.capstone_design.model

data class InitialAssessmentQuestion(
    val id: String = "",
    val type: String = "",
    val domain: String = "",
    val question: String = "",
    val options: List<String> = emptyList(),
    val optionScores: List<Int> = emptyList(),
    val answer: String = "",
    val score: Int = 1
)
