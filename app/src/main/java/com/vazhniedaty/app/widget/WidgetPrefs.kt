package com.vazhniedaty.app.widget

import android.content.Context
import com.vazhniedaty.app.data.ImportantDate
import com.vazhniedaty.app.data.totalDaysFor
import org.json.JSONArray
import org.json.JSONObject

/** Что показывает виджет: одну дату крупно или несколько строкой. */
internal enum class WidgetMode { SINGLE, LIST }

/** Оформление виджета. AUTO — так же, как включено в самом приложении. */
internal enum class WidgetTheme { AUTO, LIGHT, DARK }

/**
 * Настройки одного виджета. У каждого экземпляра на главном экране свои
 * настройки, поэтому храним их по appWidgetId в SharedPreferences.
 */
internal data class WidgetConfig(
    val mode: WidgetMode = WidgetMode.SINGLE,
    val dateIds: List<Long> = emptyList(),
    val theme: WidgetTheme = WidgetTheme.AUTO,
    val palette: WidgetPalette = WidgetPalette.DEFAULT,
    val showStart: Boolean = true,
    val showMilestone: Boolean = true,
    val showNotes: Boolean = false
)

internal object WidgetPrefs {

    private const val FILE = "vazhnye_daty_widgets"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun key(widgetId: Int) = "widget_$widgetId"

    fun load(context: Context, widgetId: Int): WidgetConfig? {
        val raw = prefs(context).getString(key(widgetId), null) ?: return null
        return runCatching { fromJson(raw) }.getOrNull()
    }

    fun save(context: Context, widgetId: Int, config: WidgetConfig) {
        prefs(context).edit().putString(key(widgetId), toJson(config)).apply()
    }

    fun remove(context: Context, widgetId: Int) {
        prefs(context).edit().remove(key(widgetId)).apply()
    }

    fun exists(context: Context, widgetId: Int): Boolean =
        prefs(context).contains(key(widgetId))

    /**
     * Настройки по умолчанию: если виджет поставили, не открыв экран настройки
     * (некоторые лаунчеры так умеют), показываем первую «прошедшую» дату.
     */
    fun fallback(dates: List<ImportantDate>): WidgetConfig {
        val picked = dates.firstOrNull { totalDaysFor(it.startedAt) >= 0 } ?: dates.firstOrNull()
        return WidgetConfig(dateIds = listOfNotNull(picked?.id))
    }

    private fun toJson(config: WidgetConfig): String = JSONObject().apply {
        put("mode", config.mode.name)
        put("theme", config.theme.name)
        put("palette", config.palette.name)
        put("showStart", config.showStart)
        put("showMilestone", config.showMilestone)
        put("showNotes", config.showNotes)
        put("dates", JSONArray().apply { config.dateIds.forEach { put(it) } })
    }.toString()

    private fun fromJson(raw: String): WidgetConfig {
        val json = JSONObject(raw)
        val ids = mutableListOf<Long>()
        json.optJSONArray("dates")?.let { array ->
            for (index in 0 until array.length()) ids += array.optLong(index)
        }
        return WidgetConfig(
            mode = runCatching { WidgetMode.valueOf(json.optString("mode", WidgetMode.SINGLE.name)) }
                .getOrDefault(WidgetMode.SINGLE),
            dateIds = ids,
            theme = runCatching { WidgetTheme.valueOf(json.optString("theme", WidgetTheme.AUTO.name)) }
                .getOrDefault(WidgetTheme.AUTO),
            palette = runCatching {
                WidgetPalette.valueOf(json.optString("palette", WidgetPalette.DEFAULT.name))
            }.getOrDefault(WidgetPalette.DEFAULT),
            showStart = json.optBoolean("showStart", true),
            showMilestone = json.optBoolean("showMilestone", true),
            showNotes = json.optBoolean("showNotes", false)
        )
    }
}
