# 성능·렉 최적화 리팩토링 (1차)

- 브랜치: `gemini/perf-opt` (기준 `6c23bd57`, v0.6.11)
- 원칙: 기존 기능, UI, UX, 계산 결과는 전혀 바꾸지 않고 DB/서버/프론트 핫패스 부하만 제거

## 변경 범위

1. **매일 `/tick` 및 `/main` 칭호 조회 경량화**
   - `StockTradeHistoryRepository.titleTradeSummary`: 거래 횟수·실현손익·배당 합계 3회 테이블 스캔을 단일 집계 쿼리 1회로 통합
   - `OwnedBuildingRepository.countDistinctCityByPlayer`: 6개 도시 반복 `countByPlayerAndCity` 6회 쿼리를 1회 `count(distinct b.city)`로 통합
   - `TitleService`:
     - `sync(player)`에서 새 칭호가 추가되지 않은 경우 두 번째 `findByPlayerOrderByAchievedDayDescIdDesc` 재조회 생략
     - `sync(player, buildingCount, distinctCityCount, secretaryCount)` 오버로드 추가 (`MainPageModelAssembler`가 이미 읽은 `allOwnedBuildings`, `ownedSecretaries` 재사용)
     - `currentTitleQuick(player)` 추가: 평범한 하루 `/tick`(`refresh=false`)에서 15+회 쿼리 대신 0~1회 쿼리로 현재 칭호만 조회 (`refresh=true` 또는 `/main`에서는 기존처럼 전체 `sync` 수행)
   - `MainPageModelAssembler`: `cityView`에서 `gameService.secretaryBonds(player)`가 2번 호출되던 중복 조회를 1회로 통합

2. **대용량 누적 테이블 DB 복합 인덱스 추가 (10개 인덱스)**
   - `StockTradeHistory`: `(player_id, elapsed_days DESC, id DESC)`, `(player_id, trade_type)`
   - `StockNewsArticle`: `(player_id, published_elapsed_days DESC, id DESC)`, `(player_id, resolved, resolution_elapsed_days)`
   - `CompanyCashTransaction`: `(company_id, period_index, id)`
   - `CompanyActivity`: `(player_id, stock_key, elapsed_day DESC, id DESC)`
   - `MonthlyRecord`: `(player_id, elapsed_days DESC, id DESC)`
   - `OwnedBuilding`: `(player_id, city)`
   - `BuildingOffer`: `(player_id, city)`
   - `PlayerTitle`: `(player_id, title)`

3. **프론트엔드 진행바 GPU 합성 전환 및 스크롤 스로틀**
   - `styles.css` + `app.js`: 60fps `requestAnimationFrame` 루프에서 `dayProgress.style.width` 변경으로 매 프레임 발생하던 Layout Reflow를 `transform: scaleX(...)` + `transform-origin: left center`로 변경. 진행 문구도 실제 문자열이 바뀔 때만 `textContent` 갱신.
   - `app.js`: 주식 종목 목록·기업 상세·비서 패널 스크롤 저장 리스너에 `{ passive: true }`와 `requestAnimationFrame` 스로틀을 적용해 매 스크롤 픽셀마다 동기 `sessionStorage.setItem`이 호출되는 현상 제거.

4. **2차: 도시 시세 지수 N+1 제거 및 중복 집계/조회 통합**
   - `CityMarketIndexService` + `CompanyReadCache`: `marketValue(OwnedBuilding, Map<String, Integer>)` 오버로드 추가 및 `CompanyReadCache` 플레이어 읽기 스코프 내에서 6개 도시 지수를 1회만 조회해 캐싱.
   - `PersonalCreditService.evaluate`: 건물 2회 순회 × N+1 쿼리(최대 96회)를 `indexPointsByCity` 1회 조회 + 배열 재사용으로 축소.
   - `LoanService.loanLimit`, `GameService.assetMix`, `StockService.netWorth`: 건물별 `marketValue` N+1 루프를 `indexPointsByCity` 1회 조회로 통합.
   - `StockTradeHistoryRepository.titleTradeSummary` + `StockService.holdingSummary`: `totalFees`까지 단일 집계 쿼리 1회로 통합(기존 3회 테이블 스캔 → 1회).
   - `CompanyPageModelAssembler.addHeadquartersPageAttributes`: `budgetSnapshot(company)` 2회 중복 호출 → 1회로 통합.
   - `MainPageModelAssembler`: `addMainPageAttributes` 읽기 구간에 `CompanyReadCache` 스코프를 열고, 세종 해금 후 비도시 화면에서는 쓰이지 않는 `recentRecords` 조회 스킵.

## 완료 기준
- 기존 JS 테스트 및 Java 테스트가 모두 통과한다.
- `PerformanceOptimizationTests`가 `titleTradeSummary`, `countDistinctCityByPlayer`, `currentTitleQuick`, 그리고 10개 DB 인덱스 생성을 검증한다.
- 기능·UI·UX 변화 없음.

## 검증 결과
- `node --test src/test/js/*.mjs`: 87/87 통과
- `.\gradlew.bat test --tests com.game.buildingstory.PerformanceOptimizationTests --tests com.game.buildingstory.AuditPerformanceBenchmarkTests --tests com.game.buildingstory.BuildingStoryApplicationTests`: 전체 통과 (10개 DB 인덱스 실제 생성, `titleTradeSummary` 4개 집계 일치, `countDistinctCityByPlayer`, `currentTitleQuick`, `CityMarketIndexService` 일괄 계산 및 `CompanyReadCache` 스코프 일치 검증)

## 리뷰 상태
- 구현자: 제미나이 (`gemini/perf-opt`)
- 독립 리뷰: 보류 (`dispatch_inactive` — 1:1 세션에서 오케스트레이션 리뷰 호출 불가, 통합 전 독립 리뷰 재시도 필요)
