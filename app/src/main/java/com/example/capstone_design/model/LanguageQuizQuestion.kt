package com.example.capstone_design.model

data class LanguageQuizQuestion(
    val id: Long = 0,
    val category: String = "언어능력",
    val question: String = "",
    val options: List<String> = emptyList(),
    val answer: String = "",
    val score: Int = 10,
    val difficulty: Int = 1
)
