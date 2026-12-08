package com.pokslots.austn.bxtvn

import android.app.Activity
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Bundle
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.FrameLayout

class MainActivity : Activity() {
    private lateinit var scene: ReelView
    private lateinit var audio: GameAudio

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        volumeControlStream = AudioManager.STREAM_MUSIC
        window.setDecorFitsSystemWindows(false)
        val game = GameState(this)
        audio = GameAudio(this, game)
        scene = ReelView(this, game, audio, state?.getString("page"), state?.getString("origin"))
        val root =
            FrameLayout(this).apply {
                setBackgroundColor(Palette.deep)
                addView(scene)
                setOnApplyWindowInsetsListener { view, insets ->
                    val safe =
                        insets.getInsets(
                            WindowInsets.Type.displayCutout() or WindowInsets.Type.systemBars()
                        )
                    view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
                    insets
                }
            }
        setContentView(root)
        window.insetsController?.let {
            it.hide(WindowInsets.Type.systemBars())
            it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT
            ) {
                if (!scene.back()) finish()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        audio.resume()
        scene.resume()
    }

    override fun onPause() {
        scene.suspendGame()
        audio.pause()
        super.onPause()
    }

    override fun onDestroy() {
        audio.close()
        super.onDestroy()
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putString("page", scene.page.name)
        out.putString("origin", scene.origin.name)
    }

    // Android 11 and 12 use this callback. Newer releases use the dispatcher above.
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Deprecated("Legacy Android navigation")
    override fun onBackPressed() {
        if (!scene.back()) super.onBackPressed()
    }
}

internal class GameAudio(context: Context, private val game: GameState) {
    private val pool =
        SoundPool.Builder()
            .setMaxStreams(5)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
    private val noises =
        mapOf(
            "click" to pool.load(context, R.raw.click, 1),
            "tick" to pool.load(context, R.raw.tick, 1),
            "award" to pool.load(context, R.raw.award, 1),
        )
    private val melody =
        MediaPlayer.create(context, R.raw.treasury)?.apply {
            isLooping = true
            setVolume(.38f, .38f)
        }
    private var active = false

    fun effect(which: String, rate: Float = 1f) {
        if (active && game.effects) noises[which]?.let { pool.play(it, .6f, .6f, 1, 0, rate) }
    }

    fun update() {
        melody?.let { if (active && game.music) it.start() else if (it.isPlaying) it.pause() }
    }

    fun resume() {
        active = true
        update()
    }

    fun pause() {
        active = false
        update()
        pool.autoPause()
    }

    fun close() {
        melody?.release()
        pool.release()
    }
}
