# 대출 가용 한도 설명 보강 및 안내 모달 개선 변경 내역

- 작업일: 2026-12-06
- 배경:
  1. 보유 원룸을 매각해 대출을 상환했는데 가용 한도가 오히려 줄어들고, 오피스텔을 구매하니 가용 한도가 다시 늘어나는 현상을 버그로 오해한 피드백 대응.
  2. 세이브 데이터(`building-story.mv.db`)와 `LoanService.loanLimit()` 확인 결과 기존 규칙(`전체 대출 한도 = 현재 보유 건물 시세 합계 × 60%`, `가용 한도 = 전체 한도 - 대출 원금`, 구매 예정 건물은 미포함)에 의한 정상 동작임을 확인.
  3. 좁은 `?` 팝오버에 긴 줄글을 넣으면 수치를 가리고 가독성이 떨어지므로, 기존 `자산 흐름`/`업적` 모달(`asset-flow-dialog`)과 동일한 스타일의 **전용 `<dialog>` 모달 창**으로 개선.

---

## 수정된 파일 목록

### 1. `src/main/resources/templates/fragments/main-info-grid.html`
- `대출현황` 헤더의 `?` 팝오버 버튼을 **`대출 안내` 버튼**(`data-loan-help-open`, `aria-controls="loan-help-dialog"`)으로 교체.
- 헤더 아래 간결한 1줄 요약(`<p class="loan-limit-note">보유 건물 시세 60% 기준 · 매각 시 한도 감소 가능</p>`) 추가.
- 전용 모달 `<dialog id="loan-help-dialog" class="asset-flow-dialog loan-help-dialog" data-loan-help-dialog>` 추가:
  - **가용 한도 계산식 박스**: `보유 건물 현재 시세 합계 × 60% − 기존 대출 원금` + 구매 예정 건물 미포함 강조
  - **2열 비교 카드**: 건물 매각 시 한도 감소 이유 vs 건물 추가 보유 시 한도 증가 이유
  - **기본 대출 규칙 표(`<dl>`)**: 이자율, 대출 기간, 상환 방식, 연체 및 처분

### 2. `src/main/resources/static/app.js`
- `hasBlockingOverlay()`에 `[data-loan-help-dialog][open]` 조건 추가 (모달이 열려 있는 동안 5초 자동 진행 일시정지).
- `setupLoanHelpDialog()` 추가 (`[data-loan-help-open]` 클릭 시 `dialog.showModal()`, 바깥 클릭/닫기 시 `syncGamePauseState()` 호출).

### 3. `src/main/resources/static/styles.css`
- `.loan-panel-head` 좌우 정렬, `.loan-help-open`, `.loan-limit-note` 스타일 추가.
- `.loan-help-dialog`, `.loan-help-formula`, `.loan-help-compare`, `.loan-help-card` (`.down`/`.up` 상단 포인트 컬러), `.loan-help-rules` 및 모바일 반응형 스타일 추가.

### 4. `src/main/resources/templates/info.html`
- `대출 기본정보(#info-loan)` → `전체 대출 한도` 항목에 `구매 예정 건물은 미포함 · 매각 시 한도 감소, 추가 보유 시 증가` 문구 보강.

### 5. `src/main/resources/templates/main.html`
- 캐시 버스팅 쿼리 갱신: `/styles.css?v=workspace-v4`, `/app.js?v=guide-v1`.

---

## 추가 보강 (실시간 계산식 및 매물 한도 부족 표시)

### 1. `src/main/resources/templates/fragments/main-info-grid.html`
- `대출현황` 패널에 **실시간 계산식 스트립(`.loan-formula-strip`)** 추가:
  - `총 한도 (시세 60%)` − `대출 원금` = `가용 한도` (`loanLimit`, `loanPrincipal`, `availableLoanLimit` 실시간 숫자 표시).
- 기존 `.loan-box`는 `월 이자 합계`, `대출 건수` 2항목으로 정리해 중복 제거.

### 2. `src/main/resources/templates/fragments/main-market.html`
- 매물 카드에서 해금 완료 + 쿨타임 없음 + `availableLoanLimit < offer.loanAmount(player)`(한도초과)인 경우, 하단에 **`.market-loan-shortage`** 안내 문구 추가:
  - 예: `한도 부족 5,089만원 (현재 가용 5,871만원)`.

### 3. `src/main/resources/static/styles.css`
- `.loan-formula-strip`, `.loan-formula-op`, `.loan-formula-result`, `.market-loan-shortage` 스타일 추가.
