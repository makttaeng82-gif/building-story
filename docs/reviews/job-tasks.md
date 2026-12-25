# 재직 중 직장 업무(O/X 서류 판정) 및 퇴직금 개편 리뷰 문서

- 작업 브랜치/폴더: `job-minigame` (`C:/Users/maktt/orca/workspaces/gameproject/job-minigame`, 기준 커밋 `869f38b`, 미커밋)
- 구현자: Gemini
- 독립 검토자: Claude (검토 완료, 4절)

---

## 1. 구현 요약

### 규칙 및 서버 로직
- **단일 계산원 (`JobWorkService`)**:
  - 재직 중 월급: `max(75만원, min(450만원, 완료 건수 × 50만원))` — 0~1건 75만원(25%), 2건 100만원, 3건 150만원, 6건 300만원(100%), 9건 450만원(150% 상한).
  - 퇴직금: `경과일 × 30만원` (`SEVERANCE_PER_DAY = 300_000L`, `EventFlowService` 연동).
  - 4종의 월간 기준(지출결의서·출장비 정산·계약서 날인·법인카드 내역)을 달마다 순환하며, `(playerId, year, month, cardIndex)` 시드로 애매하지 않은 O/X 카드를 서버에서 결정적으로 생성·검증.
  - 오답 시 감점 없이 건수만 늘리지 않고 까닭 1줄 반환 후 다음 카드로 진행.
  - 이미 처리한 `cardIndex` 중복 제출은 `DUPLICATE`로 무시(이중 집계 방지), 9건 달성 후 추가 요청은 `ALREADY_DONE`, 퇴사 후 요청은 `400 Bad Request` 거절.
  - 매월 1일 월급 지급 후 `Player.resetMonthlyJobWork()`로 완료 건수·카드 번호를 0으로 초기화.
  - 기존 저장본 호환: `Player.monthlyJobTasksCompleted == null`이면 그 달만 기존 300만원 지급 후 다음 달부터 새 규칙 적용.
- **데이터 모델 (`Player`)**:
  - 새 테이블 없이 nullable 정수 컬럼 2개(`monthlyJobTasksCompleted`, `monthlyJobCardIndex`)만 추가. 신규 생성자는 `0, 0`으로 시작해 첫 달부터 새 규칙 적용.
- **API (`JobWorkController`)**:
  - `GET /api/job-work`, `POST /api/job-work/submit` (`SessionKeys.PLAYER_ID` 인증).
- **월급·퇴직금 연동 및 문구 통일**:
  - `SettlementService`, `EventFlowService`, `GameController`(`/asset-flow`), `CompanyPhoneService`(폰 달력), `MainPageModelAssembler`, `BeginnerGuide`, `main-beginner-guide.html`, `help-modal.js`, `EconomyBalanceSimulator`.

### 화면 및 연출
- **상단 직장 카드 (`main.html`, `job-work.css`)**:
  - 첫 줄 `직장` + `N/6건 · 예상 월급 ○○만원`, 둘째 줄 `업무 하기`(9건 달성 시 `이번 달 업무 끝` 비활성) + `퇴사` 버튼(또는 `퇴사 D-N`).
  - 첫 달(1년 1월, 미시작)에는 금색 강조(`is-hint`)로 1회 안내.
  - 퇴사 후 및 기업/사옥 화면에서는 카드·CSS·모달을 렌더링하지 않음.
- **O/X 서류 판정 모달 (`fragments/job-work-modal.html`, `job-work.css`, `job-work.js`)**:
  - 창이 열린 동안에도 게임 시간이 흐른다(5절). 단축키와 다른 창은 끼어들지 않는다.
  - `--shell-*` 색 변수, 금색 1종(`--shell-gold`), 영어 머리말·이모지 없음, 12px 이상, 다크·라이트 테마 대응.
  - 기존 녹음 도장 효과음(`playSfx("stamp-seal", 0.85)`) 사용, 키보드 `←`(반려) / `→`(승인) 지원, 동작 줄이기(`prefers-reduced-motion` / `data-reduced-motion`) 준수.
  - 정적 파일 캐시 버전 갱신: `job-work.css?v=2`, `job-work.js?v=1`, `help-modal.js?v=premium-v9`, `app.js?v=premium-v11`.

---

## 2. 변경 파일 목록

### 신규 파일
- `src/main/java/com/game/buildingstory/service/JobWorkService.java`
- `src/main/java/com/game/buildingstory/web/JobWorkController.java`
- `src/main/resources/templates/fragments/job-work-modal.html`
- `src/main/resources/static/job-work.css`
- `src/main/resources/static/job-work.js`
- `src/test/java/com/game/buildingstory/service/JobWorkTests.java`
- `docs/reviews/job-tasks.md`

### 수정 파일
- `src/main/java/com/game/buildingstory/domain/Player.java`
- `src/main/java/com/game/buildingstory/service/EventFlowService.java`
- `src/main/java/com/game/buildingstory/service/SettlementService.java`
- `src/main/java/com/game/buildingstory/service/CompanyPhoneService.java`
- `src/main/java/com/game/buildingstory/web/GameController.java`
- `src/main/java/com/game/buildingstory/web/MainPageModelAssembler.java`
- `src/main/java/com/game/buildingstory/web/BeginnerGuide.java`
- `src/main/resources/templates/main.html`
- `src/main/resources/templates/fragments/main-beginner-guide.html`
- `src/main/resources/static/app.js`
- `src/main/resources/static/help-modal.js`
- `src/test/java/com/game/buildingstory/simulation/EconomyBalanceSimulator.java`

---

## 3. 검증 결과

### 자동 테스트
- `JobWorkTests` (9건 통과): 0/1/2/3/6/9/12건 월급, 오답 무감점·까닭 표시, 중복 `cardIndex` 무시, 9건 상한, 매월 1일 정산 및 초기화, 옛 저장(`null`) 첫 달 300만원 유예 후 새 규칙 전환, 퇴사 후 거절, 경과일 × 30만원 퇴직금(181일 = 5,430만원), `/api/job-work`·`/api/job-work/submit` MockMvc 세션·거절 테스트.
- 전체 테스트 (`./gradlew.bat test --max-workers=1`, `BelowNormal` 우선순위): **663건 중 662건 통과, 1건 실패**
  - 실패 1건: `CompanyPolishEnhancementsTests > stage15_longTermAccumulatedSaveKeepsSqlAndHtmlBounded()` (`CompanyPolishEnhancementsTests.java:1078`, `view=company` HTML 크기 `353,634` vs 상한 `350,000`). 원인은 4절 참고(작업 폴더의 줄바꿈 형식 차이).

### 실제 브라우저 화면 검증
- 임시 포트 `18388` + 임시 H2 DB + 헤드리스 브라우저(CDP)로 `390 / 1200 / 1440 / 2530` × `dark / light` 전 구간 실측 및 캡처 확인.
- 캡처 위치: `C:/Users/maktt/AppData/Roaming/orca/chat-scratch/2148edc1898f55a59c8c7fbe42d6f798/results/job-work-shots/`
  - `topbar-{390,1200,1440,2530}-{dark,light}.png` (8장)
  - `modal-{390,1440}-{dark,light}.png` (4장)
- 확인 결과:
  - `1200 / 1440 / 2530`: 상단 직장 카드 높이 `47px`로 인접 카드(`47px`)와 동일, 가로 넘침 없음(`overflow <= 0`), 버튼 잘림 없음.
  - `390`: 가로 넘침 `0px`, 버튼 잘림 없음, 모달 폭 `352px`로 화면 안에 정상 배치.
  - 모달 열기·버튼 클릭·키보드(`ArrowLeft`) 제출·상단 카드 실시간 갱신 모두 동작, 콘솔 JS 오류 `0건`.
  - 1차 캡처에서 발견한 2건(`JobWorkController` 세션 키 `SessionKeys.PLAYER_ID` 불일치, `job-work.css` `[hidden]` 우선순위 및 승인 버튼 글자 명암)은 수정 후 재캡처해 해소 확인.

---

## 4. 독립 검토 결과 (Claude)

- 규칙, 중복 제출 방지, 정산과 초기화, 옛 저장본 유예, 퇴직금 계산은 코드에서 확인했고 지적이 없다.
- 실패 1건은 기준 커밋의 결함이 아니다. 기준 커밋은 본 작업 폴더에서 655건 모두 통과했다. `job-minigame` 폴더는 템플릿 40개가 CRLF로 꺼내져 있어(본 폴더는 14개) 같은 화면의 글자 수가 늘었다.
- P2, 수정: 결과가 나온 직후 창을 닫으면 상단 카드의 건수와 예상 월급이 바뀌지 않았다. 응답을 받는 즉시 갱신한다.
- P2, 수정: 틀린 까닭이 0.65초 뒤 다음 서류 아래에 그대로 남아 다음 서류의 단서처럼 보였다. 1.5초 보여 주고 지운다.
- P2, 수정: 도장이 금액과 영수증 칸을 가려 틀린 까닭을 확인할 수 없었다. 제목 오른쪽 빈자리로 옮겼다.
- P3, 수정: 6건을 넘기면 "9/6건"으로 보였다. 7건부터 "7/9건"으로 표시한다.
- P3, 수정: 처리에 실패해도 도장이 찍힌 채 남았다.

---

## 5. 시간이 흐르는 채로 업무하기 (사용자 요청, 구현 Claude)

- 창을 여는 동안 시간이 멈추면 초반의 빈 시간을 채우지 못하고 플레이만 길어진다. 일시정지를 없애고 창 머리에 게임 날짜를 보여 준다.
- `app.js`의 `hasPausingOverlay`(시간을 멈추는 창)와 `hasBlockingOverlay`(단축키·다른 창을 막는 상태)를 나눴다. 직장 업무는 뒤쪽에만 든다.
- 월급날, 이벤트, 경매로 화면이 새로 그려지면 창을 이어서 연다. 이벤트와 경매가 먼저 나오고, 끝나면 다시 열린다. 직접 닫으면 다시 열리지 않는다.
- 도장이 찍히는 동안에는 화면을 새로 그리지 않는다.
- 서류에 달 번호를 넣어, 달이 바뀌는 사이에 낸 지난달 서류를 이번 달 서류로 치지 않는다.
- 확인: 실제 화면(`/play`)에서 2배속으로 1월 3일부터 2월 8일까지 창을 연 채 진행했다. 후배 이벤트 뒤 이어서 열렸고, 월급날에 닫혀 보인 시간이 없었으며, 9/9건에서 0/6건과 새 기준으로 바뀌었다. 자바스크립트 오류 없음.
- 장면 1단계와 합친 뒤 전체 테스트 668건, 자바스크립트 21건 통과.
