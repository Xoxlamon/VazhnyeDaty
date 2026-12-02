package com.vazhniedaty.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.util.Log
import com.vazhniedaty.app.data.DatesRepository

/**
 * Виджет «Важные даты».
 *
 * Обновляется: по расписанию лаунчера (каждые 30 минут), при изменении размера
 * ячейки и сразу после того, как в приложении что-то поменяли. Поэтому цифры
 * «сколько прошло» не успевают устареть к моменту взгляда на экран.
 */
class DateWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        // ColorOS присылает периодическое обновление с id виджетов, которых уже
        // нет на экране: такие вызовы уходят в никуда, и настоящий виджет
        // остаётся со старыми цифрами. Поэтому всегда добавляем живые id,
        // которые видит сама система.
        val live = runCatching {
            appWidgetManager.getAppWidgetIds(
                ComponentName(context, DateWidgetProvider::class.java)
            )
        }.getOrDefault(intArrayOf())
        val ids = (appWidgetIds.toList() + live.toList()).distinct().toIntArray()
        Log.d(
            TAG,
            "onUpdate ids=${appWidgetIds.joinToString()} live=${live.joinToString()}" +
                " render=${ids.joinToString()}"
        )
        val pending = goAsync()
        render(context, appWidgetManager, ids) { pending.finish() }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        Log.d(TAG, "onAppWidgetOptionsChanged id=$appWidgetId opts=$newOptions")
        val pending = goAsync()
        render(context, appWidgetManager, intArrayOf(appWidgetId)) { pending.finish() }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetPrefs.remove(context, it) }
    }

    companion object {

        private const val TAG = "VdWidget"

        /** Перерисовать все виджеты этого приложения на главном экране. */
        fun refreshAll(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val component = ComponentName(appContext, DateWidgetProvider::class.java)
            val ids = runCatching { manager.getAppWidgetIds(component) }.getOrDefault(intArrayOf())
            if (ids.isNotEmpty()) render(appContext, manager, ids, null)
        }

        /** Перерисовать один виджет (после сохранения настроек). */
        fun refreshOne(context: Context, widgetId: Int) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            render(appContext, manager, intArrayOf(widgetId), null)
        }

        /**
         * Чтение DataStore и сборка RemoteViews — на отдельном потоке: у
         * BroadcastReceiver всего 10 секунд, и на главном потоке это делать
         * нельзя.
         */
        private fun render(
            context: Context,
            manager: AppWidgetManager,
            ids: IntArray,
            onDone: (() -> Unit)?
        ) {
            val appContext = context.applicationContext
            Thread {
                try {
                    val snapshot = DatesRepository.snapshotBlocking(appContext)
                    ids.forEach { widgetId ->
                        runCatching {
                            manager.updateAppWidget(
                                widgetId,
                                WidgetRenderer.build(appContext, widgetId, snapshot.dates, snapshot.darkTheme)
                            )
                        }
                    }
                } finally {
                    onDone?.invoke()
                }
            }.apply {
                name = "vd-widget-render"
                isDaemon = true
            }.start()
        }
    }
}
