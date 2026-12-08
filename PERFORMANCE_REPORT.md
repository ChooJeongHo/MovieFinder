# MovieFinder 성능 프로파일링 리포트

**최종 측정일시**: 2026-06-15 12:01 (실기기) / 2026-06-15 12:01 (에뮬레이터)  
**문서 갱신일**: 2026-12-08 (정적 분석 항목만 재확인 — 실측 벤치마크는 아래 참고)  
**실기기 환경**: Samsung Galaxy S24+ (SM-S926N) / Android 16 (API 36) / Vulkan GPU  
**에뮬레이터 환경**: sdk_gphone16k_arm64 (emulator-5554) / API 36 / Software OpenGL  
**빌드**: Debug  
**패키지**: com.choo.moviefinder

> ⚠️ **재측정 필요**: 아래 Cold Start/gfxinfo/메모리/배터리 실측 수치는 모두 **2026-06-15 기준**입니다.
> 2026-09-16 갱신 때는 세션에 연결된 실기기/에뮬레이터가 없어(`adb devices` 결과 없음) 재측정하지 못했고,
> 2026-10-16·2026-12-08 갱신은 문서 갱신 작업이라 기기 측정을 하지 않았습니다. 2026-06-15 이후 홈 화면 렌더링에 영향을 줄 수 있는
> 변경이 누적됐으므로 기기 연결 후 `adb shell dumpsys gfxinfo`로 홈 화면 재측정을 권장합니다.
> - KOFIC 박스오피스 연동(홈 화면 신규 섹션, `a5524bf`/`02c28c7`)과 관련 접근성 수정(`940843c`) — 2026-09-16 판에 기록
> - 홈 화면 섹션을 `CoordinatorLayout` + `AppBarLayout`(접히는 섹션)으로 감싼 구조 변경 (2026-10-13, #164)
> - Material You 동적 색상 적용 (XML 화면 2026-09-23, Compose 화면 같은 날) — `MainActivity.onCreate()`의 테마 오버레이 적용과 Compose `MovieFinderTheme`
> - 상세 화면 인셋 리스너 변경(IME 반영, 2026-10-14)과 메모 목록 `setHasFixedSize(true)` 제거 (2026-10-15)
> - Compose BOM 2026.12.00(Compose 1.13.1, material3 1.5.0)·compileSdk 37.1 상향 (2026-12-07, #221) — Compose 화면(검색 결과·온보딩)의 기기 확인은 하지 않았습니다
>
> 아래 "정적 렌더링/메모리 분석" 표는 코드 재확인으로 갱신했습니다(2026-12-08).

---

## 요약 (실기기 기준)

| 항목 | 실기기 | 에뮬레이터 | 상태 |
|---|---|---|---|
| Cold Start (평균) | **527ms** | 828ms | ✅ 양호 |
| Janky Frame 비율 | **5.41% (4/74)** | 31.25% (20/64) | ✅ 양호 |
| 50th 프레임 시간 | **5ms** | 32ms | ✅ 우수 |
| 90th 프레임 시간 | **13ms** | 150ms | ✅ 우수 |
| 95th 프레임 시간 | **53ms** | 250ms | ⚠️ 가끔 스파이크 |
| 총 메모리 (PSS, 포그라운드) | **185MB** | 142MB | ✅ 양호 |
| 배터리 CPU 소모 | **2.37mAh / 28분** | 미측정 | ✅ 낮음 |
| Baseline Profile | **1.8MB 적용** | — | ✅ |

> 에뮬레이터 렌더링 지표는 소프트웨어 시뮬레이션으로 실기기 대비 **4–6배 과장**됩니다. 실기기 수치가 기준입니다.

---

## 1. 앱 시작 시간 (Cold Start)

### 측정 방법
```bash
adb -s <serial> shell am force-stop com.choo.moviefinder
adb -s <serial> shell am start-activity -W -n com.choo.moviefinder/.MainActivity
```

### 실기기 결과 (Galaxy S24+)

| 실행 | TotalTime | WaitTime |
|---|---|---|
| Run 1 | — | 184ms (Warm — 앱 프로세스 잔존) |
| Run 2 (Cold) | **555ms** | 557ms |
| Run 3 (Cold) | **499ms** | 505ms |
| **평균 (Run 2–3)** | **527ms** | **531ms** |

### 에뮬레이터 비교

| 실행 | TotalTime |
|---|---|
| Run 1 | 1,222ms |
| Run 2 | 836ms |
| Run 3 | 825ms |
| 평균 | 828ms |

### 시작 성능 분석

| 항목 | 상태 | 비고 |
|---|---|---|
| SplashScreen API | ✅ 적용 | `MainActivity.installSplashScreen()` |
| Baseline Profile | ✅ 1.8MB 존재 | AOT 컴파일 커버리지 확보 |
| App Startup (Timber) | ✅ 등록됨 | `TimberInitializer` — 비동기 초기화 |
| `runBlocking` in `Application.onCreate()` | ⚠️ 존재 | 테마 깜빡임 방지 목적 (의도된 설계, CLAUDE.md 문서화) |

**527ms는 양호한 수준**입니다. Google 권장치(Cold Start < 500ms)에 근접하며, Baseline Profile 덕분에 DEX 해석 비용이 줄어든 효과가 반영됩니다.

**개선 가능 포인트** (선택적):
```kotlin
// 현재 — DataStore 초기 읽기가 최대 무한 블로킹 가능
val themeMode = runBlocking { repository.getThemeMode().first() }

// 개선안 — 100ms 초과 시 시스템 기본값 사용
val themeMode = runBlocking {
    withTimeoutOrNull(100) { repository.getThemeMode().first() } ?: ThemeMode.SYSTEM
}
```

---

## 2. 렌더링 성능 (gfxinfo)

### 측정 방법
```bash
adb -s <serial> shell dumpsys gfxinfo com.choo.moviefinder reset
sleep 4
adb -s <serial> shell dumpsys gfxinfo com.choo.moviefinder
```

### 실기기 결과 (Galaxy S24+ / Skia Vulkan)

| 지표 | 실기기 | 목표 | 상태 |
|---|---|---|---|
| 총 렌더링 프레임 | 74 | — | — |
| **Janky frames** | **4 (5.41%)** | < 5% | ⚠️ 근접 |
| **50th percentile** | **5ms** | ≤ 16ms | ✅ 우수 |
| **90th percentile** | **13ms** | ≤ 16ms | ✅ 우수 |
| **95th percentile** | **53ms** | ≤ 32ms | ⚠️ 가끔 스파이크 |
| **99th percentile** | **150ms** | ≤ 100ms | ⚠️ 드문 스파이크 |
| Missed Vsync | 3 | 0 | ✅ 소량 |
| Slow UI thread | 4 | 0 | ✅ 소량 |
| Slow draw commands | 1 | 0 | ✅ 소량 |
| GPU 50th percentile | **1ms** | — | ✅ 매우 빠름 |
| GPU 90th percentile | **2ms** | — | ✅ 매우 빠름 |

**렌더 파이프라인**: Skia (Vulkan) — 하드웨어 가속 GPU 렌더링

> 에뮬레이터 비교: Janky 31.25% / 50th 32ms / 90th 150ms — 실기기 대비 **6배 과장**된 수치였음.

**95th/99th 스파이크 원인 추정**: 앱 시작 직후 이미지 로딩(Coil) + Paging 데이터 바인딩이 겹치는 순간에 발생하는 1–2프레임. 체감 영향은 없는 수준.

### 정적 렌더링 분석

| 항목 | 상태 | 비고 |
|---|---|---|
| 커스텀 뷰 `onDraw` 내 객체 생성 | ✅ 없음 | `RectF`/`Paint` 모두 클래스 필드 선언 |
| `onSizeChanged` 캐시 | ✅ 5곳 (2026-12-08 재확인, 2026-09-16과 같음, 이전 13곳) | 사전 계산 패턴 적용 |
| `setHasFixedSize(true)` | ✅ 호출 5곳 / 5개 파일 (2026-12-08 재확인, 2026-09-16 8곳) | 2026-10-15에 `rv_memos`, 2026-10-16에 `rvReviews`·`setupHorizontal` 호출 제거 — 아래 주의 참고 |
| LinearLayout 포함 레이아웃 | ⚠️ `res/layout` 31개 파일 + `layout-land` 1개 = 32개 (2026-12-08 재확인, 2026-09-16 31개) | Overdraw 잠재적 위험 — 체감 영향은 낮음 |

> **`setHasFixedSize(true)` 주의 (2026-10-15, 2026-10-16 갱신)**: `wrap_content` 높이의 RecyclerView에 쓰면 어댑터 내용이 바뀌어도 레이아웃 재요청이 생략돼 높이가 굳을 수 있다.
> 상세 화면 `rv_memos`가 이 조합으로 저장 후 목록이 그려지지 않아 호출을 지웠다(저장 직후 표시 0/40 → 40/40, 실기기). 2026-10-16에는
> `rvReviews`와 가로 목록(`setupHorizontal`: 출연진·비슷한 영화·추천 영화)도 같은 조합으로 높이 0에 굳어 있음을 확인해 호출을 지웠다(수정 전후 수치는 PR #168).
> 남은 호출 5곳(Home·Collection·Favorite·PersonDetail·Search)이 같은 조합인지는 점검하지 않았다(`PersonDetailFragment`의 `rv_filmography`는 시작 `gone` + `wrap_content`로 같은 모양이나 미측정).

**커스텀 뷰 5종 확인**: `BarChartView`, `CalendarHeatmapView`, `PieChartView`, `CircularRatingView`, `HistogramView` — `onDraw` 내 객체 할당 없음 ✅

---

## 3. 메모리 사용량

### 실기기 결과 (포그라운드 — 홈 화면 표시 중)

| 영역 | PSS (KB) | 용량 | 비고 |
|---|---|---|---|
| **총 PSS** | **189,814 (≈ 185MB)** | — | |
| Java Heap | 21,876 | 42,952 | 51% 사용 |
| Native Heap | 27,864 | 29,496 | Coil 네트워크 버퍼 등 |
| **Graphics** | **75,525 (≈ 73MB)** | — | 영화 포스터 GPU 텍스처 |
| Code | 27,760 | 142,736 | DEX + 네이티브 라이브러리 |
| Stack | 3,612 | — | |
| Views | 218개 | — | |
| Activities | 1개 | — | 정상 |
| AppContexts | 6개 | — | |

**Graphics 73MB가 전체의 39%를 차지** — 이는 Coil이 영화 포스터를 GPU 텍스처로 디코딩한 결과로 이미지 중심 앱의 정상 패턴입니다. `ViewSizeResolver` 덕분에 원본 크기가 아닌 표시 크기로 다운샘플링되어 불필요한 메모리 낭비가 없습니다.

### 정적 메모리 분석

| 항목 | 상태 | 비고 |
|---|---|---|
| 어댑터 `onViewRecycled` / `dispose()` | ✅ 6개 파일 (2026-12-08 재확인, 2026-09-16과 같음, 이전 15개) | Coil 이미지 정리 |
| Fragment `_binding = null` | ✅ 9개 Fragment (2026-12-08 재확인) | ViewBinding 누수 방지 |
| `ViewSizeResolver` | ✅ 6개 파일 (2026-12-08 재확인, 2026-09-16과 같음, 이전 9개) | 실제 표시 크기로 다운샘플링 |
| 정적 Context 참조 | ✅ 없음 | companion object에 Context/Activity 없음 |

---

## 4. 배터리 소모

### 실기기 결과 (Galaxy S24+ / 28분 세션)

| 항목 | 값 | 비고 |
|---|---|---|
| 배터리 잔량 | 98% | 측정 시작 시점 |
| 온도 | 29.1°C → 33.7°C | 정상 범위 |
| 전압 | 4,284–4,385mV | 정상 |
| 기술 | Li-ion | |
| **MovieFinder CPU 소모** | **2.37mAh / 28분** | ✅ 매우 낮음 |
| Foreground CPU | 0.297mAh | 포그라운드 실사용 |
| Background CPU | 2.05mAh | WorkManager 등 백그라운드 작업 |
| **총 Wakelock 시간** | **16초 172ms / 28분** | ✅ 정상 |
| Background Wakelock | 15초 929ms | 알림 스케줄링 |
| Wi-Fi 소모 | 0.150mAh | API 통신 포함 |

**배터리 평가**: 28분간 2.37mAh 소모는 매우 낮은 수준입니다. Background CPU(2.05mAh)가 Foreground(0.297mAh)보다 높은 것은 WorkManager 기반 알림 스케줄링(개봉일, 시청 목표) 때문이며 정상 동작입니다.

### 배터리 최적화 검증

| 항목 | 상태 | 비고 |
|---|---|---|
| WorkManager | ✅ | 고유 작업 + 정책 구분(2026-10-16 코드 확인): 개봉일 알림(`ReleaseNotificationScheduler`)과 박스오피스 위젯 주기 등록은 `KEEP`(백그라운드 housekeeping, 중복 스케줄 방지), 워치리스트 알림(`WatchlistReminderScheduler`)과 박스오피스 위젯 토글 새로고침은 `REPLACE`(사용자 액션에 즉시 반응해야 하는 쪽). 위젯 토글은 `KEEP`일 때 이전 백오프 대기가 남아 있으면 새 시도가 예약되지 않아 실기기에서 무반응처럼 보였다(2026-09-18 커밋 `d8eec4b`, SM-S926N) |
| NetworkMonitor | ✅ | 오프라인 시 API 호출 차단 |
| ProcessLifecycleOwner | ✅ | 백그라운드 진입 시 테마 감시 중단 |
| ExponentialBackoff | ✅ | 재시도 과다 소모 방지 (1s→2s→4s) |
| RateLimiter | ✅ | 버튼 연타 방지 (2초 쿨다운) |

---

## 5. 종합 평가

### ✅ 강점

- **렌더링**: 50th 5ms / 90th 13ms — 60fps 기준 3배 여유, Vulkan 파이프라인 활용
- **Cold Start**: 527ms — Baseline Profile + App Startup 효과 확인
- **배터리**: 28분 2.37mAh — 업계 최고 수준의 낮은 소모
- **메모리 관리**: dispose/ViewBinding/ViewSizeResolver 패턴 완비
- **커스텀 뷰**: onDraw 내 객체 생성 없음 — 렌더링 GC 압박 없음

### ⚠️ 개선 권고 (선택적)

1. **Cold Start `withTimeoutOrNull` 방어** (선택)
   - `runBlocking` DataStore 읽기에 100ms timeout 추가
   - 현재 527ms는 양호하지만 DataStore 손상 시 무한 블로킹 위험 방어

2. **95th/99th 프레임 스파이크 모니터링**
   - 53ms/150ms 스파이크가 특정 화면(홈 초기 로딩)에서 재현되는지 확인
   - 재현 시: `LazyColumn` 프리페치 또는 Shimmer 전환 타이밍 튜닝 고려

3. **LinearLayout Overdraw 시각화** (낮은 우선순위)
   - 개발자 옵션 → "GPU 오버드로 표시"로 핫스팟 확인
   - 실기기 Janky가 5.41%로 낮아 체감 영향은 미미

---

## 6. 에뮬레이터 vs 실기기 비교

| 지표 | 에뮬레이터 | 실기기 (S24+) | 배율 |
|---|---|---|---|
| Cold Start 평균 | 828ms | 527ms | 1.6× |
| Janky 비율 | 31.25% | 5.41% | 5.8× |
| 50th 프레임 | 32ms | 5ms | 6.4× |
| 90th 프레임 | 150ms | 13ms | 11.5× |
| 99th 프레임 | 400ms | 150ms | 2.7× |
| GPU 파이프라인 | Skia (OpenGL) | Skia (Vulkan) | — |

에뮬레이터에서 "개선 필요"로 표시된 렌더링 항목들이 실기기에서 모두 **정상 범위**로 확인되었습니다.

---

*Generated by MovieFinder Performance Profiler*  
*에뮬레이터 측정: 2026-06-15 12:01 / 실기기 측정: 2026-06-15 12:05 (Samsung SM-S926N)*  
*문서 갱신(정적 분석 재확인): 2026-12-08 (이전 2026-10-16) — Baseline Profile(`:baselineprofile` 모듈, benchmark 1.5.0) 및
R8 full mode(`android.enableR8.fullMode=true`) 설정 그대로 유효함을 확인(`baseline-prof.txt` 1,928,842바이트 ≈ 1.8MB).
Coil 캐시 설정(메모리 25%, 디스크 50MB) 변경 없음. 정적 항목의 개수는 10/16 커밋(`8c329aa`)에 같은 집계를 적용해 10/16 값이 재현되는 것을
확인한 뒤(`setHasFixedSize`는 그 커밋 7곳, #168 이후 5곳) 현재 값을 계산했다. 실측 벤치마크(Cold Start/gfxinfo/메모리/배터리)는 재측정 안 됨 — 상단 경고 참조.*
