# 확인 모달 Enter 키 통일

기준: 2026-12-10. 건물 판매 확인에만 있던 Enter 확정 동작을 같은 성격의 확인·결정 화면에 맞췄다.

## 기준 사례

건물 판매 확인은 열릴 때 `[data-sale-confirm-btn]`에 포커스를 주고, 다이얼로그 keydown에서 Enter를 확정 버튼 클릭으로 바꾼다. 버튼에는 `Enter ↵` 캡이 붙어 있다. [building-sale.html](src/main/resources/templates/fragments/building-sale.html), [app.js](src/main/resources/static/app.js)

## 바꾼 것

| 화면 | 이전 | 이후 |
|---|---|---|
| 공용 확인창 — 선물 보내기·기부·사치품 구매·선물 구매·관리직원 채용 | 열릴 때 취소 버튼에 포커스 → **Enter가 취소** | 확인 버튼에 포커스, Enter = 확인 |
| 이벤트 모달 (버튼 1개: 계속 진행하기·고용하기 등) | Enter 무반응 | Enter = 이벤트 처리 |
| 경매 결과 확인 | Enter 무반응 | Enter = 확인 |
| 연간 결산 리포트 "N년차 시작하기" | Enter 무반응 | Enter = 시작 |

구현은 [app-ui.js](src/main/resources/static/app-ui.js)의 `setupDecisionEnterKeys()` 한 곳에 모았다. Enter는 모달의 주 버튼을 클릭하고, `form[method="dialog"]`(닫기·취소), 입력 중인 컨트롤, 자체 Enter 처리가 있는 보고서 다이얼로그는 건드리지 않는다.

확인창에서는 Space 기본 동작을 막는다. Space는 전역 시간 정지 키이고, 확인 버튼에 포커스가 있으면 Space가 결제·구매를 확정해 버리기 때문이다.

## 시각 안내

건물 판매 확정 버튼과 같은 `Enter ↵` 캡을 주 버튼에 함께 넣었다. 동작만 바꾸고 표시가 없으면 눌러야 하는 키를 알 수 없다.

| 화면 | 표시 |
|---|---|
| 공용 확인창 | `확인/선물 보내기` + `Enter ↵` |
| 이벤트 모달 (버튼 1개) | 이벤트 버튼 라벨 + `Enter ↵` |
| 경매 결과 확인 | `확인` + `Enter ↵` |
| 연간 결산 리포트 | `N년차 시작하기` + `Enter ↵` |
| 이직 확인 (버튼 2개) | 캡 없음 (Enter 미적용) |

- 캡은 [asset-flow.css](src/main/resources/static/asset-flow.css)의 기존 `.enter-key-cap`을 그대로 쓰고, 버튼 정렬용 `.enter-key-btn`만 추가했다.
- 라벨이 스크립트로 바뀌는 공용 확인창은 `<span data-confirm-label>`을 갱신하도록 [app-ui.js](src/main/resources/static/app-ui.js)를 고쳤다. `textContent`로 버튼 전체를 덮으면 캡이 지워지기 때문이다.

## 적용하지 않은 곳

| 화면 | 이유 |
|---|---|
| 경매 입찰 (시장가 95/88/80% 3택) | 선택지가 셋이라 Enter 기본값을 정할 근거가 없다. 잘못된 입찰 위험이 있다. |
| 비서 고용 제안 (고용하기/나중에 2택), 이직 확인 (2택) | 선택지가 둘이다. |
| 특수임대 계약 확정 | 서명 입력이 필수 조건이고, 서명 칸의 Enter는 의도적으로 막혀 있다. |
| 공모주 청약·증권계좌 입출금·주식 주문·새 게임 | 이미 네이티브 form이라 입력 중 Enter가 제출된다. |

## 캐시

`app.js?v=enter-confirm-v2`, `app-ui.js?v=enter-confirm-v2`, `asset-flow.css?v=enter-confirm-v1`.

## 검증

- 서버 재시작 후 `/app-ui.js?v=enter-confirm-v2`에 `data-confirm-label` 처리, `/asset-flow.css?v=enter-confirm-v1`에 `.enter-key-btn`이 포함된 것을 확인했다.
- 전체 `.\gradlew.bat test --console=plain` 348개 통과(실패·스킵 0). 이벤트·경매·연간 리포트 모달을 렌더링하는 기존 테스트가 포함된다.
- 브라우저 확인 항목: 선물 수량 입력 → Enter(폼 제출) → 확인창에서 Enter(확정), 기부·사치품 구매·관리직원 채용 확인창, 단일 버튼 이벤트, 경매 결과, 연간 리포트.
