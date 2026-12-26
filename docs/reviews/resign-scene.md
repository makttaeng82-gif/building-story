# 퇴사 장면 (`resign-scene`) 구현 및 검증 기록

## 1. 변경 목적과 범위
- 기존 일반 이벤트 팝업 2단계(`RESIGN_CONFIRM` → `RESIGN_PAYOUT`)를 `scene-kit.js` 기반 전체 화면 장면으로 전환했다.
- 퇴직금 공식(`근무일 × 30만원`, `JobWorkService.severanceAmount`), 퇴사 가능일(30일), 6개월 권유 시점(181일), 이벤트 키·효과 처리·취소 흐름(`/events/{id}/cancel`)은 변경하지 않았다.
- 1024×1024 정사각 일러스트(`resign-think.jpg`, `resign-submit.jpg`)의 말풍선과 인물 얼굴이 어떤 화면 비율(`1920×1000`, `1300×820`, `1300×600`, `390×844`)에서도 잘리거나 글자에 가려지지 않도록 정사각 액자(`object-fit: contain`)와 설명 패널을 분리해 배치했다.

## 2. 변경 파일
- `src/main/java/com/game/buildingstory/service/EventFlowService.java`: `RESIGN_CONFIRM_EFFECT`, `RESIGN_PAYOUT_EFFECT` 상수 가시성 공개(로직 무변경).
- `src/main/java/com/game/buildingstory/web/ResignSceneView.java`: 퇴사 고민(`CONFIRM`) 및 사직서 제출·퇴직금 수령(`PAYOUT`) 장면 뷰 레코드 추가.
- `src/main/java/com/game/buildingstory/web/MainPageModelAssembler.java`: `resignScene` 모델 속성 추가.
- `src/main/resources/templates/fragments/resign-scene.html`: 2단계 퇴사 장면 `<dialog>` 프래그먼트 추가.
- `src/main/resources/static/resign-scene.css`: 데스크톱 2단·모바일 세로 스택 정사각 액자 레이아웃 및 다크/라이트 공용 대비 스타일 추가.
- `src/main/resources/static/resign-scene.js`: `scene-kit.js` 기반 순차 연출, `PAYOUT` 퇴직금 카운트업, 기존 SFX(`deal-paper`, `stamp-seal`, `cash-mid`/`cash-big`, `achieve`) 연결, 오클릭·`Esc`·연출 중 `Enter`/`Space` 오제출 차단.
- `src/main/resources/templates/fragments/main-modals.html`: 일반 이벤트 모달에서 `resignScene == null` 조건 추가.
- `src/main/resources/templates/main.html`: `resign-scene.css?v=1` 및 `resign-scene` 프래그먼트 연결(`app.js` 버전 번호 무변경).
- `src/main/resources/static/app.js`: `hasPausingOverlay`, `hasFullscreenScene`, `showResignScene` 호출 연결.
- `src/main/resources/static/patch-notes-modal.js`: `PENDING_WINDOWS`에 `[data-resign-scene]` 추가.
- `src/test/java/com/game/buildingstory/service/ResignSceneTests.java`: 직접 퇴사·취소, 6개월 권유·2단계 전환·새로고침 유지·정확한 퇴직금 1회 지급 자동화 테스트 추가.

## 3. 검증 내역
- Java 단위·통합 테스트: `ResignSceneTests`, `FoundingStorySceneTests` 통과(5/5).
- JS 테스트: `node --test src/test/js/*.test.mjs` 통과(34/34).
- 실브라우저(임시 포트 `18470`, 임시 H2 DB) 캡처 및 DOM 검사:
  - 대상: `CONFIRM`, `PAYOUT` × `1300×820`(다크), `1300×600`(다크), `1920×1000`(라이트), `390×844`(다크·라이트).
  - 확인: `resign-submit.jpg` 말풍선·얼굴 무잘림·무가림(`overlapArea: 0`, `overflowX: false`), `Esc` 무반응, 콘솔/런타임 오류 0건, 실제 퇴직금 금액 일치, 고민 단계 초점 안전 버튼(`직장 계속 다니기`) 고정.

## 4. 독립 리뷰 상태
- 구현자: Gemini (`resign-scene` 브랜치)
- 독립 리뷰어: Claude (완료)
- 합치며 고친 것:
  - 건너뛰려고 두 번 연달아 누르면 두 번째 클릭이 방금 나타난 퇴사 버튼에 닿을 수 있어, 연출이 끝난 뒤 0.4초 동안 클릭을 막았다.
  - 항목 사이 선이 두 줄로 겹쳐 보이던 것을 한 줄로 바꿨다.
  - "세종 2호부터 매입할 수 있습니다"는 평판이 모자라도 바로 살 수 있는 것처럼 읽혀 평판 조건을 함께 적었다.
  - 일반 이벤트 창에 남아 있던 퇴사 전용 버튼을 지웠다.
  - 전부터 있던 버그: "계속 다니기"를 누른 뒤 같은 날 퇴사를 다시 누르면 이벤트 이름이 겹쳐 서버 오류가 났다. 오늘 취소한 기록을 먼저 지우게 했다(`playerCanOpenTheResignSceneAgainOnTheSameDayAfterCancelling`).
  - "퇴사 여부를 선택하세요." 알림이 퇴사를 마친 화면에 뒤늦게 떠서 없앴다. 장면이 바로 열리므로 필요 없다.
- 퇴직금 계산, 두 번 지급 방지, 새로고침, 취소, 화면별 그림 잘림은 문제없음.
