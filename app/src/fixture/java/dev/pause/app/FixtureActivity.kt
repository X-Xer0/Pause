package dev.pause.app

import android.app.Activity
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.widget.*

/** Synthetic signals on an emulator. Compiled only with -PpauseFixture=true for debug. */
class FixtureActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.fixture)
        var index = 0
        val caption = findViewById<TextView>(R.id.clips_caption)
        val ad = findViewById<TextView>(R.id.ad_badge)
        fun next() {
            Log.d("PauseFixture", "next at=${SystemClock.elapsedRealtime()}")
            ad.visibility = View.INVISIBLE
            caption.text = "Synthetic clip ${++index}"
        }
        findViewById<Button>(R.id.comment_button).setOnClickListener { next() }
        findViewById<Button>(R.id.show_ad).setOnClickListener {
            ad.visibility = View.VISIBLE
            caption.text = "Synthetic promotion"
            ad.postDelayed({ if (ad.isShown) next() }, 2500)
        }
        findViewById<Button>(R.id.like_button).setOnClickListener { it.isSelected = !it.isSelected }
        findViewById<Button>(R.id.negative).setOnClickListener {
            setContentView(TextView(this).apply { text = "No player" })
        }
    }
}
