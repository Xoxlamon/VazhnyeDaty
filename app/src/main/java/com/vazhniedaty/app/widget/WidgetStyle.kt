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
 * Подложка виджета — drawable с inset 4dp: внутри карточки полезной площади
 * на 8dp меньше, чем сообщает лаунчер. Раньше в бюджет высоты это не входило,
 * и последняя строка упиралась в край карточки.
 */
internal const val INSET_DP = 4f

/** Отступы внутри карточки в dp: left, top, right, bottom. */
internal data class WidgetPads(val left: Float, val top: Float, val right: Float, val bottom: Float)

internal fun padsFor(bucket: SizeBucket, list: Boolean = false): WidgetPads = when {
    list && bucket == SizeBucket.FULL -> WidgetPads(16f, 12f, 16f, 12f)
    list -> WidgetPads(14f, 8f, 14f, 8f)
    bucket == SizeBucket.TINY -> WidgetPads(10f, 6f, 10f, 6f)
    bucket == SizeBucket.SHORT -> WidgetPads(14f, 6f, 14f, 6f)
    else -> WidgetPads(12f, 8f, 12f, 8f)
}

internal fun innerWidth(widthDp: Int, pads: WidgetPads): Float =
    (widthDp - 2 * INSET_DP - pads.left - pads.right).coerceAtLeast(8f)

internal fun innerHeight(heightDp: Int, pads: WidgetPads): Float =
    (heightDp - 2 * INSET_DP - pads.top - pads.bottom).coerceAtLeast(8f)

/**
 * Кегли и зазоры одного виджета. Считаются из фактического размера ячейки —
 * поэтому один и тот же макет нормально выглядит и в 2×1, и в 4×4.
 */
internal data class WidgetLayout(
    val bucket: SizeBucket,
    /** Широкая крупная ячейка (4×2, 4×4): итог и разбивка в одну строку. */
    val wide: Boolean,
    val title: Float,
    val titleLines: Int,
    val hero: Float,
    val heroLabel: Float,
    val number: Float,
    val label: Float,
    val caption: Float,
    val hint: Float,
    val notes: Float,
    /** Зазор между блоками, dp. */
    val gap: Float,
    /** Высота черты между итогом и разбивкой, dp. */
    val divider: Float,
    val showDivider: Boolean,
    /** Помещается ли разбивка (годы, месяцы, дни) — в очень узкой ячейке её нет. */
    val showCells: Boolean,
    /** Подпись «дней» под числом в 1×1. */
    val showLabel: Boolean,
    /** Дата стоит справа от названия, а не отдельной строкой. */
    val capInline: Boolean
)

/** Кегли списка дат. */
internal data class WidgetListLayout(
    val count: Int,
    val header: Float,
    val number: Float,
    val title: Float,
    val sub: Float,
    /** Зазор между записями, dp. */
    val gap: Float
)

/** Средняя ширина знака полужирным шрифтом с кириллицей. */
private const val CHAR_W = 0.64f

/** Кегль названия подбирается так, чтобы текст влез целиком. */
private fun fitSp(text: String, availDp: Float, maxSp: Float, minSp: Float, factor: Float = CHAR_W): Float {
    val chars = text.length.coerceAtLeast(1)
    return (availDp / (chars * factor)).coerceIn(minSp, maxSp)
}

private fun digitsW(maxDigits: Int): Int = maxDigits.coerceIn(1, 7)

/** Базовые кегли разбивки: по ним считаются остальные размеры. */
private data class Base(val title: Float, val number: Float, val label: Float, val hint: Float, val notes: Float)

private fun fullBase(width: Int, height: Int, cellsCount: Int, maxDigits: Int): Base {
    val scale = minOf(width / 130f, height / 147f).coerceIn(0.85f, 1.7f)
    val cellWidth = (width - 34f).coerceAtLeast(40f) / cellsCount.coerceAtLeast(1)
    val fitWidth = cellWidth / (digitsW(maxDigits) * 0.62f)
    val fitHeight = ((height - 96f) / 1.2f).coerceAtLeast(11f)
    return Base(
        title = 14.5f * scale,
        number = minOf(20f * scale, fitWidth, fitHeight).coerceAtLeast(9f),
        label = 9f * scale,
        hint = 9.5f * scale,
        notes = 10.5f * scale
    )
}

internal fun layoutFor(
    bucket: SizeBucket,
    widthDp: Int,
    heightDp: Int,
    titleChars: Int,
    maxDigits: Int,
    cellsCount: Int,
    hasCaption: Boolean,
    hasSubtitle: Boolean,
    hasMilestone: Boolean,
    hasNotes: Boolean,
    captionChars: Int = 0,
    heroDigits: Int = 1,
    maxLabelChars: Int = 4,
    future: Boolean = false
): WidgetLayout {
    val width = widthDp.coerceIn(35, 400).toFloat()
    val height = heightDp.coerceIn(30, 600).toFloat()
    return when (bucket) {
        SizeBucket.TINY -> tinyLayout(width, height, titleChars, maxDigits, hasCaption)
        SizeBucket.SHORT -> shortLayout(
            width, height, titleChars, maxDigits, cellsCount,
            hasCaption, captionChars, heroDigits, maxLabelChars
        )
        SizeBucket.FULL -> fullLayout(
            width, height, titleChars, maxDigits, cellsCount,
            hasCaption, hasSubtitle, hasMilestone, hasNotes, captionChars
        )
    }
}

/**
 * 1×1: название в две строки, крупное число, «дней» и (в высокой ячейке) дата.
 * Вся колонка должна влезть в ячейку, поэтому кегли ужимаются одним множителем.
 */
private fun tinyLayout(
    width: Float,
    height: Float,
    titleChars: Int,
    maxDigits: Int,
    hasCaption: Boolean
): WidgetLayout {
    val pads = padsFor(SizeBucket.TINY)
    val inner = innerWidth(width.toInt(), pads)
    val availH = innerHeight(height.toInt(), pads)
    val showLabel = height >= 58f
    // 0.55 — средняя ширина знака при полужирном начертании: 0.62 для него
    // слишком пессимистично, и число из-за этого неоправданно мельчало.
    val titleRoom = (inner - 4f).coerceAtLeast(8f)
    var titleSp = (2f * titleRoom / (titleChars.coerceIn(3, 24) * 0.55f)).coerceIn(7.2f, 9.5f)
    val charsPerLine = (titleRoom / (titleSp * 0.55f)).coerceAtLeast(3f)
    val titleLines = kotlin.math.ceil(titleChars.coerceIn(3, 24) / charsPerLine).toInt().coerceIn(1, 2)
    val available = (width - 26f).coerceAtLeast(16f)
    val fitWidth = available / (digitsW(maxDigits) * 0.62f)
    val fitHeight = ((height - 26f) / 1.38f).coerceAtLeast(11f)
    val base = (width * 0.46f).coerceIn(17f, 40f)
    var bigSp = minOf(base, fitWidth, fitHeight).coerceAtLeast(10f)
    var labelSp = 8.5f
    val need = titleSp * 1.16f * titleLines + bigSp * 1.06f +
        (if (showLabel) labelSp * 1.15f else 0f) +
        (if (hasCaption) labelSp * 1.15f + 2f else 0f)
    val k = minOf(1f, availH / need)
    titleSp *= k
    bigSp *= k
    labelSp *= k
    return WidgetLayout(
        bucket = SizeBucket.TINY,
        wide = false,
        title = titleSp,
        titleLines = titleLines,
        hero = bigSp,
        heroLabel = labelSp,
        number = 12f,
        label = 8.5f,
        caption = labelSp,
        hint = labelSp,
        notes = 8.5f,
        gap = 2f,
        divider = 0f,
        showDivider = false,
        showCells = false,
        showLabel = showLabel,
        capInline = false
    )
}

/**
 * Полоса в один ряд (2×1, 3×1, 4×1): название с датой справа, ниже итог
 * акцентным цветом, черта и разбивка в две линии.
 */
private fun shortLayout(
    width: Float,
    height: Float,
    titleChars: Int,
    maxDigits: Int,
    cellsCount: Int,
    hasCaption: Boolean,
    captionChars: Int,
    heroDigits: Int,
    maxLabelChars: Int
): WidgetLayout {
    val pads = padsFor(SizeBucket.SHORT)
    val inner = innerWidth(width.toInt(), pads)
    val availH = innerHeight(height.toInt(), pads)
    val scale = minOf(width / 130f, height / 62f).coerceIn(0.8f, 1.45f)
    val cellWidth = (width - 30f).coerceAtLeast(40f) / cellsCount.coerceAtLeast(1)
    val fitWidth = cellWidth / (digitsW(maxDigits) * 0.62f)
    val fitHeight = ((height - 44f) / 1.2f).coerceAtLeast(9f)
    var numberSp = minOf(15.5f * scale, fitWidth, fitHeight).coerceAtLeast(8.5f)
    var labelSp = 8.2f * scale
    var heroSp = numberSp * 1.28f
    val capSp = minOf(9f * scale, 9.5f)
    // Черта занимает 15dp, и в тесной полосе (ColorOS отдаёт 2×1 всего
    // 121dp) она отнимала место у разбивки: подписи упирались в многоточие.
    // Поэтому в узкой ячейке черты нет, а ширина уходит цифрам.
    val spread = width >= 300f
    var showDivider = cellsCount > 0 && !spread
    // Сколько ширины остаётся каждой колонке разбивки: из неё вычитаются
    // крупное число и черта. По этой ширине подбирается кегль подписи.
    fun cellsRoom(withDivider: Boolean): Float {
        val heroRoom = heroDigits.coerceIn(1, 6) * heroSp * 0.62f
        val dividerRoom = if (withDivider) 15f else 0f
        return ((inner - heroRoom - dividerRoom) / cellsCount.coerceAtLeast(1)).coerceAtLeast(10f)
    }
    // В узкой полосе (ColorOS отдаёт 2×1 всего 121dp) на разбивку не остаётся
    // ширины: «810» и черта съедают всю строку, а цифры наезжают друг на друга.
    // Тогда оставляем название, итог и подпись — без разбивки.
    if (cellsRoom(true) < 16f) showDivider = false
    val showCells = cellsCount > 0 && cellsRoom(true) >= 16f
    if (!showCells) showDivider = false
    val perCell = cellsRoom(showDivider)
    // Подпись должна влезть в колонку целиком: «дней» в 4 знака.
    val labelNeed = maxLabelChars.coerceIn(2, 8) * labelSp * 0.5f
    if (labelNeed > perCell) {
        labelSp = (perCell / (maxLabelChars.coerceIn(2, 8) * 0.5f)).coerceIn(6.6f, labelSp)
    }
    // Справа от названия стоит дата — на название остаётся меньше ширины.
    val titleRoom = if (hasCaption) {
        inner - captionChars * capSp * 0.56f - 12f
    } else {
        inner - 4f
    }
    var titleSp = fitSp("x".repeat(titleChars.coerceIn(3, 40)), titleRoom,
        minOf(12.5f * scale, 13f), 9f)
    val gap = 3f
    // Блок из трёх строк должен влезть целиком, иначе подписи упираются
    // в нижний край карточки.
    val needH = titleSp * 1.18f + gap + heroSp * 1.12f + labelSp * 1.25f
    if (needH > availH) {
        val k = availH / needH
        titleSp = maxOf(8f, titleSp * k)
        heroSp *= k
        numberSp *= k
        labelSp *= k
    }
    return WidgetLayout(
        bucket = SizeBucket.SHORT,
        wide = false,
        title = titleSp,
        titleLines = 1,
        hero = heroSp,
        heroLabel = labelSp,
        number = numberSp,
        label = labelSp,
        caption = capSp,
        hint = 9f * scale,
        notes = 9f * scale,
        gap = gap,
        divider = numberSp * 0.95f + labelSp * 1.1f,
        // В широкой полосе промежутков и так хватает: черта висела бы
        // посреди карточки.
        showDivider = showDivider,
        showCells = showCells,
        showLabel = true,
        capInline = hasCaption
    )
}

/** Крупная ячейка: узкая — всё столбиком, широкая — итог и разбивка в строку. */
private fun fullLayout(
    width: Float,
    height: Float,
    titleChars: Int,
    maxDigits: Int,
    cellsCount: Int,
    hasCaption: Boolean,
    hasSubtitle: Boolean,
    hasMilestone: Boolean,
    hasNotes: Boolean,
    captionChars: Int
): WidgetLayout {
    val base = fullBase(width.toInt(), height.toInt(), cellsCount, maxDigits)
    val wide = width >= 300f && height >= 120f
    return if (wide) {
        fullWideLayout(
            width, height, titleChars, base, cellsCount,
            hasMilestone, hasNotes, hasCaption, hasSubtitle, captionChars
        )
    } else {
        fullStackedLayout(
            width, height, titleChars, base, cellsCount,
            hasCaption, hasSubtitle, hasMilestone, hasNotes
        )
    }
}

private fun fullStackedLayout(
    width: Float,
    height: Float,
    titleChars: Int,
    base: Base,
    cellsCount: Int,
    hasCaption: Boolean,
    hasSubtitle: Boolean,
    hasMilestone: Boolean,
    hasNotes: Boolean
): WidgetLayout {
    val pads = padsFor(SizeBucket.FULL)
    val inner = innerWidth(width.toInt(), pads)
    val availH = innerHeight(height.toInt(), pads)
    val gap = if (height >= 220f) 8f else 6f
    val titleSp = fitSp("x".repeat(titleChars.coerceIn(3, 40)), inner, minOf(base.title, 16f), 10f)
    val heroSp = minOf(base.number * 1.25f, 34f)
    var needH = titleSp * 1.16f + 2f
    if (hasCaption) needH += base.hint * 1.2f
    if (hasSubtitle) needH += base.hint * 1.2f
    needH += gap + heroSp * 1.06f
    if (cellsCount > 0) needH += gap + base.number * 1.06f + base.label * 1.2f
    if (hasMilestone) needH += gap + base.hint * 1.2f * 2
    if (hasNotes) needH += 4f + base.notes * 1.2f * 2
    // Запас 4%: реальные строки чуть выше расчётных.
    needH *= 1.04f
    var k = 1f
    if (needH > availH) k = maxOf(0.72f, availH / needH)
    return WidgetLayout(
        bucket = SizeBucket.FULL,
        wide = false,
        title = titleSp * k,
        titleLines = 1,
        hero = heroSp * k,
        heroLabel = base.label * k,
        number = base.number * k,
        label = base.label * k,
        caption = base.hint * k,
        hint = base.hint * k,
        notes = base.notes,
        gap = gap,
        divider = 0f,
        showDivider = false,
        showCells = cellsCount > 0,
        showLabel = true,
        capInline = false
    )
}

private fun fullWideLayout(
    width: Float,
    height: Float,
    titleChars: Int,
    base: Base,
    cellsCount: Int,
    hasMilestone: Boolean,
    hasNotes: Boolean,
    hasCaption: Boolean,
    hasSubtitle: Boolean,
    captionChars: Int
): WidgetLayout {
    val pads = padsFor(SizeBucket.FULL)
    val inner = innerWidth(width.toInt(), pads)
    val availH = innerHeight(height.toInt(), pads)
    val gap = if (height >= 220f) 12f else 8f
    val hasHeadCap = hasCaption || hasSubtitle
    val capBase = minOf(base.hint, 10f)
    var titleSp = fitSp(
        "x".repeat(titleChars.coerceIn(3, 40)),
        if (hasHeadCap) inner - captionChars * capBase * 0.56f - 12f else inner - 4f,
        minOf(base.title, 17f),
        10f
    )
    var heroSp = minOf(base.number * 1.35f, 36f)
    var hintSp = base.hint
    var needH = titleSp * 1.16f + gap + heroSp * 1.1f + base.label * 1.2f + gap
    if (hasMilestone) needH += hintSp * 1.2f * 2
    if (hasNotes) needH += 4f + base.notes * 1.2f * 2
    needH *= 1.04f
    var kUsed = 1f
    if (needH > availH) {
        kUsed = maxOf(0.72f, availH / needH)
    } else {
        // Высокая широкая ячейка (4×4): подрастаем кеглями, иначе блок висит
        // посреди пустого прямоугольника.
        val kUp = minOf(1.3f, availH * 0.86f / needH)
        if (kUp > 1f) kUsed = kUp
    }
    return WidgetLayout(
        bucket = SizeBucket.FULL,
        wide = true,
        title = titleSp * kUsed,
        titleLines = 1,
        hero = heroSp * kUsed,
        heroLabel = base.label * kUsed,
        number = base.number * kUsed,
        label = base.label * kUsed,
        caption = minOf(capBase * kUsed, 14f),
        hint = hintSp * kUsed,
        notes = base.notes,
        gap = gap,
        divider = base.number * kUsed * 0.95f + base.label * kUsed * 1.1f,
        showDivider = cellsCount > 0,
        showCells = cellsCount > 0,
        showLabel = true,
        capInline = true
    )
}

/** Сколько записей влезает и какими кеглями — для списка дат. */
internal fun listLayoutFor(
    bucket: SizeBucket,
    widthDp: Int,
    heightDp: Int,
    rows: Int
): WidgetListLayout {
    val full = bucket == SizeBucket.FULL
    val pads = padsFor(bucket, list = true)
    val availH = innerHeight(heightDp, pads)
    return if (full) {
        val header = (availH * 0.07f).coerceIn(8.5f, 10f)
        val headerH = header * 1.3f
        val gap = (availH * 0.045f).coerceIn(4f, 9f)
        val count = maxOf(1, minOf(5, rows, Math.round((availH - headerH) / 34f)))
        val rowH = (availH - headerH - gap - (count - 1) * gap) / count
        val number = (rowH * 0.55f).coerceIn(12f, 20f)
        WidgetListLayout(
            count = count,
            header = header,
            number = number,
            title = (number * 0.72f).coerceIn(10f, 14f),
            sub = (number * 0.52f).coerceIn(8.5f, 10.5f),
            gap = gap
        )
    } else {
        val gap = (availH * 0.07f).coerceIn(2f, 6f)
        val count = maxOf(1, minOf(3, rows, Math.round((availH + gap) / 22f)))
        val rowH = (availH + gap) / count - gap
        val number = (rowH * 0.62f).coerceIn(11f, 16f)
        WidgetListLayout(
            count = count,
            header = 0f,
            number = number,
            title = (number * 0.82f).coerceIn(10f, 13f),
            sub = 0f,
            gap = gap
        )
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
