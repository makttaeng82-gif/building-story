# 주식 주문창: 이번에 살 수 있는 수량 안내 개선

- 브랜치: `gemini/stock-order-limit` (기준 `01dde2f6`, v0.6.12)
- 목적: 100% 버튼 클릭 시 5일 거래 한도로 덜 사지거나 덜 팔리는 이유를 매수·매도 탭 각각에 한눈에 보이게 안내하고, 매도 탭에 매수 한도가 표시되던 오류를 수정

## 변경 범위

1. **서버 안내 모델 및 오류 문구 통일**
   - `StockOrderLimitGuide.java`: 상황에 맞는 이유 하나만 반환(매수: 20% 지분 한도 / 5일 치 소진 / 예수금 부족 / 5일 한도 + 근사 금액·`D-N`, 매도: 보유 0주 / 5일 치 소진 / 5일 한도 + `D-N` / 전량 매도 가능).
   - `StockQuoteView.java`, `StockService.java`: `StockOrderLimitGuide`를 `StockQuoteView`에 포함. 매수·매도 초과 오류 문구에서 `"유동성"`을 `"이번 5일 치 매수/매도 한도 부족"`으로 변경.
2. **화면 템플릿·주가 갱신·날짜 진행 연동**
   - `main-stock-panel.html`: 매수·매도 비율 버튼 바로 위에 `stock-limit-guide` (`buy-limit-guide`, `sell-limit-guide`) 배치. 매도 탭에 잘못 나오던 하단 `stock-capacity-note` 3줄 제거. 예약 탭과 하단 주의 문구의 `"유동성"`을 쉬운 말로 통일.
   - `stock-price-update.html`, `stock-price-refresh.js`: 주가 갱신 시 `buy-limit-guide`, `sell-limit-guide`, `data-buy-ownership-capped`를 양쪽 모두 교체.
   - `app.js`: 소진·초과 힌트 문구를 5일 한도·20% 한도·`D-N` 기준으로 통일, 날짜 진행 시 `[data-stock-refill-note]`와 `data-days-until-update` 실시간 갱신.
   - `help-modal.js`: `"유동성"` 항목을 `"5일 거래 한도"`로 통일.
   - `stock-desk.css`, `stock.css`, `main.html`, `stock-window.html`: `.stock-limit-guide` 스타일 추가, 미사용 `.stock-capacity-note` 정리, 바뀐 JS/CSS `?v=` 증가.
3. **바꾸지 않은 것**
   - 한도 수량, 가격 영향, 수수료, 100% 버튼 동작, 20% 지분 한도 계산 로직.

## 후속 수정 (리뷰·실게임 확인 반영)
- `StockOrderLimitGuide.java`: `buyOwnershipCapped`를 문구 분기와 분리해 `remainingOwnershipBuy <= 0L || remainingOwnershipBuy <= liquidityBuy`로 독립 판정. 예수금이 20% 잔여 한도보다 작을 때도 초과 입력 시 20% 한도 사유로 안내.
- `StockOrderLimitGuide.java`, `main-stock-panel.html`: 매수 5일 한도 안내를 첫 줄(`이번에 살 수 있는 최대 899,891주`)과 둘째 줄(`지금 주가로 약 915억원 · D-4에 다시 채워집니다`)로 분리해 줄바꿈 어긋남을 없애고, 날짜 틱 시 `data-stock-refill-note`만 갱신해 근사 금액 유지.
- `app.js`: 상단 안내에 이미 나온 소진·미보유·20% 한도 사유를 하단 `data-stock-order-hint`에 중복 표시하지 않도록 숨김(예수금·가격 영향 안내처럼 새 정보가 있는 힌트는 유지).
- `stock-chart-window.html`: `/stock.css?v=premium-v7` → `premium-v8` 캐시 무효화 버전 맞춤(딥식이 P3-3 반영).

## 검증 결과
- `.\gradlew.bat test`: 전체 Java 테스트 통과(`StockOrderLimitGuideTests` 7건 포함, `buyOwnershipCapped` 예수금 우선 분기 테스트 추가)
- `node --test src/test/js/*.mjs`: 87/87 통과
- 실세이브 복사본(예수금 2조, 바이트코어 보유 1,000만 주 설정, 1440 다크)으로 매수 5일 한도 2줄 안내·매도 5일 한도 안내·매수 5일 치 소진(하단 중복 힌트 숨김) 3개 상태 화면 확인 완료

## 리뷰 상태
- 구현자: 제미나이 (`gemini/stock-order-limit`)
- 1차 독립 리뷰(`60e4ab59`): 딥식이 완료 (P0/P1 없음, P2 1건 `buyOwnershipCapped` 분기 및 가격 영향·예수금 표현·P3 3건) → `buyOwnershipCapped` 독립 판정 및 P3-3(`stock-chart-window.html` 버전) 수정 반영
- 2차 재검수(`64c05427`): 딥식이 완료 (P0/P1 없음. `buyOwnershipCapped` 독립 판정, 매수 2줄 분리, 날짜 틱 근사 금액 보존, `stock-chart-window.html` 버전 일치 해결 확인. 잔여 P2 1건: `maxAffordableBuy` 가격 영향 포함 시 상단 예수금 문구와 하단 힌트 표현 차이, 잔여 P3: 예약 탭 한도 안내 공백·`data-days-until-update` 미사용 속성·UI 자동 테스트 범위)
- 교차 확인 및 승인: 클로드 확인(Java 847/847, JS 87/87, 화면 3장 이상 없음), 사용자 합치기 승인 완료
