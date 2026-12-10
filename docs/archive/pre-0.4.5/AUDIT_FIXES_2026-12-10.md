# 감사 지적 수정 기록 (2026-12-10)

기준: 2026-12-10, `codex/economy-rebalance`. 감사에서 나온 항목 중 P0 1~4, P1 6·7·8·10·11·12·14·15·16, P2 17~20을 수정했다.

## P0 — 위험 요소

| # | 문제 | 수정 |
|---|---|---|
| 1 | 서명 버튼이 잔금을 확인하지 않아, 서명 후 `잔금 부족`으로 실패하고 포기(-10)만 남았다 | `canSign`을 화면에 연결. 잔금 부족이면 서명 버튼이 잠기고 사유 문구를 표시한다([main-modals.html](../../../src/main/resources/templates/fragments/main-modals.html), [app-ui.js](../../../src/main/resources/static/app-ui.js)) |
| 2 | 폼 이중 제출 방지가 없어 두 번 클릭 시 같은 요청이 두 번 나갔다 | 전역 submit 핸들러가 다른 리스너(확인 모달 등) 판정이 끝난 뒤 제출 버튼을 비활성화([app.js](../../../src/main/resources/static/app.js)) |
| 3 | 경매 액션이 행 잠금 없이 `findById`를 써서 두 탭 동시 요청 시 이중 처리 가능 | `raiseBid/passTurn/withdraw/sign/cancel/bid/completeResult` 전부 `findByIdForUpdate`([AuctionService.java](../../../src/main/java/com/game/buildingstory/service/AuctionService.java)) |
| 4 | H2 콘솔이 모든 실행에서 열려 있었다 | 기본 비활성. 필요하면 `--spring.profiles.active=dev`([application.properties](../../../src/main/resources/application.properties), [application-dev.properties](../../../src/main/resources/application-dev.properties)) |

## P1 — 사용성/안내

| # | 문제 | 수정 |
|---|---|---|
| 6 | 낙찰 포기가 확인 없이 즉시 평판 -10 | 게임 공통 확인창(`confirm-form`)으로 변경. "평판 -10 · 참가비 환불 없음"을 확인창에 표시 |
| 7 | 인게임 도움말에 경매 설명이 없었다 | 도움말 부동산 분류에 "경매 — 대화형 경쟁 입찰" 항목 추가(진행·인상 폭·관망·비용·낙찰/포기·비서 소문) |
| 8 | 관망 사용 후 라벨이 "관망 (0회)" | "관망 사용함"으로 바꾸고, 비활성 사유를 `title`로 안내 |
| 10 | 대화 자동 스크롤이 위로 읽는 중에도 끌어내렸다 | 사용자가 하단 근처(48px)일 때만 자동 스크롤 |
| 11 | 결과 화면에 같은 문장이 두 번 | 부제를 "낙찰가 X (시장가 N%)"로 변경 |
| 12 | "도장 찍고 낙찰 확정"인데 도장 연출이 없었다 | 서명 제출 시 도장 애니메이션 후 실제 제출 |
| 14 | 경매 기록을 볼 화면이 없었다 | 도시 화면에 **경매 기록** 버튼과 다이얼로그 추가. 최근 20건의 날짜·도시·물건·결과·사유 표시. `AuctionEvent.createdElapsedDay` 추가 |
| 15 | 현재 도시가 꽉 차면 다른 도시에 자리가 있어도 경매가 없었다 | `chooseAuctionCity`로 해금·자리 남은 도시 중 선택(현재 도시 우선 60%) |
| 16 | 주식·기업 화면 위에도 경매 모달이 떴다 | `DailyAuctionGateProcessor`가 `deferCityEvents`를 존중하고, 도시 화면에서만 모달을 렌더 |

## P2 — 정리

| # | 문제 | 수정 |
|---|---|---|
| 17 | 죽은 코드 | `SecretaryOperationsService.pausedActionMessage`, `StockLimitOrderService`의 중복 일시정지 검사 제거 |
| 18 | RESULT 상태에서도 대화 뷰 계산 | ACTIVE일 때만 계산 |
| 19 | 수동 캐시 버전 의존 | 정적 자원에 `Cache-Control: no-cache`(매번 재검증) 적용. `?v=` 없이도 최신 파일 사용 |
| 20 | 조용한 예외 처리 | app.js·app-ui.js의 `catch {}`를 `console.debug` 기록으로 변경 |

추가로 감사 P0-5(모바일 경매 레이아웃)도 함께 처리했다. 760px 이하에서 상태줄 2열, 인상 버튼 1열, 경쟁자 카드 1열, 서명 캔버스 축소.

## 경매 기록 UI 보정 (같은 날 후속)

- 다크 모드에서 카드가 흰색으로 남아 대비가 깨졌다. 기록 다이얼로그 자체에 테마 변수(--flow-*)를 지정하고, `html[data-city-theme="dark"]`에서 다크 값을 명시했다.
- 라이트/다크 공통으로 카드 간격·테두리·호버·결과 배지·금액 강조를 정리해 다른 다이얼로그와 같은 결로 맞췄다.
- 낙찰가를 **조·억·만 단위**로 표시한다(예: 14억1366만원). 결과 메시지가 없는 옛 행은 시장가·성공 여부로 대체 문구를 만든다.
- 개발 중 심었던 테스트 경매 3건(결과 메시지가 비어 있던 사창동 행)과 경쟁자 9건을 삭제해 기록을 실제 플레이 4건만 남겼다.
- 낙찰 행에 시장가 대비 차이(예: `시장가 -6%`)를 추가했다. 값은 낙찰률−100으로 계산하므로 표시 금액의 반올림과 무관하게 정확하다.
- 헤더에 경매봉 엠블럼, 골드 영문 아이브로우, 요약(최근 N건 · 낙찰/패찰 · 총 낙찰액)을 추가했다.

## 검증

- 새 테스트 5개: 도시 대체 선택, 전 도시 만석 시 null, 비도시 화면 게이트 지연, 경매 기록, 잔금 부족 시 서명 차단.
- 전체 `.\gradlew.bat test --console=plain` **363개 통과**, 실패·스킵 0.
- 서버 재기동 후 확인: `/styles.css` 응답 `Cache-Control: no-cache`, `/h2-console` 404.

## 남은 항목

- P1-9(대화 순차 등장 건너뛰기), P1-13(경매 닫기·미루기), P2-21(거대 클래스 분리), P2-22(문서 드리프트).
