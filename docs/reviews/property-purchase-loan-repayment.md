# 건물 매입·대출 상환 예상 정보

## 목적

도시 매물 카드에서 매입 후 예상 임대수익, 이자, 수익률과 매입 방식별 현금 잔액을 비교한다. 대출 카드에서 전액 상환 후 현금 잔액 또는 부족액, 월 이자 절감액을 표시한다.

## 비교 범위

- 매물 예상 월 순임대수익은 현재 대출 한도 산식과 동일한 `월세 × 75% × 90%`로 계산한다. 임대율 75%, 운영비 10%를 반영하고 비서 임대 보너스는 제외한다.
- 예상 대출 이자는 실제 `Loan` 계산과 동일하게 원금의 월 0.4%를 올림한다.
- 대출 구매 후 월 현금흐름은 예상 순임대수익에서 새 대출 월 이자를 뺀 값이다.
- 순임대수익률은 연간 예상 순임대수익을 매입가와 부대비용 합계로 나눈 값이며, 대출 이자를 제외한다.
- 매입 방식별 현금 비교에는 매입가·부대비용과 현재 현금을 반영한다. 부족하면 잔액 대신 부족액을 표시한다.
- 대출 구매는 화면 버튼뿐 아니라 서버에서도 현재 가용 한도를 확인한다.
- 모든 매입·대출 비교 금액은 원 단위로 표시한다. 건물 입주 전 월세 수입은 0원임을 안내한다.
- 대출 전액 상환 후 현금 또는 부족액과 해당 대출의 월 이자 절감액을 표시한다.

## 변경 파일

- `src/main/java/com/game/buildingstory/domain/BuildingOffer.java`
- `src/main/java/com/game/buildingstory/domain/Loan.java`
- `src/main/java/com/game/buildingstory/service/BuildingTradeService.java`
- `src/main/java/com/game/buildingstory/web/MoneyText.java`
- `src/main/resources/templates/fragments/main-market.html`
- `src/main/resources/templates/fragments/main-info-grid.html`
- `src/main/resources/static/city.css`
- `src/main/resources/templates/main.html`
- `src/test/java/com/game/buildingstory/BuildingStoryApplicationTests.java`
- `src/test/java/com/game/buildingstory/domain/BuildingOfferPreviewTest.java`

## 기준과 검증

- 기준 커밋: `22def8d`
- 검증: 계산·화면·현금 경계·대출한도·상환 경계 및 기존 대출 구매 테스트 8건 통과
- 8080 서버 재시작 후 `/login` HTTP 200, `city.css?v=auction-dialogue-v5`에서 매입·상환 미리보기 스타일 확인
- 서버는 기존 `jdbc:h2:file:./data/building-story` 데이터베이스로 연결됨. 실제 구매·상환은 실행하지 않음
- 데스크톱 브라우저 시각 검증은 브라우저 자동화 호스트를 사용할 수 없어 미실행

## 리뷰 요청

매입 계산식, 이자 반올림, 잔액·부족액 경계, 서버 대출한도 검증, 실제 구매·상환 규칙과 화면 설명의 일치 여부를 검토해 주세요. 소스는 수정하지 말고 지적마다 심각도, 파일·라인, 재현 조건, 기대·실제 결과를 기록해 주세요.

## 리뷰 결과

리뷰냥이는 전달 역할로 제한한다. 자체 검토 응답은 최종 리뷰에서 제외했다. 제미나이는 쿼터 초과 상태에서 배정되어 수행할 수 없었고, 2026-12-13 08:06 KST경 자동 재개 예정이라고 회신했다. 리뷰는 완료 처리하지 않고 대기한다.

## 딥시크 직접 배정 결과

- 구조화 worker 방식은 deepseek-official 경로에 로그인 정보와 DEEPSEEK_API_KEY가 없어 시작하지 못했다.
- Dispatch ctx_2ed70e61237b는 인증 실패 후 중지했고, 해당 Orca 작업은 blocked로 기록했다.
- 이후 기존 DeepSeek 채팅으로 같은 리뷰 범위를 직접 전달해 결과를 받았다.

## 딥시크 채팅 직접 전달

- 새 구조화 워커는 인증 오류로 중지했지만, 기존 DeepSeek 채팅 세션에 독립 읽기 전용 리뷰 요청을 별도로 전송했다.
- 전송 메시지: msg_2b19e895c6b5. 독립 리뷰 결과는 아래에 기록했다.

## 독립 리뷰 결과

- DeepSeek 판정: P0/P1/P2 없음, P3 5건.
- 별도 8091 테스트 서버와 인메모리 DB에서 관련 테스트 8건 및 현금 매입·대출 매입·대출 상환을 검증했다. 실제 세이브는 사용하지 않았다.
- P3: 대출 요약 금액 표기 불일치, 해금/한도 초과 매물의 대출 미리보기 노출, 소프트 틱 현금 변경 시 매입 잔액 미갱신, 상환 경계 테스트가 0원/0원이라 무의미함, formatExact의 기본 로케일 의존.
- 모바일·다른 폭, 다일 경과 중 갱신 실측, 실제 세이브는 검증하지 않았다.

## 리뷰 후 수정

- 대출 현황 요약 금액을 원 단위 표기로 통일했다.
- 해금 전 또는 가용 한도 부족 매물에서는 대출 금액·이자·현금흐름·대출 후 잔액을 숨긴다.
- 소프트 틱에서 현금이 바뀌면 매입 패널을 갱신한다.
- formatExact에 Locale.ROOT를 고정했다.
- 상환 경계 테스트 픽스처를 2,400만원 원금과 동일한 현금으로 바꿔 실제 경계를 구성했다. 이번 수정 후 테스트는 실행하지 않았다.
- app.js 수정이 반영되도록 main.html의 캐시 키를 갱신했다.

## 수정 후 확인 및 재리뷰

- 기존 jdbc:h2:file:./data/building-story를 사용하는 8080 서버를 재시작했다. /login과 수정된 app.js 요청이 모두 HTTP 200을 반환했고, 응답 JS에 현금 변경 감지와 매입 패널 갱신 조건이 포함됐다.
- 수정 후 자동화 테스트와 브라우저 시각 검증은 실행하지 않았다. 실제 세이브는 사용하지 않았다.
- DeepSeek 재리뷰 요청을 기존 채팅으로 전송했다(msg_d256d8652416). P3 해소 여부 및 남은 결함 회신 대기.

## 후속 재리뷰 결과 및 대응

- DeepSeek는 앞서 수정한 P3 5건이 코드상 해소됐다고 확인했다. 단, 전체 gradlew test에서 402건 중 cityShowsPurchaseAndRepaymentPreviews 1건이 실패했다.
- 원인은 테스트의 가용 대출 한도가 0이라 대출 전용 미리보기가 의도대로 숨겨졌는데, 기존 단언은 해당 행이 렌더된다고 가정한 것이다.
- 해당 통합 테스트에 시세 1,000,000,000원 담보 건물 픽스처를 추가했다. 현재 대출 원금 118,000,000원을 빼도 대출 미리보기를 표시할 수 있는 한도가 남도록 한 설정이다.
- 수정 후 테스트는 구현자가 실행하지 않았다. DeepSeek가 임시 복사본에서 해당 테스트와 전체 gradlew test를 재실행했다(msg_adb8e85edecb).
- 단일 테스트 통과. 전체 402건 중 실패 0, 에러 0, 스킵 0으로 BUILD SUCCESSFUL. 레포 소스와 문서는 수정되지 않았다.
- 범위 밖 참고: 전역 헤더 현금은 축약 표기이고 매입 카드 금액은 원 단위 표기라 화면에 표기 방식이 섞여 있다.
