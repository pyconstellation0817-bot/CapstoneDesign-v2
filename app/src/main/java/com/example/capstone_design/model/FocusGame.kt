package com.example.capstone_design.model

data class FocusGame(
    val id: Int = 0,
    val base: String = "",
    val target: String = "",
    val gridSize: Int = 4,
    val difficulty: Int = 1,
    val score: Int = 10,
    val category: String = ""
)
