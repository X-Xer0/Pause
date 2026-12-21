package dev.pause.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import android.widget.Toast
import dev.pause.app.MainActivity
import dev.pause.app.R
import dev.pause.app.data.PauseApplication
import dev.pause.app.data.PauseStore
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class TodayWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_TIME_CHANGED,
            AppWidgetManager.ACTION_APPWIDGET_UPDATE -> {
                val pending = goAsync()
                val app = context.applicationContext as PauseApplication
                CoroutineScope(Dispatchers.Main.immediate).launch {
                    try {
                        val store = app.store
                        withTimeoutOrNull(8000) { store.state.first { it.ready || it.failed } }
                        store.refresh()
                        render(app, store)
                    } finally {
                        pending.finish()
                    }
                }
            }
            else -> super.onReceive(context, intent)
        }
    }

    companion object {
        private fun component(context: Context) = ComponentName(context, TodayWidget::class.java)

        fun pin(context: Context) {
            val requested = Build.VERSION.SDK_INT >= 26 && runCatching {
                val manager = AppWidgetManager.getInstance(context)
                manager.isRequestPinAppWidgetSupported &&
                    manager.requestPinAppWidget(component(context), null, null)
            }.getOrDefault(false)
            if (!requested) Toast.makeText(context, R.string.widget_help, Toast.LENGTH_LONG).show()
        }

        // Don't redraw for every second of viewing time. Manual edits, undo, erasure and
        // detected visits all pass through the same state as the Today screen.
        fun observe(context: Context, store: PauseStore) {
            store.state.filter { it.ready || it.failed }
                .map { it.history.date to if (it.failed) null else it.counter.today.total }
                .distinctUntilChanged()
                .onEach { render(context, store) }
                .launchIn(CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))
        }

        private fun render(context: Context, store: PauseStore) {
            // Widget support is optional. A missing or restricted launcher must not stop counting.
            val manager = runCatching { AppWidgetManager.getInstance(context) }.getOrNull() ?: return
            val ids = runCatching { manager.getAppWidgetIds(component(context)) }.getOrNull() ?: return
            if (ids.isEmpty()) return
            val state = store.state.value
            val total = if (state.ready && !state.failed) state.counter.today.total.toString() else "–"
            val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val flags = if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0
            val open = PendingIntent.getActivity(context, 0, intent, flags)
            val views = RemoteViews(context.packageName, R.layout.widget_today).apply {
                setTextViewText(R.id.widget_count, total)
                setContentDescription(R.id.widget_root, context.getString(R.string.widget_readout, total))
                setOnClickPendingIntent(R.id.widget_root, open)
            }
            runCatching { manager.updateAppWidget(ids, views) }
        }
    }
}
