# 기업 컨텐츠 8단계 고도화 결과 보고서 (설립 기념일 주총·다양한 대화·2라운드 1:1 면담·대표실 2×2 탭·서사 연혁)

- 작업 저장소: `D:/codex/gameproject` (브랜치 `codex/economy-rebalance`)
- 기준선: 7단계 + 손맛 피드백(스탬프·효과음·플로팅 수치 배지) 완료 이후
- 범위: 사용자 요청 5대 항목 및 딥시크 깊이 진단(반복성·전략 연동·서사 기록) 반영

## 1. 구현 내역

### 1) 회사 설립일 기준 정기 주주총회 + D-60 업무 현황 카운트다운 + 4종 테마 대화
- **`CompanyDepartmentActionService.java`**:
  - `agmSchedule(PlayerCompany company, int currentElapsedDays, boolean listed)` 추가:
    - `establishedElapsedDay` 기준 360일 주기로 정기 주주총회 일정을 계산 (`D-15 ~ D+30` 개회 창 허용, 상장 직후 1년차 `marketMonthsProcessed == 0`은 즉시 개회 허용).
    - `upcomingWithin60Days`: 미개최 상태에서 개회 창이거나 `daysUntilOpen <= 60`이면 `true`.
    - `player` 지연 로딩 프록시 접근 대신 `currentElapsedDays` 인자를 받아 `LazyInitializationException`과 중복 SQL을 원천 차단.
  - **4종 주총 테마** (`selectAgmThemeKey`, `buildAgmRounds`):
    1. `SHAREHOLDER_RETURN_AGM`: 자본 배분 · 주주환원 집중 총회 (기관투자자 대표 / 소액주주 연대 / 사외이사)
    2. `TECH_SUPREMACY_AGM`: AI 기술 초격차 · R&D 집중 총회 (테크 애널리스트 / AI 윤리·보안 자문위원 / CTO 추천 사외이사)
    3. `GLOBAL_EXPANSION_AGM`: 글로벌 확장 · 플랫폼 생태계 총회 (해외 기관투자자 / 글로벌 파트너사 대표 / 감사위원장)
    4. `TURNAROUND_TRUST_AGM`: 신뢰 회복 · 거버넌스 쇄신 총회 (행동주의 펀드 대표 / 위기대응 소액주주 모임 / 준법감시 사외이사)
    - 전략 노선(`FOUNDATION_MODEL` / `MASS_PLATFORM` / `ENTERPRISE_TRUST`), 해외 거점 수, 회계연도(`fiscalYear`)에 따라 매년 다른 주제·화자·질문·대표 발언이 등장.
  - `concludeInteractiveAgm`: `schedule.windowOpen()` 서버 검증 추가 (개회 창 외부 호출 차단).
- **`CompanyPageModelAssembler.java`**:
  - `liveDashboard`의 `workQueue`(업무 현황) 최상단에 주총 D-60 카운트다운 / 개회 가능 항목 추가 (`finance` 화면으로 바로 이동).
  - 사전 계산된 `agmSchedule`을 `annualGeneralMeetingView`에 그대로 전달해 중복 DB 조회 0건.
- **`main-company-panel.html`**:
  - 주총 패널·모달에 `themeTitle`, `themeSubtitle`, `scheduleLabel` 표시 및 개회 창 외 버튼 비활성화.

### 2) 핵심인재 1:1 2라운드 대화형 면담 + 신뢰도 기억 (`interviewTrust`)
- **`CompanyCoreEmployee.java`**:
  - nullable `Integer interviewTrust` 필드 추가 (기존 세이브 호환, 기본값 50, 0~100 클램프).
- **`CompanyWorkforceService.java` & `CompanyController.java`**:
  - `conductCoreInterview(long playerId, long employeeId, String toneKey, String responseKey)` 확장 (기존 3인자 오버로드는 `"CANDID"` 위임).
  - 1라운드 대표 대화 톤(`EMPATHY` / `CANDID` / `TOUGH`)에 따라 신뢰도·퇴사위험·완성도 추가 효과 및 2라운드 합의안(`BONUS_AND_RAISE` / `EMPOWER_VISION` / `STRICT_EXPECTATION`) 결합 반영.
- **`CompanyCoreTalentView.java` & `CompanyPageModelAssembler.java`**:
  - 부서·직책(팀장)·퇴사위험·신뢰도 기반 개성 있는 `interviewPersona`와 `interviewPrompt` 생성.
- **`main-company-panel.html` & `app.js`**:
  - 1라운드(대표 첫마디 3택) → 2라운드(핵심인재의 위험도·신뢰도 기반 반응 대사 + 최종 합의안 3택 + "1라운드 다시 선택") 대화형 모달 구현 (`textContent` 전용, `playCompanyStampSound` 연동).

### 3) 대표실 2×2 그라디언트 섹션 탭 (`현황 / 전략·거점 / 인력·지시 / 연혁`) + 기업 서사 연혁
- **`main-company-panel.html`**:
  - 대표실(`company-executive-detail`)의 8개 카드를 기존 `setupDetailSections`(`[data-company-detail-section]`) 규격에 맞춰 4개 직계 그룹으로 구성:
    - `현황`: 회사·주식 현황 + 실시간 시장 이슈 긴급 대응
    - `전략·거점`: 전략 노선·라이벌 대결 + 글로벌 해외 거점 확장
    - `인력·지시`: 전사 인력·과부하 일괄 관리 + 전사 업무 지시
    - `연혁`: 성장 마일스톤 + **최근 기업 서사 · 주요 결정 로그** (`company-chronicle`, 기조회된 `companyNews` 상위 6건 재사용 → 추가 SQL 0건, 클릭 시 상세 뉴스 모달 오픈)
  - 기존 핵심제품 탭(`비용 / 제품 / 시장 / 장애`)과 동일한 `company-detail-section-tabs` 2×2 블루 보더·그라디언트 버튼 자동 적용.
- **`company.css`**:
  - `.company-exec-tab-group`, `.company-chronicle`, `.company-interview-step`, `.company-interview-reply`, `.company-agm-theme-sub` 스타일 추가 (정의된 `--company-*` 토큰만 사용, 다크/라이트 양립).

### 4) 전략 연동 랜덤 현장 뉴스
- **`CompanyNewsService.java`**:
  - `selectStrategyAwareFieldEvent(PlayerCompany, int month)` 추가: 35% 확률로 현재 가격 전략(`PREMIUM_MARGIN` 가격 저항 / `AGGRESSIVE_GROWTH` 바이럴 급증) 및 전략 노선(`FOUNDATION_MODEL` 학술 논문 / `ENTERPRISE_TRUST` 금융권 B2B 보안 / `MASS_PLATFORM` 생태계 폭증)을 반영한 현장 뉴스 발행.

## 2. 검증 결과
- `.\gradlew.bat test --tests "*CompanyPolishEnhancementsTests*" --tests "*CompanyBalanceSimulationTests*" --tests "*AuditPerformanceBenchmarkTests*"` → **13/13 통과 (BUILD SUCCESSFUL)**
  - `stage8_anniversaryAgmCountdownTwoRoundInterviewAndExecTabsWork`:
    - 설립일 +320일(D-40): `windowOpen=false`, `upcomingWithin60Days=true`, `daysUntilOpen=40`, 개회 차단 확인, `GET /main?view=company`에 `D-40` 업무 현황·대표실 4개 섹션 탭(`현황`, `전략·거점`, `인력·지시`, `연혁`)·`company-chronicle`·`data-interview-step="1"` 렌더 확인.
    - 설립일 +350일(D-10) + `FOUNDATION_MODEL`: `windowOpen=true`, `themeKey=TECH_SUPREMACY_AGM`, 3라운드 표결 성공 확인.
    - 2라운드 1:1 면담(`EMPATHY` + `EMPOWER_VISION`): 퇴사위험 `60 → 36`, 신뢰도 `50 → 68` 검증.
- 기존 세이브(`./data/building-story`) 미접촉, 배포 미진행.
