package com.example.capstone_design.model

data class ProverbItem(
    val id: String,
    val domain: String,
    val content: ProverbContent,
    val modes: List<ProverbMode>,
    val difficulty: Int = 1,
    val rewardExp: Int = 10
)

data class ProverbContent(val term: String, val meaning: String)

data class ProverbMode(
    val type: String,
    val question: String,
    val answerText: String = "",
    val answerIndex: Int = -1,
    val options: List<String> = emptyList(),
    val imageOptions: List<String> = emptyList()
)
