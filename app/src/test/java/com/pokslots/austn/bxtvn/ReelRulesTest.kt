package com.pokslots.austn.bxtvn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReelRulesTest {
    @Test
    fun paysOnlyUnbrokenRunsStartingOnFirstReel() {
        val board = listOf(2, 2, 2, 1, 2, 4, 0, 0, 0, 0, 3, 1, 0, 5, 2)
        assertEquals(listOf(Match(0, 3, 40)), ReelRules.matches(board, 5))
    }

    @Test
    fun bothDiagonalRoutesCanWinTogether() {
        val board = listOf(0, 2, 1, 4, 0, 2, 0, 5, 0, 3, 1, 4, 0, 3, 1).toMutableList()
        for (line in 3..4) for (col in 0..4) board[ReelRules.routes[line][col] * 5 + col] = 0
        val wins = ReelRules.matches(board, 10)
        assertEquals(listOf(Match(3, 5, 400), Match(4, 5, 400)), wins)
    }

    @Test
    fun awardCalendarHandlesDuplicatesGapsAndWeekRollover() {
        assertEquals(0, ReelRules.offer(-1, 0, 100))
        assertEquals(-1, ReelRules.offer(100, 1, 100))
        assertEquals(-1, ReelRules.offer(101, 1, 100))
        assertEquals(1, ReelRules.offer(100, 1, 101))
        assertEquals(0, ReelRules.offer(100, 5, 103))
        assertEquals(0, ReelRules.offer(100, 7, 101))
    }

    @Test
    fun drawsFitTheBoardAndPublishedPrizes() {
        repeat(100) {
            val board = ReelRules.draw()
            assertEquals(15, board.size)
            assertTrue(board.all { it in Emblem.entries.indices })
            ReelRules.matches(board, 1).forEach { match ->
                val id = board[ReelRules.routes[match.line][0] * 5]
                assertEquals(Emblem.entries[id].prizes[match.count - 3].toLong(), match.prize)
            }
        }
    }
}
