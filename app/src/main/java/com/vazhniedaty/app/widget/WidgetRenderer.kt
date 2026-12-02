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

    private val CELL_NUMBERS = intArrayOf(R.id.w_n1, R.id.w_n2, R.id.w_n3)
    private val CELL_LABELS = intArrayOf(R.id.w_l1, R.id.w_l2, R.id.w_l3)
    private val CELL_CONTAINERS = intArrayOf(R.id.w_cell1, R.id.w_cell2, R.id.w_cell3)

    private val LIST_SHORT_ROWS = intArrayOf(R.id.w_row1, R.id.w_row2, R.id.w_row3)
    private val LIST_SHORT_NUMBERS = intArrayOf(R.id.w_ld1, R.id.w_ld2, R.id.w_ld3)
    private val LIST_SHORT_TITLES = intArrayOf(R.id.w_lt1, R.id.w_lt2, R.id.w_lt3)

    private val LIST_FULL_ROWS = intArrayOf(R.id.w_row1, R.id.w_row2, R.id.w_row3, R.id.w_row4, R.id.w_row5)
    private val LIST_FULL_NUMBERS = intArrayOf(R.id.w_ld1, R.id.w_ld2, R.id.w_ld3, R.id.w_ld4, R.id.w_ld5)
    private val LIST_FULL_TITLES = intArrayOf(R.id.w_lt1, R.id.w_lt2, R.id.w_lt3, R.id.w_lt4, R.id.w_lt5)
    private val LIST_FULL_SUBS = intArrayOf(R.id.w_ls1, R.id.w_ls2, R.id.w_ls3, R.id.w_ls4, R.id.w_ls5)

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
        val single = content as? WidgetContent.Single
        val layout = layoutFor(
            bucket = content.bucket,
            widthDp = width,
            heightDp = height,
            titleChars = content.titleChars(),
            maxDigits = content.maxNumeralLength(),
            cellsCount = content.cellsCount(),
            hasCaption = single?.caption != null,
            hasSubtitle = single?.subtitle != null,
            hasMilestone = single?.milestone != null,
            hasNotes = single?.notes != null,
            captionChars = content.captionChars(),
            heroDigits = content.heroDigits(),
            maxLabelChars = content.maxLabelChars()
        )
        Log.d(
            TAG,
            "widget=$widgetId opts[minW=${options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)}" +
                " minH=${options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)}" +
                " maxW=${options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)}" +
                " maxH=${options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)}]" +
                " use=${width}x$height bucket=${content.bucket} wide=${layout.wide}" +
                " mode=${config.mode} fonts[t=${layout.title} hero=${layout.hero}" +
                " n=${layout.number} l=${layout.label} cap=${layout.caption}]" +
                " content=${content.javaClass.simpleName}"
        )

        return when (content) {
            is WidgetContent.Empty -> empty(context, widgetId, content.bucket, colors)
            is WidgetContent.Multiple -> when (content.bucket) {
                SizeBucket.FULL -> listFull(context, widgetId, content, colors, width, height, clickToConfig)
                else -> listShort(context, widgetId, content, colors, width, height, clickToConfig)
            }
            is WidgetContent.Single -> when {
                content.bucket == SizeBucket.TINY ->
                    tiny(context, widgetId, content, colors, layout, clickToConfig)
                content.bucket == SizeBucket.SHORT ->
                    short(context, widgetId, content, colors, layout, clickToConfig)
                layout.wide ->
                    fullWide(context, widgetId, content, colors, layout, clickToConfig)
                else ->
                    full(context, widgetId, content, colors, layout, clickToConfig)
            }
        }
    }

    // -----------------------------------------------------------------------
    // 1×1
    // -----------------------------------------------------------------------

    private fun tiny(
        context: Context,
        widgetId: Int,
        content: WidgetContent.Single,
        colors: WidgetColors,
        layout: WidgetLayout,
        clickToConfig: Boolean
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_tiny)
        views.setup(context, widgetId, colors, clickToConfig, padsFor(SizeBucket.TINY))
        views.setViewVisibility(R.id.w_content, View.VISIBLE)
        views.setViewVisibility(R.id.w_empty, View.GONE)

        views.setTextViewText(R.id.w_title, content.tinyTitle)
        views.setTextViewText(R.id.w_big, content.big)
        views.setTextViewText(R.id.w_big_label, content.heroLabel)
        views.setViewVisibility(R.id.w_big_label, if (layout.showLabel) View.VISIBLE else View.GONE)

        views.setTextViewTextSize(R.id.w_title, TypedValue.COMPLEX_UNIT_SP, layout.title)
        views.setTextViewTextSize(R.id.w_big, TypedValue.COMPLEX_UNIT_SP, layout.hero)
        views.setTextViewTextSize(R.id.w_big_label, TypedValue.COMPLEX_UNIT_SP, layout.heroLabel)

        views.setTextColor(R.id.w_title, colors.muted)
        views.setTextColor(R.id.w_big, colors.text)
        views.setTextColor(R.id.w_big_label, colors.muted)

        val caption = content.caption
        views.setViewVisibility(R.id.w_caption, if (caption != null) View.VISIBLE else View.GONE)
        if (caption != null) {
            views.setTextViewText(R.id.w_caption, caption)
            views.setTextColor(R.id.w_caption, colors.muted)
            views.setTextViewTextSize(R.id.w_caption, TypedValue.COMPLEX_UNIT_SP, layout.caption)
        }
        return views
    }

    // -----------------------------------------------------------------------
    // Полоса в один ряд (2×1, 3×1, 4×1)
    // -----------------------------------------------------------------------

    private fun short(
        context: Context,
        widgetId: Int,
        content: WidgetContent.Single,
        colors: WidgetColors,
        layout: WidgetLayout,
        clickToConfig: Boolean
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_short)
        views.setup(context, widgetId, colors, clickToConfig, padsFor(SizeBucket.SHORT))
        views.setViewVisibility(R.id.w_content, View.VISIBLE)
        views.setViewVisibility(R.id.w_empty, View.GONE)

        views.setTextViewText(R.id.w_title, content.title)
        views.setTextColor(R.id.w_title, colors.text)
        views.setTextViewTextSize(R.id.w_title, TypedValue.COMPLEX_UNIT_SP, layout.title)

        val caption = content.caption
        views.setViewVisibility(
            R.id.w_caption,
            if (caption != null && layout.capInline) View.VISIBLE else View.GONE
        )
        if (caption != null) {
            views.setTextViewText(R.id.w_caption, caption)
            views.setTextColor(R.id.w_caption, colors.muted)
            views.setTextViewTextSize(R.id.w_caption, TypedValue.COMPLEX_UNIT_SP, layout.caption)
        }

        views.setTextViewText(R.id.w_hero_num, content.big)
        views.setTextColor(R.id.w_hero_num, colors.accent)
        views.setTextViewTextSize(R.id.w_hero_num, TypedValue.COMPLEX_UNIT_SP, layout.hero)
        views.setTextViewText(R.id.w_hero_label, content.heroLabel)
        views.setTextColor(R.id.w_hero_label, colors.muted)
        views.setTextViewTextSize(R.id.w_hero_label, TypedValue.COMPLEX_UNIT_SP, layout.heroLabel)

        views.dividers(context, layout, colors)
        views.fillCells(if (layout.showCells) content.cells else emptyList(), colors, layout, context)
        return views
    }

    // -----------------------------------------------------------------------
    // Крупная узкая ячейка (2×2, 2×3)
    // -----------------------------------------------------------------------

    private fun full(
        context: Context,
        widgetId: Int,
        content: WidgetContent.Single,
        colors: WidgetColors,
        layout: WidgetLayout,
        clickToConfig: Boolean
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_full)
        views.setup(context, widgetId, colors, clickToConfig, padsFor(SizeBucket.FULL))
        views.setViewVisibility(R.id.w_content, View.VISIBLE)
        views.setViewVisibility(R.id.w_empty, View.GONE)

        views.setTextViewText(R.id.w_title, content.title)
        views.setTextColor(R.id.w_title, colors.text)
        views.setTextViewTextSize(R.id.w_title, TypedValue.COMPLEX_UNIT_SP, layout.title)

        views.setViewVisibility(R.id.w_caption, if (content.caption != null) View.VISIBLE else View.GONE)
        if (content.caption != null) {
            views.setTextViewText(R.id.w_caption, content.caption)
            views.setTextColor(R.id.w_caption, colors.muted)
            views.setTextViewTextSize(R.id.w_caption, TypedValue.COMPLEX_UNIT_SP, layout.caption)
        }
        views.setViewVisibility(R.id.w_subtitle, if (content.subtitle != null) View.VISIBLE else View.GONE)
        if (content.subtitle != null) {
            views.setTextViewText(R.id.w_subtitle, content.subtitle)
            views.setTextColor(R.id.w_subtitle, colors.muted)
            views.setTextViewTextSize(R.id.w_subtitle, TypedValue.COMPLEX_UNIT_SP, layout.hint)
        }

        views.setTextViewText(R.id.w_hero_num, content.big)
        views.setTextColor(R.id.w_hero_num, colors.accent)
        views.setTextViewTextSize(R.id.w_hero_num, TypedValue.COMPLEX_UNIT_SP, layout.hero)
        views.setTextViewText(R.id.w_hero_label, content.heroLabel)
        views.setTextColor(R.id.w_hero_label, colors.muted)
        views.setTextViewTextSize(R.id.w_hero_label, TypedValue.COMPLEX_UNIT_SP, layout.heroLabel)

        val cellsVisible = content.cells.isNotEmpty() && layout.showCells
        views.setViewVisibility(R.id.w_cells, if (cellsVisible) View.VISIBLE else View.GONE)
        views.fillCells(if (cellsVisible) content.cells else emptyList(), colors, layout, context)
        views.setBottom(content.milestone, content.notes, colors, layout, R.id.w_milestone, R.id.w_notes)
        return views
    }

    // -----------------------------------------------------------------------
    // Крупная широкая ячейка (4×2, 4×4)
    // -----------------------------------------------------------------------

    private fun fullWide(
        context: Context,
        widgetId: Int,
        content: WidgetContent.Single,
        colors: WidgetColors,
        layout: WidgetLayout,
        clickToConfig: Boolean
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_full_wide)
        views.setup(context, widgetId, colors, clickToConfig, padsFor(SizeBucket.FULL))
        views.setViewVisibility(R.id.w_content, View.VISIBLE)
        views.setViewVisibility(R.id.w_empty, View.GONE)

        views.setTextViewText(R.id.w_title, content.title)
        views.setTextColor(R.id.w_title, colors.text)
        views.setTextViewTextSize(R.id.w_title, TypedValue.COMPLEX_UNIT_SP, layout.title)

        // В широкой ячейке дата стоит рядом с названием; если её нет, но есть
        // полная дата со временем — показываем её там же.
        val headCaption = content.caption ?: content.subtitle
        views.setViewVisibility(R.id.w_caption, if (headCaption != null) View.VISIBLE else View.GONE)
        if (headCaption != null) {
            views.setTextViewText(R.id.w_caption, headCaption)
            views.setTextColor(R.id.w_caption, colors.muted)
            views.setTextViewTextSize(R.id.w_caption, TypedValue.COMPLEX_UNIT_SP, layout.caption)
        }

        views.setTextViewText(R.id.w_hero_num, content.big)
        views.setTextColor(R.id.w_hero_num, colors.accent)
        views.setTextViewTextSize(R.id.w_hero_num, TypedValue.COMPLEX_UNIT_SP, layout.hero)
        views.setTextViewText(R.id.w_hero_label, content.heroLabel)
        views.setTextColor(R.id.w_hero_label, colors.muted)
        views.setTextViewTextSize(R.id.w_hero_label, TypedValue.COMPLEX_UNIT_SP, layout.heroLabel)

        views.dividers(context, layout, colors)
        views.fillCells(if (layout.showCells) content.cells else emptyList(), colors, layout, context)

        // Высокая широкая ячейка (4×4): блоки расходятся по высоте, иначе
        // содержимое висит посреди пустого прямоугольника.
        val stretched = layout.gap >= 12f
        views.setViewVisibility(R.id.w_spacer, if (stretched) View.VISIBLE else View.GONE)

        views.setBottom(content.milestone, content.notes, colors, layout, R.id.w_milestone, R.id.w_notes)
        return views
    }

    // -----------------------------------------------------------------------
    // Список дат
    // -----------------------------------------------------------------------

    private fun listShort(
        context: Context,
        widgetId: Int,
        content: WidgetContent.Multiple,
        colors: WidgetColors,
        width: Int,
        height: Int,
        clickToConfig: Boolean
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_list_short)
        views.setup(context, widgetId, colors, clickToConfig, padsFor(content.bucket, list = true))
        views.setViewVisibility(R.id.w_content, View.VISIBLE)
        views.setViewVisibility(R.id.w_empty, View.GONE)

        val layout = listLayoutFor(content.bucket, width, height, content.rows.size)
        val density = context.resources.displayMetrics.density
        for (index in LIST_SHORT_ROWS.indices) {
            val row = content.rows.getOrNull(index)
            val visible = row != null && index < layout.count
            views.setViewVisibility(LIST_SHORT_ROWS[index], if (visible) View.VISIBLE else View.GONE)
            if (!visible) continue
            views.setTextViewText(LIST_SHORT_NUMBERS[index], row!!.number)
            views.setTextViewText(LIST_SHORT_TITLES[index], row.title)
            views.setTextColor(LIST_SHORT_NUMBERS[index], colors.accent)
            views.setTextColor(LIST_SHORT_TITLES[index], colors.text)
            views.setTextViewTextSize(LIST_SHORT_NUMBERS[index], TypedValue.COMPLEX_UNIT_SP, layout.number)
            views.setTextViewTextSize(LIST_SHORT_TITLES[index], TypedValue.COMPLEX_UNIT_SP, layout.title)
            views.setInt(
                LIST_SHORT_NUMBERS[index],
                "setMinimumWidth",
                (layout.number * 1.4f * density).toInt()
            )
        }
        return views
    }

    private fun listFull(
        context: Context,
        widgetId: Int,
        content: WidgetContent.Multiple,
        colors: WidgetColors,
        width: Int,
        height: Int,
        clickToConfig: Boolean
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_list_full)
        views.setup(context, widgetId, colors, clickToConfig, padsFor(content.bucket, list = true))
        views.setViewVisibility(R.id.w_content, View.VISIBLE)
        views.setViewVisibility(R.id.w_empty, View.GONE)

        val layout = listLayoutFor(content.bucket, width, height, content.rows.size)
        val density = context.resources.displayMetrics.density
        views.setTextViewText(R.id.w_list_title, context.getString(R.string.widget_list_header))
        views.setTextColor(R.id.w_list_title, colors.muted)
        views.setTextViewTextSize(R.id.w_list_title, TypedValue.COMPLEX_UNIT_SP, layout.header)

        for (index in LIST_FULL_ROWS.indices) {
            val row = content.rows.getOrNull(index)
            val visible = row != null && index < layout.count
            views.setViewVisibility(LIST_FULL_ROWS[index], if (visible) View.VISIBLE else View.GONE)
            if (!visible) continue
            views.setTextViewText(LIST_FULL_NUMBERS[index], row!!.number)
            views.setTextViewText(LIST_FULL_TITLES[index], row.title)
            views.setTextViewText(LIST_FULL_SUBS[index], row.sub)
            views.setTextColor(LIST_FULL_NUMBERS[index], colors.accent)
            views.setTextColor(LIST_FULL_TITLES[index], colors.text)
            views.setTextColor(LIST_FULL_SUBS[index], colors.muted)
            views.setTextViewTextSize(LIST_FULL_NUMBERS[index], TypedValue.COMPLEX_UNIT_SP, layout.number)
            views.setTextViewTextSize(LIST_FULL_TITLES[index], TypedValue.COMPLEX_UNIT_SP, layout.title)
            views.setTextViewTextSize(LIST_FULL_SUBS[index], TypedValue.COMPLEX_UNIT_SP, layout.sub)
            views.setInt(
                LIST_FULL_NUMBERS[index],
                "setMinimumWidth",
                (layout.number * 2.3f * density).toInt()
            )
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
        val layoutId = when (bucket) {
            SizeBucket.TINY -> R.layout.widget_tiny
            SizeBucket.SHORT -> R.layout.widget_short
            SizeBucket.FULL -> R.layout.widget_full
        }
        val views = RemoteViews(context.packageName, layoutId)
        // Пустой виджет настраивается по нажатию — это единственный способ
        // выбрать дату, если виджет поставили без экрана настройки.
        views.setup(context, widgetId, colors, clickToConfig = true, padsFor(bucket))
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
        pads: WidgetPads
    ) {
        setInt(R.id.w_root, "setBackgroundResource", widgetBackground(colors.palette, colors.dark))
        // View.setBackgroundDrawable() подменяет padding вьюхи отступами фона,
        // а у нашей подложки это <inset> в 4dp. Из-за этого paddingLeft и
        // соседи из XML молча терялись, и текст прилипал к краю карточки.
        // Возвращаем отступы после фона — действие применяется последним.
        val density = context.resources.displayMetrics.density
        setViewPadding(
            R.id.w_root,
            (pads.left * density).toInt(),
            (pads.top * density).toInt(),
            (pads.right * density).toInt(),
            (pads.bottom * density).toInt()
        )
        setOnClickPendingIntent(R.id.w_root, clickIntent(context, widgetId, clickToConfig))
    }

    /** Черта между итогом и разбивкой: высота считается от кеглей строки. */
    private fun RemoteViews.dividers(context: Context, layout: WidgetLayout, colors: WidgetColors) {
        setViewVisibility(R.id.w_div, if (layout.showDivider) View.VISIBLE else View.GONE)
        if (!layout.showDivider) return
        setInt(R.id.w_div, "setBackgroundColor", colors.line)
        setInt(
            R.id.w_div,
            "setMinimumHeight",
            (layout.divider * context.resources.displayMetrics.density).toInt()
        )
    }

    /**
     * Круглая дата и заметка внизу крупной ячейки.
     */
    private fun RemoteViews.setBottom(
        milestone: String?,
        notes: String?,
        colors: WidgetColors,
        layout: WidgetLayout,
        milestoneId: Int,
        notesId: Int
    ) {
        setViewVisibility(milestoneId, if (milestone != null) View.VISIBLE else View.GONE)
        if (milestone != null) {
            setTextViewText(milestoneId, milestone)
            setTextColor(milestoneId, colors.muted)
            setTextViewTextSize(milestoneId, TypedValue.COMPLEX_UNIT_SP, layout.hint)
        }
        setViewVisibility(notesId, if (notes != null) View.VISIBLE else View.GONE)
        if (notes != null) {
            setTextViewText(notesId, notes)
            setTextColor(notesId, colors.text)
            setTextViewTextSize(notesId, TypedValue.COMPLEX_UNIT_SP, layout.notes)
        }
    }

    /**
     * Колонки разбивки. Числа сидят по нижнему краю своей строки, а не по
     * верхнему: кегль у итога крупнее, и без выравнивания подписи «года /
     * мес. / дней» разъезжались по высоте.
     */
    private fun RemoteViews.fillCells(
        cells: List<WidgetCell>,
        colors: WidgetColors,
        layout: WidgetLayout,
        context: Context
    ) {
        val box = (layout.hero * context.resources.displayMetrics.scaledDensity * 1.18f).toInt()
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
            setTextViewTextSize(CELL_NUMBERS[index], TypedValue.COMPLEX_UNIT_SP, layout.number)
            setTextViewTextSize(CELL_LABELS[index], TypedValue.COMPLEX_UNIT_SP, layout.label)
            setInt(CELL_NUMBERS[index], "setMinimumHeight", box)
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
