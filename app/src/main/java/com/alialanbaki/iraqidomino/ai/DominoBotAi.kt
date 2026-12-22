package com.alialanbaki.iraqidomino.ai

import com.alialanbaki.iraqidomino.model.BoardSide
import com.alialanbaki.iraqidomino.model.BotDifficulty
import com.alialanbaki.iraqidomino.model.MoveOption
import com.alialanbaki.iraqidomino.model.Team
import com.alialanbaki.iraqidomino.model.Tile

class DominoBotAi(private val difficulty: BotDifficulty) {

    fun chooseMove(
        seatIndex: Int,
        team: Team,
        isTeamMode: Boolean,
        hand: List<Tile>,
        leftEnd: Int?,
        rightEnd: Int?,
        playedTiles: List<Tile>,
        passedBySeat: Map<Int, Set<Int>>,
        legalMoves: List<MoveOption>
    ): MoveOption? {
        if (legalMoves.isEmpty()) return null
        return when (difficulty) {
            BotDifficulty.EASY -> legalMoves.random()
            BotDifficulty.MEDIUM -> scoreMoves(seatIndex, isTeamMode, hand, leftEnd, rightEnd, playedTiles, passedBySeat, legalMoves, hard = false)
            BotDifficulty.HARD -> scoreMoves(seatIndex, isTeamMode, hand, leftEnd, rightEnd, playedTiles, passedBySeat, legalMoves, hard = true)
        }
    }

    private fun scoreMoves(
        seatIndex: Int,
        isTeamMode: Boolean,
        hand: List<Tile>,
        leftEnd: Int?,
        rightEnd: Int?,
        playedTiles: List<Tile>,
        passedBySeat: Map<Int, Set<Int>>,
        moves: List<MoveOption>,
        hard: Boolean
    ): MoveOption {
        val partnerSeat = if (isTeamMode) (seatIndex + 2) % 4 else null
        val partnerPasses = partnerSeat?.let { passedBySeat[it].orEmpty() } ?: emptySet()
        val opponentPasses = passedBySeat
            .filterKeys { seat ->
                if (!isTeamMode) seat != seatIndex else (seat % 2) != (seatIndex % 2)
            }
            .values.flatten().toSet()

        val counts = IntArray(7)
        (playedTiles + hand).forEach { t ->
            counts[t.left]++
            if (!t.isDouble) counts[t.right]++
        }

        return moves.maxByOrNull { move ->
            var score = move.tile.pips * (if (hard) 3 else 2)
            val newEnd = resultingEnd(move, leftEnd, rightEnd)
            val remaining = hand.filterNot { it == move.tile }

            if (newEnd != null) {
                if (isTeamMode && newEnd in partnerPasses) score -= if (hard) 45 else 25
                if (newEnd in opponentPasses) score += if (hard) 35 else 15
                if (hard && counts[newEnd] + 1 >= 6) score += 20
            }

            if (move.tile.isDouble) {
                val hasSupport = remaining.any { it.matches(move.tile.left) }
                score += if (hasSupport) 10 else -20
            }

            if (hard) {
                val distinctEnds = remaining.flatMap { listOf(it.left, it.right) }.toSet().size
                score += distinctEnds * 4
            }
            score
        } ?: moves.first()
    }

    private fun resultingEnd(move: MoveOption, leftEnd: Int?, rightEnd: Int?): Int? {
        val l = leftEnd ?: return move.tile.right
        val r = rightEnd ?: return move.tile.left
        return when (move.side) {
            BoardSide.LEFT -> if (move.tile.left == l) move.tile.right else move.tile.left
            BoardSide.RIGHT -> if (move.tile.right == r) move.tile.left else move.tile.right
        }
    }
}
