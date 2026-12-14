# 기업 컨텐츠 고도화 및 안정성 개선 보고서

- **기준 저장소**: `D:/codex/gameproject` (`codex/economy-rebalance`, 기존 미배포 수정 보존)
- **목표**: 기업 컨텐츠의 버그·안정성(Track C), 시각화·분석(Track A), 상장 후 엔드게임 & CEO 경영 딜레마(Track B) 보강을 **UI 깔끔함·렉 제로·다크/라이트 테마 호환·편의성** 기준으로 구현 및 검증

---

## 1. 구현 내역

### Track C — 안정성 및 테마 일관성 보강
1. **미존재 ID 500 예외 방어**:
   - `CompanyShortTermProjectService.resolveRisk`: `findById().orElseThrow()` → Optional 안전 처리.
   - `CompanyNewsService.markRead`: `findById().orElse(null)` + 소유 기업 검증, 미존재/타 기업 ID 시 `false` 반환.
2. **다크/라이트 테마 CSS 변수 통일**:
   - `company.css`의 미정의 변수(`--company-danger`, `--company-warning`, `--company-good`)를 실제 테마 토큰(`--company-red`, `--company-orange`, `--company-green`)으로 일괄 정리해 라이트 테마(`html[data-company-theme="light"] .view-company`)에서도 정상 대비 보장.

### Track A — 월간 실적 추이 SVG 그래프 & 손익 구조 워터폴 (추가 SQL 0회)
- `CompanyPerformanceAnalyticsView.java`: 이미 로드된 `monthlySettlements`만 사용해 추가 DB 조회 없이 최근 12개월 매출·영업이익 순수 SVG 폴리라인(`revenuePolyline`, `profitPolyline`, `zeroLineY`), 최신 월 손익 워터폴(`매출 / 클라우드·인프라 / 인건비 / 개발·마케팅 / 기타·이자(0원 시 생략) / 영업이익`), 예상 현금 런웨이를 계산.
- `CompanyPageModelAssembler.java`: `companyPerformanceAnalytics` 모델 속성 연결.
- `main-company-reporting.html` & `company-reporting.css`: 접이식 `<details class="company-analytics-card" open>`으로 배치하고 각 손익 항목 클릭 시 담당 부서/화면으로 즉시 이동.

### Track B-1 — 상장(IPO) 후 자본 정책 (자사주 매입·소각 / 구주 블록딜)
- `PlayerCompany.java`: `cancelMarketShares(long)`, `sellPlayerShares(long)` 추가.
- `ListedCompany.java`: `cancelMarketShares(long)`, `transferFounderSharesToMarket(long)` 추가 (`hasConservedShares` 주식 보존 불변식 유지).
- `CompanyIpoService.java`:
  - `listedCapitalActions(PlayerCompany)`: 상장 완료 시에만 현재가 기준 자사주 매입(2%) 예상 비용·지분 변화 및 구주 블록딜(5%, 시세 5% 할인) 예상 매각 대금·남는 지분 계산.
  - `buybackShares(long playerId, int percent)`: 법인 현금 차감(`CompanyCashLedgerService.withdraw`), 시장 유통 주식 소각 및 총발행주식 감소 → 창업자 지분율 상승.
  - `sellBlockDeal(long playerId, int percent)`: 창업자 보유 주식 → 시장 유통 물량 이전, 개인 현금 입금, 매각 후 창업자 지분 20% 이상 유지 검증.
- `CompanyController.java` & `main-company-panel.html`: `POST /companies/ipo/buyback`, `POST /companies/ipo/block-deal` (`rejectDuplicateCompanyCommand` 중복 제출 방어 + 명시적 `data-company-*` 확인창).

### Track B-2 — CEO 경영 딜레마 이벤트 (선택형 결재 시스템)
- `CompanyDilemmaEvent.java` & `CompanyDilemmaEventRepository.java`: 신규 테이블 `company_dilemma_event` (기존 세이브 자동 호환, 회사당 미해결 조회 SQL 1회).
- `CompanyDilemmaService.java`:
  - 5종 AI 기업 경영 딜레마(`TALENT_POACHING`, `OPEN_SOURCE_RELEASE`, `ENTERPRISE_CUSTOM_RFP`, `SECURITY_BUG_BOUNTY`, `GOV_AI_CONSORTIUM`) 제공.
  - 3개월 주기로 최대 1건 발생, 2개월 내 미결재 시 자동 만료(강제 팝업 없음, 진행 차단 없음).
  - 모든 비용·수익은 회사의 실제 월 필수비용(`essentialMonthlyCost`) 기반 1억원 단위 실시간 산출(하드코딩 예시 수치 없음).
  - `choose(...)`: `findByIdForUpdate` 락, 현금원장 기록, `PlayerCompany.applyDilemmaOutcome(...)` 반영, 중복 결재·미존재 ID·현금 부족 500 예외 없이 안전 처리.
- `CompanySettlementService.java`, `CompanyPageModelAssembler.java`, `CompanyController.java`: 월 결산 정상 완료 시 딜레마 주기 처리 및 `POST /companies/dilemmas/{dilemmaId}/choose` 연결.
- `main-company-panel.html`, `company.css`, `app.js`:
  - 미해결 딜레마가 있을 때만 상단 컴팩트 배너(`company-dilemma-banner`) 표시.
  - 클릭 시 `<dialog class="company-dilemma-modal">` 열리며, `hasBlockingOverlay()`에 연동되어 모달 열람 중 게임 시간 자동 일시정지.

---

## 2. 검증 결과

1. **자동 테스트 (`gradlew test --tests "*Company*" --tests "*AuditPerformanceBenchmarkTests*"`)**:
   - 신규 통합 테스트 `CompanyPolishEnhancementsTests` 3/3 통과 (Track A SVG/워터폴, Track B-1 자사주/블록딜 주식 보존, Track B-2 CEO 딜레마 렌더링·결재·중복/미존재 ID 방어 + Track C `markRead` 방어).
   - 기존 기업 전체 테스트 + `CompanyAudit1213Tests` + `AuditPerformanceBenchmarkTests` **전건 통과 (실패 0, 에러 0)**.
2. **실제 Chrome 브라우저 다크/라이트 × 3해상도 검증** (격리 H2 인메모리 DB, 8080 포트, 기존 `./data/building-story` 미접촉):
   - 대상: `dark` / `light` × `1264×749`, `1440×900`, `1920×900` (총 6개 조합)
   - 결과: **6/6 조합 모두** `pageOverflow: 0`, `hasAnalyticsSvg: true`, `waterfallRows: 5`, `modalOpen: true`, `pausedWhileOpen: true`, `modalOverflow: 0`, `optionCount: 3`, `buybackBtn: true`, `blockDealBtn: true`.

---

## 3. DeepSeek 독립 검수 반영 내역
- **[P2-1 해소]** `main-company-reporting.html`: 손익 워터폴 `<button>`에 `data-company-close-report` 추가 → 클릭 시 보고서 모달을 닫고 해당 부서/화면으로 즉시 이동.
- **[P2-2 해소]** `CompanyPerformanceAnalyticsView.java`: 인건비 행 `navTarget`을 `organization` → 유효 키 `hr`로 수정.
- **[P3-1 해소]** `company.css`: 잔여 미정의 변수(`--company-panel-soft`, `--company-warning`, `--company-yellow`)를 테마 토큰(`--company-surface-2`, `--company-orange`)으로 통일.
- **[P3-2 해소]** `CompanyNewsService.markRead`, `CompanyShortTermProjectService`: 기업 미설립 플레이어 요청 시 `.orElseThrow()` 500 대신 안전 반환 처리.
- **[P3-3 해소]** `CompanyDilemmaService.choose`: `cashLedgerService.withdraw(...)` 반환값 검사 추가.
- **[P3-5 해소]** `CompanyPerformanceAnalyticsView.pct`: 0원 항목은 막대 폭 `0%`로 처리.
- **[P3-6 보강]** `CompanyPolishEnhancementsTests`: 워터폴 유효 `navTarget` 단언, 블록딜 20% 하한 거절, 기업 미설립 `markRead` 500 방어 테스트 추가 후 `CompanyPolishEnhancementsTests` + `CompanyAudit1213Tests` + `AuditPerformanceBenchmarkTests` 전건 통과 확인.

## 4. 잔여 사항 / 후속 고려
- 상장 후 자사주 매입·구주 블록딜 버튼은 현재 전략재무팀 상세 패널(IPO 섹션)에 배치되어 있으며, 향후 필요 시 대표실·재무 탭에서도 바로가기 링크를 추가할 수 있음.
- 배포/패키징은 사용자 별도 요청 시 진행 예정.
