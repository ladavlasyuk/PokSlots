package com.pokslots.austn.bxtvn

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Bundle
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityEvent
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.customview.widget.ExploreByTouchHelper
import com.pokslots.austn.bxtvn.Palette as P
import kotlin.math.*
import kotlin.random.Random

internal enum class Page {
    HOME,
    GAME,
    BONUS,
    PAYS,
    SETTINGS,
    RESET,
}

internal data class Hotspot(
    val key: String,
    val label: String,
    val bounds: RectF,
    val enabled: Boolean,
)

internal class ReelView(
    context: Context,
    private val game: GameState,
    private val audio: GameAudio,
    saved: String?,
    previous: String?,
) : View(context) {
    var page = Page.entries.firstOrNull { it.name == saved } ?: Page.HOME
        private set

    var origin = if (previous == Page.GAME.name) Page.GAME else Page.HOME
        private set

    private val art = Artwork(context)
    private var zoom = 1f
    private var leftEdge = 0f
    private var topEdge = 0f
    private var h = 820f
    private val hotspots = mutableListOf<Hotspot>()
    private var touched: String? = null
    private var active = false
    private var moving = false
    private var automatic = false
    private var began = 0L
    private var stopped = 0
    private var holdBalance = 0L
    private var strips = emptyList<List<Int>>()
    private var status = ""
    private var collected = 0
    private val nextRound = Runnable {
        if (active && automatic && page == Page.GAME && !moving) startRound()
    }
    private val midnight = Runnable {
        refresh()
        scheduleDateCheck()
    }

    private val access =
        object : ExploreByTouchHelper(this) {
            override fun getVirtualViewAt(x: Float, y: Float): Int =
                hotspots
                    .indexOfFirst {
                        it.bounds.contains((x - leftEdge) / zoom, (y - topEdge) / zoom)
                    }
                    .let { if (it < 0) INVALID_ID else it }

            override fun getVisibleVirtualViews(ids: MutableList<Int>) {
                ids.addAll(hotspots.indices)
            }

            override fun onPopulateNodeForVirtualView(id: Int, node: AccessibilityNodeInfoCompat) {
                val area = hotspots.getOrNull(id)
                if (area == null) {
                    node.contentDescription = " "
                    node.setBoundsInParent(Rect(0, 0, 1, 1))
                    return
                }
                node.contentDescription = area.label
                node.className =
                    if (area.key.isEmpty()) "android.widget.TextView" else "android.widget.Button"
                node.isEnabled = area.enabled
                node.isClickable = area.enabled && area.key.isNotEmpty()
                if (node.isClickable) node.addAction(AccessibilityNodeInfoCompat.ACTION_CLICK)
                node.setBoundsInParent(
                    Rect(
                        (leftEdge + area.bounds.left * zoom).toInt(),
                        (topEdge + area.bounds.top * zoom).toInt(),
                        ceil(leftEdge + area.bounds.right * zoom).toInt(),
                        ceil(topEdge + area.bounds.bottom * zoom).toInt(),
                    )
                )
            }

            override fun onPerformActionForVirtualView(
                id: Int,
                action: Int,
                args: Bundle?,
            ): Boolean {
                val area = hotspots.getOrNull(id) ?: return false
                if (
                    action != AccessibilityNodeInfoCompat.ACTION_CLICK ||
                        !area.enabled ||
                        area.key.isEmpty()
                )
                    return false
                activate(area.key)
                return true
            }
        }

    init {
        isFocusable = true
        ViewCompat.setAccessibilityDelegate(this, access)
    }

    private fun area(
        key: String,
        title: String,
        x: Float,
        y: Float,
        w: Float,
        height: Float,
        enabled: Boolean = true,
    ) {
        hotspots.add(Hotspot(key, title, RectF(x, y, x + w, y + height), enabled))
    }

    override fun onSizeChanged(w: Int, height: Int, oldw: Int, oldh: Int) {
        zoom = min(w / 400f, height / 735f)
        h = min(950f, height / zoom)
        leftEdge = (w - 400 * zoom) / 2
        topEdge = (height - h * zoom) / 2
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val elapsed = SystemClock.uptimeMillis() - began
        if (moving) {
            while (stopped < 5 && elapsed >= reelDuration(stopped)) {
                audio.effect("tick", .89f + .07f * stopped)
                stopped++
            }
            if (stopped == 5) settle()
        }
        hotspots.clear()
        canvas.drawColor(P.deep)
        canvas.save()
        canvas.translate(leftEdge, topEdge)
        canvas.scale(zoom, zoom)
        canvas.clipRect(0f, 0f, 400f, h)
        art.c = canvas
        with(art) {
            rect(0f, 0f, 400f, h, P.midnight)
            satin(0f, 0f, 400f, h)
            when (page) {
                Page.HOME,
                Page.GAME -> playScreen(elapsed)
                else -> detailScreen()
            }
            header()
            val pressed = hotspots.find { it.key == touched && it.enabled }
            pressed?.bounds?.let {
                plate(it.left + 1, it.top + 1, it.width() - 2, it.height() - 2, 4f, 0x24fff0be)
            }
            val focused = hotspots.getOrNull(access.keyboardFocusedVirtualViewId)
            if (isFocused && focused != null) {
                val b = focused.bounds
                line(b.left + 4, b.bottom - 2, b.right - 4, b.bottom - 2, P.gold, 2.5f)
            }
        }
        canvas.restore()
        if (moving) postInvalidateOnAnimation()
    }

    private fun header() =
        with(art) {
            rect(0f, 0f, 400f, 62f, P.deep)
            satin(0f, 0f, 400f, 62f)
            line(0f, 60f, 400f, 60f, P.gilt, 1.2f)
            var start = 15f
            if (page != Page.HOME) {
                edged(12f, 12f, 36f, 37f, P.midnight, P.edge, 5f)
                icon("back", 30f, 30f, 19f, P.gold)
                area("back", "Back", 4f, 3f, 48f, 54f)
                start = 59f
            }
            if (page == Page.HOME) {
                crest(start + 18.5f, 30f, 35f)
                start += 47f
            }
            text(gameName, start, 38.5f, 23f, P.pearl, display)
            edged(267f, 10f, 118f, 40f, P.midnight, P.edge, 7f)
            coin(285f, 30f, 11f)
            val value = if (moving) holdBalance else game.tokens
            label("TOKENS", 303f, 24f, 7.5f, P.muted, 1.1f)
            text(amount(value), 303f, 41f, 17f, P.pearl, bold, limit = 70f)
            area("", "Tokens, ${amount(value)}", 267f, 10f, 118f, 40f)
        }

    private fun playScreen(elapsed: Long) =
        with(art) {
            val home = page == Page.HOME
            val heroH =
                if (home) ((h - 62) * .395f).coerceIn(255f, 346f)
                else ((h - 62) * .218f).coerceIn(136f, 188f)
            vaultTitle(62f, heroH, home)
            val navY = h - if (home) 87f else 74f
            val navH = if (home) 65f else 54f
            val actionY = navY - 82f
            val stakeY = actionY - 59f
            val caseTop = 62 + heroH - 10
            val caseEnd = if (home) actionY - 16 else stakeY - 38
            cabinet(caseTop, caseEnd - caseTop, home, elapsed)
            if (!home) {
                val message =
                    when {
                        moving -> "Reels are rolling"
                        status.isNotEmpty() -> status
                        game.winnings.isNotEmpty() ->
                            "Win  +${amount(game.winnings.sumOf { it.prize })}"
                        game.roundStake > 0 -> "No matches"
                        else -> "Choose your stake"
                    }
                val messageColor =
                    if (!moving && game.winnings.isNotEmpty() && status.isEmpty()) P.gold
                    else P.muted
                text(
                    message,
                    200f,
                    caseEnd + 23f,
                    14f,
                    messageColor,
                    sans,
                    Paint.Align.CENTER,
                    350f,
                )
                area("", message, 24f, caseEnd + 1, 352f, 32f)
                wagerBar(stakeY)
            }
            val refill = !home && !moving && game.tokens == 0L
            val action =
                when {
                    home -> "enter"
                    refill -> "refill"
                    automatic -> "auto"
                    else -> "round"
                }
            val title =
                when {
                    home -> "PLAY"
                    refill -> "GET TOKENS"
                    automatic -> "STOP AUTO PLAY"
                    moving -> "ROLLING"
                    else -> "ROLL"
                }
            mainButton(action, title, actionY, home || refill || automatic || !moving)
            navBar(navY, navH)
        }

    private fun cabinet(y: Float, height: Float, home: Boolean, elapsed: Long) =
        with(art) {
            val x = 14f
            val w = 372f
            plate(x, y + 5, w, height, 9f, 0xff0b0919.toInt())
            edged(x, y, w, height, P.deep, P.gilt, 9f)
            edged(x + 3, y + 3, w - 6, height - 6, P.velvet, 0xff947aad.toInt(), 7f)
            satin(x + 5, y + 6, w - 10, height - 12)
            val head = y + 20f
            line(x + 25, head - 2, 87f, head - 2, P.edge, .8f)
            line(313f, head - 2, 350f, head - 2, P.edge, .8f)
            star(97f, head - 2, 4.5f, P.gilt, 4, .35f)
            star(303f, head - 2, 4.5f, P.gilt, 4, .35f)
            label("5 REELS   /   5 PAYLINES", 200f, head + 1.5f, 8.5f, P.pearl, 1.25f, true)
            val gx = x + 12
            val gy = y + 36
            val gw = w - 24
            val gh = height - 52
            edged(gx - 3, gy - 3, gw + 6, gh + 6, P.deep, P.gilt, 2f)
            val rows = if (home) 2 else 3
            val cols = if (home) 3 else 5
            val cw = gw / cols
            val ch = gh / rows
            val hitCells =
                if (home || moving) emptySet()
                else
                    game.winnings
                        .flatMap { match ->
                            (0 until match.count).map { col ->
                                ReelRules.routes[match.line][col] * 5 + col
                            }
                        }
                        .toSet()
            for (col in 0 until cols) {
                val xx = gx + col * cw
                for (row in 0 until rows) {
                    val yy = gy + row * ch
                    val idx = row * 5 + col
                    rect(
                        xx,
                        yy,
                        cw,
                        ch,
                        if (idx in hitCells) P.winningReel
                        else if ((row + col) % 2 == 0) P.reel else P.alternateReel,
                    )
                    reelSheen(xx, yy, cw, ch)
                    if (idx in hitCells) {
                        rect(xx + 2, yy + 2, cw - 4, 2f, P.mint)
                        rect(xx + 2, yy + ch - 4, cw - 4, 2f, P.mint)
                    }
                }
                val shift =
                    if (moving && !home) {
                        val t = (elapsed.toFloat() / reelDuration(col)).coerceIn(0f, 1f)
                        (strips[col].size - 3) * (1f - (1f - t).pow(1.85f))
                    } else 0f
                val offset = floor(shift).toInt()
                c.save()
                c.clipRect(xx, gy, xx + cw, gy + gh)
                for (row in 0..rows) {
                    val symbol =
                        when {
                            home ->
                                if (row < 2) listOf(0, 2, 1, 3, 4, 5)[row * 3 + col] else continue
                            moving -> strips[col].getOrNull(offset + row) ?: continue
                            row < 3 -> game.board[row * 5 + col]
                            else -> continue
                        }
                    val cy = gy + (row + .5f - (shift - offset)) * ch
                    emblem(symbol, xx + cw / 2, cy, cw * .81f, ch * (if (home) .83f else .84f))
                }
                c.restore()
                if (col > 0) line(xx, gy, xx, gy + gh, 0xff77648a.toInt(), 1.2f)
            }
            for (i in 1 until rows) line(
                gx,
                gy + ch * i,
                gx + gw,
                gy + ch * i,
                0xff625176.toInt(),
                1f,
            )

            for (sx in listOf(x + 8, x + w - 8)) for (sy in listOf(y + 9, y + height - 8)) inlay(
                sx,
                sy,
                3.4f,
            )
            if (!home && !moving) {
                val info =
                    (0..2).joinToString(". ") { row ->
                        (0..4).joinToString(", ") { Emblem.entries[game.board[row * 5 + it]].title }
                    }
                area("", "Reel grid. $info", gx, gy, gw, gh)
            }
        }

    private fun mainButton(key: String, title: String, y: Float, enabled: Boolean = true) =
        with(art) {
            jewelButton(y, enabled)
            val size = if (title.length > 12) 20f else 31f
            text(
                title,
                200f,
                y + 30 + size * .32f + 1.5f,
                size,
                0xff2a124c.toInt(),
                serif,
                Paint.Align.CENTER,
                270f,
            )
            text(title, 200f, y + 30 + size * .32f, size, P.pearl, serif, Paint.Align.CENTER, 270f)
            area(key, title, 17f, y, 366f, 61f, enabled)
        }

    private fun navBar(y: Float, height: Float) =
        with(art) {
            val keys = listOf("bonus", "pays", "settings")
            val names = listOf("Daily Reward", "Paytable", "Settings")
            val symbols = listOf("gift", "pays", "options")
            for (i in 0..2) {
                val x = 17f + i * 124f
                val w = 118f
                edged(x, y, w, height, P.deep, P.edge, 5f)
                line(x + 10, y + 2, x + w - 10, y + 2, 0x80968cb7.toInt(), .65f)
                icon(
                    symbols[i],
                    x + w / 2,
                    y + height * .35f,
                    if (height > 59) 23f else 20f,
                    P.gold,
                )
                if (i == 0 && game.offered >= 0)
                    circle(x + w / 2 + 15, y + height * .35f - 8, 2.8f, 0xff81eadf.toInt())
                text(
                    names[i],
                    x + w / 2,
                    y + height * .8f,
                    13.5f,
                    P.pearl,
                    sans,
                    Paint.Align.CENTER,
                )
                area(keys[i], names[i], x, y, w, height)
            }
        }

    private fun wagerBar(y: Float) =
        with(art) {
            edged(17f, y, 222f, 45f, P.deep, P.edge)
            label("STAKE", 30f, y + 17f, 8f, P.muted, 1.2f)
            text("${game.wager}", 31f, y + 36, 17f, P.pearl, bold)
            for ((i, key) in listOf("less", "more").withIndex()) {
                val x = 139f + i * 48
                val left = key == "less"
                val enabled =
                    !moving &&
                        !automatic &&
                        if (left) game.wager > ReelRules.stakes.first()
                        else game.wager < ReelRules.stakes.last()
                edged(x, y + 5, 39f, 35f, P.velvet, if (enabled) P.edge else P.midnight, 3f)
                val col = if (enabled) P.pearl else P.edge
                line(x + 13, y + 22.5f, x + 26, y + 22.5f, col, 2f)
                if (!left) line(x + 19.5f, y + 16, x + 19.5f, y + 29, col, 2f)
                area(
                    key,
                    if (left) "Decrease stake" else "Increase stake",
                    x - 4,
                    y,
                    46f,
                    45f,
                    enabled,
                )
            }
            area("", "Stake ${game.wager}", 17f, y, 110f, 45f)
            edged(
                249f,
                y,
                134f,
                45f,
                if (automatic) P.velvet else P.deep,
                if (automatic) P.gold else P.edge,
            )
            icon("auto", 276f, y + 22, 22f, P.gold)
            text("AUTO", 297f, y + 27, 14f, P.pearl, bold)
            circle(366f, y + 22, 3f, if (automatic) P.gold else P.edge)
            area("auto", "Auto play, " + if (automatic) "on" else "off", 249f, y, 134f, 45f)
        }

    private fun detailScreen() =
        with(art) {
            val banner = (84f + (h - 735f) * .25f).coerceAtMost(130f)
            picture(62f, banner)
            rect(0f, 61 + banner, 400f, 2f, P.gilt)
            val y = 62 + banner + 34
            val heading =
                when (page) {
                    Page.BONUS -> "Daily Reward"
                    Page.PAYS -> "Paytable"
                    Page.RESET -> "Reset Progress"
                    else -> "Settings"
                }
            star(27f, y - 5, 6f, P.gold, 4, .33f)
            text(heading, 45f, y + 3, 30f, P.pearl, serif, limit = 327f)
            area("", heading, 16f, y - 25, 368f, 39f)
            line(18f, y + 16, 382f, y + 16, P.edge, .85f)
            val top = y + 35
            when (page) {
                Page.BONUS -> bonusPage(top)
                Page.PAYS -> payoutPage(top)
                Page.RESET -> resetPage(top)
                else -> optionsPage(top)
            }
        }

    private fun bonusPage(y: Float) =
        with(art) {
            val offered = game.offered
            val current = if (offered >= 0) offered else (game.claimed - 1).coerceIn(0, 6)
            val foot = h - 83f
            val featuredH = ((foot - y) * .32f).coerceIn(109f, 160f)
            edged(18f, y, 364f, featuredH, P.panel, P.gilt, 8f)
            edged(24f, y + 6, 352f, featuredH - 12, P.panel, 0xff79638e.toInt(), 5f)
            satin(25f, y + 8, 348f, featuredH - 16)
            crest(85f, y + featuredH / 2, min(101f, featuredH * .75f))
            label("DAY ${current+1} OF 7", 151f, y + featuredH * .29f, 9f, P.mint, 1.5f)
            text(
                "+${ReelRules.awards[current]}",
                147f,
                y + featuredH * .69f,
                featuredH * .37f,
                P.ink,
                serif,
            )
            text("game tokens", 151f, y + featuredH * .85f, 13.5f, P.ink, sans)
            area(
                "",
                "Day ${current+1}, reward of ${ReelRules.awards[current]} tokens",
                18f,
                y,
                364f,
                featuredH,
            )
            val gridTop = y + featuredH + 24
            val cellH = ((foot - gridTop - 57) / 2).coerceIn(60f, 92f)
            for (i in 0..6) {
                val row = i / 4
                val col = i % 4
                val boxW = if (row == 0) 86.5f else 117.33f
                val x = 18 + col * (boxW + 6)
                val yy = gridTop + row * (cellH + 7)
                val done = i < current || (offered < 0 && i == current)
                val today = i == current && offered >= 0
                edged(
                    x,
                    yy,
                    boxW,
                    cellH,
                    if (today) P.velvet else P.deep,
                    if (today) P.gold else P.edge,
                    5f,
                )
                label(
                    "DAY ${i+1}",
                    x + boxW / 2,
                    yy + cellH * .26f,
                    8f,
                    if (today) P.gold else P.muted,
                    1.1f,
                    true,
                )
                text(
                    "+${ReelRules.awards[i]}",
                    x + boxW / 2,
                    yy + cellH * .61f,
                    19f,
                    if (today) P.pearl else P.muted,
                    serif,
                    Paint.Align.CENTER,
                )
                if (today) inlay(x + boxW / 2, yy + cellH * .82f, 5f)
                else
                    icon(
                        if (done) "check" else "lock",
                        x + boxW / 2,
                        yy + cellH * .82f,
                        12f,
                        if (done) P.gold else P.edge,
                    )
                area(
                    "",
                    "Day ${i+1}, ${ReelRules.awards[i]} tokens, " +
                        if (done) "claimed" else if (today) "available" else "locked",
                    x,
                    yy,
                    boxW,
                    cellH,
                )
            }
            val message =
                when {
                    collected > 0 -> "Claimed $collected tokens. Come back tomorrow."
                    offered < 0 -> "Your next reward is available tomorrow."
                    else -> "Claim each day to build your reward streak."
                }
            text(
                message,
                200f,
                min(foot - 12, gridTop + cellH * 2 + 34),
                13f,
                P.muted,
                sans,
                Paint.Align.CENTER,
                360f,
            )
            if (offered < 0) mainButton("back", "BACK", foot)
            else mainButton("claim", "CLAIM +${ReelRules.awards[current]}", foot)
        }

    private fun payoutPage(y: Float) =
        with(art) {
            val foot = h - 83
            val lineH = ((foot - y - 192f) / 6).coerceIn(34f, 61f)
            val order =
                listOf(
                    Emblem.OPAL,
                    Emblem.CITRINE,
                    Emblem.RUBY,
                    Emblem.AMETHYST,
                    Emblem.SAPPHIRE,
                    Emblem.EMERALD,
                )
            edged(18f, y, 364f, 29 + lineH * 6 + 3, P.panel, P.gilt, 6f)
            plate(20f, y + 2, 360f, 26f, 4f, P.velvet)
            label("SYMBOL", 31f, y + 18, 8f, P.pearl, 1.5f)
            for (i in 0..2) label("${i+3} MATCHES", 208f + i * 69, y + 18, 8f, P.pearl, 1f, true)
            for ((row, em) in order.withIndex()) {
                val yy = y + 29 + row * lineH
                if (row % 2 == 1) rect(20f, yy, 360f, lineH, 0xff312943.toInt())
                if (row > 0) line(25f, yy, 375f, yy, 0xff675671.toInt(), .7f)
                emblem(em.ordinal, 48f, yy + lineH / 2, 40f, lineH * .82f)
                text(em.title, 77f, yy + lineH / 2 + 5f, 15f, P.ink, bold, limit = 89f)
                for (i in 0..2) text(
                    "×${em.prizes[i]}",
                    208f + i * 69,
                    yy + lineH / 2 + 5f,
                    15f,
                    if (i == 2) P.mint else P.ink,
                    bold,
                    Paint.Align.CENTER,
                )
                area(
                    "",
                    "${em.title}. Payout multipliers: ${em.prizes.joinToString(", ")}",
                    20f,
                    yy,
                    360f,
                    lineH,
                )
            }
            val yy = y + 29 + lineH * 6 + 24
            label("PAYLINES", 18f, yy, 10f, P.gold, 1.5f)
            for ((i, route) in ReelRules.routes.withIndex()) {
                val xx = 18f + i * 74
                edged(xx, yy + 10, 68f, 36f, P.deep, P.edge, 3f)
                for (row in 0..2) for (col in 0..4) {
                    rect(
                        xx + 6 + col * 11.4f,
                        yy + 15 + row * 9,
                        10f,
                        7f,
                        if (route[col] == row) P.gold else P.velvet,
                    )
                }
            }
            text(
                "Match 3 or more symbols starting on the leftmost reel.",
                18f,
                yy + 67,
                13f,
                P.pearl,
                sans,
                limit = 363f,
            )
            text(
                "Stake × multiplier per line. Line wins add up.",
                18f,
                yy + 86,
                12.5f,
                P.muted,
                sans,
                limit = 363f,
            )
            area(
                "",
                "Three horizontal paylines, one V and one inverted V. Match at least three symbols from the leftmost reel. Each winning line pays your stake times its multiplier. Line wins add up.",
                18f,
                yy - 10,
                364f,
                99f,
            )
            mainButton("back", "BACK", foot)
        }

    private fun optionsPage(y: Float) =
        with(art) {
            val keys = listOf("music", "sound", "vibe")
            val names = listOf("Music", "Sound effects", "Vibration")
            val values = listOf(game.music, game.effects, game.tactile)
            val step = ((h - y - 211) / 3).coerceIn(68f, 90f)
            for (i in keys.indices) {
                val yy = y + i * (step + 8)
                val on = values[i]
                edged(18f, yy, 364f, step, P.deep, P.edge, 6f)
                icon(keys[i], 45f, yy + step / 2, 24f, P.gold)
                text(names[i], 72f, yy + step / 2 + 5, 17f, P.pearl, sans)
                edged(
                    313f,
                    yy + step / 2 - 13,
                    51f,
                    26f,
                    if (on) P.velvet else P.midnight,
                    if (on) P.gilt else P.edge,
                    10f,
                )
                circle(if (on) 350f else 327f, yy + step / 2, 8.5f, if (on) P.gold else P.edge)
                if (on) icon("check", 350f, yy + step / 2, 10f, P.deep)
                area(keys[i], names[i] + if (on) ", on" else ", off", 18f, yy, 364f, step)
            }
            val ry = y + 3 * (step + 8) + 15
            edged(18f, ry, 364f, 52f, P.midnight, P.edge, 5f)
            icon("auto", 45f, ry + 26, 20f, P.gilt)
            text("Reset progress", 72f, ry + 32, 16f, P.pearl, sans)
            icon("arrow", 348f, ry + 26, 18f, P.gilt)
            area("reset", "Reset progress", 18f, ry, 364f, 52f)
            mainButton("back", "BACK", h - 83)
        }

    private fun resetPage(y: Float) =
        with(art) {
            edged(18f, y, 364f, 165f, P.panel, P.gilt, 7f)
            text("Start over?", 36f, y + 47, 26f, P.ink, serif)
            text("Your balance will return to 1,250 tokens.", 36f, y + 87, 15f, P.ink)
            text("Your daily reward streak and last result", 36f, y + 113, 15f, P.ink)
            text("will be cleared.", 36f, y + 136, 15f, P.ink)
            area(
                "",
                "Your balance will return to 1,250 tokens. Your daily reward streak and last result will be cleared.",
                18f,
                y,
                364f,
                165f,
            )
            mainButton("confirm", "RESET PROGRESS", h - 159)
            edged(18f, h - 80, 364f, 53f, P.deep, P.edge, 5f)
            text("Cancel", 200f, h - 47, 19f, P.pearl, serif, Paint.Align.CENTER)
            area("back", "Cancel", 18f, h - 80, 364f, 53f)
        }

    private fun reelDuration(col: Int) = 890L + col * 167L

    private fun refresh() {
        invalidate()
        post { access.invalidateRoot() }
    }

    private fun scheduleDateCheck() {
        removeCallbacks(midnight)
        if (active) {
            val now = java.time.ZonedDateTime.now()
            val next = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
            postDelayed(midnight, java.time.Duration.between(now, next).toMillis() + 100)
        }
    }

    fun resume() {
        active = true
        scheduleDateCheck()
        refresh()
    }

    fun suspendGame() {
        active = false
        removeCallbacks(midnight)
        stopAuto()
        moving = false
        refresh()
    }

    private fun stopAuto() {
        automatic = false
        removeCallbacks(nextRound)
    }

    private fun startRound() {
        if (moving || !active || page != Page.GAME) return
        val old = game.board
        holdBalance = game.tokens - game.wager
        if (!game.play()) {
            status =
                if (game.tokens == 0L) "Collect more tokens to play."
                else "Lower your stake or claim your daily reward."
            stopAuto()
            refresh()
            return
        }
        strips =
            List(5) { col ->
                List(3) { row -> old[row * 5 + col] } +
                    List(8 + col) { Random.nextInt(Emblem.entries.size) } +
                    List(3) { row -> game.board[row * 5 + col] }
            }
        moving = true
        stopped = 0
        began = SystemClock.uptimeMillis()
        status = ""
        refresh()
    }

    private fun settle() {
        moving = false
        val won = game.winnings.sumOf { it.prize }
        if (won > 0) {
            audio.effect("award")
            if (game.tactile) performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        }
        announceForAccessibility(if (won > 0) "Win of ${amount(won)} tokens" else "No matches")
        if (automatic && active && game.tokens >= game.wager) postDelayed(nextRound, 1100)
        else stopAuto()
        refresh()
    }

    private fun open(to: Page) {
        stopAuto()
        moving = false
        status = ""
        collected = 0
        touched = null
        page = to
        refresh()
        sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
    }

    fun back(): Boolean {
        when (page) {
            Page.HOME -> return false
            Page.GAME -> open(Page.HOME)
            Page.RESET -> open(Page.SETTINGS)
            else -> open(origin)
        }
        return true
    }

    private fun activate(key: String) {
        if (key.isEmpty()) return
        if (key != "sound") audio.effect("click")
        if (game.tactile) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        when (key) {
            "enter" -> open(Page.GAME)
            "back" -> back()
            "bonus",
            "pays",
            "settings" -> {
                origin = page
                open(
                    when (key) {
                        "bonus" -> Page.BONUS
                        "pays" -> Page.PAYS
                        else -> Page.SETTINGS
                    }
                )
            }
            "round" -> startRound()
            "refill" -> {
                game.refill()
                status = "Added 50 tokens"
            }
            "more",
            "less" ->
                if (!moving && !automatic) {
                    game.adjust(if (key == "more") 1 else -1)
                    status = ""
                }
            "auto" ->
                if (automatic) stopAuto()
                else {
                    automatic = true
                    if (!moving) startRound()
                }
            "claim" -> {
                collected = game.collect()
                if (collected > 0) {
                    audio.effect("award")
                    announceForAccessibility("Claimed $collected tokens")
                }
            }
            "music" -> {
                game.music = !game.music
                game.saveOptions()
                audio.update()
            }
            "sound" -> {
                game.effects = !game.effects
                game.saveOptions()
                audio.effect("click")
            }
            "vibe" -> {
                game.tactile = !game.tactile
                game.saveOptions()
            }
            "reset" -> open(Page.RESET)
            "confirm" -> {
                game.reset()
                open(Page.HOME)
            }
        }
        refresh()
    }

    private fun hit(x: Float, y: Float) =
        hotspots
            .firstOrNull {
                it.key.isNotEmpty() &&
                    it.enabled &&
                    it.bounds.contains((x - leftEdge) / zoom, (y - topEdge) / zoom)
            }
            ?.key

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touched = hit(event.x, event.y)
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE ->
                if (touched != hit(event.x, event.y)) {
                    touched = null
                    invalidate()
                }
            MotionEvent.ACTION_UP -> {
                val key = touched
                touched = null
                invalidate()
                if (key != null && key == hit(event.x, event.y)) {
                    performClick()
                    activate(key)
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                touched = null
                invalidate()
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun dispatchHoverEvent(event: MotionEvent) =
        access.dispatchHoverEvent(event) || super.dispatchHoverEvent(event)

    override fun dispatchKeyEvent(event: KeyEvent) =
        access.dispatchKeyEvent(event) || super.dispatchKeyEvent(event)

    override fun onFocusChanged(gain: Boolean, direction: Int, prior: Rect?) {
        super.onFocusChanged(gain, direction, prior)
        access.onFocusChanged(gain, direction, prior)
    }
}
