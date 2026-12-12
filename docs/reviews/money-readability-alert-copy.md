# 금액 가독성과 알림 설명 줄바꿈

## 목적

매물 카드, 대출 현황, 선물 상점에서 긴 원 단위 금액이 좁은 칸에서 여러 줄로 쪼개지는 문제를 줄인다. 금액은 반올림 없이 `조·억·만·원` 단위로 정확히 표시하고, 설명과 값은 별도 행으로 정렬한다. 알림 설정 설명은 짧게 줄여 마지막 글자만 다음 줄로 넘어가는 현상을 막는다.

## 변경 범위

- `MoneyText.formatKoreanExact`로 정확한 한국식 단위 금액을 표시한다. 기존 계산값과 `formatExact`는 변경하지 않는다.
- 매물 카드의 대출금·필요 현금 및 예상 수치, 대출 현황의 한도·원금·이자·상환 예상, 선물 단가·구매 총액·잔액을 같은 단위 표기로 통일한다.
- 매입 예상치와 대출 상환 예상치는 라벨/값 행으로 정렬하고 금액 안에서 줄바꿈하지 않는다.
- 중요 알림 설명만 짧게 표시한다. 전체/중요/직접 설정/끄기 모드, 유형 분류, 저장 동작은 변경하지 않는다.
- 새 금액 표기에 맞춰 기존 화면 단언 문자열을 갱신한다.

## 변경 파일

- `src/main/java/com/game/buildingstory/web/MoneyText.java`
- `src/main/resources/templates/fragments/main-market.html`
- `src/main/resources/templates/fragments/main-info-grid.html`
- `src/main/resources/static/city.css`
- `src/main/resources/static/app-ui.js`
- `src/main/resources/templates/fragments/workspace-navigation.html`
- `src/main/resources/static/workspace-nav.css`
- `src/main/resources/static/app.js`
- `src/main/resources/templates/main.html`
- `src/test/java/com/game/buildingstory/BuildingStoryApplicationTests.java`

## 기준과 검증

- 검토 대상: `D:\codex\gameproject` (Orca worktree `wt2:local:3bc14369-73c5-4641-ae57-33b5dacb94bc`, branch `codex/economy-rebalance`). 기준 커밋은 `22def8d`이며 별도 작업의 미커밋 변경도 있다. 이 문서 범위에 해당하는 변경만 검토한다.
- `git diff --check` 실행. 공백 오류는 보고되지 않았다.
- 자동화 테스트는 구현자가 실행하지 않았다.
- 8080 서버를 기존 `jdbc:h2:file:./data/building-story` 저장소로 재시작했다. 서버 시작 로그에서 같은 H2 URL을 확인했다.
- `/login`, `city.css`, `workspace-nav.css`, `app.js`, `app-ui.js` 요청이 모두 HTTP 200을 반환했다. 실제 구매·선물·상환은 실행하지 않았다.
- 자동화 테스트와 브라우저 시각 검증은 구현자가 실행하지 않았다. Orca CLI가 `browser_use_disabled`를 반환했다. 실제 세이브에 쓰기 작업을 하지 않았다.

## 독립 리뷰 요청

DeepSeek는 읽기 전용으로 검토한다. 한국식 단위 분해가 양수·음수·0과 단위 경계에서 원 단위 값을 보존하는지, 템플릿의 금액이 계산값과 일치하는지, 데스크톱 매물 카드와 대출/선물 영역에서 라벨·금액 정렬 및 줄바꿈이 개선되는지 확인한다. 선물 총액·구매 후 잔액 또는 부족액의 동적 갱신과 확인창 표시도 확인한다. 알림 유형·저장 동작이 변경되지 않았는지 확인한다. 발견 사항은 심각도, 파일·라인, 재현, 기대/실제를 기록한다. 테스트가 필요하면 임시 복사본과 별도 테스트 계정만 사용하고, 소스·문서는 수정하지 않는다.

## 리뷰 결과

DeepSeek 독립 리뷰(msg_a0ef8030337f): P0/P1 없음, P2 1건, P3 2건.

- 임시 복사본의 전체 `gradlew test` 402건 통과. `formatKoreanExact`는 0, 부호, 단위 경계, `Long.MAX_VALUE`/`Long.MIN_VALUE` 보존을 확인했다.
- 별도 서버·테스트 계정·Chrome 159에서 매입 예상액, 대출·상환 금액, 선물 총액·잔액·확인창, 알림 설정 저장/복원을 확인했다. 실제 세이브는 건드리지 않았다.
- P2: 한도 부족 문구의 금액이 1264px 4열 카드에서 숫자 중간에 줄바꿈된다 (`main-market.html:98-99`).
- P3: 긴 부족액에서는 `현금 구매 후 잔액` 라벨이 값과 붙는다 (`city.css:544-563`).
- P3 참고: `MoneyText.formatExact`는 현재 호출부가 없다.

## 리뷰 후 수정

- 한도 부족 안내를 `추가 필요 대출`과 `현재 가용 한도` 두 행으로 분리하고 값 안에서 줄바꿈하지 않게 했다.
- 매입/상환 미리보기 라벨은 공백 기준으로 줄바꿈할 수 있게 해 값과 겹치지 않게 했다.
- 미사용 `formatExact` 메서드를 제거했다.
- CSS 캐시 키를 `market-money-layout-v2`로 갱신했다.
- 변경 후 8080을 같은 H2 저장소로 다시 시작했다. 서버 로그에서 DB URL·포트 8080을 확인했고, `/login`, 새 `city.css`, `app.js`, `app-ui.js`가 HTTP 200을 반환했다. 프로세스 PID는 35724다.
- 구현자 테스트와 브라우저 시각 검증은 실행하지 않았다. 실제 구매·선물·상환 및 세이브 변경은 없다.

- 최초 리뷰 요청: msg_2cf05acec8d5. 대상 작업 트리 안내: msg_4801113.

## 후속 독립 리뷰 결과

DeepSeek 후속 확인(msg_b06e6a49c559): P2/P3 해소, 미해결 항목 없음.

- 후속 검토 요청 전송: msg_fb6159f9b67e.
- 1264px·4열·카드 폭 284px에서 한도 부족 안내 두 금액이 각각 한 줄로 표시되고 넘치지 않았다.
- 가장 긴 부족액 카드의 `현금 구매 후 잔액` 라벨이 공백 단위로 두 줄이 되었고, 라벨/값 간격은 7~8px이며 겹침이 없다. 값은 한 줄을 유지했다.
- `formatExact` 호출부 0건, 컴파일 및 전체 테스트 404건 통과(실패·에러 0).
- 스크린샷: `.e2e-serve/shot-money-followup2.png`.
- 실제 세이브·8080, 1264px 이외 화면 폭·테마는 검증하지 않았다.

이번 작업은 독립 리뷰에서 미해결 결함 없이 승인됐다. 구현자 테스트는 실행하지 않았고, 8080은 기존 DB로 실행 중이다.
