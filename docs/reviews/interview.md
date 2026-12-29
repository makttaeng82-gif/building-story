# 큰손 인터뷰 구현

- 브랜치: `gemini/interview` (기준 `bc29e0e9`)
- 기획·지시서: `docs/content-design/BIG_INVESTOR_INTERVIEW_SPEC.md`, `docs/content-design/STOCK_PUMP_PLAN.md`
- 목적: 상장기업의 신사업·증설(`EXPAND`) 발표 45~60일 전 주요 주주(1% 이상)에게 기자 인터뷰를 제공하고, 열기(p)와 군중 수(c)에 따라 매도 한도(1~3배, 초과 물량 -5% 체결)와 결과 신문 기사를 제공하는 기능 구현.

## 변경 범위

1. **도메인·저장 (`BigInvestorInterview`, `Player`, `StockPriceHistory`, `StockLiquidityState`)**
   - `BigInvestorInterview` 엔티티·리포지토리 추가(`uk_interview_player_decision`으로 한 결정당 1회 DB 제약, 1년 지난 완료 기록 정리). 진행 중에는 `resultSuccess`를 저장하지 않고 완료 시점에만 기록.
   - `Player.interviewTrust` (nullable, 기본 1.0, 범위 0.5~1.2), `StockPriceHistory.interviewImpactBasisPoints` (nullable), `StockLiquidityState.sellCapacity` (nullable) 추가(`ddl-auto=update` 기존 세이브 호환).
   - 진행 중 추가 매수(`boughtQuantity`, `boughtCost`)와 매도(`soldQuantity`, `soldProceeds`)를 모두 기록해 기사 번 돈 = `판 돈 + 남은 주식 평가액 - (시작 보유 원가 + 추가 매수 금액)`으로 계산.
2. **열기 수학 모델·서비스·주가/유동성 연동 (`BigInvestorInterviewModel`, `BigInvestorInterviewService`, `StockService`, `StockLiquidityPolicy`, `StockLiquidityService`, `StockDividendService`, `StockOrderLimitGuide`)**
   - `BigInvestorInterviewModel`: 첫 갱신(20% 허탕 / 80% 상승), 이후 갱신(25% 하락 / 75% 상승, 평균 변화 0), 두 번째 질문(`dueDay-35..dueDay-20` 사전 예약, `[그렇습니다]` 절반 ±0.5s 평균 0 / `[기대가 앞섰네요]` -0.4s), 결과 날(성공 `+0.25·max(p,0)`, 실패 `min(p,0)`), `c = clamp((p+0.02)/0.20, 0, 1)`, 매도 한도 배수 `1 + 2c`.
   - `StockService`: `StockPriceModel` 15% 제한 뒤 `exp(deltaP)`를 별도 반영하고 고가·저가·변동 원인을 맞춤(`chartFactorText`의 기존 `noise` 이중 합산 오류도 수정해 원인 합계 = 실제 실현 변동 일치). 인터뷰 난수를 별도 분리해 비인터뷰·`답하지 않기`는 기존 가격·거래량과 완전히 동일.
   - `StockLiquidityPolicy` / `StockLiquidityService` / `StockDividendService`: 매도 한도만 확장(매수 한도·평소 구간 매수 가격 불변), 평소 한도 초과 구간(`netBuy < -buyCapacity`)은 방향과 무관하게 `-5%(-500bp)` 적분으로 체결해 분할 매도 평균가 동일 및 매도 후 되사기 무위험 이익 차단(최종 충격 `-8%`), 배당일 `rebase`는 기준가만 배당만큼 낮추고 누적 주문량 유지(전 종목), `updateCapacity` 축소 시 평범한 종목의 `sellCapacity`가 남지 않도록 보정.
   - `StockOrderLimitGuide`: 확장 매도 안내 문구(`지금 사람이 많아 이번에 N주까지 팔 수 있습니다 / 평소 M주의 X배 · M주를 넘는 몫은 싸게 팔립니다`).
3. **화면·컨트롤러·휴대폰 (`BigInvestorInterviewView`, `GameController`, `MainPageModelAssembler`, `CompanyPhoneService`, `stock-interview.js/css`, `stock-chart.js`, `stock-price-refresh.js`, `stock-chart-window.js`, 템플릿)**
   - 화면 DTO(`BigInvestorInterviewView`)에 성공 여부(완료 전)·열기·비율·믿음 수치·`secondQuestionDay`를 절대 포함하지 않음. 사람 수는 정수 `crowdCount`(0~34)와 현재형 문구(`지금은 모인 사람이 없습니다 / 지금 모인 사람 적음 / 보통 / 많음`)만 전달.
   - 차트 `plotBottom`을 인터뷰 중 158px(좁은 화면 128px) 부드럽게 올려 `<svg class="stock-candle-chart">` 하단에 34명 군중 캔버스·질문 카드(비서 초상 또는 `기자의 연락`)·반응 말풍선(이번 5일 반응만)·결과 신문 기사(`/assets/deal/desk.webp`, `paper.webp`) 배치. `stock-price-refresh.js` 교체 시 캔버스가 유지됨.
   - 차트에 `"말"`/`"판"` 배지 표시(E/N과 겹치지 않음), 종목 목록 `"인터뷰 D-N"` 태그, 소식 줄, 휴대폰 능동 보고(답변 대기 시 `"주식 화면에서 답해 주세요"` + 이동 버튼, 완료 시 기사 요약).
   - 적용 범위: 본 화면 주식, 주식 분리 창, 떼어 낸 차트 창(그림만, 질문 카드 숨김), 390px 좁은 화면, 다크·라이트 테마, `prefers-reduced-motion`, `IntersectionObserver` 비가시 정지.

## 검증 결과
- 전체 Java 테스트(`.\gradlew.bat test`): 868/868 통과(`a9ae11cb`/`dfd36dea`), 이후 관련 테스트(`BigInvestorInterviewTests` 24/24 + `StockOrderLimitGuideTests` + `StockLiquidityTests`) 전원 통과
- `node --test src/test/js/*.mjs`: 91/91 통과
- 임시 테스트 DB 기반 실제 화면 캡처 확인(1320 다크/라이트, 760 다크, 390 다크, 분리 창 1320 다크, 결과 기사 올랐을 때 1320·내렸을 때 390, 0명·1명·많음 및 1명→0명 말풍선 즉시 제거)

## 리뷰 상태
- 구현자: 제미나이 (`gemini/interview`)
- 1단계 서버 규칙 중간 점검: 클로드 확인 완료(지적 6건 모두 2단계에 반영)
- 1차 독립 리뷰(`dee4a7ef`): 딥식이 완료 (P0/P1 없음, P2 1건·P3 7건 → `74a7a514`에 반영)
  - P2-1(소식 줄 미갱신): `stock-interview.js` `syncNewsStrip()` + `app.js` 소프트 틱 `D-N` 갱신으로 수정.
  - P3-3(떼어 낸 차트 창 문구/말풍선): `isChartOnlyWindow` 가드 추가.
  - P3-4(떼어 낸 차트 창 말/판 배지 갱신): `syncMarkers` 변경 시 즉시 `stock:chart-relayout` 발행.
  - P3-5(`dismissArticle` 상태 검증): `Status.FINISHED`만 허용하도록 서버 검증 추가.
  - P3-6(확장 매도 안내 경계 및 `updateCapacity` 음수 누적): `ownedQuantity > baseSellCapacity` 조건 추가 및 평범한 종목 `capacity == sellCapacity` 유지.
  - P3-7(상태 없는 배당 `rebase` 이중 차감): 상태 부재 시 이미 배당락 반영된 현재가로 초기화하고 추가 차감 생략.
  - P3-2(답변 시점 기준 손익)와 P3-8(선택지 설명 문구): 답변한 시점이 실제 인터뷰 시작 시점이고 선택지 설명은 승인 시안(`ivreal.js`) 문구여서 현재 유지(클로드에게 함께 보고).
- 클로드 실게임 확인(`74a7a514`) 후속 수정 7건 반영:
  1. 답변/두 번째 답변/닫기 응답에 최신 `view`와 `listTags`를 포함해 `location.reload()` 없이 제자리 갱신(`stock:interview-updated`, `null` 폴백 버그 방지), 스크롤 유지, `ok: false` 안내 토스트(`gameToasts.push`) 표시.
  2. 종목 목록에 `[data-interview-list-tag]`가 비어 있지 않을 때 업종/신호/NEW 배지를 숨겨 `"인터뷰 D-35"` 잘림 방지(거절/완료 시 복원).
  3. `BigInvestorInterview.finishedPrice`에 발표일 종가를 저장하고 이후 주가가 변해도 차트 기사·휴대폰 기사가 발표일 기준으로 고정되도록 수정(기존 저장분은 발표일 캔들 폴백).
  4. 기사 문구 4건 보완(성공+손실 제목 `"신사업은 성공했지만"` / 부제 `"내 주식은 아직 손해다"`, `기대가 앞섰네요`+성공 믿음 문구 `"신사업이 성공해 다음에도 사람이 모입니다."`, 두 번째 답 `그렇습니다` 표시 `"“여전히 확신합니다”"`, `발표 0일 전` → `"발표 직전"`).
  5. 신문지 가로 여백 확대(56px / 모바일 30px) 및 제호(`데일리브루 특집`) 색 `#57452e !important` 고정.
  6. 비서 없음(`기자의 연락`) 직접 기자 말투(`"왜 사셨나요? 한마디 부탁드립니다."` / `"지금도 같은 생각이신가요?"`) 적용.
  7. 390px `말`/`판`/E/N 배지 충돌 검사 및 가로 시프트 보정.
- 2차 독립 재검수(`74a7a514..efea0c96`): 딥식이 완료 (P0/P1 없음, P2 1건·P3 4건 → 후속 커밋에 반영)
  - P2-1(떼어 낸 차트 창·본 창 즉시 동기화): `stock-interview.js`에서 답변/닫기 시 `document.body.dataset.interviewRevision` 증가 + `onStateChange`로 `stockHost()?.changed(window)` 호출, `stock-chart-window.js`가 `interviewRevision` 변경을 감지해 `knownMarketDay`/`knownRevision`을 생략하고 즉시 재요청하도록 수정.
  - P3-2(액션 응답 경쟁 조건/다른 종목 덮어쓰기 방지): `stock-interview.js`에 `stateVersion`·`stockKey` 일치 가드 추가.
  - P3-3(`finishedPrice == null` 기존 세이브 폴백)·P3-5(기사 문구 회귀 테스트 보강): `BigInvestorInterviewTests`에 레거시 `finishedPrice=null` 폴백, `STILL_CONFIDENT` 기사 `saidText`, `발표 직전 2번` 단언 추가.
  - P3-4(0일차 마커 경계): `stock-chart.js`의 `!targetDay` 조건을 `!Number.isFinite(targetDay) || targetDay < 0`으로 보정.
- 사용자 시험 뒤 추가 작업(`2a3d1632..HEAD`):
  1. 판단 근거 "회사 사정" 한 줄: `CompanyDecision`에 발표 시점 3종 단서(nullable 열 3개) 저장, `CompanyDecisionView.expansionFacts`로 질문 카드·경영 결정(신사업)에 표시(옛 결정은 인터뷰 미시작 및 줄 숨김, `%` 숫자·확률·결론·성공 여부 미노출).
  2. 초과 매도 -8% → -5%(`StockLiquidityPolicy.EXCESS_SELL_IMPACT_BASIS_POINTS = 500`, 최종 충격 -800bp·매수·평소 매도·분할 매도 평균가 불변, `StockOrderLimitGuide` 안내 문구 반영).
  3. 믿음 규칙 및 안내: `WATCH` +0.10(1.0 상한), 확신 성공 +0.15 / 기대가 앞섰네요 성공 +0.10, 5단계 점(`trustLevel` 1~5, 낮음/보통/높음)과 2줄 답 버튼 안내, 기사 끝 믿음 변화(이전/이후 단계 저장, 휴대폰 기사 동일 반영).
  4. 화면·도움말: 질문 중 차트 하단 확장 및 좁은 화면(760/390px)·짧은 차트 시 차트 아래 배치, 390px 기사 스크롤 없음 확인, `help-modal.js` 주식 시장에 "큰손 인터뷰" 주제 추가, `BIG_INVESTOR_INTERVIEW_SPEC.md` 갱신.
- 3차 독립 검수(`2a3d1632..a9ae11cb`): 딥식이 완료 (P0/P1 없음, P2 2건·P3 5건 → 후속 커밋에 반영)
  - P2-1(좁은 화면·닫기 시 군중 zone 높이 0 찌그러짐 및 스냅): `stock-interview.js`에서 `lastZoneHeight`로 닫기 퇴장 페이드 유지, `ASKING_SECOND` 아래 배치 시 군중 zone 유지, `currentPx < 20`일 때 군중 드로잉 스킵.
  - P2-2(초과 구간 매수/매도 방향 분기): 당초 매수만 `-800bp`로 분리했으나, 클로드 검토에서 같은 5일 내 초과 매도 후 되사기 시 약 3% 무위험 이익(P1)이 발생하는 문제가 확인되어 초과 구간 적분을 방향과 무관하게 `-500bp`로 통일하고(매수 한도·평소 구간 매수 가격은 그대로 유지) 한도 2배·3배 분할·반복 왕복 무위험 이익 차단 테스트를 추가.
  - P3-3(문서 -8% 잔여 및 테스트명): `interview.md`, `BIG_INVESTOR_INTERVIEW_SPEC.md`, 테스트 메서드명을 `-5%` 기준으로 통일.
  - P3-5(성공 응답 중 5일 틱 경합): `stock-interview.js` `applyActionResponse`에서 `data.ok === true`인 동일 종목 응답은 틱으로 인한 `stateVersion` 증가에도 폐기하지 않도록 보완.
  - P3-1(`trustCanRecover`)·P3-2(미출시 구규칙 세이브 폴백): 원시 믿음 숫자 없이 `1.0 미만 여부`만 표현하기 위한 최소 불리언이며(`지켜보겠습니다` 버튼 문구 규칙 필수), 미출시 브랜치라 구규칙 완료 세이브는 없음.
- 코덱스 전체 검수(`dfd36dea`) 뒤 후속 수정 4건 반영:
  1. 두 번째 질문 10일 기한(`today < secondAskedDay + 10`): `BigInvestorInterview.isAwaitingSecondAnswer(today, 10)`로 서버 검증·화면·휴대폰 문자 통일. 10일 경과 시 질문 카드·휴대폰 숨김 및 처음 말 유지(열어 둔 화면도 `stock:interview-day-tick`으로 즉시 카운트다운 및 만료 처리). 질문 카드 이름 줄 옆에 `"답할 시간 N일"` 표시(높이 증가 없음), 도움말 반영.
  2. 늦은 답변 응답 덮어쓰기 방지: `stock-interview.js`에 `isStaleActionResponse` 추가해 같은 인터뷰(`id`)의 앞 단계 또는 `remainingDays`가 더 큰 응답은 `view`·`listTags` 모두 적용하지 않고 안내 문구만 표시.
  3. 일부 판 뒤 5% 안내 유지: `StockOrderLimitGuide`가 `normalRemaining = max(0, availableSell - (expanded - base))`, `effectiveSellable = min(owned, availableSell)`로 판정해 첫 줄은 보유량을 넘지 않고, `normalRemaining == 0`이면 `"평소 한도를 다 써서 지금부터는 5% 싸게 팔립니다"` 표시.
  4. 0주인 채 답변 시 기사 불일치 수정: 시작 수량과 추가 매수가 모두 0이면 `"말만 남긴 사람"` / `"답할 때는 이미 주식을 모두 판 뒤였다"` / `"답하기 전에 모두 팜"` / `"0원"`.
  - **고치지 않은 항목(클로드 판단 기록)**:
    - 주당 가격 원 단위 절사로 생기는 왕복 이익(코덱스 P1): 수수료 0.3% 기준으로 주가 약 170원 미만에서만 성립하나 실제 세이브(최대 4,169일) 최저 주가가 10,292원이고 기존 전 종목 거래 계산 변경 위험이 커 유지.
    - 평균단가 1원 미만 차이·극단값 넘침 유지, 배당은 기사 손익에서 제외(`BIG_INVESTOR_INTERVIEW_SPEC.md` 명시).
- 4차 독립 검수(`dfd36dea..7b547615`): 코덱스 1 완료 (P0/P1 없음, P2 1건·P3 2건 → 후속 커밋에 전부 반영)
  - P2(두 번째 질문 D-24 답변 중 소프트 틱 D-23 시 `ACTIVE` D-24 응답 폐기 및 첫 질문 날짜 되돌림): `stock-interview.js`에 `resolveActionView` 도입(`ASKING_FIRST < ASKING_SECOND < ACTIVE < ARTICLE`), 질문 해결 응답은 수용하되 `remainingDays`와 `listTags`를 현재 화면의 더 작은 일수로 유지.
  - P3-1(`syncNewsStrip` 옛 `newsDueText` 복원): `state.remainingDays` 기준으로 `신사업 결과까지 D-N`을 직접 계산하도록 수정.
  - P3-2(분리 창 다일 병합 소프트 틱 `deltaDays=1` 고정): `app.js` `applySoftTick`에서 실제 경과 일수 차이(`result.elapsedDays - prevElapsedDays`)를 계산해 `D-N`과 `stock:interview-day-tick`에 전달.
- 사용자 실플레이 제보 수정(0명 말풍선·문구·소수 인원 말풍선 위치, `9f7467fd..HEAD`):
  1. `BigInvestorInterviewService`: 진행 중 `crowdCount == 0`이면 말풍선 빈 문자열, 인원 문구 `"지금은 모인 사람이 없습니다"`(1~11 적음, 12~22 보통, 23~ 많음 유지). 결과 발표(`FINISHED`) 시에도 발표 직전(`previousHeat`) 인원이 0명이었으면 말풍선 미생성.
  2. `stock-interview.js`: `bubblePositionForCrowd`로 화면에 보이는 사람 머리 위에 말풍선 배치 및 차트 영역 클램핑(1~3명일 때 빈 자리 떠 있음 방지), 0명으로 줄어든 갱신 시 기존 `.stock-interview-bub` 즉시 제거.
  3. 테스트: `BigInvestorInterviewTests`(0/1/11/12/23명 경계 + 발표 직전 0명/유인원 결과 말풍선), `stock-interview.test.mjs`(`bubblePositionForCrowd` 0/1/3/28명 경계), 0/1/많음 실제 화면(1320·390·분리 창, 다크/라이트) 및 1명→0명 즉시 제거 확인.
- 5차 독립 검수(`9f7467fd..16538648`): 딥식이 완료 (P0/P1/P2 없음, P3 5건 — 문서 수치·0명 문구 현행화 반영, 나머지 경계 메모 확인).
- 병합 상태: 사용자 확인 후 `makttaeng82-gif/gameproject`에 `172e25b2` fast-forward 병합 완료.
