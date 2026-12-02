package com.vazhniedaty.app

import com.vazhniedaty.app.data.ImportantDate
import com.vazhniedaty.app.widget.SizeBucket
import com.vazhniedaty.app.widget.WidgetConfig
import com.vazhniedaty.app.widget.WidgetContent
import com.vazhniedaty.app.widget.WidgetContentFactory
import com.vazhniedaty.app.widget.WidgetMode
import com.vazhniedaty.app.widget.bucketFor
import com.vazhniedaty.app.widget.fontsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/**
 * Логика виджета: какие размеры во что превращаются и что попадает на экран.
 * Проверяется без телефона — это единственная часть виджета, которую можно
 * прогнать на обычной машине.
 */
class WidgetContentTest {

    private fun past(days: Long, id: Long = 1L) =
        ImportantDate(id, "Дата $id", LocalDateTime.now().minusDays(days))

    private fun future(days: Long, id: Long = 2L) =
        ImportantDate(id, "Будущее", LocalDateTime.now().plusDays(days))

    // Ключевой сценарий задачи: «разные размеры».
    @Test
    fun sizeBucketsMatchRealCellSizes() {
        assertEquals(SizeBucket.TINY, bucketFor(56, 56))     // 1×1
        assertEquals(SizeBucket.SHORT, bucketFor(140, 66))   // 2×1
        assertEquals(SizeBucket.SHORT, bucketFor(110, 110))   // стартовый размер ColorOS
        assertEquals(SizeBucket.FULL, bucketFor(140, 140))   // 2×2
        assertEquals(SizeBucket.FULL, bucketFor(266, 140))   // 4×2
        assertEquals(SizeBucket.FULL, bucketFor(140, 210))   // 2×3
    }

    @Test
    fun oneDateShowsDaysAndBreakdown() {
        val content = WidgetContentFactory.build(
            WidgetConfig(dateIds = listOf(1L)),
            listOf(past(800)),
            140, 140
        )
        assertTrue(content is WidgetContent.Single)
        val single = content as WidgetContent.Single
        assertEquals("800", single.big)
        assertTrue(single.cells.isNotEmpty())
        assertTrue(single.total.contains("800"))
    }

    @Test
    fun futureDateCountsDownInsteadOfUp() {
        val single = WidgetContentFactory.build(
            WidgetConfig(dateIds = listOf(2L)),
            listOf(future(30)),
            140, 140
        ) as WidgetContent.Single
        assertEquals("30", single.big)
        assertTrue(single.total.startsWith("осталось"))
        assertTrue(single.cells.isEmpty())
    }

    @Test
    fun severalDatesAreLimitedByHeight() {
        val dates = (1..7).map { past(it.toLong(), it.toLong()) }
        val config = WidgetConfig(mode = WidgetMode.LIST, dateIds = dates.map { it.id })

        val short = WidgetContentFactory.build(config, dates, 140, 66) as WidgetContent.Multiple
        assertTrue("в низком виджете не больше 3 строк", short.rows.size <= 3)

        val full = WidgetContentFactory.build(config, dates, 140, 210) as WidgetContent.Multiple
        assertTrue("в крупном не больше 5 строк", full.rows.size <= 5)
        assertTrue(full.rows.size > short.rows.size)
    }

    @Test
    fun noChosenDateMeansEmptyState() {
        assertTrue(WidgetContentFactory.build(WidgetConfig(), emptyList(), 140, 140) is WidgetContent.Empty)
    }

    @Test
    fun longNumbersShrinkButFitTheCell() {
        val oneDigit = fontsFor(SizeBucket.TINY, 56, 56, maxDigits = 1)
        val fiveDigits = fontsFor(SizeBucket.TINY, 56, 56, maxDigits = 5)

        assertTrue("длинное число должно быть мельче", fiveDigits.big < oneDigit.big)
        assertTrue("но не микроскопическим", fiveDigits.big >= 10f)
        // 5 цифр при таком кегле укладываются в доступную ширину ячейки
        assertTrue(5 * fiveDigits.big * 0.6f <= 56f - 22f + 1f)
    }

    @Test
    fun flatCellKeepsNumberReadable() {
        // 1×1: ширина 66, высота 56 — типичная ячейка на телефоне с 5 колонками
        val fonts = fontsFor(SizeBucket.TINY, 66, 56, maxDigits = 4)
        assertTrue(fonts.big >= 10f)
        // название + число + подпись не должны превысить высоту ячейки
        val needed = 39f + fonts.big * 1.2f
        assertTrue(needed <= 56f + 1f)
    }

    @Test
    fun wideShortWidgetGetsLargerNumbersThanNarrow() {
        val narrow = fontsFor(SizeBucket.SHORT, 126, 66, cellsCount = 3, maxDigits = 3)
        val wide = fontsFor(SizeBucket.SHORT, 266, 66, cellsCount = 4, maxDigits = 3)
        assertTrue(wide.number >= narrow.number)
    }
}
