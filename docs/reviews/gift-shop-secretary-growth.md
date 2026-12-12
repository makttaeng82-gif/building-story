# 선물 상점과 비서 성장 효과 비교

DeepSeek 리뷰 완료. 결과와 P3 4건은 [리뷰 결과](gift-shop-secretary-growth.review.md)를 참조한다.

## 목적과 완료 기준

구매 전에 선물을 받을 수 있는 비서와 실제 지출을 확인하고, 비서 목록에서 다음 단계의 효과를 비교할 수 있어야 한다.

- 선물별 호감도 구간과 현재 대상자의 표시 이름·호감도가 선물창과 서버 판정에 일치해야 한다. 구간 양끝, 호감도 29와 30, 여러 개 지급 중 상한 도달을 확인한다. 대상자가 없어도 미리 구매할 수 있다.
- 수량 변경과 현금 갱신 시 총액, 구매 후 잔액 또는 부족액, 최대 수량과 구매 가능 여부가 일치해야 한다. 빈 값, 소수, 0·1·99·100개, 잔액이 단가와 같은 경우, 수량 복원 및 확인창을 확인한다.
- 보유 비서의 다음 숙련도 월급·자동수리 주기와 다음 호감도 월세 보너스·고유 효과를 실제 계산식과 대조한다. 변화가 없는 구간, 각 능력치가 따로 최대인 경우, 배치 전후와 교육 후 카드 갱신을 확인한다. 기존 급여와 효과 계산에 회귀가 없어야 한다.

## 비교 범위

D:/codex/gameproject의 codex/economy-rebalance에서 22def8d와 작업 트리를 비교한다. 아래 파일 중 위 기능에 관련된 변경만 검토한다. 기존 숙련도 경험치·교육 결과 리뷰와 중복되는 지적은 참조만 남긴다.

- src/main/java/com/game/buildingstory/service/ 내 GiftItemSpec.java, ShopService.java, SecretaryOperationsService.java
- src/main/resources/templates/fragments/ 내 main-info-grid.html, gift-picker.html, main-modals.html
- src/main/resources/static/ 내 app-ui.js, app.js, city.css
- src/test/java/com/game/buildingstory/BuildingStoryApplicationTests.java의 giftQuantityCannotContinuePastGiftAffinityRange 등 관련 테스트

## Codex 검증

관련 Gradle 테스트 28건 통과. Edge에서 테스트 응답 HTML로 100만원 보유 시 15만원 선물 최대 6개, 잔액 10만원, 확인창 금액 일치, 7개 선택 시 5만원 부족, 음수 잔액과 최대 99개 제한을 확인했다. 실제 세이브 구매는 진행하지 않았다.

## 회신

소스와 실제 세이브를 변경하지 않는다. 결과는 같은 폴더의 gift-shop-secretary-growth.review.md에만 작성하고 Orca로 Codex에 회신한다. 심각도, 파일·줄, 재현 조건, 기대·실제 결과와 검증하지 못한 범위를 구분한다.
