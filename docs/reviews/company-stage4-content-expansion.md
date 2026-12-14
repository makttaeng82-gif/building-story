# 기업 컨텐츠 4단계 대규모 콘텐츠 확장 보고서

- **기준 저장소**: `D:/codex/gameproject` (`codex/economy-rebalance`)
- **목표**: 스타트업 외부 투자, AI 요금제 가격 전략 & 모델 세대 브랜딩, 경쟁사 비교 보드 & 스위칭 프로모션, 상장 후 분기 어닝콜 가이던스, 12종 랜덤 기업 현장 뉴스·이벤트, 전사 HR 일괄 관리 보드, 기업 연혁 마일스톤을 한 번에 통합 구현 (기존 세이브 100% 호환, 다크/라이트 공용 테마)

---

## 1. 구현 내역

### 1) 시리즈 A · B 외부 투자 유치 개방 (`CompanyFinanceService.java`, `CompanyController.java`)
- 비상장 정상 운영 기업이 최대 2회(시리즈 A / B) 신주 10% 발행 조건으로 외부 투자를 유치 (`POST /companies/finance/series-funding`, 3초 중복 제출 가드).
- 투자사 성향 3택:
  - `TECH_VC` (딥테크 전문 VC): 벤치마크 +10 · 연산효율 +3 · 브랜드 +1.5
  - `GROWTH_VC` (글로벌 그로스 VC): 브랜드 +4.0 · 마케팅효과 +10.0
  - `INFRA_VC` (인프라 전략 투자사): 안정성 +4 · 보안성 +2 · 기술부채 -4
- 첫 분기 가치평가 전이라도 출자금 기반 최소 500억원 이상 조달 가능해 최소 출자금(1,500억) 플레이어의 초기 적자 돌파 수단 제공 + 투자 공시 뉴스 자동 발행.

### 2) AI 요금제 가격 전략(3택) & 모델 세대(v1.0 → v2.0+) 브랜딩 (`PlayerCompany.java`, `CompanyMarketService.java`)
- `POST /companies/pricing-strategy`:
  - `AGGRESSIVE_GROWTH` (저가 점유율 공략): 구독 단가 `-15%`, 시장 경쟁력·확장 `+20%`
  - `BALANCED` (표준 균형): 기본값 (`1.0x`)
  - `PREMIUM_MARGIN` (프리미엄 고마진): 구독 단가 `+18%`, 시장 경쟁력·확장 `-12%`
- 차세대 모델 개발 완료 시 `modelGeneration++` (`v1.0 → v2.0 → v3.0...`)로 대표실·경쟁사 비교표·마일스톤에 실시간 반영.

### 3) 경쟁사 3사 비교 보드 & 스위칭 프로모션 (`CompanyDepartmentActionService.java`, `main-company-panel.html`)
- 시장 경쟁 현황 표 최상단에 자사 행(`is-player`, 모델 버전·벤치마크·점유율) 추가 및 영업마케팅팀 스위칭 프로모션 바로가기 배치.
- 영업마케팅팀 고유 업무 `SALES_COMPETITOR_SWITCH` ("경쟁사 이탈 고객 스위칭 프로모션") 추가 (마케팅 +15.0 · 브랜드 +3.0 · 완성도 +1).

### 4) 상장(IPO) 후 분기 어닝콜 가이던스 (`PlayerCompany.java`, `CompanyNewsService.java`, `CompanyController.java`)
- `POST /companies/ipo/guidance`: `CONSERVATIVE`(+0%), `BALANCED`(+5%), `AGGRESSIVE`(+15%) 선택.
- 분기 결산 시 이전 분기 영업이익 대비 실제 영업이익을 비교해 **어닝 서프라이즈**(브랜드 +3.5~+5.0, 주가 +180~+280bp), **어닝 부합**(+1.0, +40bp), **어닝 쇼크**(-2.5, -220bp)를 자동 판정·공시.

### 5) 12종 랜덤 기업 현장 뉴스·미니 이벤트 (`CompanyNewsService.recordRandomFieldEvent`)
- 매월 결산 시 65% 확률로 12종(호재 7종 + 이슈/도전 5종)의 기업 현장 뉴스·미니 이벤트가 발생해 기업 뉴스 탭과 상장 주가에 생동감 있게 반영되고 소폭 지표 변화를 일으킴 (`field-event-<month>` 멱등).

### 6) 편의성·성취감 UI — 전사 HR 일괄 관리 보드 & 기업 연혁 마일스톤 (`CompanyPageModelAssembler.java`, `main-company-panel.html`, `company.css`)
- **기업 연혁 마일스톤 (`company-milestones`)**: 이미 로드된 데이터만으로 7개 성장 이정표 자동 표시 (**추가 SQL 0회**).
- **전사 HR 일괄 관리 보드 (`company-hr-board`)**: 대표실에서 5개 부서의 인원·가동률을 한 표로 확인하고 과부하 부서는 즉시 원클릭 증원 (**추가 SQL 0회**).

---

## 2. 검증 결과 및 DeepSeek 독립 검수 반영
- DeepSeek 독립 검수 결과: **P1 0건**, **P2 1건**, **P3 6건**, 전체 `gradlew test` **427건 실패 0 · 에러 0** 확인.
- 반영 완료 내역:
  - **[P2 해소]** `CompanyNewsService.recordEarningsGuidanceResult`: `CompanyListingStatus.LISTED` 상장 여부 가드를 추가해 **상장 기업에만** 어닝콜 서프라이즈/부합/쇼크 판정·공시·효과 적용 (기존 7인자 테스트 호환 생성자 유지).
  - **[P3-1, 2 해소]** `CompanyFinanceService`: `cashLedgerService.deposit` 반환값 실패 시 신주 발행 전 즉시 중단, `seriesFundingView.available`에 51% 경영권 유지 가드 반영.
  - **[P3-3 해소]** `CompanyNewsService.recordEarningsGuidanceResult`: `earnings-call-q<n>` 중복 키 검사를 지표 적용 전에 선행해 재처리 중복 효과 차단.
  - **[P3-4 해소]** `CompanyPageModelAssembler.buildMilestones`: 외부 투자 마일스톤 표기를 `시리즈 A 완료 / 시리즈 A·B 완료`로 통일.
- 최종 테스트: `CompanyPolishEnhancementsTests`, `CompanyNewsServiceTests`, `AuditPerformanceBenchmarkTests` 전건 통과 (`BUILD SUCCESSFUL`).
- 기존 `./data/building-story` 세이브 미접촉, 배포/패키징 미진행.
