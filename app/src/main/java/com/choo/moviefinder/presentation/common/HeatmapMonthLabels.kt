package com.choo.moviefinder.presentation.common

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus

// 히트맵 위에 그리는 월 라벨 하나. column은 0부터 세는 주(열) 번호다.
internal data class HeatmapMonthLabel(val column: Int, val month: Int)

internal const val HEATMAP_DAYS_PER_WEEK = 7

// 라벨 글자가 한 열보다 넓어, 시작 열이 이만큼은 떨어져야 겹쳐 그려지지 않는다.
internal const val MIN_LABEL_COLUMN_GAP = 2

// 격자의 첫 칸: startDate 당일이거나 그 앞의 일요일
internal fun heatmapGridStart(startDate: LocalDate): LocalDate =
    startDate.minus(DatePeriod(days = (startDate.dayOfWeek.ordinal + 1) % HEATMAP_DAYS_PER_WEEK))

// 각 달이 처음 보이는 날의 열을 구한다. 열 = index / 7 로, onDraw의 칸 배치와 같은 식이다.
internal fun heatmapMonthLabels(startDate: LocalDate, today: LocalDate): List<HeatmapMonthLabel> {
    val labels = generateSequence(heatmapGridStart(startDate)) { it.plus(DatePeriod(days = 1)) }
        .takeWhile { it <= today }
        .withIndex()
        .filter { (_, date) -> date >= startDate }
        .distinctBy { (_, date) -> date.month.number }
        .map { (index, date) -> HeatmapMonthLabel(index / HEATMAP_DAYS_PER_WEEK, date.month.number) }
        .toList()
    return resolveLabelOverlap(labels)
}

// labels는 열 순서대로 들어온다. 겹칠 수 있는 것은 앞의 두 개뿐이다(이후 달은 첫날이 4열 이상 떨어진다).
// 겹치면 며칠만 보이는 첫 달의 라벨을 버려, 다음 달 라벨이 제 열에 남게 한다.
internal fun resolveLabelOverlap(labels: List<HeatmapMonthLabel>): List<HeatmapMonthLabel> {
    val overlaps = labels.size > 1 && labels[1].column - labels[0].column < MIN_LABEL_COLUMN_GAP
    return if (overlaps) labels.drop(1) else labels
}
