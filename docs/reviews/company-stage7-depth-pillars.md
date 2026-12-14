# 기업 컨텐츠 7단계 — 깊이감 3대 축 구현 보고서 (전략 포지셔닝·라이벌 / 2막 스토리 체인 / 핵심인재 1:1 면담)

- **기준 저장소**: `D:/codex/gameproject` (`codex/economy-rebalance`)
- **목표**: ① 회사 전략 포지셔닝 & 1:1 라이벌 대결 구도, ② 인과관계 2막 스토리 체인 4종, ③ 핵심인재 1:1 대화형 면담 모달 구현 (기존 세이브 100% 호환, 다크/라이트 공용 테마)

---

## 1. 구현 내역

### 1) 회사 전략 포지셔닝 & 1:1 라이벌 구도 (`PlayerCompany.java`, `CompanyMarketService.java`, `CompanyPageModelAssembler.java`)
- `PlayerCompany.strategicPositioning` (nullable, 기본 `UNDECIDED`) 및 `POST /companies/strategic-positioning`:
  - `FOUNDATION_MODEL` (초격차 모델 · 라이벌 `프론티어AI`): 기술 가중치 0.35→0.40 강화, 마케팅 0.15→0.11 트레이드오프
  - `MASS_PLATFORM` (대중 플랫폼 · 라이벌 `모두AI`): 마케팅 0.15→0.20 · 브랜드 0.10→0.13 강화, 기술 0.35→0.30 트레이드오프
  - `ENTERPRISE_TRUST` (엔터프라이즈 신뢰 · 라이벌 `트러스트랩`): 안정성 0.15→0.18 · 보안 0.12 반영, 마케팅 0.15→0.08 트레이드오프
- 대표실에 `company-rival-board`를 배치해 지정 라이벌과의 벤치마크·점유율 격차 및 `라이벌 우세 / 추격 중` 배지를 실시간 표시.

### 2) 인과관계 2막 스토리 체인 4종 (`CompanyDilemmaService.java`)
- 과거 CEO 결재 선택에 따라 2~3개월 뒤 **후속 2막 딜레마**가 최우선 발생하는 4대 스토리 아크 추가 (새 테이블 0개):
  1. `OPEN_SOURCE_RELEASE` (`RELEASE_WEIGHTS`) → **`ARC_OPENSOURCE_CLONE`** (해외 경쟁사 무단 상용화 포착)
  2. `ENTERPRISE_CUSTOM_RFP` (`ACCEPT_CUSTOM`) → **`ARC_CUSTOM_EXPANSION`** (전 계열사 본계약 확대 요청)
  3. `RESEARCH_LAB_SPINOFF` (`FUND_FULL_LAB`) → **`ARC_LAB_BREAKTHROUGH`** (독립 R&D 랩 차세대 추론 돌파구)
  4. `AI_STARTUP_ACQUISITION` (`FULL_ACQUISITION`) → **`ARC_PMI_CLASH`** (인수 스타트업-기존 팀 기술 문화 충돌)

### 3) 핵심인재 1:1 대화형 면담 모달 (`CompanyCoreEmployee.java`, `CompanyWorkforceService.java`, `CompanyController.java`, `main-company-panel.html`, `app.js`, `company.css`)
- `CompanyCoreEmployee.lastInterviewedMarketMonth` (nullable, 2개월 쿨다운) + `POST /companies/workforce/interview` (3초 중복 제출 가드).
- 인재의 실제 상태(퇴사 위험 60+ / 팀장 / 일반 핵심인재)에 맞춘 맞춤 대사와 3택 답변:
  - `BONUS_AND_RAISE` (특별 격려금, 연봉 15%): 퇴사위험 -35 · 경험치 +8
  - `EMPOWER_VISION` (핵심 권한 위임, 비용 없음): 퇴사위험 -18 · 경험치 +4
  - `STRICT_EXPECTATION` (성과 중심 독려, 비용 없음): 완성도 +1 · 안정성 +1 · 퇴사위험 +8
- `<dialog class="company-interview-modal">`은 `hasBlockingOverlay()` 연동 자동 일시정지, `textContent` 전용으로 XSS 원천 차단.

---

## 2. 검증 결과 및 DeepSeek 독립 검수 반영
- DeepSeek 독립 검수 결과: **P1 0건**, **P2 1건**, **P3 4건**, 전체 `gradlew test` **432건 실패 0 · 에러 0** 확인.
- 반영 완료 내역:
  - **[P2 해소]** `CompanyDilemmaEventRepository.existsByCompanyAndDilemmaKey` + `CompanyDilemmaService.followUpStoryArc`: 이미 발생한 2막 스토리 아크의 중복 재발을 원천 차단.
  - **[P3-2 해소]** `CompanyPageModelAssembler`: `companyMarketService.snapshot(company)`를 1회만 호출해 `companyMarket`과 `companyRivalComparison`에서 재사용(중복 DB 조회 제거).
- 최종 테스트: `CompanyPolishEnhancementsTests` (9/9) + `AuditPerformanceBenchmarkTests` 전건 통과 (`BUILD SUCCESSFUL`).
- 기존 `./data/building-story` 세이브 미접촉, 배포/패키징 미진행.
