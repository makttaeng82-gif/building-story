# 기업 콘텐츠 전체 점검 후속 수정·개선 기록 (2026-12-13)

- 기준 문서: `docs/reviews/company-audit-1213.md`
- 작업 저장소: `D:/codex/gameproject` (`codex/economy-rebalance`, 기존 v0.4.8 미배포 변경 보존)
- 구현자: Gemini (Antigravity)
- 리뷰 상태: **DeepSeek-V4.1-Flash 독립 검수 완료 및 P3 보완 반영** (`orca_session_id:b51c5bf6-b1e6-422a-8ad9-bcca7366b436`)
- 배포 여부: 미배포 (별도 요청 시 진행)

---

## 1. 거래와 의사결정 수정 (6건)

1. **[P1] 출자 프리셋 표시와 실제 차감액 일치 + 확정 전 잔액·이전액 표시** (`main-company-panel.html`, `app.js`)
   - 프리셋 버튼 텍스트의 하드코딩(`권장 3,000억`, `공격적 5,000억`)을 제거하고 `PlayerCompanyService` 단일 정책 상수(`MINIMUM_INVESTMENT=1,500억`, `RECOMMENDED_INVESTMENT=8,000억`, `AGGRESSIVE_INVESTMENT=1조 2,000억`)를 `@moneyText.format(...)`으로 그대로 출력하도록 통일했습니다.
   - 출자 예상 패널에 `법인 이전액(출자금)`(`#companyTransferPreview`)과 `출자 후 개인 잔액`(`#companyPersonalRemainingPreview`)을 추가해 확정 전 실제 차감과 잔액을 확인할 수 있습니다.
2. **[P2] 전액 출자 1억원 단위 위반 수정** (`app.js`)
   - 전액 버튼 클릭 시 보유 현금을 1억원 단위(`100,000,000`)로 내림해 HTML5 `step` 검증을 통과(`checkValidity() === true`)하도록 수정하고, 안내 문구와 미리보기에 출자 후 남는 개인 잔액을 명시했습니다.
3. **[P2] 회사채·부서 출범·IPO 확인창 요약 직접 전달** (`main-company-panel.html`, `app.js`)
   - `app.js`의 주변 DOM 텍스트 정규식 탐색(`matchingSummary`, `departmentNames`)을 제거하고, 각 명령 폼에 명시적 `data-company-period`, `data-company-cost`, `data-company-monthly-cost`, `data-company-departments`, `data-company-risk`를 전달하도록 변경했습니다.
   - 회사채 5%/10% 발행·상환, 부서 출범(해당 1개 팀만 표시), IPO 신청이 정확한 현금 유입/유출·월 비용·기간·담당 부서를 표시합니다.
4. **[P2] 전략재무팀 미출범 시 '분기 배당 결정' 이동 처리** (`CompanyPageModelAssembler.java`, `main-company-panel.html`, `app.js`)
   - 전략재무팀이 미출범이면 업무 현황의 `분기 배당 결정` 상태를 `"전략재무팀 출범 필요"`, 이동 대상을 `department:STRATEGY_FINANCE`로 연결해 클릭 시 전략재무팀 출범 행(`[data-department-launch-key="STRATEGY_FINANCE"]`)으로 스크롤·강조합니다. 출범 후에는 기존대로 배당 정책(`finance`)으로 이동합니다.
5. **[P2] IPO 예상 공모가 원 단위 및 조달금 정확액 표시** (`CompanyPageModelAssembler.java`)
   - 예상·확정 공모가를 원 단위(`%,d원`, 예: `106,000원`)로 표시하고, 예상·확정 조달금은 `MoneyText.formatKoreanExact(...)`로 정확액(예: `3,533억 3,340만 4,000원`)을 표시해 단가×신주 수와 일치시켰습니다.
6. **[P3] IPO 업무 여력 '판정 전' 구분** (`CompanyIpoOverview.java`, `CompanyPageModelAssembler.java`)
   - 전략재무팀 미출범 또는 전문성 0인 선행 조건 미충족 상태에서는 `"부족"` 대신 `"판정 전"`(목표: `"전략재무팀 출범·전문성 확보 후 판정"`)으로 표기해 실제 슬롯 부족과 구분했습니다.

---

## 2. 화면 배치 수정 (4건)

7. **[P2] 1264px 조직표 우측 잘림 해소** (`company.css`)
   - `.company-operation-row` 및 `.business-group .company-operation-row`의 최소 열 너비와 간격을 조정해 1264px에서도 가로 넘침 `0px` 달성.
8. **[P2] 1440px(및 1264px) 업무표 상태 열 잘림 해소** (`company-reporting.css`)
   - `.work-columns`의 열 비율을 조정해 기한·상태 열을 우선 보존하며 1264·1440·1920px 전 구간 가로 넘침 `0px` 달성.
9. **[P2] 핵심제품 상세 탭 2×2 배치 + 장애 배지 및 상단 경고** (`company.css`, `main-company-panel.html`, `CompanyPageModelAssembler.java`, `app.js`)
   - `.company-detail-section-tabs`를 `repeat(2, minmax(0, 1fr))` 2×2 그리드로 변경해 4개 탭(`비용`, `제품`, `시장`, `장애`)이 모두 기본 뷰포트 안에 표시되도록 수정했습니다.
   - 미해결 장애가 있으면 탭에 `장애 (1)` 경고 스타일(`is-alert`)을 표시하고, 치명(`CRITICAL`) 장애 시 상단 법인현금 상태에 `"긴급 장애 대응 필요"`(danger)를 표시합니다.
10. **[P3] 배당 상세 및 재무 전망 줄바꿈 방지** (`company.css`, `company-reporting.css`)
    - `.company-dividend-policy dl > div`와 `.company-financial-forecast p`를 라벨/값 세로 배치하고 값 영역에 `white-space: nowrap`을 적용해 `'1년 2분기'`와 금액 단위 분리를 방지했습니다.

---

## 3. 콘텐츠 개선 (실제 계산 근거 기반, 예시 수치 미사용)

- **창업팀 구성 안내** (`main-company-panel.html`, `app.js`): 정원·부서 조건 미달 시 실제 선택 인원 기준으로 다음 행동(`개발 N명 해제 후 영업 M명 · 운영 K명 필요`)과 계약금·월 급여 합계를 표시합니다.
- **클라우드 요금제 비교 미리보기** (`main-company-panel.html`, `app.js`): 현재 요금제·처리수요와 변경 선택 요금제의 클라우드 한도·월 비용 변화를 실시간 비교 표시합니다.
- **경영 진단 연결** (`main-company-reporting.html`, `app.js`): 분기 경영보고 상세에 담당 부서 조치 버튼(연산 인프라·클라우드 요금제 비교, 핵심 제품·매출/장애, 영업·마케팅, 전략재무)을 연결해 클릭 시 보고서를 닫고 해당 구역으로 이동합니다.
- **성장·IPO 조건별 해결 안내** (`CompanyPageModelAssembler.java`, `main-company-panel.html`, `app.js`): 성장단계(월 반복매출·유료 이용자) 및 IPO 미충족 조건마다 실제 부족량과 해결 화면 이동 버튼을 연결했습니다.

---

## 4. 검증 결과

- **기업 관련 Gradle 테스트**:
  - `CompanyAudit1213Tests`: 2 / 2 통과
  - `CompanySettlementServiceTests`, `CompanyIpoServiceTests`, `CompanyFinanceServiceTests`, `PlayerCompanyServiceTests`, `CompanyControllerTests`, `CompanyReportingModelAssemblerTests`: **62 / 62 통과**
  - 앞서 전체 `*Company*` `*Product*` 필터 실행 165건 중 수정 대상 2건 외 163건 전건 통과 확인
- **실제 Chrome 1264×749 · 1440×900 · 1920×900 실측 (격리 8080 서버 · 인메모리 H2 DB)**:
  - 설립 화면 (`1,500,002,012,345원` 계정): 프리셋 `최소 1500억원` / `권장 8000억원` / `공격적 1조2000억원`, 전액 클릭 시 `1500000000000` (`allValid: true`), `transferPreview: 1조5000억원`, `personalRemaining: 3201만원`, 전 해상도 `pageOverflow: 0`
  - 운영 화면 (월 결산 3회 후): 1264·1440·1920px 모두 `pageOverflow: 0`, `maxOpRowOverflow: 0`, `maxWorkRowOverflow: 0`, `tabNavOverflow: 0` (`비용`, `제품`, `시장`, `장애` 4개 탭 전부 뷰포트 내 표시)
- **기존 세이브**: `./data/building-story` 미변경 보존.

---

## 5. 독립 검수 결과 및 후속 보완 (DeepSeek-V4.1-Flash)

- **결과**: 10개 점검 항목 및 콘텐츠 개선 반영 확인, **신규 P1/P2 없음**, 전체 `gradlew test` **421건 실패 0 · 에러 0 통과**.
- **P3 보완 반영**:
  1. `main.html:87` `companyTopMetrics[0].note`에 `th:classappend="${companyTopMetrics[0].tone}"` 및 `.status-subline.danger` 스타일 추가(치명 장애 시 상단바 빨간색 경고 적용).
  2. `app.js` 출자 후 개인 잔액 프리뷰(`#companyPersonalRemainingPreview`)를 원 단위(`toLocaleString("ko-KR") + "원"`)로 정확 표기해 9,999원 이하 절사 제거.
  3. `app.js` 클라우드 요금제 비교 미리보기에 **월 영업손익 영향**과 **남는 클라우드 용량** 계산 표시 추가.
- **남은 사항**:
  - 권장(8,000억)·공격적(1조 2,000억) 출자 금액은 서버 상수(`PlayerCompanyService`)를 단일 기준으로 통일했으며, 기획적으로 다른 금액을 원할 경우 해당 상수만 변경하면 버튼·입력·미리보기·서버가 함께 바뀝니다.
  - 상장 후 장기 균형, 모든 계약·장애 분기, 라이트 테마는 이번 범위에서 미검증 상태입니다.
