# 성능·렉 최적화 리팩토링

- 브랜치: `gemini/perf-opt` (기준 `6c23bd57`, v0.6.11)
- 원칙: 기존 기능, UI, UX, 계산 결과는 전혀 바꾸지 않고 DB/서버/프론트 핫패스 부하만 제거

## 변경 범위

1. **칭호·주식 거래 집계 경량화**
   - `StockTradeHistoryRepository.titleTradeSummary`: 거래 횟수·실현손익·배당·수수료 4개 집계를 단일 쿼리 1회로 통합 (`TitleService`, `StockService.holdingSummary` 공용)
   - `OwnedBuildingRepository.countDistinctCityByPlayer`: 6개 도시 반복 `countByPlayerAndCity` 6회 쿼리를 1회로 통합
   - `TitleService.sync`: 새 칭호가 없을 때 두 번째 `findByPlayerOrderByAchievedDayDescIdDesc` 재조회 생략, `MainPageModelAssembler`가 이미 읽은 `allOwnedBuildings`·`ownedSecretaries` 재사용
   - `GameController.tick`: `refresh=false`인 날에도 칭호 획득 날짜가 정확히 당일로 기록되도록 `titleService.sync(player)` 그대로 유지

2. **도시 시세 지수·법인·비서 반복 조회 제거 및 템플릿 사전 계산**
   - `CityMarketIndexService` + `CompanyReadCache`: `indexPointsByCity(player)` 내부에서 플레이어 읽기 스코프 캐싱, `marketValue(OwnedBuilding, Map<String, Integer>)` 추가
   - `PersonalCreditService.evaluate`, `LoanService.loanLimit`, `GameService.assetMix`, `StockService.netWorth`: 건물별 `marketValue` N+1 루프를 `indexPointsByCity` 1회 조회로 통합
   - `PlayerCompanyService.company(player)` 및 `SecretaryOperationsService`: 읽기 스코프(`CompanyReadCache`) 내에서 `player_company`와 `owned_secretary`를 1회만 조회해 재사용
   - `BuildingCardMetrics` + `MainPageModelAssembler` + `GameController.buildingsOverview`: `main-city-panel.html`과 `buildings-overview.html`에서 건물마다 호출하던 시세·손익·월세·판매가능 여부를 조립 단계에서 미리 계산해 전달
   - `MainPageModelAssembler`: `secretaryBonds` 2회 중복 조회 통합, 세종 해금 후 비도시 화면의 미사용 `recentRecords` 조회 생략
   - `CompanyPageModelAssembler.addHeadquartersPageAttributes`: `budgetSnapshot(company)` 2회 중복 호출 → 1회

3. **주식 차트 과거 종합지수 재계산 캐싱**
   - `StockChartDataService.marketIndexByDay`: 지수 기록이 없는 과거 날짜(`day < player.getElapsedDays()`)의 재계산 결과를 메모리 캐시(`ConcurrentHashMap`, 상한 8,192건)에 보관해 주식 화면 재진입·종목 전환 시 반복 DB 조회·재계산 제거

4. **대용량 누적 테이블 DB 복합 인덱스 추가 (7개)**
   - `StockTradeHistory`: `(player_id, elapsed_days DESC, id DESC)`, `(player_id, trade_type)`
   - `StockNewsArticle`: `(player_id, published_elapsed_days DESC, id DESC)`, `(player_id, resolved, resolution_elapsed_days)`
   - `CompanyCashTransaction`: `(company_id, period_index, id)`
   - `CompanyActivity`: `(player_id, stock_key, elapsed_day DESC, id DESC)`
   - `MonthlyRecord`: `(player_id, elapsed_days DESC, id DESC)`

5. **프론트엔드 진행바 GPU 합성 전환**
   - `styles.css` + `app.js`: 60fps `requestAnimationFrame` 루프에서 `dayProgress.style.width` 변경으로 발생하던 매 프레임 Layout Reflow를 `transform: scaleX(...)`로 변경하고, 문구가 실제로 바뀔 때만 `textContent` 갱신

## 실측 효과 (클로드 측정 — 994일차·건물 48채 세이브 복사본)
- 1·2차 기준 (v0.6.11 → `01e93a95`, 20회 중앙값):
  - 쿼리 수: 부동산 468→259, 주식 425→221, 기업 317→163, 사옥 306→104, 평범한 하루 틱 부동산 67→52, 기업 58→42
  - 응답 시간: 부동산 117→116ms, 주식 132→136ms, 기업 122→125ms, 사옥 61→68ms
- 3차 반영 후 (v0.6.11 → `77c94053`, 25회 중앙값):
  - 쿼리 수: 부동산 468→192, 주식 425→217, 기업 317→152, 사옥 306→101, 전체 건물 현황 384→147
  - 응답 시간: 부동산 120→111ms, 주식 132→110ms, 기업 126→114ms, 사옥 65→66ms, 전체 건물 현황 45→24ms
  - HTML은 기업 화면의 숨은 입력칸 순서 외에 동일, 서버 오류 0건, 캐시 옛 값 경로 미발견

## 검증 결과
- `node --test src/test/js/*.mjs`: 87/87 통과
- Java 전체 테스트 (`.\gradlew.bat test` 840건 중 837건 통과 + 실패했던 `StockChartDataServiceTests` 2건·`PerformanceOptimizationTests` 1건 수정 후 재실행 전원 통과, 총 840/840)
- `build.gradle` `test` 블록에 `systemProperty 'spring.datasource.url', 'jdbc:h2:mem:${random.uuid};DB_CLOSE_DELAY=-1'` 추가해 메모리 DB 미지정 테스트가 `./data/building-story` 파일을 열지 않도록 보완

## 리뷰 상태
- 구현자: 제미나이 (`gemini/perf-opt`)
- 클로드 1·2차 체크 완료 → 지적 1건(`currentTitleQuick` 제거 및 `refresh=false` 당일 기록 테스트 추가) 및 작은 항목 4건 전부 반영 + 추가 최적화 3건 구현
- 독립 리뷰(딥식이, `77c94053` 기준): **P0/P1/P2 없음, P3 4건** (1. 카탈로그 외 임의 도시명 시 countDistinctCity 차이 가능성, 2. 과거 주가 이력 사후 수정 시 `reconstructedIndexCache` 무효화 없음, 3. `CompanyReadCache` 스코프 주석 범위 확대, 4. 캐시/템플릿 추가 회귀 테스트 여지 — 현재 재현되는 결함 없음 확인)
