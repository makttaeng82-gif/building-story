# 비서 숙련도와 교육 결과 리뷰

DeepSeek 리뷰 완료. 결과와 P3 4건은 [리뷰 결과](secretary-training.review.md)를 참조한다.

## 목적과 완료 기준

보유 비서 카드에서 현재 숙련도 경험치, 다음 단계까지 남은 양과 진행률을 확인할 수 있어야 한다. 교육 전 예상 결과와 교육 후 같은 카드에 표시되는 실제 지급 결과가 일치해야 한다.

| 교육 전 | 기대 결과 |
|---|---|
| 숙련도 1, 경험치 0/3 | +2, 숙련도 1 유지, 2/3 |
| 숙련도 1, 경험치 2/3 | +2, 숙련도 2, 1/4 |
| 숙련도 29, 경험치 30/31 | +1, 숙련도 30 달성, 이후 교육 불가 |

## 비교 범위

`D:/codex/gameproject`의 `codex/economy-rebalance`에서 `22def8d`와 작업 트리를 비교한다. 아래 파일의 숙련도·교육 변경과 이에 직접 영향을 받는 경로만 검토한다.

- [OwnedSecretary](../../src/main/java/com/game/buildingstory/domain/OwnedSecretary.java)와 [SecretaryOperationsService](../../src/main/java/com/game/buildingstory/service/SecretaryOperationsService.java)에서 필요 경험치, 단계 상승과 초과분, 실제 차감액, 15일 대기 및 중복 요청 처리를 확인한다.
- [GameController](../../src/main/java/com/game/buildingstory/web/GameController.java)와 [app-ui.js](../../src/main/resources/static/app-ui.js)에서 교육 요청 후 리다이렉트 응답, 카드 부분 갱신, 실패 시 재시도와 알림을 확인한다. 팝업을 끈 경우에도 카드에서 결과를 볼 수 있어야 한다.
- [보유 비서 목록](../../src/main/resources/templates/fragments/main-modals.html), [배치 패널](../../src/main/resources/templates/fragments/main-secretary-panel.html), [스타일](../../src/main/resources/static/styles.css)에서 최대치, 잔액 부족, 교육 대기, 미배치 상태와 목록 갱신 후 선물창 동작을 확인한다.
- [통합 테스트](../../src/test/java/com/game/buildingstory/BuildingStoryApplicationTests.java)의 `secretaryTrainingShowsPreviewAndActualProgressIncludingMaximum`에서 빠진 경계 사례를 확인한다.

## Codex 검증

숙련도·선물·급여 관련 Gradle 테스트 8건이 통과했다. Edge 테스트 화면에서 모의 교육 응답으로 경험치 막대와 카드 결과가 갱신되고 선물 확인창이 열리는 것을 확인했다. 로그인한 게임에서 교육을 끝까지 진행하는 검증은 남아 있다.

## 회신

결과는 `secretary-training.review.md`에 남긴다. 지적마다 심각도, 파일·줄 번호, 재현 조건, 기대·실제 결과를 기록한다. 직접 검증한 범위와 미검증 항목을 구분한다.
