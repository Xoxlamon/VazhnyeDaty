package com.vazhniedaty.app.widget

import com.vazhniedaty.app.R

/**
 * Цвет виджета: подложка и цвет цифр. Пара «светлая/тёмная» задана явно, потому
 * что RemoteViews не умеет брать цвета из темы: он красит всё программно.
 */
internal enum class WidgetPalette(
    val title: String,
    val accentLight: Int,
    val accentDark: Int,
    val surfaceLight: Int,
    val surfaceDark: Int
) {
    DEFAULT("Основная", 0xFF4F6A62.toInt(), 0xFF9BB8AE.toInt(), 0xFFFBFAF6.toInt(), 0xFF222829.toInt()),
    GREEN("Зелёная", 0xFF2E7D5B.toInt(), 0xFF7FD3A8.toInt(), 0xFFE3F1E7.toInt(), 0xFF1E3A2A.toInt()),
    BLUE("Синяя", 0xFF2A5EA8.toInt(), 0xFF8CB8F0.toInt(), 0xFFE0ECFA.toInt(), 0xFF1C3350.toInt()),
    VIOLET("Фиолетовая", 0xFF6A4FB5.toInt(), 0xFFB9A6F2.toInt(), 0xFFEAE3F7.toInt(), 0xFF2F2350.toInt()),
    SUNSET("Тёплая", 0xFFC2571E.toInt(), 0xFFF0A972.toInt(), 0xFFFBE9DB.toInt(), 0xFF432A16.toInt()),
    ROSE("Розовая", 0xFFB03B5E.toInt(), 0xFFF0A0B8.toInt(), 0xFFF9E4EA.toInt(), 0xFF3F1F2C.toInt()),
    GRAPHITE("Графит", 0xFF37414A.toInt(), 0xFFC3CBD4.toInt(), 0xFFE9ECEF.toInt(), 0xFF23282E.toInt());

    fun accent(dark: Boolean) = if (dark) accentDark else accentLight

    fun surface(dark: Boolean) = if (dark) surfaceDark else surfaceLight
}

/**
 * Палитра виджета. Цвета те же, что в приложении, но заданы явными int:
 * RemoteViews красит элементы только программно, ресурсных тем у него нет.
 */
internal data class WidgetColors(
    val dark: Boolean,
    val surface: Int,
    val text: Int,
    val muted: Int,
    val accent: Int,
    val line: Int,
    val palette: WidgetPalette = WidgetPalette.DEFAULT
) {
    companion object {
        /**
         * AUTO означает «как в приложении»: у «Важных дат» своя тёмная тема,
         * и виджет должен выглядеть так же, а не спорить с системной.
         */
        fun resolve(
            theme: WidgetTheme,
            appDarkTheme: Boolean,
            palette: WidgetPalette = WidgetPalette.DEFAULT
        ): WidgetColors = of(
            dark = when (theme) {
                WidgetTheme.LIGHT -> false
                WidgetTheme.DARK -> true
                WidgetTheme.AUTO -> appDarkTheme
            },
            palette = palette
        )

        fun of(dark: Boolean, palette: WidgetPalette = WidgetPalette.DEFAULT): WidgetColors =
            if (dark) {
                WidgetColors(
                    dark = true,
                    surface = palette.surfaceDark,
                    text = 0xFFEEF1EF.toInt(),
                    muted = 0xFFA7B1AF.toInt(),
                    accent = palette.accentDark,
                    line = 0xFF343D3D.toInt(),
                    palette = palette
                )
            } else {
                WidgetColors(
                    dark = false,
                    surface = palette.surfaceLight,
                    text = 0xFF20242A.toInt(),
                    muted = 0xFF707984.toInt(),
                    accent = palette.accentLight,
                    line = 0xFFE5E8EB.toInt(),
                    palette = palette
                )
            }
    }
}

/** Насколько крупно рисовать: маленькая ячейка, полоса в один ряд или блок. */
internal enum class SizeBucket { TINY, SHORT, FULL }

/**
 * Размеры в dp, которые лаунчер сообщает виджету, — это не размеры ячейки,
 * а «минимальный комфортный» размер: примерно 70·n − 30. Отсюда пороги.
 */
internal fun bucketFor(widthDp: Int, heightDp: Int): SizeBucket = when {
    // Лаунчеры иногда сообщают для 1×1 ширину чуть больше 85dp, но
    // высота всё равно остаётся маленькой. Такой виджет не должен получать
    // двухрядную раскладку SHORT.
    widthDp < 85 || heightDp < 65 -> SizeBucket.TINY
    heightDp < 85 -> SizeBucket.SHORT
    // На ColorOS стартовый виджет часто получает ровно 110dp по высоте.
    // Подробная раскладка FULL в такой области режется лаунчером, поэтому
    // оставляем её только для действительно высокой ячейки.
    heightDp < 130 -> SizeBucket.SHORT
    else -> SizeBucket.FULL
}

/**
 * Кегли виджета считаются из фактической ширины и высоты ячейки, поэтому одна
 * и та же вёрстка выглядит нормально и в 1×1, и в 2×1, и в 4×2, и в 2×4.
 */
internal data class WidgetFonts(
    val title: Float,
    val number: Float,
    val label: Float,
    val big: Float,
    val total: Float,
    val hint: Float,
    val notes: Float,
    /**
     * Сколько строк отдано названию в тесной ячейке 1×1. Длинное название
     * («Kia Sportage») переносится на вторую строку, короткое («Не курю») —
     * нет; от этого зависит, сколько места останется крупному числу.
     */
    val titleLines: Int = 1
)

/** Кегль названия даты в тесной ячейке 1×1 — верхняя граница. */
private const val TITLE_SP = 9.5f

/** Во сколько раз высота строки больше кегля: по этому считаем, влезет ли текст. */
private const val LINE = 1.38f

/** Ниже этого кегля название уже не прочитать: лучше обрезать многоточием. */
private const val TITLE_FLOOR = 7.5f

/**
 * Уменьшенные вертикальные отступы полосы 2×1. Включаются, когда название
 * заняло две строки: они и дают место надписи, не отнимая его у цифр.
 */
private const val TIGHT_PAD = 4f

internal fun fontsFor(
    bucket: SizeBucket,
    widthDp: Int,
    heightDp: Int,
    cellsCount: Int = 3,
    maxDigits: Int = 4,
    titleChars: Int = 10
): WidgetFonts {
    val width = widthDp.coerceIn(35, 400).toFloat()
    val height = heightDp.coerceIn(30, 600).toFloat()
    val digits = maxDigits.coerceIn(1, 7)
    return when (bucket) {
        SizeBucket.TINY -> {
            // Крупное число должно влезть по ширине ячейки, а не по шаблону:
            // «7198» и «7» — разные кегли при одинаковой ширине.
            val available = (width - 22f).coerceAtLeast(18f)
            val fitWidth = available / (digits * 0.6f)
            // Верхняя строка — название даты. Длинное название переносим на
            // вторую строку: в 1×1 важнее прочитать имя целиком, чем сэкономить
            // строку. «Kia Sportage» ставится в две строки, «Не курю» — в одну.
            val chars = titleChars.coerceIn(3, 24)
            // Сколько знаков влезает в одну строку при кегле 9.5sp.
            val oneLineChars = ((width - 14f) / (TITLE_SP * 0.62f)).coerceAtLeast(4f)
            val titleLines = if (chars > oneLineChars) 2 else 1
            val perLineChars = kotlin.math.ceil(chars / titleLines.toFloat()).toInt().coerceAtLeast(3)
            val prefixFit = ((width - 14f) / (perLineChars * 0.62f)).coerceIn(8.5f, 11f)
            // Крупное число одинаковое независимо от названия: его кегль
            // считается так же, как при одной строке надписи.
            val fitHeight = ((height - 26f) / LINE).coerceAtLeast(11f)
            val base = (width * 0.46f).coerceIn(17f, 40f)
            val big = minOf(base, fitWidth, fitHeight).coerceAtLeast(10f)
            // Меньше места — мельче надпись, а не цифры.
            val titleSize = if (titleLines == 1) {
                minOf(TITLE_SP, prefixFit)
            } else {
                ((height - 12f - LINE * big) / (LINE * titleLines)).coerceIn(7.5f, TITLE_SP)
            }
            WidgetFonts(
                title = titleSize,
                number = 12f,
                label = 8.5f,
                big = big,
                total = 9f,
                hint = 8.5f,
                notes = 8.5f,
                titleLines = titleLines
            )
        }

        SizeBucket.SHORT -> {
            // Кегль растёт только если растут оба размера: у 4×1 высота та же,
            // что у 2×1, и одна ширина не должна раздувать текст.
            val scale = minOf(width / 130f, height / 62f).coerceIn(0.8f, 1.45f)
            val cellWidth = (width - 30f).coerceAtLeast(40f) / cellsCount.coerceAtLeast(1)
            val fitWidth = cellWidth / (digits * 0.62f)
            val label = 8.2f * scale
            // Цифры у всех виджетов одного размера одинаковые: их кегль не
            // зависит от того, в одну строку встало название или в две.
            val fitHeight = ((height - 44f) / 1.2f).coerceAtLeast(9f)
            val number = minOf(15.5f * scale, fitWidth, fitHeight).coerceAtLeast(8.5f)
            // Слева название, справа «всего N дней» — на название остаётся
            // примерно 55% внутренней ширины.
            val titleRoom = (width - 28f).coerceAtLeast(40f) * 0.55f
            val oneLineChars = (titleRoom / (12.5f * scale * 0.52f)).coerceAtLeast(4f)
            // «Владею Kia Sportage» в 2×1 в одну строку не влезает: переносим
            // название на две строки, иначе от него остаётся «владе…».
            val lines = if (titleChars.coerceIn(3, 30) > oneLineChars) 2 else 1
            val titleMax = 12.5f * scale
            // В две строки надпись делается мельче, а цифры остаются прежними.
            // Запас по высоте берём из уменьшенных отступов (TIGHT_PAD).
            val title = if (lines == 1) {
                titleMax
            } else {
                ((height - 2f * TIGHT_PAD - 3f - LINE * (number + label)) / (LINE * lines))
                    .coerceIn(TITLE_FLOOR, titleMax)
            }
            WidgetFonts(
                title = title,
                number = number,
                label = label,
                big = 26f,
                total = 10.5f * scale,
                hint = 9f * scale,
                notes = 9f * scale,
                titleLines = lines
            )
        }

        SizeBucket.FULL -> {
            // На 4×2 высота та же, что у 2×2, поэтому шрифты не увеличиваем:
            // иначе «всего N дней» уезжало за нижний край ячейки.
            val scale = minOf(width / 130f, height / 147f).coerceIn(0.85f, 1.7f)
            val cellWidth = (width - 34f).coerceAtLeast(40f) / cellsCount.coerceAtLeast(1)
            val fitWidth = cellWidth / (digits * 0.62f)
            val fitHeight = ((height - 96f) / 1.2f).coerceAtLeast(11f)
            WidgetFonts(
                title = 14.5f * scale,
                number = minOf(20f * scale, fitWidth, fitHeight).coerceAtLeast(9f),
                label = 9f * scale,
                big = 30f,
                total = 11.5f * scale,
                hint = 9.5f * scale,
                notes = 10.5f * scale
            )
        }
    }
}

/** Плашка виджета, подложка: у RemoteViews фон меняется только ресурсом. */
internal fun widgetBackground(palette: WidgetPalette, dark: Boolean): Int = when (palette) {
    WidgetPalette.DEFAULT -> if (dark) R.drawable.widget_bg_dark else R.drawable.widget_bg_light
    WidgetPalette.GREEN -> if (dark) R.drawable.widget_bg_green_dark else R.drawable.widget_bg_green_light
    WidgetPalette.BLUE -> if (dark) R.drawable.widget_bg_blue_dark else R.drawable.widget_bg_blue_light
    WidgetPalette.VIOLET -> if (dark) R.drawable.widget_bg_violet_dark else R.drawable.widget_bg_violet_light
    WidgetPalette.SUNSET -> if (dark) R.drawable.widget_bg_sunset_dark else R.drawable.widget_bg_sunset_light
    WidgetPalette.ROSE -> if (dark) R.drawable.widget_bg_rose_dark else R.drawable.widget_bg_rose_light
    WidgetPalette.GRAPHITE -> if (dark) R.drawable.widget_bg_graphite_dark else R.drawable.widget_bg_graphite_light
}
