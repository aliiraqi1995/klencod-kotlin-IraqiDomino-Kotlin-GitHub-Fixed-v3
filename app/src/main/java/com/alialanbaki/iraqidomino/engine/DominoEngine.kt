package com.alialanbaki.iraqidomino.engine

import com.alialanbaki.iraqidomino.model.BoardSide
import com.alialanbaki.iraqidomino.model.GameMode
import com.alialanbaki.iraqidomino.model.MoveOption
import com.alialanbaki.iraqidomino.model.PlayerState
import com.alialanbaki.iraqidomino.model.RoundResult
import com.alialanbaki.iraqidomino.model.Team
import com.alialanbaki.iraqidomino.model.Tile

class DominoEngine(val mode: GameMode) {

    val players: MutableList<PlayerState> = mutableListOf()
    val boneyard: MutableList<Tile> = mutableListOf()
    val board: MutableList<Tile> = mutableListOf()
    val passedBySeat: MutableMap<Int, MutableSet<Int>> = mutableMapOf()

    var leftEnd: Int? = null
        private set
    var rightEnd: Int? = null
        private set
    var currentTurn: Int = 0
        private set
    var consecutivePasses: Int = 0
        private set
    var scoreA: Int = 0
        private set
    var scoreB: Int = 0
        private set

    fun setupPlayers(customNames: List<Pair<String, Boolean>>? = null) {
        players.clear()
        when (mode) {
            GameMode.DUO_VS_AI, GameMode.TWO_LOCAL -> {
                val p1 = customNames?.getOrNull(0) ?: ("لاعب 1" to true)
                val p2 = customNames?.getOrNull(1) ?: (
                    if (mode == GameMode.TWO_LOCAL) ("لاعب 2" to true) else ("الجهاز" to false)
                )
                players.add(PlayerState(0, p1.first, Team.A, p1.second))
                players.add(PlayerState(1, p2.first, Team.B, p2.second))
            }
            GameMode.QUAD_VS_AI, GameMode.QUAD_LAN -> {
                val defaults = listOf(
                    "أنت" to true,
                    "خصم 1" to false,
                    "شريكك" to false,
                    "خصم 2" to false
                )
                for (i in 0 until 4) {
                    val cfg = customNames?.getOrNull(i) ?: defaults[i]
                    val team = if (i % 2 == 0) Team.A else Team.B
                    players.add(PlayerState(i, cfg.first, team, cfg.second))
                }
            }
        }
    }

    fun startNewRound() {
        board.clear()
        boneyard.clear()
        passedBySeat.clear()
        leftEnd = null
        rightEnd = null
        consecutivePasses = 0

        val deck = mutableListOf<Tile>()
        for (l in 0..6) {
            for (r in l..6) {
                deck.add(Tile(l, r))
            }
        }
        deck.shuffle()

        players.forEach { it.hand.clear() }
        var idx = 0
        repeat(7) {
            players.forEach { p ->
                if (idx < deck.size) p.hand.add(deck[idx++])
            }
        }
        while (idx < deck.size) {
            boneyard.add(deck[idx++])
        }
        currentTurn = 0
    }

    fun legalMovesFor(playerIndex: Int): List<MoveOption> {
        val hand = players[playerIndex].hand
        val l = leftEnd
        val r = rightEnd
        if (l == null || r == null) {
            return hand.map { MoveOption(it, BoardSide.RIGHT) }
        }
        val moves = mutableListOf<MoveOption>()
        hand.forEach { t ->
            if (t.matches(l)) moves.add(MoveOption(t, BoardSide.LEFT))
            if (t.matches(r)) moves.add(MoveOption(t, BoardSide.RIGHT))
        }
        return moves
    }

    fun playMove(playerIndex: Int, move: MoveOption): RoundResult? {
        if (playerIndex != currentTurn) return null
        val player = players[playerIndex]
        val removed = player.hand.remove(move.tile)
        if (!removed) return null

        if (board.isEmpty()) {
            board.add(move.tile)
            leftEnd = move.tile.left
            rightEnd = move.tile.right
        } else {
            when (move.side) {
                BoardSide.LEFT -> {
                    val oriented = if (move.tile.right == leftEnd) move.tile else Tile(move.tile.right, move.tile.left)
                    board.add(0, oriented)
                    leftEnd = oriented.left
                }
                BoardSide.RIGHT -> {
                    val oriented = if (move.tile.left == rightEnd) move.tile else Tile(move.tile.right, move.tile.left)
                    board.add(oriented)
                    rightEnd = oriented.right
                }
            }
        }

        consecutivePasses = 0

        if (player.hand.isEmpty()) {
            val loserHands = players.filter { it.team != player.team }.flatMap { it.hand }
            val result = DominoScoring.scoreNormalWin(player.team, loserHands)
            applyScore(result)
            return result
        }

        currentTurn = (currentTurn + 1) % players.size
        return null
    }

    fun passOrDraw(playerIndex: Int): RoundResult? {
        if (playerIndex != currentTurn) return null
        if (mode == GameMode.DUO_VS_AI && boneyard.isNotEmpty()) {
            players[playerIndex].hand.add(boneyard.removeAt(0))
            return null
        }

        val ends = setOfNotNull(leftEnd, rightEnd)
        passedBySeat.getOrPut(playerIndex) { mutableSetOf() }.addAll(ends)
        consecutivePasses++

        if (consecutivePasses >= players.size) {
            val teamA = players.filter { it.team == Team.A }.flatMap { it.hand }
            val teamB = players.filter { it.team == Team.B }.flatMap { it.hand }
            val result = DominoScoring.scoreBlockedRound(teamA, teamB)
            applyScore(result)
            return result
        }

        currentTurn = (currentTurn + 1) % players.size
        return null
    }

    private fun applyScore(result: RoundResult) {
        when (result.winnerTeam) {
            Team.A -> scoreA += result.pointsAwarded
            Team.B -> scoreB += result.pointsAwarded
            null -> Unit
        }
    }
}
