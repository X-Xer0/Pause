package dev.pause.app.service

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.RippleDrawable
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.*
import android.view.WindowManager.LayoutParams as Params
import android.widget.*
import dev.pause.app.*

enum class Choice { Leave, Continue, Stop }

val supportsOverlays get() = Build.VERSION.SDK_INT >= 22

class Overlay(private val context: Context, private val choose: (Choice) -> Unit) {
    private val manager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private fun TextView.applyWeight(weight: Int) {
        if (Build.VERSION.SDK_INT >= 26) {
            typeface = context.resources.getFont(R.font.manrope)
            fontVariationSettings = "'wght' $weight"
        } else {
            typeface = if (weight >= 700) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
    }
    private var view: View? = null
    private data class Display(val text: String, val style: Badge, val cue: Cue)
    private var current: Display? = null
    private fun dp(v: Int) = (v * context.resources.displayMetrics.density).toInt()

    fun hide() {
        view?.let { runCatching { manager?.removeViewImmediate(it) } }
        view = null
        current = null
    }

    fun render(counter: Counter, cue: Cue, uncertain: Boolean, pending: Boolean = false): Boolean {
        if (Build.VERSION.SDK_INT < 22 || manager == null) return false
        val label = when {
            uncertain -> "${counter.today.total} · ?"
            cue == Cue.Inline -> "${counter.today.total} · Take a break"
            cue == Cue.Quiet -> "Quiet hours"
            cue == Cue.Reminder -> "Ready for a break?"
            cue == Cue.Pause -> "Daily limit reached"
            pending -> "${counter.today.total}  +1…"
            else -> counter.today.total.toString()
        }
        val style = counter.badge
        val display = Display(label, style, cue)
        if (current == display) return view != null
        // Keep the window in place as a pending visit becomes a confirmed count.
        val badge = view as? TextView
        if (badge != null && !cue.coversViewer && current?.style == style) {
            badge.text = label
            current = display
            return true
        }
        hide()
        current = display
        view = try {
            show(manager, display, counter.today.total)
        } catch (_: RuntimeException) {
            // A device may deny accessibility windows even with the service connected.
            null
        }
        return view != null
    }

    @androidx.annotation.RequiresApi(22)
    private fun show(manager: WindowManager, display: Display, total: Int): View {
        val (label, style, cue) = display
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
                applyWeight(720)
                includeFontPadding = false
                setTextColor(0xfffff8f0.toInt())
                val sun = context.getDrawable(R.drawable.ic_sun)?.apply {
                    val side = dp(style.size + 4)
                    setBounds(0, 0, side, side)
                }
                setCompoundDrawablesRelative(sun, null, null, null)
                gravity = Gravity.CENTER_VERTICAL
                compoundDrawablePadding = dp(7)
                setPadding(dp(11), dp(6), dp(11), dp(6))
                background = GradientDrawable().apply {
                    cornerRadius = dp(40).toFloat()
                    setColor(0xff10111b.toInt())
                    setStroke(dp(1), 0xff333547.toInt())
                }
            }
        } else cover(label, total, cue == Cue.Reminder)
        manager.addView(content, params)
        return content
    }

    private fun cover(label: String, total: Int, reminder: Boolean) = ScrollView(context).apply {
        isFillViewport = true
        isClickable = true
        background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xfa32263e.toInt(), 0xfa10111b.toInt(), 0xfa10111b.toInt()))
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(22), dp(20), dp(22), dp(20))
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_sun)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, dp(68), dp(68))
            addView(TextView(context).apply {
                text = label
                applyWeight(720)
                textSize = 28f
                gravity = Gravity.CENTER
                setTextColor(0xfffff8f0.toInt())
                setPadding(0, dp(24), 0, dp(8))
            })
            addView(TextView(context).apply {
                text = context.getString(R.string.interruption_title, total)
                applyWeight(500)
                textSize = 16f
                gravity = Gravity.CENTER
                setTextColor(0xffc1bfd4.toInt())
                setPadding(0, 0, 0, dp(30))
            })
            fun button(title: String, choice: Choice) {
                val primary = choice == Choice.Leave
                addView(Button(context).apply {
                    text = title
                    applyWeight(720)
                    textSize = 16f
                    isAllCaps = false
                    minHeight = dp(54)
                    setTextColor(if (primary) 0xff2b1921.toInt() else 0xfffff8f0.toInt())
                    backgroundTintList = null
                    stateListAnimator = null
                    val shape = GradientDrawable().apply {
                        cornerRadius = dp(32).toFloat()
                        setColor(when (choice) {
                            Choice.Leave -> 0xffffbd83.toInt()
                            Choice.Continue -> 0xff282b3e.toInt()
                            Choice.Stop -> 0x00000000
                        })
                    }
                    background = RippleDrawable(ColorStateList.valueOf(0x33ffffff), shape, null)
                    filterTouchesWhenObscured = true
                    setOnClickListener { choose(choice) }
                }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
            }
            button("Leave viewer", Choice.Leave)
            button(if (reminder) "Keep watching" else "Continue for 2 minutes", Choice.Continue)
            button("Stop counting", Choice.Stop)
        })
    }
}
