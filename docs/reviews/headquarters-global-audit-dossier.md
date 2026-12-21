# 🏢 사옥 탭 신설 · 해외지사 개편 · 경쟁사 라이벌 누적 구현 & 최종 검수 문서

> 코덱스(Codex) 최종 독립 검수를 위해 **1차(스토리라인) + 2차(Step A · Step B · Step C)**의 모든 변경 파일, 설계 규칙, 밸런스 산식, 기검증 이력, 중점 확인 포인트를 누적 정리한 문서입니다.

---

## 0. 기준선 및 체크포인트 커밋 이력
- **기준 릴리스**: `472aaf5` (`v0.5.5`)
- **1차 체크포인트**: `671ed0b` — 기업 설립 스토리라인(서울 2·3호 1막 + 정부 지원금 100억 + 서울 4호 180일 2막 + 4컷 만화 8장 `seoul2-cut1~4.png`, `launch-cut1~4.png`)
- **2차 Step A 체크포인트**: `0cdda78` — 사옥 탭(`view=headquarters`) · 본사 Lv.1~5 · 해외지사 자유 순서 3단계 · 기존 세이브 무손실 이관 · 다크/라이트 테마 & 단체방 긴급 배지
- **2차 Step B 체크포인트**: `5da960e` — 해외지사 Lv.2~3 증축 · 표준→대형 부지 차액 확장 · 거점별 특화 효과 · 사옥 고유 이벤트 15종 + 비서 1:1 톡 연동
- **2차 Step C**: *(현재 작업 트리)* — 경쟁사 라이벌 사옥/해외 선점 레이스 · 선발/후발 보정 · 맞대응 속보/비서 톡 · 경쟁사 대결 사옥 이벤트 4종(총 19종)

---

## 1. 2차 작업 Step A 구현 내역 (커밋 `0cdda78`)

### 1-1. 신규/수정 파일
- **도메인/레포(신규)**:
  - `src/main/java/com/game/buildingstory/domain/CompanyHeadquartersTier.java` (본사 Lv.1~5 정책)
  - `src/main/java/com/game/buildingstory/domain/CompanyHeadquarters.java` (본사 엔티티 · 공사 분납 · 월/누적 절감)
  - `src/main/java/com/game/buildingstory/domain/CompanyOverseasRegion.java` (도쿄·실리콘밸리·런던·싱가포르 정책)
  - `src/main/java/com/game/buildingstory/domain/CompanyOverseasBranch.java` (해외지사 SSOT 엔티티)
  - `src/main/java/com/game/buildingstory/domain/CompanyBranchNegotiationType.java` (협상 3안)
  - `src/main/java/com/game/buildingstory/domain/CompanyBranchStatus.java` (`NEGOTIATING`, `LAND_READY`, `CONSTRUCTING`, `OPERATING`)
  - `src/main/java/com/game/buildingstory/repo/CompanyHeadquartersRepository.java`
  - `src/main/java/com/game/buildingstory/repo/CompanyOverseasBranchRepository.java`
- **서비스**:
  - `CompanyHeadquartersService.java` (신규 SSOT 서비스)
  - 연동: `PlayerCompany`, `PlayerCompanyService`, `CompanyMarketService`, `CompanyInfrastructureService`, `CompanyWorkforceService`, `CompanyCustomerContractService`, `CompanyFinanceService`, `CompanySettlementService`, `CompanyReportingService`
- **웹/UI**:
  - `GameController` (`view=headquarters`, `togglePause` 복귀, 사옥 POST 3개), `CompanyController` (구형 `POST /companies/global-branch/expand` → `/main?view=headquarters` 안내 리다이렉트), `MainPageModelAssembler`, `CompanyPageModelAssembler`, `InfoPageModelAssembler`
  - `main.html`, `workspace-navigation.html`, `main-company-panel.html` (1클릭 버튼 제거 → 사옥 탭 링크), `main-headquarters-panel.html` (신규 5채 전용 UI), `styles.css`, `phone.css`, `app.js`
- **테스트**: `CompanyHeadquartersStepATests.java` (신규), `CompanyPolishEnhancementsTests.java` (stage17 마크업 갱신)

### 1-2. 핵심 설계 규칙 (Step A)
- **본사 사옥(HQ) Lv.1~5**:
  - 설립 시 Lv.1 기본 지급(출자금 포함 0원). Lv.2(150억/3개월) · Lv.3(1,500억/4개월) · Lv.4 삼성동 하이테크 사옥(4,500억/6개월) · Lv.5 글로벌 AI 캠퍼스(1.2조/8개월, 대기업 + **MRR 1.5조+** 필수).
  - 착공 40% + 월 균등 분할 60%, 현금 부족·운영중단 시 무패널티 일시정지.
  - 클라우드 최적화(-2~-8%, 자체 IDC와 역할 분리), 플랫폼 수수료(-0.5~-2.0%p), 사무·복리비(20→12%), Pro 목표(+0.5~+1.5%p), B2B 계약 한도(+1/+2) 및 단가(+5~+15%), 이직위험(-4~-16%p), 업무효율(+5~+15%).
  - 자동 ROI 진단은 **직전 단계 대비 증분 절감액(최근 3개월 평균 총매출 기준)** + **진행/신규 공사 월 분납금 포함 6개월 현금 버퍼**로 판정.
- **해외지사 3단계 자유 순서 진출**:
  - 도쿄(500억 · 성장+), 실리콘밸리(1,500억 · 성장+), 런던(3,000억 · 대기업+), 싱가포르(5,000억 · 대기업+). 동시 진행 최대 2곳.
  - 비용 비율: `실사 3% + 토지 40% + 건설 57%`. Lv.1 월 기본 운영비는 기존 `2/4/6/8억` 동결.
  - 협상 3안:
    - `EMPLOYMENT_PACT`: 토지 -30%, 2개월, 개소 후 24개월 월 공약비 = **실제 부지(표준/대형 1.35x) 할인액 ÷ 20** (20개월 교차 · 24개월 120%) + HR +6.
    - `TECH_COINVEST`: 토지 -15%, 2개월, 착공 시 기술기금 10% + 공사 중 AI/운영 각 +4(합계 +8) + 거점별 영구 스펙 추가.
    - `INDEPENDENT`: 토지 정가, 3개월, 추가 부담 0.
- **기존 세이브 보호 & EV 회계**:
  - `globalBranchCount = 1~4` 기존 세이브는 `대형 부지 Lv.1 · openingBonusApplied = true · migratedLegacy = true`로 무손실 이관(추가 비용 0, 월 운영비 2/4/6/8억 동결, 과거 비용 EV 소급 미가산).
  - 신규 투자분만 EV 반영: **매입/확장 완료 토지 70% + 완공 본사/지사 건설·증축 60%** (공사 중 자산 제외).
- **딥시크 Step A 검수 결과**: 전체 회귀 478/478 통과, `view=company SQL=130 / HTML=332KB`, `view=headquarters SQL=104 / HTML=149KB`, Chrome E2E 6개 전 시나리오 통과 (P0/P1/P2 = 0).

---

## 2. 2차 작업 Step B 구현 내역 (현재 작업 트리)

### 2-1. 신규/수정 파일
- **신규**:
  - `src/main/java/com/game/buildingstory/service/CompanyHeadquartersEventCatalog.java` (사옥 고유 이벤트 15종)
  - `src/test/java/com/game/buildingstory/CompanyHeadquartersStepBTests.java`
- **수정**:
  - `CompanyOverseasRegion`, `CompanyOverseasBranch`, `CompanyHeadquarters`, `CompanyHeadquartersService`
  - `CompanyInfrastructureService`, `CompanyMarketService`, `CompanyProductProjectService`, `CompanyFinanceService`, `CompanySettlementService`, `CompanyPhoneService`
  - `GameController` (`expand-plot`, `upgrade`, `events/resolve` POST 3개), `CompanyPageModelAssembler`, `MainPageModelAssembler`
  - `workspace-navigation.html` (사옥 탭 이벤트 배지 `1`), `main-headquarters-panel.html` (이벤트 배너 · 증축 · 부지 확장 UI), `styles.css`

### 2-2. 핵심 설계 규칙 (Step B)
- **표준 → 대형 부지 차액 확장**:
  - 운영 중 표준 부지 지사에서 원클릭 확장, 비용 = `(협약 할인 적용 대형가 - 협약 할인 적용 표준가) × 1.10`.
- **해외지사 Lv.2 / Lv.3 단일 버튼 증축** (착공 40% + 월분할 60%):
  - Lv.2: 대기업+, 3개월, 기준가 60%, 월 운영비 +50%.
  - Lv.3: 글로벌+, **대형 복합 부지 필수**, 5개월, 기준가 110%, 월 운영비 +100%.
  - 거점별 누적 최종 효과:
    - **도쿄**: 유료전환 속도 `+6% / +12%`, Lv.3 B2B 계약 `+1`
    - **실리콘밸리**: AI개발 속도 `+6% / +12%`, Lv.3 분기 기술부채 자연감소 `-1`
    - **런던**: **신규 발행 채권 금리 `-0.4%p / -0.8%p`** (기존 채권 불변, 금융 화면 옵션·재융자 표시 일치), 분기 법인세율 `-1%p / -2%p`
    - **싱가포르**: 클라우드 `-1.5% / -3.0%` (**본사 합산 상한 11% = 1,100bp**), 전략재무 해외부담 `-25% / -50%`, Lv.3 B2B 계약 `+1`
- **사옥 고유 이벤트 15종 (본사 3 + 거점별 3)**:
  - 동시 대기 최대 1건(`CompanyHeadquarters` 컬럼 저장, 추가 SQL 0), 3개월 주기 반복 풀, **3개월 미응답 시 무페널티 자동 만료**.
  - 발생 시 상단 `사옥` 탭 배지(`1`) + 사옥 탭 상단 선택 배너(A/B) + 스마트폰 담당 비서 1:1 톡(`🏢 사옥 확인하기 →`) 자동 연동.
- **딥시크 Step B 검수 결과**: 지정 테스트 24/24 통과, `view=company SQL=131 / 10Y 135 / HTML=332KB`, Chrome E2E 전 시나리오 통과, 지적 P2 2건(부지 차액 확장 협약 할인 반영 · 금융 화면 런던 금리 할인 반영) + P3 `/월` 중복 즉시 수정 및 테스트 재통과.

---

## 3. 2차 작업 Step C 구현 내역 (현재 작업 트리)

### 3-1. 신규/수정 파일
- **신규**:
  - `src/main/java/com/game/buildingstory/service/CompanyRivalDynamicsService.java` (경쟁사 사옥 증축 · 해외 거점 확장 · 플레이어 성장/추월 맞대응)
  - `src/test/java/com/game/buildingstory/CompanyHeadquartersStepCTests.java`
- **수정**:
  - `CompanyCompetitor` (`headquartersLevel`, `openedBranchCodes`, `lastReactionQuarter` nullable 3필드 추가)
  - `CompanyHeadquarters` (`lastRivalAlertText`, `lastRivalAlertMonth` 추가)
  - `CompanyOverseasBranch` (후발 협상 기간 단축 오버로드), `CompanyHeadquartersEventCatalog` (경쟁사 대결 이벤트 4종 추가 → 총 19종)
  - `CompanyHeadquartersService` (선발 주자 브랜드 +3 / 후발 협상 -1개월 / 사옥 카드 경쟁사 입주 태그)
  - `CompanyPhoneService` (`hq-rival` 비서 1:1 톡 능동 보고 연동)
  - `main-headquarters-panel.html`, `styles.css` (`.hq-rival-pill` 다크/라이트 대응)

### 3-2. 핵심 설계 규칙 (Step C)
- **경쟁사 사옥 & 해외 거점 선점 레이스**:
  - 프론티어AI(실리콘밸리 M18+ → 런던 M48+), 모두AI(도쿄 M15+ → 싱가포르 M42+), 트러스트랩(런던 M24+ → TOKYO M54+), 본사 Lv.2~5 분기 성장.
  - **선발 주자 프리미엄**: 경쟁사보다 먼저 개소 시 브랜드 +3.0 추가 + `[선발 주자]` 속보.
  - **후발 유치 우대**: 경쟁사가 이미 입주한 도시에 협상 시작 시 협상 기간 -1개월 단축(최소 1개월).
- **경쟁사 맞대응 (억까 방지 쿨다운 & 상한 캡)**:
  - 플레이어가 벤치마크/점유율에서 추월 시 **연 1회(4분기 쿨다운)** · 월 최대 1개 라이벌만 상한 캡 이내에서 소폭 맞대응(프론티어 벤치마크 +1.5%·결과 상한 2,600 클램핑 / 모두AI 마케팅 +2.5·결과 상한 95.0 클램핑 / 트러스트랩 보안 +2·결과 상한 95 클램핑) + 뉴스 속보 + 비서 1:1 톡 보고(3개월 경과 시 자동 만료).
- **경쟁사 직접 대결 사옥 이벤트 4종**: `RIVAL_TOKYO_BID`, `RIVAL_SV_SCOUT`, `RIVAL_LONDON_STD`, `RIVAL_SG_HUB`.
- **딥시크 Step C 및 종합 검수 결과**: 전체 482/482 테스트 통과, `view=company SQL=131 / 10Y 135 / HTML=332KB`, Chrome E2E 4개 전 시나리오(경쟁사 선점·후발 -1개월·선발 브랜드+3·추월 맞대응+비서 1:1 톡) 통과, P0/P1/P2=0.
- **최종 UI/UX 폴리시 및 죽은 코드 정리 완료**:
  - 사옥 아코디언(`▾`) 펼침 화살표·hover 강조, 기업 화면 톤(`8px/6px`) 통일, 해외 4열 카드 하단 액션 일직선 정렬, 본사 Lv.1 다음 단계 증축 서랍 기본 펼침, 미진출 거점 기준가·진입 단계 표시
  - 모든 비활성 버튼(부지 확장·토지/착공·사옥 이벤트 A/B) 차단 사유 명시, 경쟁사 `(협상 -1개월)` 미진출 전용 분리, B2B 요약 0값 제거, 본사 회수율 소수점 표기(`0.3%`) 및 `본사 기준` 명시
  - 기업 기본 대시보드 상단에 사옥 바로가기 링크 추가, 사옥 이벤트 19종 선택지 효과 문구 100% 일치, 스마트폰 1:1 톡 액션 칩 라벨 구분(`사옥 이벤트 확인` vs `글로벌 경쟁 현황`)
  - 구형 `CompanyDepartmentActionService` 해외지사 죽은 코드(`GLOBAL_BRANCHES`, `globalExpansionView`, `expandGlobalBranch`, `GlobalExpansionView` 미사용 9필드), `CompanyHeadquartersTier.hiringQualityBonusPercent`, `CompanyCompetitor.canReactInQuarter/boostMarketing`, `CompanyOverseasRegion.employmentPactMonthlyFee(1인자)`, `company.css` 미사용 버튼 규칙 전량 제거.

---

## 4. 코덱스 최종 검수 중점 체크리스트
1. **SSOT & 세이브 무손실**: `globalBranchCount` 구형 경로 차단 여부, 기존 세이브 이관(대형부지 · 월 운영비 동결 · EV 소급 미가산 · 보너스 미중복)
2. **경제·밸런스 정합성**: 본사+싱가포르 클라우드 할인 11% 상한(IDC 공존), 런던 신규 채권 금리(발행/금융화면 일치 · 기존 채권 불변) & 법인세율, 고용협약 표준/대형 20개월 교차, 180개월 장기 시뮬레이션(점유율 폭주 없음 · M141 클라우드 절벽 생존)
3. **회계·운영중단**: 공사중 자산 EV 미가산, 운영중단 시 공사 무패널티 일시정지, 정산 보고서 라벨(`사옥 · 해외 거점 운영비`)
4. **UI/UX & 성능 가드**: Chrome 1365×900 / 1280×800 다크/라이트 대비, 상단 탭 넘침 없음, `view=company SQL < 140 / HTML < 350KB`, `view=headquarters` SQL/HTML, 콘솔 JS 에러 0건
