# 기업 컨텐츠 9단계 고도화 결과 보고서 (비서 말풍선 능동 조력자·인력 퇴직/전배/지휘·주총 안건 상정/표결·회사채 고도화)

- 작업 저장소: `D:/codex/gameproject` (브랜치 `codex/economy-rebalance`)
- 기준선: 8단계 + DeepSeek P2/P3 수정 완료 이후
- 범위: 사용자 요청 5대 축(비서 말풍선 다채로운 대화, 퇴직·전배·자동채용 보강·팀장 지휘, 주총 대표이사 안건 상정 & 채택 방향성, 회사채 신용등급·만기·부분상환·차환)

## 1. 구현 내역

### 1) 비서 6명 개성·상황별 말풍선 능동 제안 (`CompanySecretaryAdvisorService.java`)
- 추가 SQL **0건** (이미 조회된 `departments`, `loads`, `coreEmployees`, `agmSchedule`, `financeView`, `activeDilemma`, `secretaryOverview` 재사용).
- 총괄비서 · AI개발 · 영업마케팅 · 서비스운영 · 인사조직 · 전략재무 6명 각각의 말투와 캐릭터로 실시간 회사 상태(운영중단, 딜레마 결재, 주총 D-day/개회, 부서 과부하, 기술부채, 서비스 안정성, 핵심인재 퇴사위험, 부서 간 전배 기회, 회사채 저금리 차환 기회, 배당 결재 등)에 따른 말풍선 제안을 생성.
- 전략 노선·주총 채택 기조·서울 사택 특전·날짜별 일상 티타임 대사까지 2~3장 카드 덱(`data-secretary-bubble-deck`)으로 구성해 `"다른 이야기 →"` 버튼으로 넘기며 원클릭 이동/결재 실행 가능.

### 2) 인재 운용 완성 · 퇴직 시스템 · 팀장 지휘 방침 · HR/재무 업무량 현실화
- **`CompanyDepartment.java` & `CompanyWorkforceService.java`**:
  - **일반인력 희망퇴직(구조조정)**: `voluntaryRetireGeneralEmployees` — 법정 퇴직금+위로금(월급 2개월분) 원장 출금 후 인원·승인 정원 즉시 감축(최소 1명 유지).
  - **핵심인재 명예 퇴직(권고사직)**: `retireCoreEmployee` — 연봉 25%(최소 3천만원) 퇴직금 지급 후 즉시 퇴직 처리.
  - **부서 간 인력 전배 (HR 전용)**: `transferGeneralEmployees` — 채용수수료 0원으로 여유 부서 일반인력(1~10명)을 과부하 부서로 이동(1개월 적응, 송출 부서 최소 1명 유지).
  - **팀장 지휘 방침 3택 토글**: `BALANCED` / `QUALITY_FIRST`(처리 -5% · 월간 기술부채/안정성/브랜드 보너스) / `SPEED_FIRST`(처리 +12%) — nullable `leaderDirective`, 기존 세이브 100% 호환.
  - **HR·전략재무 업무량 현실화**: 고정값(35/30) 대신 HR은 전사 일반인력 규모에, 전략재무는 해외 거점·시리즈 투자·유료 이용자 규모에 비례하도록 조정.
- **`CompanyOrganizationService.java`**:
  - **자동채용 보강**: 자동채용 사용 시, 승인 정원 공석이 없더라도 가동률 105% 이상 과부하 부서는 월 채용/조직 한도 및 안전 현금 범위 내에서 승인 정원을 자동 확보해 증원.

### 3) 실제 같은 정기 주주총회 (대표이사 안건 상정 + 주주 제안 안건 + 채택 방향성)
- **`PlayerCompany.java` & `CompanyDepartmentActionService.java`**:
  - nullable `agmSubmittedAgenda` / `activeAgmMandate` 추가 (기존 세이브 호환).
  - `submitAgmAgenda(playerId, agendaKey)`: 주총 전/중 대표이사(이사회) 안건 0~1건 사전 상정(`NONE` / `CEO_RD_SURGE` / `CEO_SPECIAL_RETURN` / `CEO_GLOBAL_BLITZ` / `CEO_TALENT_ESOP`).
  - 주총 표결 테이블(`ballotAgendas`): 주주 제안 안건 3건(`SH_DIVIDEND_FIRST`, `SH_GOVERNANCE_TRUST`, `SH_GROWTH_REINVEST`) + 대표이사 상정안(제출 시에만 포함).
  - `concludeInteractiveAgm`: 서버에서 미제출 대표이사 안건 채택을 차단하며, 플레이어가 자기 안건을 냈더라도 주주 제안 안건을 대신 선택해 채택 가능. 가결 시 채택 안건이 공식 회사 운영 방향성(`activeAgmMandate`)으로 기록·효과 적용되고 비서 브리핑에도 반영.

### 4) 회사채 시스템 고도화 (신용등급 · 만기 선택 · 50% 부분 상환 · 저금리 차환)
- **`CompanyBond.java` & `CompanyFinanceService.java`**:
  - nullable `creditRating`, `annualRateBps` 추가 (기존 세이브 호환).
  - `evaluateCreditProfile`: 상장·흑자·현금 런웨이·부채비율 기반 실시간 기업 신용등급(`AAA` 연 4.8% ~ `BB` 연 9.2%) 산출.
  - 만기 3택(`12개월 -0.6%p` / `24개월 기준` / `36개월 +0.6%p`).
  - `partialRepayBond`: 활성 회사채 원금의 50% 조기 상환 + 월 이자 50% 비례 절감.
  - `refinanceBond`: 현재 신용등급 금리가 기존 채권 대비 0.3%p 이상 낮을 때 0.5% 수수료로 저금리 차환(만기 연장·이자 절감).

## 2. 검증 결과
- `.\gradlew.bat test --tests "*CompanyPolishEnhancementsTests*" --tests "*CompanyBalanceSimulationTests*" --tests "*AuditPerformanceBenchmarkTests*" --tests "*CompanyFinance*"` → **16/16 통과 (BUILD SUCCESSFUL)**
- 기존 세이브(`./data/building-story`) 미접촉, 배포 미진행.
