# 가이드·튜토리얼 직장 업무 안내 및 도움말 최신화 리뷰 문서

- 작업 브랜치/폴더: `guide-refresh` (`C:/Users/maktt/orca/workspaces/gameproject/guide-refresh`, 기준 커밋 `ea79107`, 본 브랜치에 병합)
- 구현자: Gemini
- 독립 검토자: Claude

---

## 1. 변경 파일 목록

- `src/main/java/com/game/buildingstory/web/BeginnerGuide.java`: 재직 중 1단계 초보자 미션 제목·설명에 직장 업무(시간이 흐르는 동안 처리, 건당 50만원, 75~450만원, 오답 무감점, 퇴직금 근무일×30만원) 전면 배치
- `src/main/resources/templates/fragments/main-beginner-guide.html`: `1. 기본 흐름` 상단 콜아웃을 「재직 중 직장 업무와 월급」으로 개편하고, 시간이 흐르는 채로 진행하는 예외를 명시. 기업 화면 HTML 350,000자 상한을 지키기 위해 `3. 대출 시스템`의 중복 문구를 줄여 전체 길이를 기존보다 줄임
- `src/main/resources/static/spotlight-tutorial.js`:
  - `.status-card-job`을 비추는 선택 단계(`optional: true`)를 3단계(자산 현황 바로 다음)로 추가
  - `resolveActiveSteps()`로 `.status-card-job`이 없는 화면(퇴사 저장, 기업·사옥 화면)에서는 해당 단계를 자동 제외하고 `n / 총` 카운터를 재계산(재직 9단계 / 퇴사 8단계)
  - 튜토리얼 열기 시 열린 직장 업무 창(`[data-job-work-dialog][open]`)을 먼저 닫고, 직장 업무 창이 열린 상태에서는 자동 튜토리얼이 겹쳐 뜨지 않게 차단
  - 옛 버튼명 `"건물 정보 보기"` → `"보유 건물 비교"` 수정
- `src/main/resources/static/job-work.js`: 튜토리얼(`[data-spotlight-tutorial]:not([hidden])`)이 열려 있을 때 업무 창이 겹쳐 열리지 않도록 가드 추가
- `src/main/resources/static/help-modal.js`: v0.5.8~`ea79107` 변경 사항 전수 대조 및 틀린/누락된 설명 갱신
- `src/main/resources/static/app.js`, `src/main/resources/templates/main.html`: 정적 파일 캐시 버전 갱신 (`help-modal.js?v=premium-v10`, `spotlight-tutorial.js?v=premium-v4`, `job-work.js?v=2`, `app.js?v=premium-v13`)
- `docs/reviews/guide-refresh.md`: 본 리뷰 문서

---

## 2. 도움말에서 고친 틀린·누락된 설명 (전/후 및 코드 근거)

| 항목 | 위치 (`help-modal.js`) | 변경 전 | 변경 후 | 코드 근거 |
|---|---|---|---|---|
| 퇴사 가능 시점 | `reputation` (201행) | "6개월 도달 시 퇴사 선택창 제공 · 원할 때 상단 직장 카드에서 전업 건물주로 전환 가능" (30일 제한·가능 시점 누락) | "가입 30일 뒤부터 상단 직장 카드에서 언제든 퇴사 가능 · 6개월 도달 시 퇴사 선택창 1회 표시 · 퇴사하면 직장 업무가 끝나고 퇴직금(근무일 × 30만원) 수령" | `Player.java:694-700` (`canResign`: `elapsedDays > 30`), `EventFlowService.java:27` (`AUTO_RESIGN_DAY = 181`), `JobWorkService.java:26` (`SEVERANCE_PER_DAY = 300_000L`) |
| 직장 업무·시간 흐름 | `first-day`, `time-flow` (18-35행) | 직장 업무가 문단 끝 한 줄에만 있고, "안내 창이 열려 있는 동안 시간이 멈춤"으로만 표기 | 시간이 흐르는 동안 처리, 건당 50만원(75만~300만~450만원), 매달 기준 변경, 오답 무감점, 퇴사 시 종료 명시 + `time-flow`에 "직장 업무 창만 시간이 계속 흐른다" 명시 | `JobWorkService.java:20-26`, `app.js:2088`, `job-work.js:1-6` |
| 새 도시 개방 장면 | `reputation` (202행) | 누락 | 조건을 채우고 미진입한 도시는 다음 날 도시 화면에서 개방 장면과 정착지원금·첫 건물 안내가 1회 뜨며 바로 이동 가능 | `CityOpeningService.java:28-59`, `city-opening.html:1-39` |
| 초대형 오너리스크 확률 노출 | `stocks-event-chain` (385행) | "15% 확률로 중대 위반으로 확대됩니다." | "드물게 중대 위반으로 확대되며, 이 경우에만 대표가 교체됩니다." (내부 확률 제거) | 도움말 원칙(내부 확률 비공개) |
| 기업 경영 진단 옛 명칭 | `company-operations` (455행) | "상단 「기업 경영 진단」과 그 옆의 성장단계 조건 버튼을 누르면..." | "상단 「지금 할 일」 카드와 성장단계 조건 버튼을 누르면..." | `company-guidance.html:2-8` (`companyDiagnosis` 삭제됨) |
| 기업 화면 구역 접기 | `company-operations` (457행) | 누락 | 「지금 할 일」·「업계 판도」·「성장단계」·「임원 비서 기여도」·「업무·뉴스·보고」 접기/모두 접기 및 기한 결정·정산 바·체불 경고 유지 안내 추가 | `company-fold.js:1-51`, `company-fold.css:1-50` |
| 인사팀 부족 채용 안내 | `company-org-systems` (543행) | 한도 언급만 있고 부족 시 안내 누락 | 인사팀이 부족해 채용이 막히면 화면에서 원인과 필요한 인원을 안내함을 명시 | `CompanyWorkforceService`, `CompanyGuidanceService` (`d7dd88d`) |
| 상장식 장면 | `company-ipo-rules` (603행) | 상장 뒤 주식 화면 연계만 있고 상장식 누락 | 상장 확정 시 상장식 장면(북을 쳐 공모 자금·시가총액·지분 변화 확인) 안내 추가 | `CompanyListingSceneView.java`, `company-listing-scene.js` |
| 보유 건물 비교 옛 버튼명 | `building-overlay` (756행), `spotlight-tutorial.js` (121행) | "상단 「건물 정보 보기」" | "상단 「보유 건물 비교」" | `main-city-panel.html:34` |
| 효과음 개수 표기 | `display-settings` (780행) | "효과음 6종" | "효과음" (도장 등 추가 효과음 반영) | `assets/sfx/` (`stamp-seal.mp3`, `ipo-drum.mp3` 등) |

*(v0.5.8 이후 추가된 첫 제품 개발 선택·부서 업무 대가·주주 명패·주주총회 투표·고객사 계약/중견계약·글로벌기업 5조원·주식 개편 1~5단계·경쟁 3사 순위 다툼은 기존 `help-modal.js`에 이미 최신 수치로 반영되어 있음을 코드와 대조 확인했습니다.)*

---

## 3. 검증 결과

### 자동 테스트
- `./gradlew.bat test --max-workers=1` (`BelowNormal` 우선순위): **전체 통과 (BUILD SUCCESSFUL, 668건 통과, 실패 0건)**
  - `CompanyPolishEnhancementsTests.stage15_longTermAccumulatedSaveKeepsSqlAndHtmlBounded` 포함 통과 (기업 화면 HTML 350,000자 상한 유지).

### 브라우저 화면 및 동작 검증
- 임시 포트 `18389` + 임시 H2 DB(`-Xmx512m`) + 헤드리스 브라우저(CDP)
- 캡처 위치: `C:/Users/maktt/AppData/Roaming/orca/chat-scratch/2148edc1898f55a59c8c7fbe42d6f798/results/guide-refresh/`
  - `tutorial-job-{390,1440}-{dark,light}.png` (4장)
  - `guide-{390,1200,1440,2530}-{dark,light}.png` (8장)
  - `help-{390,1440}-{dark,light}.png` (4장)
- 확인 결과:
  - 초보자 배너: `"직장 업무로 월급을 올리고 첫 정산을 확인하세요"` 및 핵심 수치 정상 표시.
  - 튜토리얼-업무 창 겹침 방지: 업무 창이 열린 상태에서 튜토리얼을 열면 업무 창이 자동 닫힘(`jobOpenBefore: true -> jobOpenAfter: false`).
  - 튜토리얼 단계 수: 재직 중 `.status-card-job` 존재 시 `1 / 9 ~ 9 / 9`(3단계: `"재직 중 직장 업무와 퇴사"`), `.status-card-job` 부재 시(퇴사 저장) `1 / 8 ~ 8 / 8`(3단계: `"보유 건물과 상세 오버레이"`로 건너뜀).
  - `390 / 1200 / 1440 / 2530` × 다크·라이트: 가로 넘침 없음(`overflow <= 0`), 잘림·겹침 없음, JS 오류 `0건`.

## 4. 독립 검토 (Claude)

- 변경 전체를 읽고 코드와 대조했다. 틀린 수치는 없었다.
- 병합하면서 고친 것: 튜토리얼 표의 제목이 "월급 범/위"처럼 낱말 중간에서 줄바꿈되던 것(`spotlight-tutorial.css`), "B등급 연체 시 중단"에 빠진 대상(신규 대출), 가이드 제목의 벌어진 괄호.
- 도움말에 「도시의 불빛」 한 줄을 더했다.
