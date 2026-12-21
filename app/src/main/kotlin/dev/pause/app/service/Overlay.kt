package dev.pause.app.service

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.view.WindowManager.LayoutParams as Params
import android.widget.*
import dev.pause.app.*

enum class Choice { Leave, Continue, Stop }

class Overlay(private val context: Context, private val choose: (Choice) -> Unit) {
    private val manager = context.getSystemService(WindowManager::class.java)
    private var view: View? = null
    private data class Display(val text: String, val style: Badge, val cue: Cue)
    private var current: Display? = null
    private fun dp(v: Int) = (v * context.resources.displayMetrics.density).toInt()

    fun hide() {
        view?.let { runCatching { manager.removeViewImmediate(it) } }
        view = null
        current = null
    }

    fun render(counter: Counter, cue: Cue, uncertain: Boolean) {
        val label = when {
            uncertain -> "${counter.today.total} · ?"
            cue == Cue.Inline -> "${counter.today.total} · Take a break"
            cue == Cue.Quiet -> "Quiet hours"
            cue == Cue.Reminder -> "Ready for a break?"
            cue == Cue.Pause -> "Daily limit reached"
            else -> counter.today.total.toString()
        }
        val style = counter.badge
        val display = Display(label, style, cue)
        if (current == display) return
        hide()
        val cover = cue.coversViewer
        val size = if (cover) Params.MATCH_PARENT else Params.WRAP_CONTENT
        val params = Params(size, size, Params.TYPE_ACCESSIBILITY_OVERLAY,
            Params.FLAG_NOT_FOCUSABLE or Params.FLAG_SECURE or (if (cover) 0 else Params.FLAG_NOT_TOUCHABLE),
            PixelFormat.TRANSLUCENT)
        params.title = if (cover) "Pause break" else "Pause counter"
        val content = if (!cover) {
            params.gravity = when (style.corner) {
                Corner.TopLeft -> Gravity.TOP or Gravity.START
                Corner.TopRight -> Gravity.TOP or Gravity.END
                Corner.BottomLeft -> Gravity.BOTTOM or Gravity.START
                Corner.BottomRight -> Gravity.BOTTOM or Gravity.END
            }
            params.x = dp(12)
            params.y = dp(24)
            params.alpha = style.opacity / 100f
            TextView(context).apply {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                text = label
                textSize = style.size.toFloat()
                setTextColor(0xffffd1a8.toInt())
                val sun = context.getDrawable(R.drawable.ic_launcher_foreground)?.apply {
                    val side = dp(style.size + 16)
                    setBounds(0, 0, side, side)
                }
                setCompoundDrawablesRelative(sun, null, null, null)
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(2), dp(1), dp(12), dp(1))
                background = GradientDrawable().apply {
                    cornerRadius = dp(40).toFloat()
                    setColor(0xff171318.toInt())
                }
            }
        } else cover(label, counter.today.total, cue == Cue.Reminder)
        runCatching { manager.addView(content, params) }.onSuccess {
            view = content
            current = display
        }
    }

    private fun cover(label: String, total: Int, reminder: Boolean) = ScrollView(context).apply {
        isFillViewport = true
        isClickable = true
        setBackgroundColor(0xf5111014.toInt())
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(22), dp(20), dp(22), dp(20))
            addView(TextView(context).apply {
                text = context.getString(R.string.interruption_title, total, label)
                textSize = 26f
                gravity = Gravity.CENTER
                setTextColor(0xffffd1a8.toInt())
                setPadding(0, 0, 0, dp(30))
            })
            fun button(title: String, choice: Choice) {
                addView(Button(context).apply {
                    text = title
                    isAllCaps = false
                    filterTouchesWhenObscured = true
                    setOnClickListener { choose(choice) }
                }, LinearLayout.LayoutParams(-1, -2))
            }
            button("Leave viewer", Choice.Leave)
            button(if (reminder) "Keep watching" else "Continue for 2 minutes", Choice.Continue)
            button("Stop counting", Choice.Stop)
        })
    }
}
