# 보유 건물 평가손익 표시 및 한눈에 보기 모달 추가 변경 내역

- 작업일: 2026-12-06
- 배경: 같은 종류의 건물을 여러 채(90%/100%/110% 시세 등) 보유했을 때 매번 건물 카드를 하나씩 눌러 아래 `선택 건물` 패널까지 스크롤해 평가손익을 확인하고 판매해야 해서 불편하며, 그 사이에 시세가 바뀌는 문제가 있다는 피드백 대응.

---

## 수정된 파일 목록

### 1. `src/main/resources/templates/fragments/main-city-panel.html`
- **도시 패널 헤더(`.quick-actions`)**: 보유 건물이 1채 이상일 때 **`건물 정보 보기`** 버튼(`data-buildings-overview-open`, `aria-controls="buildings-overview-dialog"`) 추가.
- **보유 건물 슬롯 카드(`.building-slot.owned`)**: 각 카드 하단에 실시간 평가손익 1줄(`.slot-profit`, 예: `손익 +1,307만원`) 바로 표시.
- **전용 모달 `<dialog id="buildings-overview-dialog" data-buildings-overview-dialog>`**:
  - 현재 도시 보유 건물 전체(1~8채)의 건물명(#번호), 구매가, 현재 시세, 평가손익(+/-), 월세, 입주·판매 가능 상태를 한눈에 비교.
  - 각 행에서 바로 `수리` 및 `판매` 버튼 실행 가능.

### 2. `src/main/resources/static/app.js`
- `hasBlockingOverlay()`에 `[data-buildings-overview-dialog][open]` 추가 → 모달이 열려 있는 동안 **게임 시간과 시세가 자동 일시정지**.
- `setupBuildingsOverviewDialog()` 추가 (열기, 바깥 클릭 닫기, 닫기 시 일시정지 해제).

### 3. `src/main/resources/static/styles.css` & `src/main/resources/templates/main.html`
- `.slot-profit`, `.buildings-overview-open`, `.buildings-overview-dialog`, `.buildings-overview-row`, `.buildings-overview-metrics` (수익 `.money-in` 초록 / 손실 `.money-out` 빨강 색상 명시도 보강) 및 반응형 스타일 추가.
- `main.html` 캐시 버스팅 쿼리 갱신 (`/styles.css?v=workspace-v5`, `/app.js?v=guide-v2`).

### 4. `자산 흐름` 문구 보강 (`GameController.java`, `main-asset-flow.html`)
- 예상 현금흐름 카드 제목을 `한 달 예상 수입 · 지출 (1일~말일)`로 명확화하고 항목별 정산일(`1일`, `15일`, `20일`) 표기 추가.
