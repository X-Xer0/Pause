package dev.pause.app

import android.app.Activity
import android.os.Bundle
import android.widget.*

/** Synthetic signals on an emulator. Compiled only with -PpauseFixture=true for debug. */
class FixtureActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.fixture)
        var index = 0
        findViewById<Button>(R.id.comment_button).setOnClickListener {
            findViewById<TextView>(R.id.clips_caption).text = "Synthetic clip ${++index}"
        }
        findViewById<Button>(R.id.like_button).setOnClickListener { it.isSelected = !it.isSelected }
        findViewById<Button>(R.id.negative).setOnClickListener {
            setContentView(TextView(this).apply { text = "No player" })
        }
    }
}
