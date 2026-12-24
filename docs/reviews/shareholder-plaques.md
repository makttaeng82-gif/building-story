# 주주 명패와 주주총회 투표

## 요청

- 부동산의 "다음 건물 해금"처럼 주식에도 다음 목표를 만든다.
- 투표 결과는 배당에만 반영한다. 기업 쪽 고객사 목록은 이번 범위가 아니다.

## 비교 범위

`d07bb56`과 작업 폴더의 차이 중 아래 파일.

- `domain/ShareholderTier`, `domain/ShareholderMeetingChoice`, `domain/OwnedStock`
- `service/StockShareholderService`, `StockShareholderView`, `StockDividendService`, `StockService`, `StockLimitOrderService`, `GameService`, `ListedCompanyService`, `time/DailyListedCompanyProcessor`
- `web/GameController`, `web/MainPageModelAssembler`
- `templates/fragments/shareholder-plaques.html`, `main-stock-panel.html`, `main.html`
- `static/shareholder-plaques.css`, `shareholder-plaques.js`, `plaque-scene.js`, `app.js`, `game-toasts.js`, `toast-types.js`, `help-modal.js`
- `StockShareholderTests`, `game-toasts.test.mjs`

## 규칙

| 등급 | 지분 | 주주총회에서 더 받는 비율 |
| --- | --- | --- |
| 등재 주주 | 0.1% | 투표 없음 |
| 주요 주주 | 1% | 10% |
| 대주주 | 5% | 20% |
| 핵심 주주 | 20% | 30% |

- 투표는 배당하는 회사의 지분이 1% 이상일 때 4분기 결산(1월 1일)부터 다음 분기 결산 전까지 한 번 한다.
- 배당 확대: 다음 네 번의 분기 배당에 매번 위 비율을 더한다.
- 사업 투자: 네 번째 분기 배당에만 위 비율의 5배를 더한다.
- 비율은 배당받는 날의 지분으로 정한다. 더 받는 돈은 플레이어 예수금에만 들어가고, 회사 현금·배당락 가격·실적은 그대로다.
- 플레이어 기업(`player-company`)은 명패와 투표에서 제외한다.
- 20%를 "최대주주"라고 부르지 않는다. 창업자 지분이 20~55%라 사실과 다르다.

## 완료 기준

1. 등급은 정확히 해당 지분부터 시작하고, 팔아서 지분이 줄면 내려간다.
2. 투표하지 않은 기존 저장의 배당은 변경 전과 같다.
3. 투표는 열렸을 때, 한 해에 한 번만 된다. 거절되면 이유를 보여 준다.
4. 주문으로 등급이 오르면 명패 장면, 전표 순서로 나오고 그동안 게임 시간이 멈춘다. 연출을 껐거나 움직임 줄이기면 알림으로 대신한다.
5. 예약 매수로 등급이 오르면 알림에 적는다.
6. 다크·라이트, 390·1440·2530px에서 넘치거나 읽기 어려운 곳이 없다.
7. 회사 승급 현판식은 그대로다.

## 확인 결과

- 전체 Java 테스트 551건 중 실패 0건, 건너뜀 0건. JS 테스트 21건 통과.
- `StockShareholderTests`: 등급 경계, 두 투표의 네 번 배당, 배당락 가격·회사 현금, 투표 시기와 횟수, 배당 없는 회사, 화면 조각, 주문·예약 매수로 오른 등급.
- 실제 게임을 4년 5월부터 5년 1월까지 진행: 배당 확대에 투표한 회사는 세 분기 모두 20% 더, 사업 투자에 투표한 회사는 1월에만 두 배(주당 447원 → 894원). 1월 1일에 투표 알림이 나왔다.
- 브라우저: 다크·라이트 × 390·1440·2530px와 높이 620px에서 넘침 없음, 12px 미만 글자 없음, JS·서버 오류 0건.
- 매수 → 명패 → 전표 순서, 그동안 일시정지, 움직임 줄이기 설정에서는 장면 대신 알림.
- 내 회사가 상장된 기존 저장을 복사해 열어, 내 회사에는 등급 줄이 없고 명패 목록에도 빠지는 것을 확인했다.

### 확인 중 고친 것

- "투표 N" 표시가 있는 버튼으로 열면 투표할 회사가 먼저 나오게 했다.
- 내 회사 주문 칸에서 등급 줄을 숨기는 조건이 `th:replace`와 같은 태그에 있으면 무시돼 바깥 블록으로 옮겼다.

### 알고 있는 점

- 배당 수익률이 낮은 회사는 투표로 더 받는 돈도 적다.
- 필요한 돈과 걸리는 시간은 지금 가격·유동성 기준 예상이다. 여러 번 나눠 살 때 오르는 가격은 다 반영하지 않는다.

## 독립 검토

P0·P1 없음, P2 2건.

- 지분이 1% 미만일 때 투표가 거절되면 이유가 보이지 않음: 고쳤다. 고치기 전 실패하고 고친 뒤 통과하는 테스트(`rejectedVoteIsExplainedEvenBelowOnePercent`)를 추가했다. 이 수정 뒤에는 `StockShareholderTests` 15건만 다시 돌렸다.
- `?v=` 값이 그대로라 예전 파일이 캐시될 수 있음: 바꾸지 않았다. 정적 파일은 `Cache-Control: no-cache`로 나가 브라우저가 쓸 때마다 서버에 새 파일인지 확인한다(응답 헤더로 확인).

## 함께 고친 것

- 공모주 배정 결과 창의 "종목 보러가기"가 다크 모드에서 흰 바탕에 옅은 글자로 나왔다. 보조 버튼 색이 `button`에만 걸려 링크가 빠진 것이 원인이라 `game-windows.css` 선택자에 `a.secondary`를 넣었다. 도시·주식·기업·사옥 화면의 다크·라이트에서 확인했다. 창 안에서 이 조건에 걸리는 링크는 이 버튼뿐이다.
- 같은 창에서 공모가와 최종 매입금의 차이가 설명되지 않아 "청약 수수료" 줄을 넣었다. 계산은 바꾸지 않았다.

마지막 전체 테스트는 552건 중 551건 통과했다. 실패한 `stockTickRefreshesOnlyNewsAndChartOnNewIpoNewsWithoutPriceUpdate`는 다시 돌려 통과했고, 변경 전 `d07bb56`에서도 약 200번 중 5번 실패했다. 하루 진행의 시드 없는 난수 때문에 드물게 실패하는 기존 테스트이며 이번에는 고치지 않았다.
