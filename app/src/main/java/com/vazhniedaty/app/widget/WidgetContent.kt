package com.vazhniedaty.app.widget

import com.vazhniedaty.app.data.DATE_TIME_PATTERN
import com.vazhniedaty.app.data.Elapsed
import com.vazhniedaty.app.data.ImportantDate
import com.vazhniedaty.app.data.SHORT_DATE_PATTERN
import com.vazhniedaty.app.data.elapsedFor
import com.vazhniedaty.app.data.milestoneText
import com.vazhniedaty.app.data.plural
import com.vazhniedaty.app.data.totalDaysFor

internal data class WidgetCell(val number: String, val label: String)

internal data class WidgetRow(val number: String, val title: String, val sub: String)

/** Сколько колонок с цифрами занимает содержимое — нужно для кеглей. */
internal fun WidgetContent.cellsCount(): Int = when (this) {
    is WidgetContent.Single -> cells.size.coerceAtLeast(1)
    is WidgetContent.Multiple -> 1
    is WidgetContent.Empty -> 1
}

/** Самое длинное число: по нему подбирается кегль, чтобы «7198» не обрезалось. */
internal fun WidgetContent.maxNumeralLength(): Int = when (this) {
    is WidgetContent.Single -> (cells.map { it.number.length } + big.length).maxOrNull() ?: 1
    is WidgetContent.Multiple -> rows.map { it.number.length }.maxOrNull() ?: 1
    is WidgetContent.Empty -> 1
}

/** Длина названия: по ней подбирается кегль заголовка. */
internal fun WidgetContent.titleChars(): Int = when (this) {
    is WidgetContent.Single -> title.length
    is WidgetContent.Multiple -> 10
    is WidgetContent.Empty -> 10
}

/** Длина подписи с датой — она стоит справа от названия и отнимает ширину. */
internal fun WidgetContent.captionChars(): Int = when (this) {
    is WidgetContent.Single -> caption?.length ?: 0
    else -> 0
}

/** Сколько знаков в крупном числе: по нему считается ширина колонки итога. */
internal fun WidgetContent.heroDigits(): Int = when (this) {
    is WidgetContent.Single -> big.length.coerceAtLeast(1)
    else -> 1
}

/** Самая длинная подпись разбивки: «дней», «мес.», «года». */
internal fun WidgetContent.maxLabelChars(): Int = when (this) {
    is WidgetContent.Single -> cells.maxOfOrNull { it.label.length } ?: 4
    is WidgetContent.Multiple -> rows.maxOfOrNull { it.title.length } ?: 4
    is WidgetContent.Empty -> 4
}

/** Есть ли разбивка (годы, месяцы, дни). */
internal fun WidgetContent.hasCells(): Boolean = this is WidgetContent.Single && cells.isNotEmpty()

/**
 * Готовый «сценарий» отрисовки виджета: что именно выводить. Строится один
 * раз и используется и настоящим виджетом (RemoteViews), и превью в экране
 * настройки — поэтому превью не может разойтись с реальным виджетом.
 */
internal sealed interface WidgetContent {
    val bucket: SizeBucket

    data class Single(
        override val bucket: SizeBucket,
        val title: String,
        /**
         * Верхняя строка тесной ячейки (1×1) — название даты: «Не курю».
         * Пояснение «всего дней» в маленькой ячейке мешало понять, о чём речь.
         */
        val tinyTitle: String,
        /** Крупное число — всего дней (или сколько осталось у будущей даты). */
        val big: String,
        /** Подпись под крупным числом: «дней» или «дней осталось». */
        val heroLabel: String,
        /** «с 8 мар 2007» — мелкая подпись. */
        val caption: String?,
        /** «Начало: 8 мар 2007, 14:30» — только для крупных размеров. */
        val subtitle: String?,
        val cells: List<WidgetCell>,
        val milestone: String?,
        val notes: String?
    ) : WidgetContent

    data class Multiple(override val bucket: SizeBucket, val rows: List<WidgetRow>) : WidgetContent

    data class Empty(override val bucket: SizeBucket) : WidgetContent
}

internal object WidgetContentFactory {

    fun build(
        config: WidgetConfig,
        dates: List<ImportantDate>,
        widthDp: Int,
        heightDp: Int
    ): WidgetContent {
        val bucket = bucketFor(widthDp, heightDp)
        val selected = config.dateIds.mapNotNull { id -> dates.firstOrNull { it.id == id } }
        if (selected.isEmpty()) return WidgetContent.Empty(bucket)

        // В ячейке 1×1 список не читается — показываем первую дату крупно.
        if (config.mode == WidgetMode.LIST && bucket != SizeBucket.TINY) {
            // Сколько записей влезет — решает раскладка по фактической высоте
            // (listLayoutFor), здесь отдаём все выбранные, но не больше пяти.
            return WidgetContent.Multiple(bucket, selected.take(5).map(::row))
        }
        return single(selected.first(), bucket, config, widthDp, heightDp)
    }

    private fun single(
        item: ImportantDate,
        bucket: SizeBucket,
        config: WidgetConfig,
        widthDp: Int,
        heightDp: Int
    ): WidgetContent.Single {
        val totalDays = totalDaysFor(item.startedAt)
        val future = totalDays < 0
        val absDays = kotlin.math.abs(totalDays)

        // Что помещается — решается здесь, чтобы превью в настройках и сам
        // виджет принимали одинаковые решения по одним и тем же размерам.
        val captionRoom = when (bucket) {
            SizeBucket.TINY -> heightDp >= 96
            // В полосе дата помещается справа от названия только начиная с 3×1;
            // у будущей даты она нужна и в 2×1 — иначе справа пустое поле.
            SizeBucket.SHORT -> widthDp >= 300 || future
            SizeBucket.FULL -> widthDp >= 150
        }
        val caption = when {
            !config.showStart || !captionRoom -> null
            future -> "до ${item.startedAt.format(SHORT_DATE_PATTERN)}"
            else -> "с ${item.startedAt.format(SHORT_DATE_PATTERN)}"
        }
        val subtitle = when {
            // Если короткая подпись с датой уже есть, полная дата со временем —
            // дубль. Второй строкой она съедала высоту, и подписи обрезались.
            !config.showStart || heightDp < 150 || caption != null -> null
            future -> "Начнётся ${item.startedAt.format(DATE_TIME_PATTERN)}"
            else -> "Начало: ${item.startedAt.format(DATE_TIME_PATTERN)}"
        }

        // Для будущей даты разбивки нет — только крупное число и подпись.
        val cells = if (future) emptyList() else cellsFor(elapsedFor(item.startedAt))
        // Круглая дата: в высокой ячейке она идёт под разбивкой, а в широкой
        // полосе помещается сбоку — поэтому высоты хватает меньшей.
        val milestoneRoom = heightDp >= 170 || (widthDp >= 300 && heightDp >= 140)
        val milestone = if (config.showMilestone && milestoneRoom) milestoneText(item, totalDays) else null
        val notes = if (config.showNotes && heightDp >= 200) {
            item.notes.trim().ifBlank { null }
        } else {
            null
        }

        return WidgetContent.Single(
            bucket = bucket,
            title = item.title,
            // Если название пустое, показываем хотя бы пояснение к числу.
            tinyTitle = item.title.trim().ifEmpty {
                if (future) "осталось дней" else "всего дней"
            },
            big = absDays.toString(),
            heroLabel = if (future) "дней осталось" else "дней",
            caption = caption,
            subtitle = subtitle,
            cells = cells,
            milestone = milestone,
            notes = notes
        )
    }

    private fun row(item: ImportantDate): WidgetRow {
        val totalDays = totalDaysFor(item.startedAt)
        val future = totalDays < 0
        val absDays = kotlin.math.abs(totalDays)
        return WidgetRow(
            number = absDays.toString(),
            title = item.title,
            sub = if (future) {
                "до ${item.startedAt.format(SHORT_DATE_PATTERN)}"
            } else {
                "с ${item.startedAt.format(SHORT_DATE_PATTERN)}"
            }
        )
    }

    /**
     * Разбивка — только годы, месяцы и дни: часы и минуты в тесной ячейке
     * не помещались и читались как шум.
     */
    private fun cellsFor(elapsed: Elapsed): List<WidgetCell> {
        val cells = mutableListOf<WidgetCell>()
        if (elapsed.years > 0) {
            cells += WidgetCell(elapsed.years.toString(), plural(elapsed.years, "год", "года", "лет"))
        }
        if (elapsed.months > 0 || elapsed.years > 0) {
            cells += WidgetCell(elapsed.months.toString(), "мес.")
        }
        cells += WidgetCell(elapsed.days.toString(), plural(elapsed.days, "день", "дня", "дней"))
        return cells
    }
}
