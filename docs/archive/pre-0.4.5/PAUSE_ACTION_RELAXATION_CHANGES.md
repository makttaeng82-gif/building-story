# 일시정지 중 행동 제한 해제

기준: 2026-12-10, 브랜치 `codex/economy-rebalance`. v0.3.9 배포 이후 작업.

## 배경

v0.3.9에서 사치품 구매·선물 구매·비서에게 선물 3가지만 일시정지 중 허용했다. 같은 성격의 다른 행동은 계속 막혀 있었다.

일시정지는 상단 버튼이나 Space 키로 **플레이어가 직접 걸 수 있다.** 그래서 "일시정지 중 거래 차단"은 우회가 가능해 exploit 방지가 되지 않고, 실제 효과는 "고민하려고 멈췄더니 아무것도 못 함"뿐이었다. 도움말의 "매물을 비교하거나 대출·매각을 신중히 결정하고 싶을 때 일시정지"와도 충돌했다.

그래서 **일시정지 = 시간만 멈춤**으로 통일하고, 플레이어가 누르는 행동은 모두 허용한다.

## 해제한 것 (서버)

| 행동 | 파일 | 이전 응답 |
|---|---|---|
| 건물 매수(현금·대출) | [BuildingTradeService](src/main/java/com/game/buildingstory/service/BuildingTradeService.java) | 일시정지 중에는 경제 행동을 할 수 없음 |
| 건물 매도 | 같은 파일 | 같음 |
| 수리 요청·수리 처리 | 같은 파일 | 같음 |
| 임대료 조정 | 같은 파일 | 같음 |
| 월세형·반전세형 전환 | 같은 파일 | 같음 |
| 리모델링 | 같은 파일 | 같음 |
| 대출 전액 상환 | [LoanService](src/main/java/com/game/buildingstory/service/LoanService.java) | 같음 |
| 기부 | [ShopService](src/main/java/com/game/buildingstory/service/ShopService.java) | 같음 |
| 주식 매수·매수 최대·매도·전량 매도 | [StockService](src/main/java/com/game/buildingstory/service/StockService.java) | 일시정지 중에는 주식을 거래할 수 없습니다 |
| 공모주 청약 | [NpcIpoSubscriptionService](src/main/java/com/game/buildingstory/service/NpcIpoSubscriptionService.java) | 일시정지 중에는 공모주를 청약할 수 없습니다 |
| 관리직원 채용 | [PropertyManagementService](src/main/java/com/game/buildingstory/service/PropertyManagementService.java) | 일시정지 중에는 관리직원을 채용할 수 없음 |
| 비서 제안 고용·나중에 | [GameService](src/main/java/com/game/buildingstory/service/GameService.java) `dismissSecretaryOffer` | 조용히 무시 |

## 유지한 것

| 항목 | 이유 |
|---|---|
| 시간 진행 [GameService.processTick](src/main/java/com/game/buildingstory/service/GameService.java#L158) | 일시정지의 정의 |
| 예약 주문 체결 [StockLimitOrderService.processTriggeredOrders](src/main/java/com/game/buildingstory/service/StockLimitOrderService.java#L95) | 날짜 진행 경로(tick)에서만 호출된다. 플레이어가 직접 누르는 행동이 아니다. |
| `StockService` 배당·결산 등 일일 처리 | 같은 이유 |

## UI

- 건물 카드·상세의 `disabled`/`일시정지` 라벨 제거: 수리, 판매 확인, 임대료, 월세형·반전세형, 리모델링.
- 시장 매물 `현금구매`/`대출구매`, 대출 상환, 기부, 관리직원 채용, 비서 고용 제안 버튼의 `disabled` 제거.
- 도시 탭 `일시정지 중 · 진행 재개 후 거래 가능` 칩과 해당 CSS 삭제.
- 주식 주문 버튼: 일시정지 표시 제거, 수량·잔액 조건만 남김.
- 도움말 공모주 항목의 "(일시정지 중에는 신청 불가)" 삭제.
- 캐시 버전: `app.js?v=pause-relax-v1`, `help-modal.js?v=pause-relax-v1`, `city.css?v=pause-relax-v1`.

## 검증

- `pausedPlayerCanBuyAndSellStock` — 기존 `pausedPlayerCannotBuyOrSellStock`을 대체. 일시정지 상태에서 매수·매도가 성공하고 paused가 유지된다.
- `pausedPlayerCanRepairRepayLoanAndDonate` — 수리·대출 상환·기부가 모두 성공한다.
- 전체 `.\gradlew.bat test --console=plain` 통과(348개).

## 남은 것

- [SecretaryOperationsService](src/main/java/com/game/buildingstory/service/SecretaryOperationsService.java)의 `pausedActionMessage()`는 v0.3.9에서 호출부가 사라진 채 남아 있다. 동작에 영향은 없지만 이번 정리에서 손대지 않았다.
