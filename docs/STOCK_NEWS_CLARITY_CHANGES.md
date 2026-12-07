# 주식 뉴스 직관화 · 시각 강조 · 빈도 조정 기록

## 변경 요약
1. **시각적 호재(빨강) · 악재(파랑) 강조 및 반영 상태 표시**
   - `StockNewsArticleView.java`, `StockNewsFeedService.java`: 방향 라벨(`▲ 호재` / `▼ 악재` / `● 중립`), 반영 중 여부(`active`), `activeBadgeText`(`반영 중 · N회`), `impactShortText`(`±X.X%/5일`) 추가
   - 모호했던 `실적 전망 반영` / `후속 보도 완료` 문구를 `▲ 상승 압력 (5일마다 +2.0% · 앞으로 2회 남음) · 실적에도 반영` / `주가 반영 완료 (이미 시세에 반영됨)` 등 직관적인 안내 문구로 개편
   - `MainPageModelAssembler.java`: 선택한 종목에 현재 반영 중인 뉴스(시장·해당 업종·개별 기업)를 `selectedStockActiveNews`로 전달
   - `main-stock-panel.html`, `stock.css`: 종목 차트 바로 위에 클릭 가능한 `현재 반영 중 뉴스` 칩 배너 추가, 뉴스 목록·상세에 호재 빨강/악재 파랑 컬러 배지와 반영 중 좌측 강조 바 적용
2. **뉴스 기사 현실감 보완**
   - `StockNewsArticle.java`: 후속 보도(`followUp`) 제목(`[확정]`, `[사실무근]`)과 본문을 호재/악재 및 되돌림 반등·반락 맥락에 맞게 현실감 있게 보완
   - `StockMarketNewsCatalog.java`: 경기 국면 전환(확장·중립·침체) 기사를 실제 경제지 톤으로 보완
3. **뉴스 발행 빈도 추가 완화 (매 5일 기준)**
   - `StockMarketNewsService.java`: `7% → 4%`
   - `StockIndustryNewsService.java`: `15% → 8%`
   - `StockCompanyNewsService.java`: `5% → 3%`
