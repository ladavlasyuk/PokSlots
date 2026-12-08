package com.pokslots.austn.bxtvn

import android.content.Context
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import kotlin.random.Random

enum class Emblem(val asset: String, val title: String, val prizes: IntArray) {
    RUBY("ruby", "Ruby", intArrayOf(5, 12, 40)),
    EMERALD("emerald", "Emerald", intArrayOf(3, 8, 25)),
    OPAL("opal", "Opal", intArrayOf(8, 25, 80)),
    SAPPHIRE("sapphire", "Sapphire", intArrayOf(4, 10, 35)),
    AMETHYST("amethyst", "Amethyst", intArrayOf(5, 14, 45)),
    CITRINE("citrine", "Citrine", intArrayOf(6, 18, 55)),
}

data class Match(val line: Int, val count: Int, val prize: Long)

object ReelRules {
    val routes =
        listOf(
            intArrayOf(0, 0, 0, 0, 0),
            intArrayOf(1, 1, 1, 1, 1),
            intArrayOf(2, 2, 2, 2, 2),
            intArrayOf(0, 1, 2, 1, 0),
            intArrayOf(2, 1, 0, 1, 2),
        )
    val stakes = listOf(1, 5, 10, 25, 50)
    val awards = listOf(50, 75, 100, 125, 150, 200, 350)
    val initial = listOf(0, 3, 1, 4, 2, 1, 2, 0, 5, 3, 4, 5, 3, 1, 0)

    fun draw(): List<Int> = List(15) { Random.nextInt(Emblem.entries.size) }

    fun matches(board: List<Int>, stake: Int): List<Match> =
        routes.mapIndexedNotNull { i, route ->
            val symbol = board[route[0] * 5]
            val count = route.indices.takeWhile { board[route[it] * 5 + it] == symbol }.size
            if (count < 3) null
            else Match(i, count, Emblem.entries[symbol].prizes[count - 3] * stake.toLong())
        }

    fun offer(last: Long, claimed: Int, today: Long): Int =
        when {
            last >= today -> -1
            last == today - 1 -> claimed % awards.size
            else -> 0
        }
}

class GameState(context: Context) {
    private val file = context.getSharedPreferences("frontier_camp", Context.MODE_PRIVATE)
    var tokens = file.getLong("tokens", 1250L)
        private set

    var wager = file.getInt("wager", 5).takeIf { it in ReelRules.stakes } ?: 5
        private set

    var board =
        file
            .getString("board", null)
            ?.split(',')
            ?.mapNotNull { it.toIntOrNull() }
            ?.takeIf { it.size == 15 && it.all { id -> id in Emblem.entries.indices } }
            ?: ReelRules.initial
        private set

    var roundStake = file.getInt("round_stake", 0)
        private set

    var music = file.getBoolean("music", true)
    var effects = file.getBoolean("effects", true)
    var tactile = file.getBoolean("tactile", true)
    private var day = file.getLong("day", -1)
    var claimed = file.getInt("claimed", 0)
        private set

    val offered: Int
        get() = ReelRules.offer(day, claimed, LocalDate.now().toEpochDay())

    val winnings: List<Match>
        get() = if (roundStake == 0) emptyList() else ReelRules.matches(board, roundStake)

    fun adjust(direction: Int) {
        wager =
            ReelRules.stakes[(ReelRules.stakes.indexOf(wager) + direction).coerceIn(ReelRules.stakes.indices)]
        file.edit().putInt("wager", wager).apply()
    }

    fun play(): Boolean {
        if (tokens < wager) return false
        board = ReelRules.draw()
        roundStake = wager
        tokens += winnings.sumOf { it.prize } - wager
        file
            .edit()
            .putLong("tokens", tokens)
            .putInt("round_stake", wager)
            .putString("board", board.joinToString(","))
            .apply()
        return true
    }

    fun collect(): Int {
        val today = LocalDate.now().toEpochDay()
        val index = ReelRules.offer(day, claimed, today)
        if (index < 0) return 0
        day = today
        claimed = index + 1
        tokens += ReelRules.awards[index]
        file.edit().putLong("day", day).putInt("claimed", claimed).putLong("tokens", tokens).apply()
        return ReelRules.awards[index]
    }

    fun refill() {
        if (tokens != 0L) return
        tokens = 50L
        file.edit().putLong("tokens", tokens).apply()
    }

    fun saveOptions() {
        file
            .edit()
            .putBoolean("music", music)
            .putBoolean("effects", effects)
            .putBoolean("tactile", tactile)
            .apply()
    }

    fun reset() {
        tokens = 1250L
        wager = 5
        board = ReelRules.initial
        roundStake = 0
        day = -1
        claimed = 0
        file.edit().clear().apply()
        saveOptions()
    }
}

private val numerals = NumberFormat.getIntegerInstance(Locale.US)

fun amount(value: Long): String = numerals.format(value)
