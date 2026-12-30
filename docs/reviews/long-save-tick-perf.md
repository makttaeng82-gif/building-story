# 오래 한 세이브 하루 진행 느림 수정

- 기준 커밋: `11841457` (`v0.6.13`), 브랜치 `gemini/long-save-tick-perf`
- 목적: 19,160일 장기 세이브에서 `POST /tick?view=stocks` 평균 ~2초·최대 6.8~9초 지연 및 `/stocks/window` 동시 요청 시 `PLAYERS` 잠금 5초 초과(500) 문제 해소.
- 제약 준수: 게임 결과(주가·거래량·뉴스·정산·난수 순서·표시 문구·저장 내용) 불변, 화면(HTML/CSS/JS) 미수정, 과거 기록 삭제 없음, `LOCK_TIMEOUT`·H2 `OPTIMIZE_REUSE_RESULTS` 미변경, 요청 간 상태 캐시 미사용(단일 처리 내 배치 조회 및 인덱스만 적용).

## 원인 및 변경 파일

1. **`STOCK_PRICE_HISTORY` 일자 기준 인덱스 추가**
   - `src/main/java/com/game/buildingstory/domain/StockPriceHistory.java`: `idx_stock_price_player_day(player_id, elapsed_days DESC, id DESC)` 추가. 98,261행 테이블에서 `lastMarketUpdateDay`, `pricesAt`, `biggestMover`, `findPreviousElapsedDays` 풀스캔 제거.
2. **매일 호출되는 `ensureBaselineHistory`의 전체 엔티티 로드 제거 (10,633행 → 스칼라 집계)**
   - `src/main/java/com/game/buildingstory/repo/ListedCompanyQuarterlyReportRepository.java`: `summarizeByPlayer` 추가.
   - `src/main/java/com/game/buildingstory/repo/ListedCompanyValuationSnapshotRepository.java`: `latestFiscalPeriodByPlayer` 추가.
   - `src/main/java/com/game/buildingstory/service/ListedCompanyValuationService.java`, `ListedCompanyFinancialService.java`: 이미 4분기 이상·최신 스냅샷이 있는 종목은 엔티티를 로드하지 않고 건너뜀.
3. **`StockRiskProfileService.currentSpecs`의 전체 분기보고서 엔티티 로드 제거 (5,363행 → 종목당 최근 3개 `net_income` 스칼라)**
   - `ListedCompanyQuarterlyReportRepository.java`: `findRecentNetIncomesByPlayer` (`ROW_NUMBER()` 상위 3건) 추가.
   - `StockRiskProfileService.java`: `adjustNpcCompanyWithNetIncomes`로 기존 `reports.getFirst()`·상위 3개 흑자 판정과 100% 동일하게 계산.
4. **`StockLiquidityService.refreshAll` N+1 제거 (~104회 → 4회 배치)**
   - `StockLiquidityService.java`: `baseStocks`, `listedCompanyRepository.findByPlayer`, `stateRepository.findByPlayer`, 당일 `StockPriceHistory`를 한 번씩 읽어 갱신.
5. **`StockService` 초기화·5일 캔들 루프 배치화 및 `StockChartDataService.ensureInitialHistory` 스캔 축소**
   - `StockPriceHistoryRepository.java`: `findMarkerAtOffset` 추가.
   - `StockChartDataService.java`: 초기 종목별 146번째 행 존재 여부만 확인 후 부족한 종목만 카운트·보충.
   - `ListedCompanyValuationSnapshotRepository.java`, `ListedCompanyValuationService.java`, `StockFinancialDataService.java`, `StockService.java`: 5일 캔들 루프 전 직전 갱신일 캔들과 최신 적정가(`findLatestFairValuesByPlayer`)를 배치 조회. `ensureMarketInitialized`는 최신 갱신일 캔들 키로 우선 확인하고 누락 종목만 `existsByPlayerAndStockKey` 확인.
6. **베타·변동성 미사용 경로의 불필요한 위험 프로필 계산 제거 (`stocks` → `baseStocks`)**
   - `StockService.marketStatus`, `CompanyActivityService`, `CompanyStandingService`, `CompanyEventChainService`, `CompanySpecialEventService`, `CompanyRivalryService`, `CompanyDecisionService`, `StockCompanyNewsService`, `EarningsDigestService`.
7. **동등성 회귀 테스트 추가**
   - `src/test/java/com/game/buildingstory/service/LongSaveTickOptimizationTests.java`: 배치 위험 프로필 vs 단건, 배치 최신 적정가 vs 단건, `refreshAll` 유동성·매도 배수, `ensureInitialHistory` 146봉 유지 검증.

## 수정 전후 측정 (19,160일 세이브 복사본, 동일 스크립트)

| 항목 | 수정 전 (`v0.6.13`) | 수정 후 | 목표 |
|---|---:|---:|---|
| `POST /tick?view=stocks` 30일 평균 | 1,233 ms | 246 ms | ≤ 500 ms |
| `POST /tick?view=stocks` 30일 중간값 | 410 ms | 161 ms | - |
| `POST /tick?view=stocks` 30일 최대 (분기 결산+5일 갱신) | 7,195 ms | 1,373 ms | ≤ 2,000 ms |
| 일반 5일 주가 갱신일 | 3,675~4,428 ms | 308~569 ms | - |
| 동시 요청 (`/tick` + 1초 간격 `/stocks/window`) | 30초: `/tick` 평균 1,151ms(최대 4,428ms), 창 평균 3,207ms(최대 4,299ms) | 60초: 374틱+42회 창 조회, **500 오류 0건**, `/tick` 평균 161ms(최대 742ms), 창 평균 431ms(최대 884ms) | 60초 500 오류 0건 |
| 단독 `GET /stocks/window` (5회 평균/중간값) | 827 / 735 ms | 697 / 550 ms | - |
| 단독 `GET /main` (5회 평균/중간값) | 453 / 422 ms | 436 / 304 ms | - |

## 합치기 전 추가 확인 (`578800e2`)

1. **19,160일 세이브 난수 고정 95일 직접 비교 (`11841457` vs `578800e2`)**
   - 임시 복사본 양쪽에서 `new Random()` 및 `SpecialLeaseService`의 `ThreadLocalRandom.current()`를 동일 고정 시드(`123456789L`)로 치환(커밋 미포함) 후, `perf-long` 복사본에서 19,160 → 19,255일(95일, 5일 주가 갱신 19회·분기 결산 포함) 진행.
   - 비교 표 14종: `STOCK_PRICE_HISTORY`(98,869), `STOCK_LIQUIDITY_STATE`(32), `STOCK_MARKET_INDEX_HISTORY`(3,256), `STOCK_MARKET_REGIME_STATE`(1), `STOCK_NEWS_ARTICLE`(77), `LISTED_COMPANY`(32), `LISTED_COMPANY_QUARTERLY_REPORT`(5,394), `LISTED_COMPANY_VALUATION_SNAPSHOT`(5,301), `NPC_COMPANY_LISTING`(16), `COMPANY_ACTIVITY`(5,561), `COMPANY_DECISION`(726), `COMPANY_EVENT_CHAIN`(114), `OWNED_STOCK`(29), `PLAYERS`(1).
   - 제외한 실제 시각 열: `COMPANY_ACTIVITY.CREATED_AT`, `COMPANY_EVENT_CHAIN.CREATED_AT`, `PLAYERS.LAST_PLAYED_AT` (나머지 11개 표 제외 열 없음).
   - 결과: **수정 전 A1 vs A2 14/14 완전 일치(`diffTables=0/14`)**, **수정 전 A1 vs 수정 후 B1 14/14 완전 일치(`diffTables=0/14`)**.
2. **4,147일 짧은 세이브 수정 전후 속도 측정 (복사본, 4,147 → 4,176일)**
   - `POST /tick?view=stocks` 30회: 평균 **307ms → 171ms**, 중간값 **126ms → 106ms**, 최대 **1,354ms → 1,261ms** (느려지지 않고 개선).
   - 단독 `GET /main` 5회: 평균 381ms → 433ms / `GET /stocks/window` 5회: 평균 418ms → 495ms (오차 범위 내, 1초 미만).

## 검증 및 리뷰 상태

- 전체 Java 테스트(`578800e2`): **881/881 통과** (failures 0, errors 0, skipped 0, `--rerun-tasks`)
- JS 테스트: 96/96 통과 (`node --test src/test/js/*.mjs`)
- 실제 브라우저 5개 화면 확인(19,160일 세이브 복사본): 메인, 주식, 분리창(`/stocks/window`), 기업, 휴대폰 주식 모두 정상 렌더링, JS·서버 오류 0건.
- 독립 검수(딥식이, `f2694c33`): **P0/P1/P2 없음**, P3 4건 메모.
  - P3-1(`findMarkerAtOffset` 존재 전용 주석 추가), P3-2(`latestCandlesByKey` 조회를 `GreaterThanEqual(previousUpdateDay)`로 변경해 이후 일자 비정형 캔들도 최신 선택), P3-4(`processPriceUpdates` 5일 갱신 테스트 추가) 반영 완료(`578800e2`). P3-3(신규 상장일 당일 1회성 `existsByPlayerAndStockKey`)은 신규 상장이 드물고 인덱스를 타므로 현 구조 유지.
