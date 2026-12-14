# 기업 컨텐츠 6단계 — 비침습 월중(10일·20일) 리듬 & 지분 연동 대화형 정기 주주총회 보고서

- **기준 저장소**: `D:/codex/gameproject` (`codex/economy-rebalance`)
- **목표**: 플레이어 피로도를 높이지 않는 비침습 월중(10일·20일) 기업 리듬 도입, 보유 지분율에 연동되는 3라운드 대화형 정기 주주총회(AGM) 구현

---

## 1. 구현 내역

### 1) 비침습 월중(10일·20일) 분산 이벤트 리듬 (`DailyCompanyMidMonthPulseProcessor.java`)
- `day != 10 && day != 20`인 평소 28일은 **DB 조회 0회**로 즉시 리턴(틱 성능 영향 0).
- **매월 10일**: 운영 중인 기업에 12종 랜덤 현장 뉴스·미니 이벤트 1건을 조용히 발행(강제 팝업 없음, 뉴스 탭에 자연스럽게 누적).
- **매월 20일**: 3개월 주기 CEO 경영 딜레마 조건을 확인해 상단 배너에만 조용히 등록(강제 팝업 없음, 부동산·주식 플레이 중 방해 0).

### 2) 보유 지분율 연동 '대화형 정기 주주총회(AGM)' (`CompanyDepartmentActionService.java`, `CompanyController.java`, `main-company-panel.html`, `app.js`, `company.css`)
- **보유 지분율 연동 초기 우호 찬성률**:
  - `initialApproval = clamp(25 + playerOwnershipPercent × 0.65, 30, 80)`
  - 창업자 지분 80% → **초기 77%** (안정적 경영권, 압도적 가결 유리)
  - 창업자 지분 25% → **초기 41%** (지분 희석 시 기관·소액주주 설득 필수)
- **3라운드 대화형 모달 (`<dialog class="company-agm-modal">`)**:
  - 열람 중 `hasBlockingOverlay()` 연동 자동 일시정지, 3라운드 대화(① 기관투자자 대표 → ② 소액주주 연대 대표 → ③ 사외이사·기술위원)는 클라이언트에서 즉각 반응(실시간 찬성률 게이지 + 50%/75% 마커 + 누적 비용 + 대화 로그).
  - 최종 표결 시 `POST /companies/ipo/agm/conclude` (3초 중복 가드)로 1회 제출 → **서버에서 찬성률·비용·가결/부결을 100% 재계산·검증**:
    - **75% 이상 (압도적 가결)**: 3라운드 누적 효과 + **보너스(브랜드 +2.5 · 마케팅 +3.0 · 주가 +180bp 호재 공시)**
    - **50% ~ 74% (가결)**: 3라운드 누적 효과 + **주가 +70bp 공시**
    - **50% 미만 (안건 부결)**: 집행비 미차감(보전) + **브랜드 -3.0 · 주가 -140bp 공시**

---

## 2. 검증 결과 및 DeepSeek 독립 검수 반영
- DeepSeek 독립 검수 결과: **P1 0건**, **P2 1건**, **P3 5건**, 전체 `gradlew test` **431건 실패 0 · 에러 0** 확인.
- 반영 완료 내역:
  - **[P2 해소]** `CompanyController`: 구형 우회 엔드포인트 `POST /companies/ipo/agm` 제거 → 대화형 3라운드 표결(`POST /companies/ipo/agm/conclude`) 단일 경로로 통일.
  - **[P3-1 해소]** `app.js`: AGM 대화 로그 렌더링을 `innerHTML` 대신 안전한 DOM `createElement` + `textContent`로 교체.
- 최종 테스트: `CompanyPolishEnhancementsTests` 8/8 전건 통과 (`BUILD SUCCESSFUL`).
- 기존 `./data/building-story` 세이브 미접촉, 배포/패키징 미진행.
