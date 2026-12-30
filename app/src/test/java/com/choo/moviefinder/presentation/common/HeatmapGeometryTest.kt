package com.choo.moviefinder.presentation.common

import org.junit.Assert.assertTrue
import org.junit.Test

class HeatmapGeometryTest {

    private val weeks = 14
    private val pitch = 1 + HEATMAP_GAP_RATIO

    @Test
    fun `높이가 빠듯해도 토요일 줄까지 높이 안에 들어간다`() {
        val height = 160f

        val cell = heatmapCellSize(width = 10_000f, height = height, weeks = weeks)

        // onDraw와 같은 식: gridTop + row * (cell + gap) + cell
        val saturdayBottom = cell * (HEATMAP_MONTH_ROW_RATIO + 6 * pitch + 1)
        assertTrue("토요일 줄 아래 끝 $saturdayBottom > $height", saturdayBottom <= height + 0.01f)
    }

    @Test
    fun `폭이 빠듯해도 마지막 주와 그 월 라벨까지 폭 안에 들어간다`() {
        val width = 296f

        val cell = heatmapCellSize(width = width, height = 10_000f, weeks = weeks)

        val lastWeekLeft = cell * (HEATMAP_DAY_LABEL_RATIO + (weeks - 1) * pitch)
        val labelRight = lastWeekLeft + cell * (1 + HEATMAP_TRAILING_LABEL_RATIO)
        assertTrue("마지막 라벨 오른쪽 끝 $labelRight > $width", labelRight <= width + 0.01f)
    }
}
