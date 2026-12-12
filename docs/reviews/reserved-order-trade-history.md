# 예약 주문 체결 거래내역 표시

## 목적

예약 매수·매도 체결이 일반 매수·매도 기록과 구분되도록 최근 거래내역의 구분 칸에 `예약` 표식을 표시한다.

## 범위

- 예약 주문의 전량·일부 매수 및 매도 체결 이력에만 `reservedOrder` 출처를 저장한다.
- 기존 매수/매도 유형 값과 거래 유형 필터는 유지한다.
- 거래내역에는 `예약` 표식과 기존 `매수`/`매도`를 함께 보여준다. 구분 열 폭은 유지하고 표식을 유형 위에 배치한다.
- 이전 저장 데이터의 새 필드가 비어 있으면 일반 거래처럼 표시한다.

## 변경 파일

- `src/main/java/com/game/buildingstory/domain/StockTradeHistory.java`
- `src/main/java/com/game/buildingstory/service/StockService.java`
- `src/main/java/com/game/buildingstory/service/StockLimitOrderService.java`
- `src/main/resources/templates/fragments/main-stock-panel.html`
- `src/main/resources/static/stock.css`
- `src/main/resources/templates/main.html`
- `src/test/java/com/game/buildingstory/BuildingStoryApplicationTests.java`

## 기준과 검증

- 검토 대상: `D:\codex\gameproject`, Orca worktree `wt2:local:3bc14369-73c5-4641-ae57-33b5dacb94bc`, branch `codex/economy-rebalance`; 기준 커밋 `22def8d`.
- 예약 매수 일부 체결 테스트와 예약 매도 체결 테스트를 인메모리 DB에서 실행한다. 전체 테스트도 실행한다.
- 기존 8080 서버를 동일 `jdbc:h2:file:./data/building-story` 저장소로 재시작해 새 nullable 열이 반영되는지 확인한다. 실제 거래나 날짜 진행은 하지 않는다.

## 독립 리뷰 요청

DeepSeek는 소스 변경 없이 읽기 전용으로 검토한다. 예약 매수/매도 전량·부분 체결만 예약 출처로 기록되는지, 일반 매수/매도와 기존 통계·필터가 그대로 동작하는지 확인한다. 거래내역 구분 열에서 1264px 데스크톱 화면의 `예약` 표식·매수/매도 텍스트가 잘리지 않거나 겹치지 않는지 확인한다. 필요하면 임시 복사본·테스트 계정만 사용하며, 실제 세이브에서 거래하거나 날짜를 진행하지 않는다.

## 구현 검증

- 예약 매수 부분 체결, 예약 매도 체결, 일반 매수·매도 거래 기록 검증: 관련 테스트 통과.
- P3 테스트 추가 전 전체 `gradlew.bat test`: `BUILD SUCCESSFUL`.
- 예약 매수·매도 및 일반 거래 경로 관련 테스트 재실행: `BUILD SUCCESSFUL`.
- P3 테스트 추가 후 `legacyTradeHistoryWithoutReservedOrderFlagRendersAsRegularTrade`: `BUILD SUCCESSFUL`.
- `git diff --check`: 오류 없음.
- 8080 서버를 `D:\codex\gameproject`에서 같은 `jdbc:h2:file:./data/building-story` DB로 재시작했다. Spring Boot 시작 성공, `/login` 200, `/stock.css?v=reserved-trade-source-v1` 200 및 새 예약 표식 CSS 응답을 확인했다. 실제 매매와 날짜 진행은 하지 않았다.

## 독립 리뷰 및 후속 조치

DeepSeek 1차 요청(Orca 메시지 `msg_3960344685fa`) 및 결과(`msg_bd823ce7aa82`): 승인 권고, P0/P1/P2 없음, P3 테스트 공백 1건. 1264px 브라우저에서 구분 열 44px, 표식 26×14px, 유형 22px를 확인했고 잘림·겹침 없음. 기존 행의 `reserved_order = null` 처리를 직접 검증하는 테스트가 없다는 지적을 받았다. 리뷰어의 전체 테스트 404건은 실패 0건.

후속으로 `legacyTradeHistoryWithoutReservedOrderFlagRendersAsRegularTrade` 통합 테스트를 추가했다. 저장 후 `reserved_order`를 SQL에서 null로 바꾸고 영속성 컨텍스트를 비운 뒤 다시 읽어 `isReservedOrder() == false`와 페이지에 예약 표식이 없는 것을 확인한다. 새 테스트 통과.

DeepSeek 후속 확인(요청 `msg_8b6aee3abf81`, 결과 `msg_298914d819c6`): P3 해소 확인. 새 null 경로 테스트와 전체 `gradlew test`를 확인했고, 405건(레포 403 + 임시 전용 2) 실패·에러 없이 통과했다. 8080 DB 컬럼 직접 조회와 실제 예약 체결의 브라우저 실행은 미검증으로 남았다.
