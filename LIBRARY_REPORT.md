# MovieFinder 라이브러리 현황 리포트

> 작성일: 2026-12-27 (2026-12-08 리포트 갱신, 최초 2026-06-22). 2026-12-30에는 열린 PR(#180 → #247)과 유닛 테스트 수만 다시 확인해 고쳤다.
> 조사 대상: Paging 3, Hilt, Coil, Room (+ Room 3.x 배포 상태)

---

## 요약

| 라이브러리 | 현재 버전 | 최신 안정 버전 | 업그레이드 권장 | 보안 이슈 |
|---|---|---|---|---|
| Paging 3 | 3.5.3 | 3.5.3 (2026-10-12 게시) | — 최신 | 없음* |
| Hilt (Dagger) | 2.61 | 2.61 (2026-12-02 게시) | — 최신 | 없음* |
| Coil | 3.7.0 | 3.7.0 (2026-12-08 게시) | — 최신 | 없음* |
| Room | 2.8.5 | 2.8.5 (2.x) / 3.0.3 (3.x 정식, 별도 그룹 `androidx.room3`) | 2.x는 최신 / 3.x 이전은 미결정 | 없음* |

> 2026-12-27 Google Maven / Maven Central의 `maven-metadata.xml`을 직접 조회해 확인했다. 4개 모두 최신 안정 버전이다(Room은 2.x 기준). 같은 날 열려 있는 PR은 #180(Kotlin 그룹, 의도적으로 열어 둠) 하나였다. #180은 2026-12-28에 닫혔고, 2026-12-30 현재 열린 PR은 후속 #247 하나다.
>
> \* 2026-12-27 [OSV](https://osv.dev) 조회에서 해당 버전에 등록된 취약점이 0건이라는 뜻이다(조회한 좌표는 각 절에 적었다). 조회가 동작하는지는 `com.google.code.gson:gson` 2.8.8이 `GHSA-4jrv-ppp4-jm57`을 돌려주는 것으로 확인했다. 등록이 없다는 것이 취약점이 없다는 증명은 아니며, 전이 의존성은 조회하지 않았다.

---

## 1. Paging 3

### 현황
- **현재 버전**: `3.5.3`
- **최신 안정 버전**: `3.5.3` — 2026-10-12 게시(POM `Last-Modified` 기준). 3.5.3의 변경 내용(릴리스 노트)은 확인하지 않았다. 프리릴리스로는 `3.6.0-alpha01`(2026-11-18 게시)이 있다.
- 2026-09-16 판의 `3.5.1`에서 Dependabot이 3.5.2까지 올렸고, 그 뒤 나온 3.5.3은 2026-10-19 Dependabot(#170)으로 적용됐다.

### MovieFinder 영향도
- 호환성 문제 보고된 바 없음, `MoviePagingSource`/`DiscoverPagingSource`/`TrendingPagingSource`/`UpcomingPagingSource`/`MovieRemoteMediator` 정상 동작 중
- 3.5.3이 적용된 코드에서 유닛 테스트 987개가 실패 0이었다(2026-12-07 실행). 그 뒤 Coil·KSP·core-ktx·Fragment 등이 올라간 조사 당시 커밋(`333e7a8`)은 main CI의 유닛 테스트 단계를 통과했고(2026-12-24), 2026-12-30 로컬 `testDebugUnitTest`는 991개, 실패 0이었다. 이후 Paging을 올릴 때도 `PagingEmptyStateRegressionTest`(실제 Pager 파이프라인)를 포함한 유닛 테스트 전체로 회귀 확인이 필요하다.

### 보안 이슈
- OSV 등록 취약점 0건 (2026-12-27, `paging-runtime`·`paging-common` 3.5.3)

---

## 2. Hilt (Dagger)

### 현황
- **현재 버전**: `2.61` (2026-06-22 리포트 시점 `2.59.2`에서 상승, 2026-12-07 Dependabot #217로 `2.60.1` → `2.61`)
- **최신 안정 버전**: `2.61` — **최신**

### MovieFinder 영향도
- **Kotlin 버전 제약**: 확인된 2.4.x 블로커는 lint다. `InferredThreadDetector` 초기화 실패로 `lintAnalyzeDebug` 계열 3개 태스크가 전부 실패해 **보류 중**이다(Dependabot PR #92, #110, #115, #180 — #115는 2026-10-26에 병합 없이 닫혔고 같은 날 #180이 열렸다. #180은 2026-12-28에 병합 없이 닫히고 #247이 열렸다). AGP 9.4.1(2026-09-28, 10-26)과 9.5.2(11-30 #180 CI)에서 확인됐다. `CLAUDE.md`에 따르면 2.4.21의 이 실패는 `app/build.gradle.kts`의 `kotlin-stdlib` 강제 줄을 같이 올릴 때 났고, 강제를 2.3.21로 두면 통과했다(2026-10-26 로컬 A/B — 이번에 재확인하지 않음). AGP 9.5.3에서의 2.4.x는 확인하지 못했다.
- 열린 #247(이전 #180)은 Kotlin `2.5.0`(최신 안정판, 2026-12-02 게시)을 대상으로 하며 kotlinx-serialization 1.13.0, kotlinx-datetime 0.9.1을 함께 올린다. AGP 9.5.3 + Hilt 2.61 위의 CI(#180: 12-07과 12-21 head `f0d7690`, #247: 12-28 head `d771cbe`, 12-30 로그 확인)에서 `:app:hiltJavaCompileDebug`는 "Provided Metadata instance has version 2.5.0, while maximum supported version is 2.4.0"으로, `:app:lintAnalyzeDebug`는 `InferredThreadDetector` 초기화 오류로 실패했다. 즉 2.5.x는 Hilt와 lint 양쪽에 걸린다.
- Hilt는 2.4.21을 막지 않았다: #180의 PR Coverage(2026-10-26, 11-30)에서 Kotlin 2.4.21 + Hilt 2.60.1이 `hiltJavaCompileDebug`와 유닛 테스트를 통과했다. 예전 제약은 Hilt 2.59.2의 `kotlin-metadata-jvm` 상한(2.3.0) 기준이다. 2.61 + 2.4.x는 직접 빌드하지 않았다(12-07 로그상 2.61이 읽는 상한은 2.4.0). 참고로 `dagger-compiler` POM의 `kotlin-metadata-jvm` 의존은 2.59.2가 2.2.20, 2.60.1이 2.3.21(2026-10-16 조회), 2.61이 2.3.21(2026-12-08 조회)이다.
- AGP는 현재 쓰는 `9.5.3`이 최신 안정판이라(2026-12-27), lint 오류가 풀리는지 시험할 더 높은 안정판은 아직 없다.
- 현재 프로젝트 Kotlin 버전: `2.3.21` (안정적으로 유지)

### 보안 이슈
- OSV 등록 취약점 0건 (2026-12-27, `hilt-android`·`dagger` 2.61)

---

## 3. Coil

### 현황
- **현재 버전**: `3.7.0` (2026-06-22 리포트 시점 `3.4.0`에서 상승, 2026-12-14 Dependabot coil 그룹 업데이트 #230으로 3.6.3 → 3.7.0)
- **최신 안정 버전**: `3.7.0` — **최신**

### 정정 사항
- 2026-06-22 리포트는 "Coil 3.5.0은 Kotlin 2.4.0을 필수로 요구해 즉시 업그레이드 불가"라고 기록했으나, 이후 판에서 3.6.2·3.6.3이 Kotlin 2.3.21과 정상 빌드·동작했고, 현재 **Coil 3.7.0 + Kotlin 2.3.21**도 main CI(디버그·릴리스 빌드, 유닛 테스트)를 통과했다. 정확한 각 버전별 최소 Kotlin 요구사항은 필요 시 Coil 공식 릴리스 노트에서 재확인할 것(이 리포트에서는 실측 결과만 근거로 삼음).

### MovieFinder 영향도
- 메모리 25% / 디스크 50MB 캐시 설정, `@ImageOkHttpClient` Certificate Pinning 적용 등 기존 구성은 코드 변경 없이 빌드된다. 3.7.0에서의 실기기 이미지 로딩은 이번에 확인하지 않았다.

### 보안 이슈
- OSV 등록 취약점 0건 (2026-12-27, `coil`·`coil-network-okhttp` 3.7.0)

---

## 4. Room

### 현황
- **현재 버전**: `2.8.5` (2026-06-22 리포트 시점 `2.8.4`에서 패치 업)
- **최신 2.x 안정 버전**: `2.8.5` — **최신** (`androidx.room:room-runtime` 메타데이터, 2026-12-27)
- **Room 3.x: 정식판이 배포되어 있다.** 3.x는 아티팩트 그룹이 `androidx.room3`로 분리되어 있어 `androidx.room:room-runtime` 메타데이터에는 나타나지 않는다. POM `Last-Modified`는 3.0.0이 2026-07-01, 3.0.3이 2026-09-09다. 2026-12-27 조회에서 최신 정식판은 `3.0.3` 그대로이고, 프리릴리스는 `3.1.0-rc01`(2026-12-18 게시)까지 올라왔다.

### 정정 사항
- 2026-09-16 판은 "Room 3.x: 2026-09-16 기준 Google Maven 메타데이터 재확인 결과 **여전히 stable 미출시**(2.x 계열 최신판까지만 존재)"라고 적었으나, 위 날짜대로 3.0.0 정식판은 그보다 두 달 이상 앞선 2026-07-01부터 있었다. 그 판이 어떤 아티팩트를 조회했는지는 기록이 없어 확인하지 못했다. "2.x 계열 최신판까지만 존재"라는 서술은 `androidx.room` 그룹만 본 결과와 일치하지만, 그렇게 조회했는지는 추정일 뿐이다.

### MovieFinder 영향도
- `MovieDatabase`는 현재 **버전 25** (2026-09-16 판의 24에서 상승 — 2026-09-29 앱 언어 연동 때 한국어 제목 캐시 테이블 `movie_korean_title_cache` 추가)
- `@Dao` 14개 / `@Entity` 15개. 스키마 마이그레이션 객체는 12개(12→13 ~ 23→24)이고 **24→25 Migration은 없다**(자세한 내용은 `ONBOARDING.md` 실수 8 참고)
- `FavoriteMovieDao`/`WatchlistDao`/`WatchHistoryDao`의 `abstract class + @Transaction` 패턴, `withTransaction` 모킹 이슈 등 기존 대응 방식 그대로 유효 (Room 3.x로 옮길 경우 재검토 대상)
- 3.x 이전을 할지는 **미결정**이다. `room3-compiler`·`room3-paging`이 `3.0.3`으로 배포돼 있고 `sqlite-bundled`의 최신 안정판은 `2.7.1`임을 확인했다(저장소의 `2.7.0`은 `tools/codebase-rag`에서만 쓴다). Kotlin 2.3.21·KSP 2.3.16과의 호환성과 API 차이는 조사하지 않았다.

### 보안 이슈
- OSV 등록 취약점 0건 (2026-12-27, `room-runtime` 2.8.5)
- SQLite 기반이므로 SQL Injection 방어는 Room의 파라미터 바인딩으로 이미 처리됨

---

## 5. Android 플랫폼 보안 이슈

> 2026-06-30 리포트(`NETWORK_SECURITY_REPORT.md`)에서 네트워크 계층 보안은 별도로 다루므로, 이 섹션은 2026-06-22 시점 기록을 참고용으로 남긴다. OS 레벨 CVE 최신 현황은 2026-09-16부터 2026-12-27까지의 갱신에서 재조사하지 않았다(범위 밖) — 필요 시 별도 보안 리포트 갱신 시 재확인 권장.

| CVE | 심각도 | 영향 | 패치 |
|---|---|---|---|
| CVE-2025-48595 | High (활발히 악용 중) | Android Framework 정수 오버플로 → 권한 상승 | 2026-06-01 패치 |
| CVE-2026-0006 | Critical (RCE) | Android 16 대상 원격 코드 실행 | 2026-03 패치 |
| CVE-2026-0047 | Critical (EoP) | Framework 권한 상승 | 2026-03 패치 |

**MovieFinder 대응**:
- 앱 자체 취약점 아님. 사용자 기기의 보안 패치 수준에 의존

---

## 6. 업그레이드 로드맵 (2026-12-27 갱신)

### 즉시 가능
- 이 리포트의 대상에는 없음 — Paging/Hilt/Coil/Room(2.x) 모두 최신 안정 버전

### Kotlin 2.4.x 승급 (중장기, lint 블로커 해소 필요)
```toml
# AGP/Lint InferredThreadDetector 초기화 실패(lintAnalyzeDebug 계열)가 해소되거나
# 우회를 검증한 뒤에 진행 (kotlin-stdlib 강제 2.3.21 유지 우회는 2026-10-26 로컬 확인뿐, 기기 미검증)
kotlin = "2.4.x"
```
- 2.5.x는 여기에 더해 Hilt의 메타데이터 상한(2.61 기준 2.4.0)이 올라가야 한다.

### Room 3.x 마이그레이션 (정식판 `3.0.x` 존재 — 착수 여부는 호환성 조사 후 결정)
- 먼저 조사: Kotlin 2.3.21/KSP 2.3.16과의 호환성, 2.x → 3.x API 차이
- 착수한다면: `androidx.room3` artifact 전환, DAO abstract class/`@Transaction` 패턴, 테스트 코드, 스키마 마이그레이션 콜백 일괄 검토
- 24→25 Migration 공백(위 4절)은 3.x 이전 여부와 무관하게 별도로 정리가 필요한 항목이다.

---

*조사 도구: Google Maven / Maven Central maven-metadata.xml 직접 조회(2026-10-16까지와 2026-12-27은 `curl`, 2026-12-08은 Gradle Plugin Portal을 포함해 스크립트) + `gradle/libs.versions.toml` 실측. 게시일은 POM `Last-Modified` 헤더 기준(레지스트리 메타데이터에는 날짜가 없음). 취약점은 2026-12-27 OSV API 조회.*
