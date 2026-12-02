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

/** Длина верхней строки тесной ячейки: по ней подбирается кегль названия. */
internal fun WidgetContent.tinyTitleChars(): Int = when (this) {
    is WidgetContent.Single -> tinyTitle.length
    else -> 10
}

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
         * Верхняя строка тесной ячейки (1×1 и 2×1) — название даты: «Не курю».
         * Раньше здесь стояло «всего дней», но в маленькой ячейке полезнее
         * видеть, о какой дате речь, чем единицу измерения.
         */
        val tinyTitle: String,
        /** Крупное число для ячейки 1×1 — всего дней. */
        val big: String,
        val bigLabel: String,
        /** «с 8 мар 2007» — мелкая подпись. */
        val caption: String?,
        /** «Начало: 8 мар 2007, 14:30» — только для крупных размеров. */
        val subtitle: String?,
        val cells: List<WidgetCell>,
        val total: String,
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
            // Количество строк зависит от фактической высоты. Иначе пять строк
            // пытались уместиться даже в низкий 2×2 и обрезались снизу.
            val limit = when (bucket) {
                SizeBucket.TINY -> 1
                SizeBucket.SHORT -> when {
                    heightDp < 65 -> 1
                    heightDp < 82 -> 2
                    else -> 3
                }
                SizeBucket.FULL -> when {
                    heightDp < 135 -> 2
                    heightDp < 180 -> 3
                    else -> 5
                }
            }
            return WidgetContent.Multiple(bucket, selected.take(limit).map(::row))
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
        val dayLabel = plural(absDays, "день", "дня", "дней")

        // Что помещается — решается здесь, чтобы превью в настройках и сам
        // виджет принимали одинаковые решения по одним и тем же размерам.
        val captionRoom = when (bucket) {
            SizeBucket.TINY -> heightDp >= 96
            SizeBucket.SHORT -> false
            SizeBucket.FULL -> widthDp >= 150
        }
        val caption = when {
            !config.showStart || !captionRoom -> null
            future -> "до ${item.startedAt.format(SHORT_DATE_PATTERN)}"
            else -> "с ${item.startedAt.format(SHORT_DATE_PATTERN)}"
        }
        val subtitle = when {
            // Если короткая подпись с датой уже есть, полная дата со временем —
            // дубль. Второй строкой она съедала высоту, и «всего N дней»
            // обрезалось снизу (ловилось на 4×2 с длинным названием).
            !config.showStart || heightDp < 150 || caption != null -> null
            future -> "Начнётся ${item.startedAt.format(DATE_TIME_PATTERN)}"
            else -> "Начало: ${item.startedAt.format(DATE_TIME_PATTERN)}"
        }

        val cells: List<WidgetCell>
        val totalText: String
        if (future) {
            // Для будущей даты разбивки нет — крупное «через N дней» и подпись.
            cells = emptyList()
            totalText = "осталось $absDays $dayLabel"
        } else {
            cells = cellsFor(elapsedFor(item.startedAt), cellsLimit(widthDp, bucket))
            totalText = "всего $totalDays $dayLabel"
        }

        val milestone = if (config.showMilestone && heightDp >= 170) milestoneText(item, totalDays) else null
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
            big = if (future) absDays.toString() else totalDays.toString(),
            bigLabel = dayLabel,
            caption = caption,
            subtitle = subtitle,
            cells = cells,
            total = totalText,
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

    private fun cellsLimit(widthDp: Int, bucket: SizeBucket): Int = when {
        bucket == SizeBucket.TINY -> 0
        widthDp < 110 -> 3
        widthDp < 200 -> 4
        else -> 5
    }

    private fun cellsFor(elapsed: Elapsed, limit: Int): List<WidgetCell> {
        if (limit <= 0) return emptyList()
        val cells = mutableListOf<WidgetCell>()
        if (elapsed.years > 0) {
            cells += WidgetCell(elapsed.years.toString(), plural(elapsed.years, "год", "года", "лет"))
        }
        if (cells.size < limit && (elapsed.months > 0 || elapsed.years > 0)) {
            cells += WidgetCell(elapsed.months.toString(), "мес.")
        }
        if (cells.size < limit) {
            cells += WidgetCell(elapsed.days.toString(), plural(elapsed.days, "день", "дня", "дней"))
        }
        if (cells.size < limit) {
            cells += WidgetCell(elapsed.hours.toString(), plural(elapsed.hours, "час", "часа", "часов"))
        }
        return cells.take(limit)
    }
}
