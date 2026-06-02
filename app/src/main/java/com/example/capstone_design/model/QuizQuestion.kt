package com.example.capstone_design.model

import com.google.gson.annotations.SerializedName

data class QuizQuestion(
    val id: String,
    val domain: String,
    val question: String,
    val options: List<String>,
    val answer: String,
    val difficulty: Int = 1,
    @SerializedName("reward_exp") val rewardExp: Int = 10
) {
    val hasBlanks: Boolean get() = question.contains("[ ]")
}
