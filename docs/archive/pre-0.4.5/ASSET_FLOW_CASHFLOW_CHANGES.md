# 자산 흐름 모달 확장(예상 월 현금흐름 · 매매/원금 이동) 변경 내역

- 작업일: 2026-12-06
- 배경: 한 달 안에 건물을 매매하거나 대출을 상환할 때 `자산 흐름`에 매매·원금 이동 내역이 표시되지 않고, 현재 보유 구성 기준 다음 달 예상 월세·이자·급여(실제 운용 흑자/적자)를 파악하기 어렵다는 피드백 대응.
- 원칙: 기존 `이달 투자 손익`(정기 운영 손익) 집계와 반환 구조는 유지하면서, 하단에 2개의 보조 카드를 추가.

---

## 수정된 파일 목록

### 1. `src/main/java/com/game/buildingstory/web/MonthlyAssetFlow.java`
- 기존 4-파라미터 `summarize(player, records, stocksUnlocked, companyUnlocked)` 시그니처 유지(오버로딩).
- 확장 `summarize(..., ExpectedFlow expectedFlow)` 추가:
  - 이번 달(`firstDay ~ today`) 기록에서 `BUILDING_BUY`(건물 매수 지출), `BUILDING_SELL`(건물 매각 입금), `LOAN_PAYMENT` 중 `"대출상환"`(대출 원금 즉시상환), `SALARY_INCOME`(직장 월급 수령)을 별도로 집계(`capitalNet`, `capitalLines`).
  - `Summary` 레코드에 `expectedFlow`, `capitalNet`, `capitalLines` 필드 및 `ExpectedFlow(long netTotal, List<Line> lines)` 레코드 추가.

### 2. `src/main/java/com/game/buildingstory/web/GameController.java`
- `GET /asset-flow`에서 현재 보유 건물·대출·비서·관리직원·직장 상태를 기준으로 다음 달 예상 월 현금흐름(`ExpectedFlow`) 계산 후 전달:
  - 예상 월세 실수령 (운영비 10% 차감)
  - 예상 직장 월급 (재직 시 300만원)
  - 예상 대출이자 합계 (`-`)
  - 예상 비서·관리직원 급여 (`-`, 기업 배치 비서 제외)

### 3. `src/main/resources/templates/fragments/main-asset-flow.html`
- 기존 `이달 투자 손익` 및 평가손익 아래에 2열 카드 영역(`.asset-flow-extra-grid`) 추가:
  - `다음 달 예상 월 현금흐름` (`data-asset-flow-expected`)
  - `이번 달 매매 · 원금 · 급여` (`data-asset-flow-capital`)

### 4. `src/main/resources/static/asset-flow.css` & `src/main/resources/templates/main.html`
- `.asset-flow-extra-grid`, `.asset-flow-extra-card` 및 모바일 반응형 스타일 추가.
- `main.html`의 `asset-flow.css` 캐시 버스팅 갱신 (`/asset-flow.css?v=4`).
