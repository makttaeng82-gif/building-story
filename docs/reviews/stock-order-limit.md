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

## 검증 결과
- `StockOrderLimitGuideTests` 6개 상황(매수 5일 한도·예수금 부족·20% 지분 한도·매도 5일 한도·전량 매도·매수 0주/매도 90만 주 독립 안내·매도 소진·조 단위 금액) + 관련 `BuildingStoryApplicationTests` 40건 전원 통과
- `node --test src/test/js/*.mjs`: 87/87 통과
- 실세이브 복사본(예수금 2조, 보유 1,000만 주 설정)으로 주식 화면·별도 주식창 × 다크/라이트 × 1440/390 화면 확인: 넘침·어긋남·서버 오류·JS 예외 0건

## 리뷰 상태
- 구현자: 제미나이 (`gemini/stock-order-limit`)
- 독립 리뷰: 딥식이에게 요청 완료 (`orca orchestration send`)
