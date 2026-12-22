package com.alialanbaki.iraqidomino.model

data class Tile(val left: Int, val right: Int) {
    val pips: Int get() = left + right
    val isDouble: Boolean get() = left == right
    fun matches(end: Int): Boolean = left == end || right == end
    fun label(): String = "[$left|$right]"
}

enum class Team { A, B }

enum class GameMode {
    DUO_VS_AI,
    TWO_LOCAL,
    QUAD_VS_AI,
    QUAD_LAN
}

enum class BotDifficulty { EASY, MEDIUM, HARD }

enum class BoardSide { LEFT, RIGHT }

data class MoveOption(val tile: Tile, val side: BoardSide)

data class PlayerState(
    val index: Int,
    val name: String,
    val team: Team,
    val isHuman: Boolean,
    val hand: MutableList<Tile> = mutableListOf()
)

data class RoundResult(
    val winnerTeam: Team?,
    val pointsAwarded: Int,
    val wasBlocked: Boolean,
    val message: String
)
