# 연출이 이벤트 창 뒤에서 지나가는 문제

- 구현자: 제미나이
- 독립 리뷰어: 클로드 (리뷰 대기)
- 브랜치 / 기준 커밋: `effect-order` (기준 `985a419` = v0.6.1)
- 작업 폴더: `C:/Users/maktt/orca/workspaces/gameproject/effect-order`

## 1. 목적 및 완료 기준

이벤트 창(이벤트 모달, 비서 장면, 결산, 경매, 도시·주식 개방, 업데이트 내역 등)이 열려 있을 때 배경 연출 5종이 창 뒤에서 지나가거나 `sessionStorage`에 "이미 본 상태"로 저장돼 사라지지 않도록 한다.

- 창이 열려 있는 동안 도시 불빛·입주 불빛·현금 증감·칭호 배너·체결 전표가 시작하지 않고, 창이 모두 닫힌 뒤 보인다.
- 창이 없을 때는 지연 없이 기존과 동일하게 나온다.
- 기다리는 동안 도시 그림과 현금 숫자는 최신 값 그대로 유지된다.
- 자동 진행(하루 넘김)을 막거나 늦추지 않는다.
- 기존 월세 받는 날, 사치품 불빛, 건물 매매, 리모델링, 배당 전표 순서를 깨지 않는다.

## 2. 고치기 전 5종 재현 결과 (`985a419`)

1. **도시 불빛 (`city-lights.js`)**: **겹침 확인**. 업데이트 내역(`#patch-notes-dialog[open]`)이 열린 상태에서 `sessionStorage["buildingStory.cityLights"]`가 즉시 `{"cheongju":1}`로 덮어써지고 `.city-lights-canvas`가 창 뒤에서 재생됐다. 창을 닫으면 이미 소비돼 다시 나오지 않았다.
2. **입주 불빛 (`building-lights.js`)**: **겹침 확인**. `buildingDealShown`이나 차단 창을 기다리지 않아, 업데이트 내역 뒤에서 `.building-image-dark` 전환이 즉시 실행되고 `sessionStorage["buildingStory.vacantBuildings"]`가 덮어써졌다. 창을 닫으면 사라졌다.
3. **현금 증감 표시 (`city-atmosphere.js`)**: **겹침 확인**. 업데이트 내역 뒤에서 `+1조원` 배지(`.cash-delta-float`)가 뜨고 `lastCash`가 즉시 덮어써져 창을 닫으면 다시 나오지 않았다.
4. **칭호 배너 (`app.js` `[data-title-promotion]`)**: **겹침 확인**. `z-index: 1200`이라 일반 `.event-modal-backdrop`(`z-index: 50`) 위에 겹쳐 뜨고(예: 설아름 첫 만남 창 상단에 `새 칭호 · 광역 투자 준비` 동시 노출), top-layer `<dialog>.showModal()` 뒤에서는 가려진 채 2.6초 만에 사라졌다.
5. **체결 전표 (`trade-slip.js`)**: **겹침 확인(코드 대조)**. `showTradeSlip`이 차단 창을 확인하지 않고 `sessionStorage.removeItem("buildingStory.tradeSlip")`을 먼저 실행해, 주문 직후 차단 창이 열린 화면에서 전표가 top-layer `<dialog>` 뒤나 모달 위에서 3.1초 만에 소모되는 경로가 존재했다.

## 3. 변경 범위

- [effect-gate.js](../../src/main/resources/static/effect-gate.js) (신규): `shouldDeferEffect`, `waitForUnblocked`(창 없으면 지연 0ms, 창 두 개 연속 대비 `settleMs` 120ms 재확인, 페이지 이동 시 중단), `takePendingTitlePromotion`(리로드로 창이 닫혀도 칭호 문구 유지 후 1회 표시).
- [patch-notes-modal.js](../../src/main/resources/static/patch-notes-modal.js): 350ms 지연 열림 전 `document.body.dataset.patchNotesPending = "1"` 표시 후 타이머 콜백에서 제거(초기 로드 0~350ms 틈새 차단).
- [city-lights.js](../../src/main/resources/static/city-lights.js): `ready` 및 `isBlocked`/`waitReady` 해제 뒤에만 `sessionStorage` 갱신 및 도시 불빛 재생. 대기 중에는 서버가 내려준 최신 도시 그림 유지.
- [building-lights.js](../../src/main/resources/static/building-lights.js): `ready`(`buildingDealShown`) 및 차단 창 해제 뒤에만 `sessionStorage` 갱신 및 `fadeLights` 실행.
- [city-atmosphere.js](../../src/main/resources/static/city-atmosphere.js): 차단 창 해제 뒤에만 `lastCash` 갱신 및 롤업·배지·스파클·가장자리 발광 실행. 대기 중에는 최신 현금 텍스트 유지.
- [trade-slip.js](../../src/main/resources/static/trade-slip.js): `isBlocked`/`waitReady` 확인 후 차단 중이면 `STORE_KEY`를 지우지 않고 대기, 해제 뒤 꺼내 표시.
- [app.js](../../src/main/resources/static/app.js): `isEffectBlocked()`(기존 `hasBlockingOverlay()` + `patchNotesPending` + `#patch-notes-dialog[open]` + 자동 열림 모달) 및 `waitForClearStage()` 연결, 5종 호출부 갱신, `dialog[data-auto-open-modal="1"]` 닫힘 시 속성 제거.
- [main.html](../../src/main/resources/templates/main.html), [dividend-slip.js](../../src/main/resources/static/dividend-slip.js), [rent-day.js](../../src/main/resources/static/rent-day.js): 수정된 JS 모듈의 `?v=` 버전 갱신.
- [effect-order.test.mjs](../../src/test/js/effect-order.test.mjs) (신규): 6개 단위 테스트 추가.

## 4. 검증 결과

- `node --test src/test/js/*.test.mjs`: **42/42 통과** (신규 `effect-order.test.mjs` 6건 포함).
- `.\gradlew.bat test --tests "com.game.buildingstory.web.*" --tests "com.game.buildingstory.service.TitleServiceTests" --no-daemon`: **BUILD SUCCESSFUL**.
- 실제 브라우저 검증(임시 포트 `18483`, 임시 H2 DB, `--mute-audio`):
  - **창 있음(패치노트 열림)**: 도시 불빛·입주 불빛·현금 증감·칭호 배너 모두 대기 및 `sessionStorage` 미소비, 현금 텍스트는 최신 `1조원` 유지.
  - **창 두 개 연속(패치노트 → 도움말)**: 패치노트 닫고 도움말 열린 동안 계속 보류, 도움말까지 닫은 직후 4종 모두 정상 실행 및 `sessionStorage` 1회 소비.
  - **창 없음**: 현금 증감 `+5,000억3,200만원` 지연 없이 즉시 표시.
  - **390px 모바일 / 1300px 데스크톱**: 가로 넘침 `0px`, 콘솔 오류 `0건`.
  - **2배속 자동 진행**: `day 2 → 3` 정상 진행(막힘 없음).
- 미확인 항목:
  - 실제 주식 시장 해금(퇴사+평판 8,250) 상태에서의 실시간 주문 직후 체결 전표와 차단 창 동시 발생은 브라우저에서 직접 재현하지 못하고 `trade-slip.js` 코드 경로와 `effect-gate.js` 단위 테스트로 확인했다.
  - 실제 브라우저 오디오 출력(무음 플래그 사용)과 `prefers-reduced-motion` OS 전환은 코드 경로로만 확인했다.

## 5. 리뷰 반영 (클로드 1차 검토)

- **P2 (창을 닫을 때 도시 그림·건물 불빛이 한 번 되돌아가며 깜빡임)**:
  - [city-lights.js](../../src/main/resources/static/city-lights.js): `ready`/`waitReady` 대기 전에 변화 예정인 도시의 예전 그림(`cityPicture(city, before)`)을 먼저 깔고 3장 이미지를 미리 불러온다. 기다리다 중단되거나 이미지 로드에 실패하면 `now`(새 그림)로 복구하고 `sessionStorage`는 건드리지 않는다. 실제로 시작할 때만 `sessionStorage`에 `stage`를 저장한다.
  - [building-lights.js](../../src/main/resources/static/building-lights.js): 대기 전에 변화 예정인 건물의 예전 불빛 상태(`vacant`이면 `dark.style.opacity = "0"`, `!vacant`이면 `.building-image-dark`를 미리 생성·디코드해 `opacity = "1"`)를 먼저 깐다. 기다리다 중단되면 `restoreAll()`로 새 상태로 복구하고 `sessionStorage`는 건드리지 않는다.
- **P3 (미사용 함수 제거)**:
  - [effect-gate.js](../../src/main/resources/static/effect-gate.js)의 `shouldDeferEffect`와 [effect-order.test.mjs](../../src/test/js/effect-order.test.mjs)의 해당 테스트를 삭제했다.
- **재검증**:
  - `node --test src/test/js/*.test.mjs`: **41/41 통과**.
  - 1300px 프레임별 기록(임시 포트 `18484`, 임시 H2 DB, `--mute-audio`):
    - **창 닫은 뒤(패치노트)**: 닫기 전 `0ms`부터 `city-cheongju-0.webp`, `darkOpacity=1.00`, `sessionStorage` 미소비 → 닫은 뒤 `0ms·80ms` 유지(되돌아감 없음) → `220ms`에 WebGL 캔버스 시작·`sessionStorage` 갱신 → `1200ms` `darkOpacity=0.61` → `2300ms` 완료(`none`), 콘솔 오류 0건.
    - **창 없음**: `0ms`부터 `canvas=true`, `darkOpacity: 1.00 → 0.95 → 0.33 → none` 단조 변화, 되돌아감 없음.
    - **건물 매매 장면 뒤**: 동일한 `await ready`(`buildingDealShown`) 이전에 예전 모습과 이미지를 미리 준비하는 구조로 코드 확인(실제 매입 폼 실행은 이번 스크립트에서 미도달).

## 독립 리뷰 (클로드, 2026-12-26)

- P2, 반영됨(`9f9dffc`): 창을 닫으면 불빛이 새 모습 → 예전 모습 → 새 모습으로 되돌아갔다. 예전 모습을 기다리기 전에 깔도록 고쳤다.
- P3, 반영됨(`9f9dffc`): 테스트에서만 쓰던 `shouldDeferEffect` 삭제.
- 수정 뒤 확인(1300, `founding-art`와 합친 상태): 업데이트 내역을 닫은 뒤와 부산 건물을 산 뒤 모두 되돌아감 없이 이어졌다. 구매 때는 매매 장면이 끝난 뒤 시작하고, "본 상태"도 그때 저장됐다.
- 체결 전표는 주식 화면에서 확인했다(1300·390). 업데이트 내역이 열린 동안 전표를 맡아 두었다가 닫은 뒤 한 번 보여 주고, 창이 없으면 바로 나온다. 전표 내용은 시험값을 넣었고 실제 주문으로 만들지는 않았다.

## 합친 뒤 최종 검수 (클로드, 2026-12-26)

- P2, 수정함(구현 클로드): 새로 접속했을 때 이벤트 창이 이미 열려 있으면 비교할 현금을 적지 않아, 그 창에서 받은 돈이 창을 닫은 뒤 표시되지 않았다. v0.6.1에서는 나왔다. 처음 본 현금, 도시 불빛 단계, 건물 입주 상태는 창이 열려 있어도 바로 적는다. 이미 적힌 값을 창이 닫힐 때까지 바꾸지 않는 것은 그대로다.
- 확인: 배포와 같은 방식으로 빌드한 파일에서 연구원 미팅 지원금 수령(+100억원 표시와 도시 불빛), 여의도 소문 두 번째 선택, 눕힌 휴대폰(844×390) 넘침 없음. 고친 뒤 지원금 수령을 다시 확인했다.
- 실제 저장 파일의 복사본: 네 화면을 1300·390, 밝은·어두운 화면에서 가로 넘침 없음. 994일째부터 1110일째까지 진행, 오류 없음.
- 전체 테스트: 이 수정 전 Java 746/746. 수정 뒤에는 JS 41/41만 다시 돌렸다(Java 변경 없음).
- 독립 리뷰(제미나이, `d85ae04` 코드 대조): 지적 없음. 화면 확인은 구현자가 했다.
