package com.alialanbaki.iraqidomino.engine

import com.alialanbaki.iraqidomino.model.RoundResult
import com.alialanbaki.iraqidomino.model.Team
import com.alialanbaki.iraqidomino.model.Tile

object DominoScoring {
    fun scoreNormalWin(winnerTeam: Team, loserHands: List<Tile>): RoundResult {
        val total = loserHands.sumOf { it.pips }
        return RoundResult(
            winnerTeam = winnerTeam,
            pointsAwarded = total,
            wasBlocked = false,
            message = "فاز فريق ${winnerTeam.name} وأخذ $total نقطة"
        )
    }

    fun scoreBlockedRound(teamAHands: List<Tile>, teamBHands: List<Tile>): RoundResult {
        val sumA = teamAHands.sumOf { it.pips }
        val sumB = teamBHands.sumOf { it.pips }
        return when {
            sumA < sumB -> RoundResult(Team.A, sumB, true, "قفل! فريق A أقل ($sumA vs $sumB) ويأخذ $sumB")
            sumB < sumA -> RoundResult(Team.B, sumA, true, "قفل! فريق B أقل ($sumB vs $sumA) ويأخذ $sumA")
            else -> RoundResult(null, 0, true, "قفل وتعادل ($sumA == $sumB) — لا نقاط")
        }
    }
}
