package com.choo.moviefinder.presentation.common

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeatmapMonthLabelsTest {

    private fun List<HeatmapMonthLabel>.hasNoOverlap() =
        zipWithNext().all { (a, b) -> b.column - a.column >= MIN_LABEL_COLUMN_GAP }

    @Test
    fun `각 달의 라벨은 그 달 첫날 칸과 같은 열에 놓인다`() {
        val labels = heatmapMonthLabels(LocalDate(2026, 12, 8), LocalDate(2027, 3, 8))

        val expected = listOf(0 to 12, 3 to 1, 8 to 2, 12 to 3)
        assertEquals(expected, labels.map { it.column to it.month })
    }

    @Test
    fun `첫 달 라벨이 다음 달과 겹치면 첫 달 라벨을 버린다`() {
        // 9월은 30일 하루뿐이라 10월 1일과 같은 열(0)이 된다
        val labels = heatmapMonthLabels(LocalDate(2026, 9, 30), LocalDate(2026, 12, 30))

        val expected = listOf(0 to 10, 5 to 11, 9 to 12)
        assertEquals(expected, labels.map { it.column to it.month })
    }

    @Test
    fun `일 년 중 어느 날에 열어도 라벨이 겹치지 않는다`() {
        val firstDay = LocalDate(2027, 1, 1)
        val overlapping = (0 until 365).map { firstDay.plus(DatePeriod(days = it)) }
            .filterNot { today ->
                heatmapMonthLabels(today.minus(DatePeriod(months = 3)), today).hasNoOverlap()
            }

        assertTrue("겹치는 날 ${overlapping.size}일, 처음: ${overlapping.firstOrNull()}", overlapping.isEmpty())
    }
}
