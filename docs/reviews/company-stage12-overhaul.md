# 기업 컨텐츠 1·2단계 전면 개편 보고서 (채용 UX · 밸런스 · 부서 고유 업무 · CEO 딜레마 12종)

- **기준 저장소**: `D:/codex/gameproject` (`codex/economy-rebalance`)
- **목표**: 직원 고용 복잡도·안내 부족 해소, 확인창·채용 버그 3건 수정, `LARGE`/`GLOBAL` 도달 불가 병목 해소, 유휴 부서 고유 능동 업무 추가, CEO 경영 딜레마 12종 확충

---

## 1. 인력 버그 수정 및 밸런스 정상화

1. **서비스운영팀 `operationsCapacity` 하드캡 해소 (`CompanyInfrastructureService.java`)**:
   - 기존: `monthlyCapacity(SERVICE_OPERATIONS) × 5,000` 고정으로 ~1,294만(실유저 ~1,150만명)에서 영구 정지 → `LARGE`(1,500만)·`GLOBAL`(8,000만) 승급 불가.
   - 개선: `CompanyOrganizationSystem` 단계별 운영 자동화 배수 적용(`MANUAL=1x`, `RECRUITING_PAYROLL=2x`, `INTEGRATED_HR=5x`, `ENTERPRISE=15x`, `REGIONAL=35x`, `INTELLIGENT=70x`). 초기(`MANUAL`) 밸런스와 기존 테스트는 100% 보존하면서 `LARGE`/`GLOBAL` 및 상위 연산망(5,000만~6억) 도달 가능.
2. **조직관리 시스템 업그레이드 중 전사 채용 0명 동결 버그 해소 (`CompanyOrganizationService.java`)**:
   - `workPlan()`에서 인사조직팀 `availableCapacity()`를 100% 점유하던 로직을 최대 `65%`로 제한해 업그레이드 기간(2~6개월)에도 상시 채용 처리 여력을 보존.
3. **자동채용 전사 조직관리 한도 돌파 버그 및 루프 조기 중단 수정 (`CompanyOrganizationService.java`, `CompanyWorkforceService.java`)**:
   - `requestAutomaticHires()`에 `workforceService.remainingOrganizationSlots(company)` 캡핑을 추가하고, 고임금 부서 예산 부족 시 `break` → `continue`로 전환해 타 부서 채용 가능.
4. **단기사업 5종 수익성 상향 및 성격 차별화 (`CompanyShortTermProjectService.java`)**:
   - 기존 5종 동일 공식(`work=120, revenue=10%, cost=45%`)을 사업별 작업량(`90~130`), 수익률(`16~24%`), 원가율(`34~40%`)로 차별화하고 수익성을 현실화해 초기 현금 브리지 역할 강화.

---

## 2. 직원 고용·인사 UX 대개선 및 확인창 수정

- **원클릭 즉시 채용 (`POST /companies/workforce/quick-hire`, `CompanyWorkforceService.quickHireGeneralResult`)**:
  - 기존 2단계 수동 절차(정원 변경 → 리로드 → 채용 승인 → 리로드)를 원클릭으로 통합(정원 부족 시 조직 한도 내에서 자동 증원 후 즉시 채용 승인).
  - 기존 수동 정원 변경(`/companies/workforce/headcount`)은 자동채용 예약용 `<details>`로 접어 화면 단순화.
- **프리셋 & 실시간 비용 미리보기 (`main-company-panel.html`, `app.js`, `company.css`)**:
  - `+1명`, `+5명`, `+10명`, (가동률 90% 초과 시) `과부하 해소 +N명` 프리셋 버튼 제공 (`CompanyWorkforceService.recommendedHireCount`).
  - 인원 입력 시 **즉시 채용비 & 입사 후 월 인건비(+20% 복리후생 포함) 증가폭**을 실시간 계산 표시.
  - 상단에 **3중 한도 요약 바**(`이번 달 채용 가능`, `전사 잔여 한도`, `1인 월 인건비`)와 일반인력 vs 핵심인재 역할 가이드 배치, 채용 불가 시 정확한 사유 안내.
- **핵심인재 안내 개선 & 확인창 거짓 표시 버그 수정**:
  - `CompanyCoreTalentView`: 팀장 임명 불가 사유를 실제 조건별(`입사 대기 중` / `5등급 필요` / `리더십 40 필요`)로 정확히 분기, 퇴사 위험 원인 힌트 표시.
  - 인력·조직 5개 명령(`retention`, `training`, `core-hire`, `organization/upgrade`, `departments/actions`)에 실제 `data-company-period`, `data-company-cost`, `data-company-monthly-cost`를 명시해 확인 모달의 거짓 `"즉시 반영 · 비용 없음"` 표시 제거.

---

## 3. 기업 업무 다채로움 확장

1. **유휴 부서 고유 월간 업무 6종 추가 (`CompanyDepartmentActionService.java`)**:
   - 별도 DB 테이블 추가 없이 `CompanyCashTransaction`의 `eventKey` 멱등성(`dept-action:<month>:<key>`)을 재사용해 **화면 조회 시 단 1회 SQL**로 월 1회 실행 제어.
   - **영업마케팅팀**: `대규모 브랜드 캠페인`, `유료전환 집중 프로모션`
   - **인사조직팀**: `전사 역량 강화 워크숍`, `핵심인재 처우·문화 리프레시` (핵심인재 퇴사 위험 직접 완화)
   - **전략재무팀**: `전사 비용·인프라 효율 감사`, `IR·실적 가이던스 브리핑` (상장 시 브랜드 효과 강화)
2. **CEO 경영 딜레마 5종 → 12종 확충 (`CompanyDilemmaService.java`)**:
   - 신규 7종 추가: `DATA_COPYRIGHT_DEAL`(학습데이터 라이선스), `GLOBAL_CLOUD_ALLIANCE`(글로벌 클라우드 제휴), `AI_SAFETY_AUDIT`(AI 안전·윤리 외부 감사), `EXCLUSIVE_ENTERPRISE_PARTNER`(대기업 독점 공급 제안), `RESEARCH_LAB_SPINOFF`(독립 R&D 랩), `ACTIVIST_FUND_PRESSURE`(투자자 효율화 요구), `AI_STARTUP_ACQUISITION`(AI 스타트업 전략적 인수).
   - 총 12종 × 3선택지 = 36가지 경영 의사결정(모두 실제 월 필수비용 기반 실시간 산출).

---

## 4. 검증 결과 및 DeepSeek 독립 검수 반영
- DeepSeek 독립 검수 결과: **P1 0건**, **P2 2건**, **P3 6건** (전체 425개 테스트 통과 확인)
- 반영 완료 내역:
  - **[P2-1 해소]** `CompanyController.quickHireGeneralEmployees`: `rejectDuplicateCompanyCommand` 3초 중복 제출 가드 추가(더블클릭 2회 차감 방지).
  - **[P2-2 해소]** `CompanyWorkforceService` & `CompanyPageModelAssembler.workforceViews()`: 이미 계산한 `remainingMonthlyHires`/`remainingOrgSlots`와 `hasHrDepartment`를 오버로드 메서드로 재사용해 부서 루프 내 중복 DB 조회(약 25~35회) 제거.
  - **[P3-a, c 해소]** `deptQuickHireMax`에 `maximumApprovedHeadcount` 잔여 상한을 반영하고 불가 사유 분기 추가.
  - **[P3-d 해소]** `main-company-panel.html` 부서업무 확인 모달에서 `data-company-monthly-cost`를 `"월 고정비 변동 없음"`으로, 효과 요약은 `data-company-confirm`으로 분리.
- 최종 테스트: `CompanyPolishEnhancementsTests`, `CompanyAudit1213Tests`, `AuditPerformanceBenchmarkTests` 전건 통과 (`BUILD SUCCESSFUL`).
- 기존 `./data/building-story` 세이브 미접촉, 배포/패키징 미진행.
