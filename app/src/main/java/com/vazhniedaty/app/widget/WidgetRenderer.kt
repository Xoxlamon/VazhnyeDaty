package com.vazhniedaty.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.util.Log
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.vazhniedaty.app.MainActivity
import com.vazhniedaty.app.R
import com.vazhniedaty.app.data.ImportantDate

/**
 * Превращает «сценарий» [WidgetContent] в RemoteViews.
 *
 * RemoteViews не умеет ни тем, ни autoSize, поэтому цвета, кегли и видимость
 * блоков выставляются кодом под фактический размер ячейки: отсюда и разные
 * размеры одного и того же виджета.
 */
internal object WidgetRenderer {

    private const val TAG = "VdWidget"
    private const val FALLBACK_WIDTH = 150
    private const val FALLBACK_HEIGHT = 150

    private val CELL_NUMBERS = intArrayOf(
        R.id.w_n1, R.id.w_n2, R.id.w_n3, R.id.w_n4, R.id.w_n5
    )
    private val CELL_LABELS = intArrayOf(
        R.id.w_l1, R.id.w_l2, R.id.w_l3, R.id.w_l4, R.id.w_l5
    )
    private val CELL_CONTAINERS = intArrayOf(
        R.id.w_cell1, R.id.w_cell2, R.id.w_cell3, R.id.w_cell4, R.id.w_cell5
    )

    fun build(
        context: Context,
        widgetId: Int,
        dates: List<ImportantDate>,
        appDarkTheme: Boolean
    ): RemoteViews {
        val saved = WidgetPrefs.load(context, widgetId)
        val config = saved ?: WidgetPrefs.fallback(dates)
        // Пока дату не выбрали руками, виджет показывает «дату по умолчанию», и
        // нажатие на него открывает выбор даты. У настроенного виджета нажатие
        // так и остаётся переходом в приложение.
        val clickToConfig = saved == null
        val options = AppWidgetManager.getInstance(context).getAppWidgetOptions(widgetId)
        val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
            .let { if (it > 0) it else FALLBACK_WIDTH }
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
            .let { if (it > 0) it else FALLBACK_HEIGHT }

        val content = WidgetContentFactory.build(config, dates, width, height)
        val colors = WidgetColors.resolve(config.theme, appDarkTheme, config.palette)
        val fonts = fontsFor(
            bucket = content.bucket,
            widthDp = width,
            heightDp = height,
            cellsCount = content.cellsCount(),
            maxDigits = content.maxNumeralLength(),
            titleChars = content.tinyTitleChars()
        )
        Log.d(
            TAG,
            "widget=$widgetId opts[minW=${options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)}" +
                " minH=${options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)}" +
                " maxW=${options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)}" +
                " maxH=${options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)}]" +
                " use=${width}x$height bucket=${content.bucket} mode=${config.mode}" +
                " fonts[t=${fonts.title} lines=${fonts.titleLines} n=${fonts.number}" +
                " l=${fonts.label} big=${fonts.big}" +
                " tot=${fonts.total} h=${fonts.hint} notes=${fonts.notes}]" +
                " content=${content.javaClass.simpleName}"
        )

        return when (content) {
            is WidgetContent.Empty -> empty(context, widgetId, content.bucket, colors)
            is WidgetContent.Multiple -> when (content.bucket) {
                SizeBucket.FULL -> listFull(context, widgetId, content, colors, fonts, clickToConfig)
                else -> listShort(context, widgetId, content, colors, fonts, clickToConfig)
            }
            is WidgetContent.Single -> when (content.bucket) {
                SizeBucket.TINY -> tiny(context, widgetId, content, colors, fonts, clickToConfig)
                SizeBucket.SHORT -> short(context, widgetId, content, colors, fonts, clickToConfig)
                SizeBucket.FULL -> full(context, widgetId, content, colors, fonts, clickToConfig)
            }
        }
    }

    // -----------------------------------------------------------------------
    // 1x1
    // -----------------------------------------------------------------------

    private fun tiny(
        context: Context,
        widgetId: Int,
        content: WidgetContent.Single,
        colors: WidgetColors,
        fonts: WidgetFonts,
        clickToConfig: Boolean
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_tiny)
        views.setup(context, widgetId, colors, clickToConfig = clickToConfig, R.layout.widget_tiny)
        views.setViewVisibility(R.id.w_content, View.VISIBLE)
        views.setViewVisibility(R.id.w_empty, View.GONE)

        // Название даты в 1×1 не помещается рядом с числом, поэтому сверху
        // стоит само название: «Не курю». Пояснение «всего дней» в тесной
        // ячейке заменяло название и мешало понять, о какой дате речь.
        views.setViewVisibility(R.id.w_title, View.VISIBLE)
        // Число уже подписано строкой сверху — третья строка только съедала
        // высоту и обрезалась в ячейке 1×1.
        views.setViewVisibility(R.id.w_big_label, View.GONE)
        views.setViewVisibility(R.id.w_caption, if (content.caption != null) View.VISIBLE else View.GONE)

        views.setTextViewText(R.id.w_title, content.tinyTitle)
        views.setTextViewText(R.id.w_big, content.big)
        views.setTextViewText(R.id.w_big_label, content.bigLabel)
        if (content.caption != null) views.setTextViewText(R.id.w_caption, content.caption)

        views.setTextViewTextSize(R.id.w_title, TypedValue.COMPLEX_UNIT_SP, fonts.title)
        views.setTextViewTextSize(R.id.w_big, TypedValue.COMPLEX_UNIT_SP, fonts.big)
        views.setTextViewTextSize(R.id.w_caption, TypedValue.COMPLEX_UNIT_SP, fonts.hint)

        views.setTextColor(R.id.w_title, colors.muted)
        views.setTextColor(R.id.w_big, colors.text)
        views.setTextColor(R.id.w_caption, colors.muted)
        return views
    }

    // -----------------------------------------------------------------------
    // Широкий и низкий (2x1, 3x1, 4x1)
    // -----------------------------------------------------------------------

    private fun short(
        context: Context,
        widgetId: Int,
        content: WidgetContent.Single,
        colors: WidgetColors,
        fonts: WidgetFonts,
        clickToConfig: Boolean
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_short)
        views.setup(
            context,
            widgetId,
            colors,
            clickToConfig = clickToConfig,
            R.layout.widget_short,
            tight = fonts.titleLines > 1
        )
        views.setViewVisibility(R.id.w_content, View.VISIBLE)
        views.setViewVisibility(R.id.w_empty, View.GONE)

        views.setTextViewText(R.id.w_title, content.title)
        views.setTextViewText(R.id.w_total, content.total)
        views.setTextColor(R.id.w_title, colors.text)
        views.setTextColor(R.id.w_total, colors.accent)
        views.setTextViewTextSize(R.id.w_title, TypedValue.COMPLEX_UNIT_SP, fonts.title)
        views.setTextViewTextSize(R.id.w_total, TypedValue.COMPLEX_UNIT_SP, fonts.total)

        views.fillCells(content.cells, colors, fonts)
        return views
    }

    // -----------------------------------------------------------------------
    // Крупный (2x2 и больше)
    // -----------------------------------------------------------------------

    private fun full(
        context: Context,
        widgetId: Int,
        content: WidgetContent.Single,
        colors: WidgetColors,
        fonts: WidgetFonts,
        clickToConfig: Boolean
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_full)
        views.setup(context, widgetId, colors, clickToConfig = clickToConfig, R.layout.widget_full)
        views.setViewVisibility(R.id.w_content, View.VISIBLE)
        views.setViewVisibility(R.id.w_empty, View.GONE)

        views.setTextViewText(R.id.w_title, content.title)
        views.setTextColor(R.id.w_title, colors.text)
        views.setTextViewTextSize(R.id.w_title, TypedValue.COMPLEX_UNIT_SP, fonts.title)

        views.setViewVisibility(R.id.w_caption, if (content.caption != null) View.VISIBLE else View.GONE)
        if (content.caption != null) {
            views.setTextViewText(R.id.w_caption, content.caption)
            views.setTextColor(R.id.w_caption, colors.muted)
            views.setTextViewTextSize(R.id.w_caption, TypedValue.COMPLEX_UNIT_SP, fonts.hint)
        }

        views.setViewVisibility(R.id.w_subtitle, if (content.subtitle != null) View.VISIBLE else View.GONE)
        if (content.subtitle != null) {
            views.setTextViewText(R.id.w_subtitle, content.subtitle)
            views.setTextColor(R.id.w_subtitle, colors.muted)
            views.setTextViewTextSize(R.id.w_subtitle, TypedValue.COMPLEX_UNIT_SP, fonts.hint)
        }

        views.fillCells(content.cells, colors, fonts)

        views.setTextViewText(R.id.w_total, content.total)
        views.setTextColor(R.id.w_total, colors.accent)
        views.setTextViewTextSize(R.id.w_total, TypedValue.COMPLEX_UNIT_SP, fonts.total)

        views.setViewVisibility(R.id.w_milestone, if (content.milestone != null) View.VISIBLE else View.GONE)
        if (content.milestone != null) {
            views.setTextViewText(R.id.w_milestone, content.milestone)
            views.setTextColor(R.id.w_milestone, colors.muted)
            views.setTextViewTextSize(R.id.w_milestone, TypedValue.COMPLEX_UNIT_SP, fonts.hint)
        }

        views.setViewVisibility(R.id.w_notes, if (content.notes != null) View.VISIBLE else View.GONE)
        if (content.notes != null) {
            views.setTextViewText(R.id.w_notes, content.notes)
            views.setTextColor(R.id.w_notes, colors.text)
            views.setTextViewTextSize(R.id.w_notes, TypedValue.COMPLEX_UNIT_SP, fonts.notes)
        }
        return views
    }

    // -----------------------------------------------------------------------
    // Несколько дат
    // -----------------------------------------------------------------------

    private fun listShort(
        context: Context,
        widgetId: Int,
        content: WidgetContent.Multiple,
        colors: WidgetColors,
        fonts: WidgetFonts,
        clickToConfig: Boolean
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_list_short)
        views.setup(context, widgetId, colors, clickToConfig = clickToConfig, R.layout.widget_list_short)
        views.setViewVisibility(R.id.w_content, View.VISIBLE)
        views.setViewVisibility(R.id.w_empty, View.GONE)

        views.setTextViewText(R.id.w_list_title, context.getString(R.string.widget_list_header))
        views.setTextColor(R.id.w_list_title, colors.muted)
        views.setTextViewTextSize(R.id.w_list_title, TypedValue.COMPLEX_UNIT_SP, fonts.label)

        val rows = intArrayOf(R.id.w_row1, R.id.w_row2, R.id.w_row3)
        val numbers = intArrayOf(R.id.w_ld1, R.id.w_ld2, R.id.w_ld3)
        val titles = intArrayOf(R.id.w_lt1, R.id.w_lt2, R.id.w_lt3)

        for (index in rows.indices) {
            val row = content.rows.getOrNull(index)
            views.setViewVisibility(rows[index], if (row != null) View.VISIBLE else View.GONE)
            if (row == null) continue
            views.setTextViewText(numbers[index], row.number)
            views.setTextViewText(titles[index], row.title)
            views.setTextColor(numbers[index], colors.accent)
            views.setTextColor(titles[index], colors.text)
            views.setTextViewTextSize(numbers[index], TypedValue.COMPLEX_UNIT_SP, fonts.number)
            views.setTextViewTextSize(titles[index], TypedValue.COMPLEX_UNIT_SP, fonts.title)
        }
        return views
    }

    private fun listFull(
        context: Context,
        widgetId: Int,
        content: WidgetContent.Multiple,
        colors: WidgetColors,
        fonts: WidgetFonts,
        clickToConfig: Boolean
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_list_full)
        views.setup(context, widgetId, colors, clickToConfig = clickToConfig, R.layout.widget_list_full)
        views.setViewVisibility(R.id.w_content, View.VISIBLE)
        views.setViewVisibility(R.id.w_empty, View.GONE)

        views.setTextViewText(R.id.w_list_title, context.getString(R.string.widget_list_header))
        views.setTextColor(R.id.w_list_title, colors.muted)
        views.setTextViewTextSize(R.id.w_list_title, TypedValue.COMPLEX_UNIT_SP, fonts.label)

        val rows = intArrayOf(R.id.w_row1, R.id.w_row2, R.id.w_row3, R.id.w_row4, R.id.w_row5)
        val numbers = intArrayOf(R.id.w_ld1, R.id.w_ld2, R.id.w_ld3, R.id.w_ld4, R.id.w_ld5)
        val titles = intArrayOf(R.id.w_lt1, R.id.w_lt2, R.id.w_lt3, R.id.w_lt4, R.id.w_lt5)
        val subs = intArrayOf(R.id.w_ls1, R.id.w_ls2, R.id.w_ls3, R.id.w_ls4, R.id.w_ls5)

        for (index in rows.indices) {
            val row = content.rows.getOrNull(index)
            views.setViewVisibility(rows[index], if (row != null) View.VISIBLE else View.GONE)
            if (row == null) continue
            views.setTextViewText(numbers[index], row.number)
            views.setTextViewText(titles[index], row.title)
            views.setTextViewText(subs[index], row.sub)
            views.setTextColor(numbers[index], colors.accent)
            views.setTextColor(titles[index], colors.text)
            views.setTextColor(subs[index], colors.muted)
            views.setTextViewTextSize(numbers[index], TypedValue.COMPLEX_UNIT_SP, fonts.number)
            views.setTextViewTextSize(titles[index], TypedValue.COMPLEX_UNIT_SP, fonts.title)
            views.setTextViewTextSize(subs[index], TypedValue.COMPLEX_UNIT_SP, fonts.hint)
        }
        return views
    }

    // -----------------------------------------------------------------------
    // Нет выбранной даты
    // -----------------------------------------------------------------------

    private fun empty(
        context: Context,
        widgetId: Int,
        bucket: SizeBucket,
        colors: WidgetColors
    ): RemoteViews {
        val layout = when (bucket) {
            SizeBucket.TINY -> R.layout.widget_tiny
            SizeBucket.SHORT -> R.layout.widget_short
            SizeBucket.FULL -> R.layout.widget_full
        }
        val views = RemoteViews(context.packageName, layout)
        // Пустой виджет настраивается по нажатию — это единственный способ
        // выбрать дату, если виджет поставили без экрана настройки.
        views.setup(context, widgetId, colors, clickToConfig = true, layout)
        views.setViewVisibility(R.id.w_content, View.GONE)
        views.setViewVisibility(R.id.w_empty, View.VISIBLE)
        views.setTextViewText(R.id.w_empty, context.getString(R.string.widget_empty))
        views.setTextColor(R.id.w_empty, colors.muted)
        return views
    }

    // -----------------------------------------------------------------------
    // Общее
    // -----------------------------------------------------------------------

    private fun RemoteViews.setup(
        context: Context,
        widgetId: Int,
        colors: WidgetColors,
        clickToConfig: Boolean,
        layout: Int,
        tight: Boolean = false
    ) {
        setInt(R.id.w_root, "setBackgroundResource", widgetBackground(colors.palette, colors.dark))
        // View.setBackgroundDrawable() подменяет padding вьюхи отступами фона,
        // а у нашей подложки это <inset> в 4dp. Из-за этого paddingLeft и
        // соседи из XML молча терялись, и текст прилипал к краю карточки.
        // Возвращаем отступы после фона — действие применяется последним.
        val density = context.resources.displayMetrics.density
        val padding = paddingFor(layout, tight)
        setViewPadding(
            R.id.w_root,
            (padding[0] * density).toInt(),
            (padding[1] * density).toInt(),
            (padding[2] * density).toInt(),
            (padding[3] * density).toInt()
        )
        setOnClickPendingIntent(R.id.w_root, clickIntent(context, widgetId, clickToConfig))
    }

    /** Отступы в dp: left, top, right, bottom — те же числа, что в макетах. */
    private fun paddingFor(layout: Int, tight: Boolean): IntArray = when (layout) {
        // В 1×1 каждая строка на счету: вертикальные отступы уменьшены, чтобы
        // «всего», число и «дней» поместились без обрезки снизу.
        R.layout.widget_tiny -> intArrayOf(10, 6, 10, 6)
        // Двухстрочное название в полосе 2×1 не умещалось: отступы ужимаются,
        // чтобы надпись осталась над цифрами, а не выпирала за карточку.
        R.layout.widget_short -> if (tight) intArrayOf(14, 4, 14, 4) else intArrayOf(14, 6, 14, 6)
        R.layout.widget_list_short -> intArrayOf(14, 8, 14, 8)
        R.layout.widget_list_full -> intArrayOf(16, 12, 16, 12)
        else -> intArrayOf(12, 8, 12, 8)
    }

    private fun RemoteViews.fillCells(
        cells: List<WidgetCell>,
        colors: WidgetColors,
        fonts: WidgetFonts
    ) {
        for (index in CELL_NUMBERS.indices) {
            val cell = cells.getOrNull(index)
            val visibility = if (cell != null) View.VISIBLE else View.GONE
            // Скрываем всю колонку, а не только её текст. Иначе пустые колонки
            // всё равно сохраняют свой weight и оставляют справа «дыру».
            setViewVisibility(CELL_CONTAINERS[index], visibility)
            setViewVisibility(CELL_NUMBERS[index], visibility)
            setViewVisibility(CELL_LABELS[index], visibility)
            if (cell == null) continue
            setTextViewText(CELL_NUMBERS[index], cell.number)
            setTextViewText(CELL_LABELS[index], cell.label)
            setTextColor(CELL_NUMBERS[index], colors.text)
            setTextColor(CELL_LABELS[index], colors.muted)
            setTextViewTextSize(CELL_NUMBERS[index], TypedValue.COMPLEX_UNIT_SP, fonts.number)
            setTextViewTextSize(CELL_LABELS[index], TypedValue.COMPLEX_UNIT_SP, fonts.label)
        }
    }

    private fun clickIntent(context: Context, widgetId: Int, toConfig: Boolean): PendingIntent {
        val intent = if (toConfig) {
            Intent(context, WidgetConfigActivity::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            }
        } else {
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        }
        val requestCode = widgetId * 2 + if (toConfig) 1 else 0
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
