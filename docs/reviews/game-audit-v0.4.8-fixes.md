# 건물주이야기 v0.4.8 전체 점검 후속 수정 및 검증 기록

- 기준 문서: `docs/reviews/game-audit-v0.4.8.md`
- 기준 커밋: `58fd350` (`codex/economy-rebalance`)
- 작업 저장소: `D:/codex/gameproject`
- 구현자: Gemini (Antigravity)
- 리뷰 상태: **DeepSeek-V4.1-Flash 독립 검수 완료 및 지적 사항 반영 완료** (`orca_session_id:b51c5bf6-b1e6-422a-8ad9-bcca7366b436`)
- 배포 여부: 미배포 (별도 요청 시 진행)

---

## 1. 구현 내역 요약

### P1 (데이터 정합성 및 치명 오류)

1. **동시 기부 불일치 수정** (`ShopService.java`)
   - `ShopService.donate`의 플레이어 조회를 `findById`에서 `findByIdForUpdate`로 변경해 다른 구매 메서드(`buyLuxuryItem`, `buyGiftItem`, `giveGiftToSecretary`)와 동일한 쓰기 잠금을 적용했습니다.
   - 검증: `AuditV048RegressionTests.p1_concurrentDonationsSerializeAndKeepCashReputationAndRecordsConsistent` — 2개 스레드 동시 30만원 기부 시 최종 현금 3,140만원, 누적 기부 60만원, 평판 +2, 기부 내역 2건의 잔액이 각각 3,170만원·3,140만원으로 직렬화됨을 확인했습니다.
2. **기업 설립·창업팀 화면 입력 초기화 수정** (`GameController.java`, `app.js`)
   - `/tick?view=company`가 주가 갱신만으로 전체 새로고침(`refresh=true`)을 유발하지 않도록 수정하고, `app.js`의 `advanceDay()`에서 `view === "company"`도 일반 날짜에 `applySoftTick`을 사용하도록 변경했습니다.
   - `setupCompanyPreparation()`, `setupCompanyHiring()`에 `sessionStorage` 기반 입력 초안 보존/복원(회사명·서비스명·출자금·창업팀 체크박스)을 추가해 월초 정산 등으로 전체 새로고침이 발생해도 입력이 유지되고, 폼 제출 시 초안이 정리되도록 했습니다.
   - 검증: `AuditV048RegressionTests.p1_companyViewNormalDayTickUsesSoftTickWithoutFullReload` — 일반 날짜 진행 시 `refresh=false` 반환 확인.
3. **만료 매물 구매 HTTP 500 수정** (`BuildingTradeService.java`)
   - `buyOffer`에서 `offerRepository.findById(offerId).orElseThrow()` 대신 존재 여부를 확인해 만료된 매물이면 예외 없이 `"매물 가격이 갱신되었습니다 · 최신 목록에서 다시 선택해 주세요"` 메시지를 반환하고 최신 목록(`/main`)으로 302 리다이렉트되도록 수정했습니다.
   - 검증: `AuditV048RegressionTests.p1_expiredOfferBuyReturnsRedirectWithRefreshNoticeForCashAndLoan` — 현금·대출 구매 모두 302 리다이렉트, 갱신 안내 표시, 현금·보유 건물·대출 무변동 확인.

### P2 (거래·알림·표시·패치노트)

4. **주식 주문 예상 체결가·총비용 서버 기준 일치** (`StockService.java`, `GameService.java`, `GameController.java`, `app.js`, `stock-enhancements.js`, `main-stock-panel.html`)
   - `GET /stocks/{stockKey}/order-preview?side=buy|sell&quantity=N` read-only API를 추가해 `StockLiquidityService.preview`와 동일한 가격 영향·수수료 0.3% 기반 예상 평균 체결가/총비용을 계산합니다.
   - `app.js`와 `stock-enhancements.js`가 서버 프리뷰 값을 반영해 매수/매도 예상 금액, 수수료, 예상 평단가, 예상 수익률·손익, 예상 실현손익을 표시하도록 연결하고 화면 안내 문구를 일치시켰습니다.
   - 검증: `AuditV048RegressionTests.p2_stockOrderPreviewMatchesActualExecutionForOneShareLargeBuyAndPartialSell` — 1주 매수, 대량 매수(가격 영향 구간), 부분 매도 모두 실제 체결 `StockTradeHistory`의 평균가·거래대금·수수료·정산액과 1원 단위 일치 확인.
5. **속보·매물판 갱신일 및 날짜 카운트다운 동기화** (`MainPageModelAssembler.java`, `GameController.java`, `main.html`, `main-city-panel.html`, `app.js`)
   - `/tick`의 `marketCountdown`을 모든 뷰(`city`, `stocks`, `company`)의 soft-tick 응답에 포함했습니다.
   - 속보의 매물 갱신(`data-ticker-countdown="market"`), 특수임대 제안·재개발 속보(`data-ticker-countdown="day"`), 상단/도시 패널 퇴사 가능일(`data-resign-target-day`)을 `applySoftTick`에서 함께 갱신하고, 만료일 도달 시 전체 새로고침으로 전환하도록 동기화했습니다.
6. **예약 주문 알림 파서 통합 필터링** (`StockLimitOrderService.java`, `game-toasts.js`, `src/test/js/game-toasts.test.mjs`)
   - 예약 체결·일부 체결·미체결(취소) 메시지를 주문 단위로 묶어 생성하고, `game-toasts.js`에 기존 ` · ` 구분 형식까지 묶어 처리하는 `groupLimitOrderParts`를 추가했습니다.
   - 중요 모드에서 일부 체결의 종목·방향·수량·잔량이 통째로 강조(`highlight`)되고, 직접 설정 모드에서 미체결 취소 사유가 `warnings`로 분리되지 않고 `stock-orders`로 유지되며, 동시 다건 체결 시 주문별로 분리되도록 수정했습니다.
   - 검증: `src/test/js/game-toasts.test.mjs` 신규 테스트 통과.
7. **예약 매수 유동성 소진 vs 예수금 부족 정책 구분** (`StockService.java`, `StockLimitOrderService.java`, `main-stock-panel.html`)
   - `StockService.buyLimitCapacity`로 지분 한도(20%)·유동성·예수금 가능 수량을 분리했습니다.
   - 예약 매수에서 **유동성 소진**은 예약 매도와 동일하게 취소하지 않고 대기하며, **예수금 부족** 및 **매집 한도 초과**만 취소하도록 통일하고 안내 문구를 일치시켰습니다.
   - 검증: `AuditV048RegressionTests.p2_buyLimitOrderWaitsOnExhaustedLiquidityAndCancelsOnInsufficientCash`.
8. **패치노트 모달 v0.4.8 동기화** (`patch-notes-modal.js`)
   - `CURRENT_PATCH_NOTES.version`을 `v0.4.8`로 갱신하고 `docs/RELEASE_NOTES_v0.4.8.md` 기준으로 요약 내용을 반영했습니다.
   - 검증: `AuditV048RegressionTests.p2_patchNotesModalVersionMatchesAppVersionAndHelpDistinguishesCorporatePayroll`에서 `LocalGameUpdater.currentVersion()`과 `patch-notes-modal.js` 버전 일치 검증.

### P3 (도움말)

9. **도움말 비서 급여·숙련도 설명 보완** (`info.html`)
   - 숙련도 성장 경로에 **실무 교육**을 추가했습니다.
   - 비서 월급 지급일(개인 고용·법인 설립 준비: 매월 15일 / 운영 중인 법인: 매월 1일 기업 월초 정산 일괄 지급)과 미지급 계약 종료 조건(개인 고용에만 2개월 연속 미지급 시 계약 종료 적용)을 구분해 명시했습니다.

---

## 2. 성능 개선 내역 및 전후 측정 비교

### 최적화 적용 내용

1. **종목별 N+1 배치화 및 중복 초기화 제거**
   - `StockRiskProfileService.currentSpecs` 배치 조회 추가 (상장사 1회 + 분기 보고서 1회로 15개 이상 종목 N+1 제거).
   - `StockUniverseService.baseStocks` 분리로 초기화 경로에서 불필요한 리스크 프로파일/분기보고서 조회 제거.
   - `ListedCompanyService.ensureCompaniesInitialized`, `ListedCompanyFinancialService.ensureBaselineHistory`, `StockChartDataService.ensureInitialHistory`, `StockLiquidityService.ensureInitialized`, `StockService.ensureMarketInitialized`의 종목별 루프 조회를 배치 조회로 통합.
   - `GameService.orderStock`에서 `buyStockResult`/`sellStockResult`와 중복되던 `ensureMarketInitialized` 호출 제거.
2. **메인 화면 요청 내 데이터 공유 및 뷰별 분리** (`MainPageModelAssembler.java`, `ShopService.java`, `BuildingTradeService.java`, `main-info-grid.html`, `main-market.html`)
   - 주식 화면에서 조회한 `stockQuotes`, `stockNewsArticles`, `activeNpcIpo`, `stockLimitOrders`를 속보(`buildNewsTickerItems`)와 공유하고 `selectedStockLimitOrders`, `stockSpecs`를 메모리에서 파생.
   - `allOwnedBuildings`, `ownedSecretaries`, `propertyManagers`를 요청당 1회 조회해 현재 도시 건물·배치 비서·수리 대기 수 등을 메모리에서 파생.
   - 명품 보유 여부, 선물 보유 수량, 매물 구매 쿨타임을 배치 맵으로 조회해 템플릿 루프 N+1 제거.
   - 비도시 화면(`stocks`, `company`)에서는 도시 전용 데이터(관리직원, 비서 임차인 이벤트, 명품/선물 보유 조회, 도시 이벤트/경매 등) 조회를 생략.

### 개선 전후 비교 (격리 H2 인메모리 DB, 동일 계정·시드·종목 `bytecore`, Hibernate Statistics)

> 측정 클래스: `src/test/java/com/game/buildingstory/AuditPerformanceBenchmarkTests.java` (워밍업 3회 후 15회 반복, 주문은 10회 반복)

| 구간 | 개선 전 SQL | 개선 후 SQL | SQL 변화 | 개선 전 p50 / p95 | 개선 후 p50 / p95 |
|---|---:|---:|---:|---:|---:|
| 신규 도시 재방문 (해금 전) | 103 | 66 | -35.9% | 161.89 / 271.88ms | 133.68 / 276.40ms |
| 매물만 갱신 (`/market/current`) | 8 | 5 | -37.5% | 13.52 / 16.71ms | 11.01 / 14.60ms |
| 주식 최초 진입 (초기화 포함) | 2,751 | 2,517 | -8.5% | 1,222.68ms (1회) | 1,139.32ms (1회) |
| 주식 재방문 (`bytecore`) | 403 | 123 | -69.5% | 178.71 / 226.79ms | 152.17 / 184.53ms |
| 기업 설립 화면 재방문 | 131 | 51 | -61.1% | 46.29 / 65.12ms | 52.56 / 83.45ms |
| 바이트코어 매수 (`POST /stocks/bytecore/buy`) | 190 | 16 | -91.6% | 33.21 / 50.62ms | 12.77 / 21.73ms |
| 바이트코어 매수 JSON (`POST /stocks/bytecore/order`) | 369 | 20 | -94.6% | 57.77 / 76.63ms | 10.00 / 14.53ms |

---

## 2-1. 추가 개별 개선 내역 (2차 반영)

1. **[P1 · 동시성 잠금 & 멱등성]**
   - `EventFlowService.completeEvent`, `cancelEvent`, `resign`: `findByIdForUpdate` 적용, 미존재·이미 완료된 이벤트 멱등 반환(500 방지), 활성 `RESIGN_CONFIRM` 중복 생성 차단.
   - `SecretaryOperationsService.hireFirstSecretary`, `hireSecretary`, `assignSecretary`, `unassignSecretary` 및 `PropertyManagementService.hire`: `findByIdForUpdate` 적용, 미존재 비서 ID 안전 메시지 반환.
   - `MainPageModelAssembler.propertyManagersByCity`: `Collectors.toMap` 병합 함수 추가.
2. **[P2 · 만료/미존재 ID 500 방어]**
   - `AuctionService`, `CompanyCustomerContractService`, `CompanyShortTermProjectService`, `CompanyFinanceService`, `CompanyWorkforceService`의 사용자 요청 `findById().orElseThrow()`를 `Optional` 안전 처리로 변경.
3. **[P2 · 성능 2차 최적화]**
   - `CityMarketIndexService.indexPointsByCity` 배치 조회 추가 및 `MainPageModelAssembler.buildNewsTickerItems` 적용.
   - `StockLiquidityService.hasState` 기반 주문 경로(`buyStockResult`, `buyMaxStockResult`, `sellStockResult`) Fast-Path 적용 → 바이트코어 매수 SQL 16건(-91.6%), JSON 주문 SQL 20건(-94.6%).
4. **[P3 · 패치노트 안전성]**
   - `patch-notes-modal.js`에서 `window.openBuildingStoryPatchNotes` 수동 열기 함수 등록을 버전 체크 이전으로 분리.

---

## 3. 회귀 검사 결과

- **JavaScript 단위 테스트** (`node --test src/test/js/game-toasts.test.mjs src/test/js/app-ui.test.mjs`): **8 / 8 통과**
- **신규 감사 회귀 테스트** (`AuditV048RegressionTests`): **6 / 6 통과**
- **성능 벤치마크 테스트** (`AuditPerformanceBenchmarkTests`): **통과**
- **전체 Gradle 테스트** (`./gradlew test`): 총 **416건** 실행
  - 1차 전체 실행에서 413건 통과, 3건 실패:
    1. `StockUniverseServiceTests.addsPlayerCompanyOnlyAfterListingIsComplete`: 신규 배치 메서드 `currentSpecs` 모킹 누락 → 테스트 스텁 추가 후 **통과**
    2. `StockCompanyNewsBalanceTests.pairedNewsScenariosKeepQuarterlyFinancesBalancedWithoutAmplifyingAverageMoves`: 미저장 엔티티 `getId() == null` 그룹핑 및 신규 배치 리포지토리 메서드 모킹 누락 → `getStockKey()` 기준 그룹핑으로 변경 및 스텁 추가 후 **통과**
    3. `BuildingStoryApplicationTests.confirmedStockIndustryNewsIsStoredAndAffectsForecastAndNextPriceUpdate`: `processPriceUpdates` 난수 변동성으로 인한 기존 비결정적 실패 → 단독 재실행 **통과** (독립 검수에서도 전체 실행 시 기존 비결정적 테스트 1건씩 간헐 실패·단독 통과가 재현됨)
  - 수정 후 대상 테스트 스위트(`StockUniverseServiceTests`, `StockCompanyNewsBalanceTests`, `AuditV048RegressionTests`, `AuditPerformanceBenchmarkTests`) 일괄 재실행 **통과**

---

## 3-1. 독립 리뷰 결과 및 반영 내역 (DeepSeek-V4.1-Flash)

| 심각도 | 지적 내용 | 반영 여부 및 조치 |
|---|---|---|
| **P2 (신규 회귀)** | `MainPageModelAssembler`에서 `totalMonthlyRent`와 `loanRemainingRepayment`가 비도시 뷰(`stocks`, `company`)에서 `0`으로 설정되어 `main.html` 상단바 대출/월세 합계가 `0원`으로 표시됨 | **반영 완료**: `loanRemainingRepayment`는 이미 조회한 `loans`에서 메모리 합산(추가 SQL 0)으로 전 뷰 제공, `totalMonthlyRent`는 `!companyView`에서 제공. `AuditV048RegressionTests.reviewFix_nonCityViewsKeepTopBarLoanAndMonthlyRentValues` 회귀 테스트 추가 |
| **P3** | `StockLimitOrderService`에서 유동성 0 대기가 예수금 부족 취소보다 먼저 평가되어 유동성·예수금이 동시에 0이면 취소되지 않음 | **반영 완료**: `StockService.BuyLimitCapacity`에 `canAffordOneShare`를 추가하고 유동성 대기 전에 예수금 부족을 먼저 검사해 즉시 취소되도록 수정 및 테스트 보강 |
| **P3** | `MainPageModelAssembler`에서 비도시 뷰 `activeEvent` null 처리 의도 확인 | **확인(기존 의도 유지)**: `GameController.main` 150~154행의 기존 동작("주식·기업 화면에서는 도시 이벤트/경매 모달을 즉시 띄우지 않는다")과 동일 |
| **P3** | 문서의 전체 테스트 "전건 통과" 표현 보정 | **반영 완료**: 전체 실행 시 기존 비결정적 테스트 간헐 실패 및 단독 재실행 통과 사실을 정확히 구분해 기록 |
| **참고** | 기업 soft tick에서 `companyTopMetrics`(법인 자금) 갱신, P1-2 초안 보존·P2-5 브라우저 자동 테스트 부재 | **잔여 항목 기록**: 일반 날짜에는 법인 월초 정산이 발생하지 않아 `companyTopMetrics` 변동이 없으며(월초 정산 시 전체 갱신), 브라우저 E2E 항목은 잔여 검증 범위로 유지 |

### 2차 독립 검수 결과 (DeepSeek-V4.1-Flash)

- **결과**: 1차 지적 2건 해소 확인, 2차 개선 7개 항목 확인, **신규 P1/P2 없음**.
- **검증**: `AuditV048RegressionTests` 9/9, `AuditPerformanceBenchmarkTests` 통과, `node --test` 8/8 통과. (전체 `gradlew test` 419건 실행 시 기존 비결정적 테스트 1건 간헐 실패·단독/조합 재실행 통과 재확인)
- **참고 P3 메모**:
  - `StockLimitOrderService`: 미존재/상장폐지 종목이 `capacity (0,0,0,false)`로 반환될 때 "일반시장 매집 한도 초과" 문구로 취소될 여지
  - `StockService.orderPreview`: 정상 UI 경로 외 시장 미초기화 상태에서 API 직접 호출 시 `requireCompany` 예외 가능성
  - `StockLiquidityService.hasState` Fast-Path는 유동성 상태가 존재하면 가격 이력도 존재한다는 전제
  - `totalMonthlyRent`는 `stocks` 뷰 정합성 복구에 따라 쿼리 1회 유지

---

## 4. 잔여 사항 및 미검증 범위

- **실제 브라우저(Chrome) 시각/E2E 확인**: 1배속·2배속 기업 설립 입력 보존 및 창업팀 체크박스 유지, 패치노트 모달 최초 진입/재접속 동작, 특수임대 제안/재개발 속보의 브라우저 실측은 단위·통합 테스트 수준으로 검증했으며 실제 브라우저 세션에서의 육안 점검은 미수행 상태입니다.
- **독립 리뷰**: `AGENTS.md` 및 `docs/reviews/README.md` 절차에 따라 구현 외 독립 리뷰어 검토가 필요하나, Codex가 인계 후 종료되어 현재 독립 리뷰어 대기 상태입니다.
- **기존 세이브 및 배포**: 기존 `./data/building-story` 세이브 DB는 수정하지 않았으며, 배포(패키징/릴리즈)는 별도 요청 시 진행합니다.
