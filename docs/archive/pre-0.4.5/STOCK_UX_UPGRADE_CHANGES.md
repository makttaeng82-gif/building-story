# 주식 시스템 UX · 예약 주문 · 시각화 업그레이드 (2026-12-07)

## 1. 지정가 자동 매수 · 익절 · 손절 예약 주문
- `src/main/java/com/game/buildingstory/domain/StockLimitOrder.java`, `repo/StockLimitOrderRepository.java`, `service/StockLimitOrderService.java`:
  - 종목별 `BUY_LIMIT`(저점 매수), `TAKE_PROFIT`(익절 매도), `STOP_LOSS`(손절 매도) 예약 주문 엔티티 및 서비스 구현(최대 15건).
  - `DailyStockProcessor`에서 매일 주가 갱신 직후 목표가 도달 시 자동 체결 및 토스트 알림 반환.
- `web/GameController.java`, `web/MainPageModelAssembler.java`, `templates/fragments/main-stock-panel.html`, `static/stock-enhancements.js`, `static/stock.css`:
  - `POST /stocks/{stockKey}/limit-orders`, `POST /stocks/limit-orders/{orderId}/cancel` 추가.
  - 우측 주문 패널 하단에 빠른 프리셋(`-5% 저점매수`, `-10% 저점매수`, `+10% 익절`, `-7% 손절`) + 예약 등록 폼 + 대기 중인 예약 목록/취소 UI 배치.

## 2. 차트 위 '내 평단가' 가로 점선 표시
- `templates/fragments/stock-chart.html`, `static/stock-chart.js`, `static/stock.css`:
  - 보유 종목의 `averagePrice`를 SVG 차트 위에 샴페인 골드 점선(`.chart-avg-price-line`) 및 `내 평단 XX,XXX원` 배지로 표시(줌 범위 밖이면 상단/하단에 `↑`/`↓` 고정 표시).

## 3. 추가 매수 시 '예상 평단가 변화' 실시간 미리보기 (물타기/불타기 계산기)
- `templates/fragments/main-stock-panel.html`, `static/stock-enhancements.js`, `static/stock.css`:
  - 보유 종목을 추가 매수할 때 수량/슬라이더 변경에 따라 `체결 후 예상 평단가: 기존 → 변경 (±X.X%)`를 실시간 계산 표시.

## 4. 보유종목 수익률(%) & 포트폴리오 비중 바 + 재무 용어 툴팁
- `service/StockListQuoteView.java` (`returnPercentText`, `portfolioWeightPercent`), `templates/fragments/main-stock-panel.html`, `static/stock.css`:
  - 보유종목 표에 종목별 수익률(`±X.X%`)과 총 주식 평가액 대비 비중 바(`비중 XX%`) 표시.
  - 초보자가 헷갈리기 쉬운 `부채비율`, `EPS`, `BPS`, `PER`, `PBR`, `배당성향`에 쉬운 한국어 설명 툴팁(`title` + 점선 밑줄) 추가.

## 5. 상단 LIVE 속보 전광판에 주식 핵심 속보 연동
- `web/MainPageModelAssembler.java`:
  - 주식 해금 시 `공모주 청약` 접수 중 알림, 보유 종목 ±4% 이상 급등락(`보유주 급등`/`보유주 급락`), 대기 중인 `주식 예약` 주문 건수를 상단 전광판에 실시간 노출.

## 주식 주문창 레이아웃 · 라벨 · 예상 손익 보완 (2026-12-07)
- **자동 예약 주문을 `매수 · 매도 · 예약` 3탭으로 통합**: 우측 사이드바 높이가 늘어나 하단 `보유종목 / 시장 뉴스 / 거래내역` 위에 빈 공간이 생기던 문제를 해소하고, 대기 중인 예약 주문 건수를 `예약` 탭 배지로 표시.
- **예약 주문 입력칸 라벨 및 실시간 요약 추가**: `예약 유형` · `목표가 (원)` · `예약 수량 (주)` 명시적 라벨과 하단 1줄 요약(`104,500원 이상 도달 시 자동 익절 · 109주 (예상 11,390,500원)`) 표시.
- **물타기/불타기 계산기에 예상 수익률 · 평가손익 변화 추가**: `예상 평단가`와 함께 `예상 수익률 · 손익 (기존% → 변경% · 금액)`을 나란히 실시간 표시.
- **보유종목 수익률 중복 표기 제거**: `valuationProfitText()`에 이미 포함된 수익률과 겹치던 중복 `<small>`을 제거해 깔끔하게 정리.

## 추가 보완 (2차 Stock UX 업그레이드)
- **종목 탐색 정렬 확장 + 업종 필터 + 무깜빡임 종목 전환** (`main-stock-panel.html`, `app.js`, `stock.css`):
  - 정렬 옵션에 `급등 순 (등락률↑)`, `급락 순 (등락률↓)`, `시가총액 큰 순` 추가.
  - 정렬 옆 2컬럼(`.stock-sort-row`)으로 `업종 필터`(`data-stock-industry-filter`) 추가.
  - `/play` 쉘 내부에서 종목 클릭 시 `buildingStory:softReload` 더블 버퍼링으로 무깜빡임 전환.
- **예약 주문 창 초슬림 가독성 개선 (세로 영역 확장 0px)** (`main-stock-panel.html`, `stock-enhancements.js`, `stock.css`):
  - 색상 구분 프리셋(`-5% 매수`, `-10% 매수`, `+10% 익절`, `-7% 손절`), `수량 (주)` 라벨 인라인 `50%` / `전량` 마이크로 버튼, 현재가 대비 `%` 강조 1줄 요약, 예약 목록 `max-height: 144px` 내부 스크롤 적용.
- **보유 포트폴리오 요약 강화** (`main-stock-panel.html`, `stock-enhancements.js`, `stock.css`):
  - `더보기` 영역에 **다음 분기 예상 총 배당금**(`data-stock-expected-dividend-total`) 및 **업종별 보유 비중 바**(`data-stock-sector-mix`) 추가.

## 주식 뉴스 드라마 · 정치/규제 확장 (3차)
- **`StockCompanyNewsCatalog.dramaEvents(StockSpec)`** — 모든 상장 기업에 고임팩트 드라마 사건 5종 추가(`145~175bp`):
  - 오너 리스크 (`오너 일가 지분 블록딜·배임 수사설`, RUMOR)
  - 경영권 분쟁 (`행동주의 펀드 지분 5% 매입·주주제안`, OUTLOOK)
  - 주주환원 (`대규모 자사주 매입·전량 소각 결정`, CONFIRMED)
  - 정치권·규제 개입 (`국회 국정감사 증인 채택·공정위 조사설`, RUMOR)
  - 정책 수혜 (`정부 전략산업 국책과제·세액공제 선정`, CONFIRMED)
- **`StockMarketNewsCatalog`** — 거시 정치권·세제·규제·글로벌 관세 사건 6종 추가(`105~130bp`):
  - 배당소득 분리과세·세제 완화 / 금융투자 과세 강화 재추진설 / 산업 규제 완화 특별법 / 독과점 규제 강화 예고 / 고율 관세·수출 통제 쇼크 / 무역협정 타결·관세 인하.
- **`MainPageModelAssembler`** — 미열람 최신 주식 뉴스 최대 2건을 상단 LIVE 속보 전광판(`주식 속보`)에 자동 연동.
