# 주식 첫 진입·화면 테마 인수인계

범위: 최근 Codex 작업 3건. 이전 Gemini 작업과 전체 변경사항은 이 문서의 범위가 아니다.

## 1. 주식 첫 진입과 주문

- 새 주문은 1주부터 시작한다. 매수·매도 모두 수량 직접 입력, `1주` 버튼, 기존 비율 버튼·슬라이더를 지원한다. 비율은 전체 자산이 아니라 현재 주문 가능한 최대 수량을 기준으로 한다. 주문 방식과 입력값은 종목·매수/매도별로 세션에 유지한다.
- 시장에 매수할 물량이 있지만 예수금이 1주 매수 비용에 못 미치면 수수료 포함 필요 예수금과 `예수금 입금` 버튼을 표시한다. 버튼은 기존 입출금 창의 입금 탭을 열고 부족분을 입력한다.
- 기존 입출금 API는 선택 종목 `stockKey`를 선택적으로 받아 `buyLimit`을 반환한다. 화면은 응답으로 잔액·최대 매수 수량을 갱신한다. 실제 주문은 기존 서버 검증을 그대로 거친다.
- 종목 탐색에 종목 자체 변동성 오름차순과 예상 분기 배당수익률 내림차순을 추가했다. 변동성은 가격 이력에서 계산한 실현 변동성이 아니라 종목 설정값이다. 예상 배당수익률은 NPC 기업의 분기 이익 전망·배당성향·현금을 사용한 예상 주당배당을 현재가로 나눈 값이다. 실제 지급 또는 연간 수익률이 아니다. 플레이어 기업의 수익률 미산정 값은 정렬 끝에 둔다.

주요 파일: [주식 화면](../../../src/main/resources/templates/fragments/main-stock-panel.html), [화면 로직](../../../src/main/resources/static/app.js), [시세·매수 가능 수량](../../../src/main/java/com/game/buildingstory/service/StockService.java), [입출금 API](../../../src/main/java/com/game/buildingstory/web/GameController.java)

## 2. 첫 진입 튜토리얼과 다시 보기

- 주식 안내를 시장 요약 → 입금 → 종목 비교 → 차트·뉴스 → 1주 주문 → 평가·실현손익 확인의 6단계로 확장했다.
- `도움말 → 튜토리얼 다시 보기`는 현재 화면의 안내를 연다. 주식 6단계, 기업 3단계, 부동산 8단계다. 키는 `body.dataset.viewMode`의 `stocks`, `company`, `city`를 사용한다.
- 부동산과 기능별 첫 진입 기록은 따로 유지한다. 기존 사용자의 자동 표시 기록을 초기화하지 않았다. 업데이트 후 새 안내를 보려면 다시 보기를 사용한다.

주요 파일: [스포트라이트 안내](../../../src/main/resources/static/spotlight-tutorial.js), [도움말](../../../src/main/resources/static/help-modal.js)

## 3. 라이트·다크 테마

- 부동산 다크 설정이 주식·기업의 공통 UI에 적용되던 CSS 범위를 수정했다. 속보 배너, 배속 버튼, 설정 키보드, 화면 펫 말풍선은 해당 화면의 테마를 따른다.
- 주식 입출금 팝업 하단에 공통 CSS의 밝은 배경이 남던 문제를 수정하고, 입금 안내문과 제출 버튼의 글자 대비를 보완했다.
- 세 화면의 테마 버튼은 공유 내비게이션에서 같은 36px 해·달 아이콘을 사용한다. 위치는 상단 배속 버튼 바로 오른쪽이다. 주식의 시장 요약에서는 기존 버튼을 제거했다.
- 화면별 테마 저장 키(`buildingStory.cityTheme`, `buildingStory.stockTheme`, `buildingStory.companyTheme`)와 기존 `data-*-theme-option` 연결은 유지했다. 선택 표시는 `aria-pressed` 기준이다.

주요 파일: [공유 상단 내비게이션](../../../src/main/resources/templates/fragments/workspace-navigation.html), [공유 색상·테마 버튼 CSS](../../../src/main/resources/static/workspace-nav.css), [주식 입출금 CSS](../../../src/main/resources/static/stock.css), [리소스 버전](../../../src/main/resources/templates/main.html)

## 확인한 범위

- Spring 통합 테스트 2건 통과: 주식·부동산 화면 렌더링과 입금 → 1주 매수, 기업 화면 렌더링. 입출금 시 매수 가능 수량 변경도 확인했다.
- Chrome 확인: 화면별 튜토리얼 다시 보기, 직접 수량·비율 선택 및 정렬, 서로 다른 화면에 반대 테마를 저장한 경우 공통 UI의 색 분리, 테마 아이콘 위치·크기·선택 표시.
- 작업은 기존 프로젝트에 반영했다. 새 배포용 실행파일 제작이나 GitHub 반영은 이 작업에 포함하지 않았다.
