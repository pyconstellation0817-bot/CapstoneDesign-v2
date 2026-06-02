package com.example.capstone_design.ui

import java.io.Serializable

data class QuizResultItem(
    val question: String,
    val correct: Boolean
) : Serializable
