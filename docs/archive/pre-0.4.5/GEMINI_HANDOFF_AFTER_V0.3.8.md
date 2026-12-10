# 건물주이야기: 0.3.8 이후 Codex 작업 인수인계

## 기준과 배포 상태

| 범위 | 상태 | 확인 기준 |
| --- | --- | --- |
| 0.3.8 | 비교 기준 | 태그 커밋 `a320851` |
| 0.3.9 | GitHub에 공개, 기존 실행기 자동 업데이트 대상 | 기능 커밋 `046acbc`, 릴리스 태그 커밋 `bf2c1a9` |
| 예약 주문 체결·표시 추가 개선 | 로컬 작업트리 변경, 커밋·배포 전 | `git diff HEAD` |

0.3.9 이후 작업트리 수정은 GitHub에서 프로젝트를 새로 받는 것만으로는 넘어가지 않는다. 기존 저장 데이터나 DB 스키마 변경은 필요하지 않다. 이 문서 작성 시 로컬 서버는 사용자의 요청으로 종료된 상태다.

## 0.3.9에 배포한 변경

| 범위 | 변경 | Codex가 수정한 주요 파일 |
| --- | --- | --- |
| 주식 예약 주문 화면 오류 | 차트 템플릿이 문자열인 주문 유형에 `name()`을 호출해, 예약이 있는 종목의 HTML 응답이 중간에 끊기던 문제를 수정했다. 이미 저장된 예약은 삭제할 필요 없다. | [stock-chart.html](../../../src/main/resources/templates/fragments/stock-chart.html) |
| 차트 UI | 넓은 화면의 하단 여백을 차트에 배분하고 배경을 맞췄다. `보조선 전체` 버튼은 항상 표시하며, 분리 버튼은 기간 탭의 `전체` 오른쪽으로 복원했다. | [stock.css](../../../src/main/resources/static/stock.css), [stock-chart.js](../../../src/main/resources/static/stock-chart.js), [app.js](../../../src/main/resources/static/app.js), [stock-chart-window.html](../../../src/main/resources/templates/stock-chart-window.html) |
| 임대차 계약서 | 계약서나 보고서를 연 상태에서 이미 시작된 날짜 갱신이 도착해도 화면을 교체하지 않는다. 창을 닫으면 보류한 갱신을 적용한다. | [app.js](../../../src/main/resources/static/app.js), [bgm-host.js](../../../src/main/resources/static/bgm-host.js), [play-shell.html](../../../src/main/resources/templates/play-shell.html) |
| 비서 선물 UI | 보유 비서 목록과 배치 비서의 선물 창을 공통화했다. 다크모드·수량 입력칸·확인창 레이어를 수정했다. 사용 구간, 최대 수량, 받을 경험치, 예상 호감도와 남을 경험치를 표시한다. 수량은 같은 브라우저 세션에서 날짜가 지나도 유지된다. | [gift-picker.html](../../../src/main/resources/templates/fragments/gift-picker.html), [main-modals.html](../../../src/main/resources/templates/fragments/main-modals.html), [main-secretary-panel.html](../../../src/main/resources/templates/fragments/main-secretary-panel.html), [app-ui.js](../../../src/main/resources/static/app-ui.js), [styles.css](../../../src/main/resources/static/styles.css) |
| 일시정지 중 상점·선물 | 사치품·선물 구매와 비서에게 선물 전달을 허용했다. 선물 구간과 수량 상한은 유지하며, 상한 초과 시 수량을 몰래 줄이거나 소모하지 않는다. | [ShopService.java](../../../src/main/java/com/game/buildingstory/service/ShopService.java), [OwnedSecretary.java](../../../src/main/java/com/game/buildingstory/domain/OwnedSecretary.java), [main-info-grid.html](../../../src/main/resources/templates/fragments/main-info-grid.html) |
| 패치노트 | 0.3.9 내용으로 갱신했다. 런처 버전과 안내 버전이 일치할 때만 첫 진입에 버전당 1회 표시한다. | [game-version.properties](../../../src/main/resources/game-version.properties), [GameController.java](../../../src/main/java/com/game/buildingstory/web/GameController.java), [patch-notes-modal.js](../../../src/main/resources/static/patch-notes-modal.js), [main.html](../../../src/main/resources/templates/main.html), [0.3.9 릴리스 노트](RELEASE_NOTES_v0.3.9.md) |

호감도 계산 예: 호감도 1에 원두 52개는 경험치 +52이며, 결과는 호감도 9·경험치 0/11이다. 선물 하나가 호감도 한 단계를 보장하는 것이 아니다. 이 계산 규칙은 바꾸지 않았다.

## 0.3.9 배포 후 수정: 아직 미배포

- 익절은 **현재가 ≥ 목표가**, 손절은 **현재가 ≤ 목표가**일 때 게임 날짜 진행 중 실행을 시도한다. 목표가와 정확히 일치할 필요는 없다. 예: 47,000원에서 +10% 익절을 걸면 목표가가 51,700원이고, 다음 확인 가격이 61,100원이면 실행 조건을 충족한다.
- 퍼센트 프리셋은 버튼을 누른 순간의 **현재가** 기준이다. 보유종목의 평가수익률은 **매입 원가** 기준이므로 둘은 별개다. 저장된 목표가는 자동으로 바뀌지 않으며, 목표가는 체결가를 보장하지 않는다.
- 0.3.9에서는 예약 매도 수량이 거래 가능 수량보다 크면 주문을 전량 취소할 수 있었다. 미배포 수정은 거래 가능한 수량부터 부분 체결하고, 잔여 수량은 다음에 가격 조건과 유동성이 맞을 때 다시 시도한다. 가용 물량이 0이면 예약을 유지한다. 예약 매수의 체결 방식은 바꾸지 않았다.
- 예약 UI에 현재가·목표가·남은 수량과 `목표가 미도달`, `조건 충족 · 매도 가능 물량 없음` 등 대기 사유를 표시한다. 다른 종목의 예약에는 목표가와 잔량을 표시하며, 현재 선택한 종목에서 현재가와 상태를 함께 확인할 수 있다.
- 주요 수정 범위: [StockLimitOrderService.java](../../../src/main/java/com/game/buildingstory/service/StockLimitOrderService.java), [StockLimitOrder.java](../../../src/main/java/com/game/buildingstory/domain/StockLimitOrder.java), [main-stock-panel.html](../../../src/main/resources/templates/fragments/main-stock-panel.html), [stock-enhancements.js](../../../src/main/resources/static/stock-enhancements.js), [stock.css](../../../src/main/resources/static/stock.css). `app.js`와 `main.html`은 캐시 버전도 변경했다.

## 검증과 남은 확인

- 0.3.9 배포 JAR을 기존 세이브 복사본으로 실행해 부동산·주식 화면, 예약 주문이 있는 종목, 버전 일치를 확인했다. 전체 테스트 344건 중 1건은 무작위 부동산 뉴스가 게임을 먼저 일시정지해 실패했다. 해당 테스트 조건을 고정한 뒤 관련 두 테스트를 다시 통과시켰다. 이 보정 후 전체 묶음을 다시 실행하지는 않았다.
- 미배포 예약 변경은 두 가격 점프(47,000원 → 37,000원 손절, 47,000원 → 61,100원 익절), 부분 체결과 잔량 재시도, SolidCell 예약 목록 렌더링을 검증했다. 테스트는 [BuildingStoryApplicationTests.java](../../../src/test/java/com/game/buildingstory/BuildingStoryApplicationTests.java), [NpcCompanyListingServiceIntegrationTests.java](../../../src/test/java/com/game/buildingstory/service/NpcCompanyListingServiceIntegrationTests.java)에 있다.
- 제보자의 `+30%`가 어떤 수익률 지표였는지, 해당 저장에서 유동성 때문에 취소됐는지는 확인하지 못했다. BGM 트랙이 주식 화면 로딩을 막는다는 근거도 확인되지 않았다. 예약 템플릿 오류는 별도로 재현해 수정한 사항이다.
