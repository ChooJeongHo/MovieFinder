package com.choo.moviefinder.presentation.common

// 시청 달력의 크기 비율. 모두 칸 한 변(cellSize)의 배수이고 onDraw도 같은 값을 쓴다.
internal const val HEATMAP_GAP_RATIO = 0.2f

// 월 라벨 줄의 높이
internal const val HEATMAP_MONTH_ROW_RATIO = 1.5f

// 요일 라벨 열의 폭(실제 측정값보다 넉넉하게 잡는다)
internal const val HEATMAP_DAY_LABEL_RATIO = 2f

// 마지막 열에서 시작한 월 라벨이 칸 밖으로 넘치는 폭
internal const val HEATMAP_TRAILING_LABEL_RATIO = 1f

// 월 라벨 줄 + 7칸 + 그 사이 간격 6개
private const val HEIGHT_IN_CELLS =
    HEATMAP_MONTH_ROW_RATIO + HEATMAP_DAYS_PER_WEEK + (HEATMAP_DAYS_PER_WEEK - 1) * HEATMAP_GAP_RATIO

// 7줄과 모든 주가 width x height 안에 들어가는 가장 큰 칸 크기
internal fun heatmapCellSize(width: Float, height: Float, weeks: Int): Float {
    val columns = weeks.coerceAtLeast(1)
    val widthInCells = HEATMAP_DAY_LABEL_RATIO + columns + (columns - 1) * HEATMAP_GAP_RATIO +
        HEATMAP_TRAILING_LABEL_RATIO
    return minOf(height / HEIGHT_IN_CELLS, width / widthInCells)
}
