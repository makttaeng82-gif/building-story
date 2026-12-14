# 기업 컨텐츠 5단계 — 장기 밸런스 시뮬레이션·튜닝 · SQL 배치 최적화 · 글로벌 거점 & 주주총회 보고서

- **기준 저장소**: `D:/codex/gameproject` (`codex/economy-rebalance`)
- **목표**: 장기 밸런스 자동 시뮬레이션 실측 기반 튜닝, 부서 화면 잔여 SQL 배치 최적화, 글로벌 해외 거점 확장(4곳) 및 상장사 정기 주주총회(AGM 3택) 구현

---

## 1. 장기 밸런스 시뮬레이션 & 수치 근거 튜닝 (`CompanyBalanceSimulationTests.java`)
- **튜닝 전 실측 문제**:
  1. 최소 출자금(1,500억) + 시리즈 A·B(+1,000억 추가 조달) 상태에서도 `STARTER(90억/40만)` → `GROWTH(250억/200만)` 고정비 절벽으로 출시 12개월 내 운영중단(파산) 발생.
  2. `INTEGRATED_HR(5x)` + 운영 906명 기준 `operationsCapacity = 14,050,000`으로 `LARGE(1,500만)` 기준에 소폭 미달.
- **튜닝 내역**:
  - `CompanyCloudPlan.java`: `STARTER` (`40만 / 90억` → `50만 / 65억`), `GROWTH` (`200만 / 250억` → `200만 / 180억`)
  - `PlayerCompanyService.ESTIMATED_MONTHLY_FIXED_COST`: `119.6억 → 94.6억` (`main-company-panel.html` 안내 문구 동기화)
  - `CompanyInfrastructureService.operationsAutomationMultiplier`: `INTEGRATED_HR` `5x → 6x`
- **튜닝 후 실측 결과**:
  - **SIM A** (1,500억 + 시리즈 A·B, 12개월): 운영중단 없음(`suspended=false`), 유료 이용자 30만명+ 성장, 현금 여력 유지.
  - **SIM B** (운영 906명): `MANUAL` 281만 → `INTEGRATED_HR(6x)` **1,686만** (`LARGE` 1,500만 돌파) → `INTELLIGENT(70x)` **1억 9,670만** (`GLOBAL` 8,000만 돌파).

---

## 2. 부서 화면 잔여 SQL 배치 최적화
- `CompanyWorkforceService.java`: `maximumApprovedHeadcount(company, dept, activeCoreCount, allDepartments, orgLimit)` 오버로드 및 `activeCoreEmployeeCount` 추가.
- `CompanyPageModelAssembler.workforceViews()`: 이미 조회한 `departments`와 `activeCoreCount`(1회)를 재사용해 부서 5개 루프 내 중복 직원/부서 목록 조회(~10회) 제거.

---

## 3. 후반부 엔드게임 심화 기능
1. **글로벌 해외 거점 확장 (최대 4곳: 도쿄 → 실리콘밸리 → 런던 → 싱가포르)**
   - `PlayerCompany.globalBranchCount` (nullable, 기존 세이브 100% 호환), `POST /companies/global-branch/expand` (3초 중복 가드 + 확인 모달).
   - `GROWTH` 이상부터 순차 개설(500억 / 1,500억 / 3,000억 / 5,000억), 개설 시 브랜드 +4.0 · 마케팅 +8.0 · 글로벌 공시 뉴스 발행.
   - `CompanyMarketService`: 해외 거점 1곳당 **시장 경쟁력 +4% · 시장 성장률 +3%** 영구 적용.
2. **상장사 정기 주주총회 (AGM, 연 1회 특별 안건 3택)**
   - `POST /companies/ipo/agm` (3초 중복 가드 + 확인 모달, `agm:y<year>:<agenda>` 멱등).
   - 상장 완료 기업이 매년 1회 선택:
     - `SHAREHOLDER_RETURN` (주주친화 특별환원 결의): 브랜드 +5.0 · 주가 호재 공시(+150bp)
     - `RD_INVESTMENT_MANDATE` (차세대 R&D 집중 투자 승인): 벤치마크 +20 · 연산효율 +4 · 기술부채 -4
     - `ESOP_TALENT_LOCKIN` (임직원 스톡옵션 부여): 전사 핵심인재 퇴사위험 -30 · 안정성 +4 · 완성도 +3

---

## 4. 검증 결과 및 DeepSeek 독립 검수 반영
- DeepSeek 독립 검수 결과: **런타임 버그 P1/P2 0건**, 전체 430건 테스트 중 `STARTER` 클라우드 튜닝(`40만/90억 → 50만/65억`)으로 인해 구 기대값이 남아 있던 기존 단위 테스트 1건(`CompanyMarketInfrastructureServiceTests.reserveCapacityIsPrepaidAppliedImmediatelyAndExpiresAfterThirtyDays`) 확인.
- 반영 완료 내역:
  - `CompanyMarketInfrastructureServiceTests.java`: 예비용량 50% 기대값을 신규 `STARTER` 기준(`250,000`, `5,850,000,000원`, 영구 `500,000`, 총 `750,000`)으로 갱신 후 통과 확인 (`BUILD SUCCESSFUL`).
  - `main-company-panel.html:82`: 정적 대체 문구(`119억6000만원` → `94억6000만원`) 동기화.
- 기존 `./data/building-story` 세이브 미접촉, 배포/패키징 미진행.
