package com.pokslots.austn.bxtvn

import android.content.Context
import android.graphics.*
import kotlin.math.*

internal object Palette {
    val midnight = 0xff19162f.toInt()
    val deep = 0xff111024.toInt()
    val velvet = 0xff30294c.toInt()
    val edge = 0xff75628f.toInt()
    val gilt = 0xffc29c60.toInt()
    val gold = 0xfff4d597.toInt()
    val pearl = 0xfffff3df.toInt()
    val muted = 0xffd0c6dc.toInt()
    val panel = 0xff28233e.toInt()
    val mint = 0xff8df0e2.toInt()
    val ink = 0xfff4edf8.toInt()
    val reel = 0xff221c39.toInt()
    val alternateReel = 0xff2a2145.toInt()
    val winningReel = 0xff28595f.toInt()
}

internal class Artwork(context: Context) {
    lateinit var c: Canvas
    val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val display: Typeface =
        Typeface.create(Typeface.createFromAsset(context.assets, "type/cinzel.ttf"), 800, false)
    val serif: Typeface = Typeface.create(display, 650, false)
    val sans: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    val bold: Typeface = Typeface.create("sans-serif", Typeface.BOLD)

    private fun load(context: Context, name: String): Bitmap =
        context.assets.open("art/$name.webp").use { BitmapFactory.decodeStream(it) }

    private val landscape = load(context, "vault")
    private val crest = BitmapFactory.decodeResource(context.resources, R.drawable.launcher_opal)
    val gameName = context.getString(R.string.app_name)
    private val glyphs = Emblem.entries.map { load(context, it.asset) }
    private val reelLight =
        LinearGradient(
            0f,
            0f,
            0f,
            1f,
            intArrayOf(0x4c060618, 0x194e67a2, 0x264190ad, 0x0e463873, 0x77080519),
            floatArrayOf(0f, .17f, .38f, .74f, 1f),
            Shader.TileMode.CLAMP,
        )
    private val cabinetLight =
        LinearGradient(
            0f,
            0f,
            1f,
            1f,
            intArrayOf(0x314a76b9, 0x064d3f83, 0x2e7547a4),
            null,
            Shader.TileMode.CLAMP,
        )
    private val buttonLight =
        LinearGradient(
            0f,
            0f,
            0f,
            1f,
            intArrayOf(
                0xff9876d3.toInt(),
                0xff7044a5.toInt(),
                0xff4c2d7a.toInt(),
                0xff31204e.toInt(),
            ),
            floatArrayOf(0f, .18f, .58f, 1f),
            Shader.TileMode.CLAMP,
        )

    private fun glaze(x: Float, y: Float, w: Float, h: Float, shader: Shader) {
        c.save()
        c.translate(x, y)
        c.scale(w, h)
        fill(Color.WHITE)
        p.shader = shader
        c.drawRect(0f, 0f, 1f, 1f, p)
        p.shader = null
        c.restore()
    }

    fun satin(x: Float, y: Float, w: Float, h: Float) = glaze(x, y, w, h, cabinetLight)

    fun reelSheen(x: Float, y: Float, w: Float, h: Float) = glaze(x, y, w, h, reelLight)

    fun crest(cx: Float, cy: Float, size: Float) {
        val half = size * 216f / 230f
        fill(Color.WHITE)
        c.drawBitmap(crest, null, RectF(cx - half, cy - half, cx + half, cy + half), p)
    }

    fun fill(color: Int) {
        p.shader = null
        p.style = Paint.Style.FILL
        p.color = color
    }

    fun rect(x: Float, y: Float, w: Float, h: Float, color: Int) {
        fill(color)
        c.drawRect(x, y, x + w, y + h, p)
    }

    fun line(x: Float, y: Float, x2: Float, y2: Float, color: Int, width: Float = 1f) {
        fill(color)
        p.strokeWidth = width
        p.strokeCap = Paint.Cap.ROUND
        c.drawLine(x, y, x2, y2, p)
    }

    fun circle(x: Float, y: Float, r: Float, color: Int) {
        fill(color)
        c.drawCircle(x, y, r, p)
    }

    fun poly(color: Int, vararg xy: Float) {
        val path =
            Path().apply {
                moveTo(xy[0], xy[1])
                for (i in 2 until xy.size step 2) lineTo(xy[i], xy[i + 1])
                close()
            }
        fill(color)
        c.drawPath(path, p)
    }

    fun plate(x: Float, y: Float, w: Float, h: Float, cut: Float, color: Int) =
        poly(
            color,
            x + cut,
            y,
            x + w - cut,
            y,
            x + w,
            y + cut,
            x + w,
            y + h - cut,
            x + w - cut,
            y + h,
            x + cut,
            y + h,
            x,
            y + h - cut,
            x,
            y + cut,
        )

    fun edged(
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        color: Int,
        outline: Int = Palette.edge,
        cut: Float = 5f,
    ) {
        plate(x, y, w, h, cut, outline)
        plate(x + 1, y + 1, w - 2, h - 2, max(0f, cut - .6f), color)
    }

    fun text(
        s: String,
        x: Float,
        baseline: Float,
        size: Float,
        color: Int,
        font: Typeface = sans,
        align: Paint.Align = Paint.Align.LEFT,
        limit: Float = Float.MAX_VALUE,
    ) {
        fill(color)
        p.typeface = font
        p.textSize = size
        p.textAlign = align
        p.textScaleX = 1f
        val width = p.measureText(s)
        if (width > limit) p.textScaleX = limit / width
        c.drawText(s, x, baseline, p)
        p.textScaleX = 1f
    }

    fun label(
        s: String,
        x: Float,
        baseline: Float,
        size: Float,
        color: Int,
        space: Float = 1.6f,
        center: Boolean = false,
    ) {
        fill(color)
        p.typeface = bold
        p.textSize = size
        p.textAlign = Paint.Align.LEFT
        var left = if (center) x - (p.measureText(s) + space * (s.length - 1)) / 2 else x
        for (ch in s) {
            val part = ch.toString()
            c.drawText(part, left, baseline, p)
            left += p.measureText(part) + space
        }
    }

    fun star(x: Float, y: Float, r: Float, color: Int, points: Int = 5, inner: Float = .45f) {
        val coordinates = FloatArray(points * 4)
        for (i in 0 until points * 2) {
            val theta = -Math.PI / 2 + i * Math.PI / points
            val radius = if (i % 2 == 0) r else r * inner
            coordinates[i * 2] = x + cos(theta).toFloat() * radius
            coordinates[i * 2 + 1] = y + sin(theta).toFloat() * radius
        }
        poly(color, *coordinates)
    }

    fun coin(x: Float, y: Float, r: Float) {
        circle(x, y + .9f, r, 0xff755231.toInt())
        circle(x, y, r, Palette.gold)
        circle(x, y, r * .84f, 0xffa76b33.toInt())
        circle(x, y, r * .74f, 0xffe3af5a.toInt())
        inlay(x, y, r * .57f)
    }

    fun inlay(x: Float, y: Float, radius: Float) {
        poly(Palette.gilt, x, y - radius, x + radius, y, x, y + radius, x - radius, y)
        poly(
            Palette.mint,
            x,
            y - radius * .68f,
            x + radius * .68f,
            y,
            x,
            y + radius * .68f,
            x - radius * .68f,
            y,
        )
        poly(Palette.pearl, x, y - radius * .68f, x, y, x - radius * .68f, y)
    }

    fun picture(y: Float, h: Float) {
        val factor = max(400f / landscape.width, h / landscape.height)
        val w = landscape.width * factor
        val scaled = landscape.height * factor
        val left = (400 - w) * .68f
        val top = y + (h - scaled) * .47f
        c.save()
        c.clipRect(0f, y, 400f, y + h)
        fill(Color.WHITE)
        c.drawBitmap(landscape, null, RectF(left, top, left + w, top + scaled), p)
        c.restore()
    }

    fun emblem(id: Int, cx: Float, cy: Float, w: Float, h: Float) {
        val b = glyphs[id]
        val scale = min(w / b.width, h / b.height)
        val sw = b.width * scale / 2
        val sh = b.height * scale / 2
        fill(Color.WHITE)
        c.drawBitmap(b, null, RectF(cx - sw, cy - sh, cx + sw, cy + sh), p)
    }

    fun vaultTitle(y: Float, h: Float, large: Boolean) {
        picture(y, h)
        val x = if (large) 21f else 19f
        val size = if (large) min(64f, h * .255f) else min(44f, h * .265f)
        val baseline = y + h * (if (large) .425f else .42f)
        val words = gameName.uppercase(java.util.Locale.US).split(" ")
        for ((row, word) in words.withIndex()) {
            val b = baseline + row * size * .87f
            text(word, x + 1.3f, b + 2.4f, size, 0xff20132f.toInt(), display, limit = 187f)
            fill(Color.WHITE)
            p.typeface = display
            p.textSize = size
            p.textAlign = Paint.Align.LEFT
            p.textScaleX = min(1f, 187f / p.measureText(word))
            p.shader =
                LinearGradient(
                    x,
                    b - size * .7f,
                    x,
                    b,
                    intArrayOf(
                        0xfffff8d7.toInt(),
                        0xffffdc85.toInt(),
                        0xffdcaa54.toInt(),
                        0xffffeabc.toInt(),
                    ),
                    floatArrayOf(0f, .45f, .8f, 1f),
                    Shader.TileMode.CLAMP,
                )
            c.drawText(word, x, b, p)
            p.shader = null
            p.textScaleX = 1f
        }
        val tag = baseline + size * .87f + if (large) 23f else 16f
        inlay(x + 3f, tag - 3, 3f)
        label("OPAL TREASURE", x + 13f, tag, if (large) 9f else 7.5f, Palette.pearl, 1.7f)
        rect(0f, y + h - 1.5f, 400f, 1.5f, Palette.gilt)
    }

    fun jewelButton(y: Float, enabled: Boolean) {
        plate(17f, y + 4, 366f, 60f, 14f, 0xff0b091a.toInt())
        edged(17f, y, 366f, 60f, Palette.deep, Palette.gilt, 14f)
        edged(20f, y + 2, 360f, 55f, Palette.velvet, Palette.gold, 12f)
        val bevel =
            Path().apply {
                moveTo(33f, y + 5)
                lineTo(367f, y + 5)
                lineTo(376f, y + 14)
                lineTo(376f, y + 44)
                lineTo(367f, y + 53)
                lineTo(33f, y + 53)
                lineTo(24f, y + 44)
                lineTo(24f, y + 14)
                close()
            }
        c.save()
        c.clipPath(bevel)
        if (enabled) glaze(24f, y + 5, 352f, 48f, buttonLight)
        else rect(24f, y + 5, 352f, 48f, Palette.velvet)
        line(30f, y + 8, 370f, y + 8, 0x88decbef.toInt(), .8f)
        c.restore()
        for (cx in listOf(54f, 346f)) {
            line(cx - 22, y + 29, cx - 9, y + 29, Palette.gilt, .8f)
            line(cx + 9, y + 29, cx + 22, y + 29, Palette.gilt, .8f)
            inlay(cx, y + 29, 5.7f)
        }
    }

    fun icon(kind: String, cx: Float, cy: Float, sz: Float, color: Int) {
        c.save()
        c.translate(cx - sz / 2, cy - sz / 2)
        c.scale(sz / 24, sz / 24)
        fun path(vararg xy: Float) {
            for (i in 2 until xy.size step 2) line(
                xy[i - 2],
                xy[i - 1],
                xy[i],
                xy[i + 1],
                color,
                1.65f,
            )
        }
        fun ring(x: Float, y: Float, r: Float, stroke: Float = 1.5f) {
            fill(color)
            p.style = Paint.Style.STROKE
            p.strokeWidth = stroke
            c.drawCircle(x, y, r, p)
            p.style = Paint.Style.FILL
        }
        when (kind) {
            "gift" -> {
                path(3f, 9f, 21f, 9f, 21f, 13f, 3f, 13f, 3f, 9f)
                path(5f, 13f, 5f, 21f, 19f, 21f, 19f, 13f)
                path(12f, 9f, 12f, 21f)
                path(
                    12f,
                    9f,
                    8f,
                    4f,
                    5f,
                    4f,
                    4f,
                    6f,
                    6f,
                    9f,
                    12f,
                    9f,
                    16f,
                    4f,
                    19f,
                    4f,
                    20f,
                    6f,
                    18f,
                    9f,
                )
            }
            "pays" -> {
                path(4f, 3f, 20f, 3f, 20f, 21f, 4f, 21f, 4f, 3f)
                for (y in listOf(8f, 12f, 16f)) {
                    circle(8f, y, .85f, color)
                    path(11f, y, 16f, y)
                }
            }
            "options" -> {
                val coords = FloatArray(64)
                for (i in 0 until 32) {
                    val a = i * Math.PI / 16
                    val r = if (i % 4 in 1..2) 10f else 7.6f
                    coords[2 * i] = 12 + cos(a).toFloat() * r
                    coords[2 * i + 1] = 12 + sin(a).toFloat() * r
                }
                path(*coords, coords[0], coords[1])
                ring(12f, 12f, 3.5f)
            }
            "arrow" -> path(3f, 12f, 20f, 12f, 14f, 6f, 20f, 12f, 14f, 18f)
            "back" -> path(21f, 12f, 4f, 12f, 10f, 6f, 4f, 12f, 10f, 18f)
            "auto" -> {
                path(3f, 10f, 6f, 6f, 17f, 6f, 20f, 9f, 20f, 4f)
                path(21f, 14f, 18f, 18f, 7f, 18f, 4f, 15f, 4f, 20f)
            }
            "sound" -> {
                path(3f, 10f, 7f, 10f, 12f, 5f, 12f, 19f, 7f, 14f, 3f, 14f, 3f, 10f)
                path(16f, 8f, 19f, 12f, 16f, 16f)
            }
            "music" -> {
                path(7f, 17f, 7f, 6f, 19f, 3f, 19f, 14f)
                circle(5f, 17f, 3f, color)
                circle(17f, 14f, 3f, color)
            }
            "vibe" -> {
                path(8f, 4f, 16f, 4f, 16f, 20f, 8f, 20f, 8f, 4f)
                path(4f, 8f, 3f, 12f, 4f, 16f)
                path(20f, 8f, 21f, 12f, 20f, 16f)
            }
            "check" -> path(4f, 12f, 10f, 18f, 21f, 5f)
            "lock" -> {
                path(5f, 11f, 19f, 11f, 19f, 21f, 5f, 21f, 5f, 11f)
                path(8f, 11f, 8f, 6f, 10f, 3f, 14f, 3f, 16f, 6f, 16f, 11f)
            }
        }
        c.restore()
    }
}
