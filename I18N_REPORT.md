# MovieFinder i18n 감사 보고서

**감사 일시:** 2026-06-26 (최종 재검증: 2026-10-16)  
**대상:** `values/strings.xml` (KO, 기준) ↔ `values-en/strings.xml` (EN)  
**총 키:** KO 338개 / EN 338개 (2026-10-16 재계산, 완전 일치 — 06-26 이후 박스오피스/KMRB 등급 등
신규 기능 문자열 37개가 양쪽 로케일에 함께 추가됨(09-16까지 35개 + 위젯 기간 전환 2개). 누락 키 0건)

---

## 수정 완료 항목

### 1. 누락 키 3개 추가

영어 로케일 기기에서 해당 시나리오 발생 시 한국어 원문이 그대로 노출되던 버그.

| 키 | 추가된 영어 번역 | 사용 위치 |
|----|-----------------|-----------|
| `import_empty` | `No data to restore.` | 데이터 복원 시 백업 파일 비어있을 때 |
| `tmdb_disconnected` | `TMDB account disconnected.` | TMDB 계정 연결 해제 후 확인 메시지 |
| `tmdb_no_browser` | `No browser found to open TMDB authentication.` | TMDB OAuth 브라우저 없을 때 |

---

### 2. 의미 오역 수정

#### `notification_channel_description`

| | 내용 |
|--|------|
| **KO (원문)** | `즐겨찾기한 영화의 개봉일을 알려줍니다` |
| **EN (수정 전)** | `Get notified when your **watchlist** movies are released` |
| **EN (수정 후)** | `Get notified of release dates for your **favorited** movies` |

한국어 원문은 **즐겨찾기(favorites)** 기반 개봉일 알림을 명시하는데, 영어가 **watchlist**로 잘못 번역되어 있었습니다. Android 설정 앱 → 알림 채널 설명란에 그대로 노출됩니다.

---

### 3. 품질 개선: `stats_chart_month_format`

| | 내용 |
|--|------|
| **KO** | `%1$d월` (예: "3월") |
| **EN (수정 전)** | `%1$d mo` ("3 mo" — 어색한 약어) |
| **EN (수정 후)** | `%1$d` ("3" — 차트 축 레이블로 충분) |

월 이름 표기(Jan/Feb…)는 문자열 리소스가 아닌 `java.time.Month.getDisplayName()` 또는 `DateFormatSymbols` API로 처리하는 것이 표준입니다. 정수 그대로 노출하는 것이 더 정확하며, 향후 코드 레벨에서 월 약자가 필요하면 포맷 변경으로 대응할 수 있습니다.

---

## 추가 개선 사항

### R-1 · 복수형 처리 — ✅ 완료

6개 키를 `<string>` → `<plurals>` 리소스로 전환하고 Kotlin 호출부 8곳을 `getQuantityString()`으로 수정했습니다.

| 키 | 수정 전 EN | 수정 후 (one / other) |
|----|-----------|----------------------|
| `stats_count_format` | `%d movies` | `%d movie` / `%d movies` |
| `stats_genre_item` | `%1$d. %2$s (%3$d movies)` | `…(%3$d movie)` / `…(%3$d movies)` |
| `stats_share_total` | `Total: %d movies` | `Total: %d movie` / `Total: %d movies` |
| `stats_share_monthly` | `This month: %d movies` | `This month: %d movie` / `This month: %d movies` |
| `genre_count` | `%d Genres` | `%d Genre` / `%d Genres` |
| `reminder_count` | `%d Reminders` | `%d Reminder` / `%d Reminders` |

**생성된 파일:** `values/plurals.xml` (KO — 단수/복수 동형), `values-en/plurals.xml` (EN — one/other)

**수정된 Kotlin 호출부 (8곳):**
- `StatsFragment.kt` — 5곳 (totalWatched, monthlyWatched, genreItem, shareTotal, shareMonthly)
- `SettingsFragment.kt` — 1곳 (watchGoal display)
- `FavoriteFragment.kt` — 1곳 (reminderChip)
- `SearchFragment.kt` — 1곳 (genreChip)

> `stats_goal_progress_format` (`%1$d / %2$d movies`)는 두 인자 구조로 pluralization 대상이 모호하여 `<string>` 유지.

---

### R-2 · `person_known_for_format` 의미 중복 — MINOR

| 키 | KO | EN (현재) |
|----|-----|-----------|
| `person_known_for_format` | `%s 분야` (검색 목록용 간단 표기) | `Known for: %s` |
| `person_known_for` | `분야: %s` (상세 화면 레이블) | `Known for: %s` |

두 키가 완전히 동일한 영어 번역을 갖고 있습니다. 한국어에서는 사용 맥락이 달라 차별화되어 있지만, 영어에서 동일 표현이어도 기능적으로는 문제없습니다. 다만 `PersonSearchAdapter`의 칩 레이블로 쓰이는 `person_known_for_format`은 `%s` 단독(부서명만)이 더 간결합니다.

```xml
<!-- 선택적 개선 -->
<string name="person_known_for_format">%s</string>  <!-- "Acting" (칩용) -->
<string name="person_known_for">Known for: %s</string>  <!-- "Known for: Acting" (상세용) -->
```

---

### R-3 · `filter_year_value` 단위 표시 없음 — INFO

| 키 | KO | EN |
|----|----|----|
| `filter_year_value` | `%d년` (예: "2024년") | `%d` (예: "2024") |

영어에서 연도 필터 칩에 숫자만 표시하는 것은 UI 맥락상 충분히 이해 가능합니다. 필요 시 `%d` 대신 `"%d"` 또는 맥락 표기를 추가할 수 있으나 현재 수준은 허용 범위입니다.

---

## 번역 품질 총평

| 카테고리 | 평가 | 비고 |
|---------|------|------|
| 네비게이션 / 탭 레이블 | ✅ 우수 | 표준 영어 표현 사용 |
| 에러 메시지 | ✅ 우수 | 자연스럽고 명확 |
| 접근성 contentDescription | ✅ 우수 | TalkBack 발화 기준 자연스러움 |
| 알림 채널 / 알림 본문 | ⚠️ 양호 | `notification_channel_description` 수정 완료 |
| 온보딩 문구 | ✅ 우수 | 자연스러운 마케팅 어조 |
| 통계 화면 | ⚠️ 양호 | 복수형 처리 완료 (R-1, 2026-12-08 정정) |
| TMDB 연동 | ✅ 양호 | 누락 2개 추가 완료 |
| 위젯 | ✅ 우수 | — |

---

## 파일 변경 요약

| 파일 | 변경 내용 |
|------|-----------|
| `values-en/strings.xml` | 키 3개 추가 (`import_empty`, `tmdb_disconnected`, `tmdb_no_browser`) |
| `values-en/strings.xml` | 오역 수정 (`notification_channel_description`: watchlist → favorited) |
| `values-en/strings.xml` | 품질 개선 (`stats_chart_month_format`: `%1$d mo` → `%1$d`) |

**수정 전:** EN 298키 (KO 대비 3개 누락)  
**수정 후:** EN 301키 = KO 301키 (완전 일치)

---

## 2026-09-16 재검증

`grep -c`로 키 개수, 키 이름 diff(`comm`)로 양방향 누락 여부를 다시 계산했다.

- **문자열 키**: KO 336개 / EN 336개 — 이름까지 완전 일치(양방향 diff 0건). 06-26 이후 박스오피스
  (`box_office_*`, `cd_box_office_*`)와 KMRB 등급(`box_office_rating_badge_*` 등) 관련 신규 키가
  양쪽 로케일에 누락 없이 함께 추가됐다.
- **복수형(plurals.xml)**: `values/plurals.xml` ↔ `values-en/plurals.xml` 6개 키
  (`genre_count`, `reminder_count`, `stats_count_format`, `stats_genre_item`,
  `stats_share_monthly`, `stats_share_total`) 모두 양쪽에 동일하게 존재 — R-1 항목이 이후에도
  퇴행 없이 유지됨.
- `locales_config.xml`: `ko`/`en` 2개 로케일 등록 그대로, Per-App Language 설정과 일치.
- R-2(`person_known_for_format` 중복 영어 표현)와 R-3(`filter_year_value` 단위 표시 없음)는
  둘 다 "선택적 개선/허용 범위" 권고였고 실제로 미적용 상태 그대로 — 회귀는 아님.

---

## 2026-10-16 재검증

2026-09-16과 같은 방식(`grep`으로 키 개수, `comm`으로 키 이름 양방향 diff)으로 다시 계산했다. **키 이름만 비교했고, 번역 값의 품질이나 `%d`/`%s` 자리표시자 일치는 이번에도 검토하지 않았다.**

- **문자열 키**: KO 338개 / EN 338개 — 이름까지 완전 일치(양방향 diff 0건). 줄 수는 KO 449줄 / EN 459줄(9/16 447/457).
  2026-09-16 이후 `strings.xml`을 건드린 커밋은 `d8eec4b`(박스오피스 위젯 일별/주간 토글, 2026-09-18) 하나이고, 추가된 키는
  `widget_box_office_title_weekly`, `cd_widget_period_toggle` 2개 — 양쪽 로케일에 함께 들어갔다.
- **앱 언어 연동(2026-09-29)과 문자열 리소스**: TMDB 데이터를 앱 언어로 받는 변경(`184f5f5`)과 검색 표시 제목 지연 조회(`af76e33`)는
  문자열 키를 추가하지 않았다 — 영화 제목·줄거리는 리소스가 아니라 TMDB 응답이라 이 보고서의 키 일치 검사 대상이 아니다.
- **복수형(plurals.xml)**: `values/plurals.xml` ↔ `values-en/plurals.xml` 6개 키(`stats_count_format`, `stats_genre_item`,
  `stats_share_total`, `stats_share_monthly`, `genre_count`, `reminder_count`) 이름이 양쪽에서 동일 — R-1 항목이 퇴행 없이 유지됨.
- `locales_config.xml`: `ko`/`en` 2개 로케일 등록 그대로.
- R-2·R-3는 값을 다시 읽어 미적용 상태임을 확인했다(`person_known_for_format` EN `Known for: %s`, `filter_year_value` EN `%d`) — 회귀는 아님.
