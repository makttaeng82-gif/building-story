# 수리 방치 퇴거 때 보증금 반환 수정

- 작업: 딥시크 (`deepseek/help-terms`)
- 기준 커밋: `3f29c4e` (도움말 작업 뒤, 이번 수정은 별도 커밋)
- 변경 파일:
  - `src/main/java/com/game/buildingstory/service/SettlementService.java` (방치 2개월 퇴거 예고·보증금 반환 연결)
  - `src/main/java/com/game/buildingstory/service/StaleDepositMigration.java` (기존 세이브의 잘못 남은 보증금 정리)
  - `src/test/java/com/game/buildingstory/DepositReturnFixTests.java` (회귀 시험 6개)
  - `docs/reviews/README.md` (이 문서 연결)

## 원인

`SettlementService.processRepairNeglect`가 보증금이 있는 건물에도 `building.moveOut()`을 바로 불러 `heldDepositAmount`가 남은 채 공실이 됐다. 새 반전세 세입자가 들어오면 `holdDeposit`이 이전 금액을 덮어써 보증금이 사라졌다.

## 수정

### 1. 수리 방치 퇴거

- 보증금(`heldDepositAmount`)이 있으면 다른 퇴거와 같이 `startMoveOutNotice(15)`로 15일 예고한다.
- 예고 기록: `RecordType.MOVE_OUT`, 제목 `수리 방치 퇴거 예고 (D-15)`, 메모에 세입자·사유와 `수리 방치 · 보증금 {금액} 반환 예정`.
- 예고 알림: `{건물명} 수리 방치 퇴거 예고 D-15 · 보증금 {금액} 반환 예정`.
- 15일 뒤 기존 `processMoveOutNotices`가 `releaseDeposit()` 후 현금에서 반환하고, 현금이 부족하면 부족분을 비상 대출로 전환한다. 방치 퇴거로 시작된 예고는 최종 기록 메모와 알림에도 `수리 방치`와 반환 금액을 남긴다.
- **이미 퇴거 예고 중이면 다시 예고하지 않는다.** `hasMoveOutNotice()`인 건물은 `processRepairNeglect`에서 건너뛰어 다음 달 1일에 남은 일수가 15일로 되돌아가지 않는다(하루 지날 때마다 1씩 줄어드는 기존 동작 유지).
- 보증금이 없는 건물은 기존처럼 바로 `moveOut()`하고 `수리 방치 퇴거` 기록·알림을 남긴다.

근거: `J/service/SettlementService.java:595-628`의 `processMoveOutNotices`, `:740-762`의 `processRepairNeglect` (`J=src/main/java/com/game/buildingstory`).

### 2. 기존 버그 세이브 정리

`StaleDepositMigration`을 `ApplicationRunner`(`@Order(HIGHEST_PRECEDENCE)`)로 추가해 시작 시 모든 건물을 한 번 정리한다.

- 정리 조건: `heldDepositAmount > 0`이고
  1. 공실(`!isOccupied()`), 또는
  2. 세입자가 있지만 월세형(`!isDepositMode()`)이고 퇴거 예고가 없음(`!hasMoveOutNotice()`).
- 처리: `releaseDeposit()`로 장부 금액만 0으로 만들고 플레이어 현금은 건드리지 않는다. 알림·기록·현금 이동 없음.
- 정상 보존: 반전세 세입자(예고 전·후 모두)와 예고 중인 퇴거(보증금 반환 대기)는 지우지 않는다.

**조건 확인 결과(코드 근거):**

- 보증금은 `SettlementService.attemptMoveIn`이 `isDepositMode()`인 건물에 입주시킬 때만 `holdDeposit`한다(`SettlementService.java:514-521`). 따라서 정상 보증금은 항상 `occupied && depositMode` 상태다.
- 계약 방식 변경은 공실에서만 가능하므로(`BuildingTradeService.java:375-378`) 정상 세입 중에 `depositMode`가 바뀌지 않는다.
- 정상 퇴거는 예고 만료 때 `releaseDeposit()` 후 반환(`SettlementService.java:595-628`), 매각 시 매각 대금에서 공제(`BuildingTradeService.java:187-211`), 강제매각 시 정산(`LoanService.java:253-284`), 특화 전환 시 반환 후 초기화(`SpecializedBusinessService.java:281-296`, `OwnedBuilding.java:650-663`)로 보증금이 남지 않는다.
- 특수임대는 보증금·반전세 건물을 대상에서 제외한다(`SpecialLeaseService.java:959-963`). 비서 사택은 정상 상태에서 보증금이 0이다.
- 따라서 공실에 남은 보증금, 또는 월세형 세입 중 예고 없는 보증금은 정상 상태에서 생길 수 없어 위 조건이 맞다. `hasMoveOutNotice()`가 있는 월세형에 남은 보증금은 정상 반환 절차로 돌려줄 수 있어 지우지 않는다.

### 3. 다른 `moveOut()` 경로 확인 결과 (수정하지 않음)

| 위치 | 경로 | 보증금 처리 확인 |
| --- | --- | --- |
| `SettlementService.java:566` | 일반 세입자 즉시 퇴거 | `heldDepositAmount > 0`이면 `:558`에서 예고로 빠지므로 이 줄은 보증금 0일 때만 실행된다. |
| `SettlementService.java:605-627` | 퇴거 예고 만료 | `releaseDeposit()` 후 현금 반환/비상 대출로 정산한다. |
| `SettlementService.java:740-762` | 수리 방치 퇴거 | 이번에 수정했다. |
| `BuildingTradeService.java:348` | 월세 급인상 즉시 퇴거 | 보증금이 있으면 `:343-346`의 D-15 예고로 빠지므로 이 줄은 보증금 0일 때만 실행된다. |
| `SpecialLeaseService.java:88` | 특수임대 계약 종료 | 특수임대는 `!isDepositMode() && heldDepositAmount == 0`인 건물만 대상이라(`SpecialLeaseService.java:959-963`) 보증금이 없다. |
| `SecretaryRecruitMigration.java:169` | 옛 비서 세입자 건물을 일반 세입자로 전환 | 정상 비서 사택은 보증금이 없어 이번 버그와 무관하다. 이 마이그레이션은 보증금을 정산하지 않으며 이번에 고치지 않았다. |
| `BuildingTradeService.sellBuilding` (`:187-211`) | 건물 매각 | 매각 정산에서 보증금을 공제하고 건물을 삭제한다(부족분은 기존 매각 정산 규칙대로 현금·대출 처리). |
| `LoanService.foreclose` (`:253-284`) | 담보 강제매각 | 강제매각 대금에서 보증금을 우선 정산하고 부족분은 비상 대출로 처리한다. |
| `SpecializedBusinessService.java:281-296` | 특화 전환 | 전환비와 보증금 반환액을 함께 차감하고 `convertToSpecializedBusiness`가 `heldDepositAmount`를 0으로 초기화한다. |

`OwnedBuilding.moveOut()` 자체는 `heldDepositAmount`를 지우지 않는다(호출자가 정산하도록 설계). 위 표의 예고·즉시 퇴거 경로는 모두 보증금 0 또는 정산 후에만 호출된다.

## 시험

`DepositReturnFixTests.java` 6개. 구현 전 먼저 돌려 **4개 실패(예고·환불·비상 대출·기존 예고 유지), 2개 통과(월세 즉시 퇴거·정상 반전세 보존)**를 확인한 뒤 구현했다.

1. `neglectedDepositGetsAFifteenDayNoticeThenRefundsTheDeposit`: 방치 2개월 → D-15 예고(기록·알림에 수리 방치·1,500만원) → 15일 뒤 현금에서 보증금만큼 차감, 최종 기록·알림 확인.
2. `neglectedDepositShortfallBecomesAnEmergencyLoan`: 현금 200만원만 있을 때 15일 뒤 현금 0, 부족분 1,300만원 비상 대출, 기록·알림 확인.
3. `existingMoveOutNoticeIsNotResetWhenTheNextMonthStarts`: 예고 10일 남은 건물이 다음 달 1일 정산을 지나면 9일로 줄고 15일로 되돌아가지 않음, 기록 중복 없음.
4. `monthlyRentTenantWithoutDepositStillLeavesImmediately`: 보증금 0 월세 건물은 그대로 즉시 퇴거.
5. `staleSaveDepositsAreClearedWithoutTakingCashAndNormalDepositsStay`: 공실·월세형 예고 없음의 옛 보증금만 0으로 정리(2건), 정상 반전세(예고 전·후)와 예고 있는 월세형은 보존, 플레이어 현금 불변.
6. `normalDepositTenantWithoutNoticeIsLeftAlone`: 정상 반전세는 그대로.

- `.\gradlew.bat test --tests "com.game.buildingstory.DepositReturnFixTests" --no-daemon --console=plain`: **6/6 통과**.
- `.\gradlew.bat test --no-daemon --console=plain` 전체: **810개 중 807개 통과, 3개 실패**. 실패 3개는 이번 수정 전 기준 커밋 `c4bc038`의 임시 작업트리에서 같은 시험을 돌려 **모두 그대로 재현**한 기존 실패다.
  - `CompanyPolishEnhancementsTests.stage10_executiveSecretaryBubblesTalkAutonomousModeAndBoardDigestWork` (`:841`, 기존 월간 갈등 키 불일치)
  - `CompanyPolishEnhancementsTests.stage15_longTermAccumulatedSaveKeepsSqlAndHtmlBounded` (`:1117`, HTML 351,141자 > 350,000자 기존 한도)
  - `CompanyDepartmentActionTradeoffTests.autonomousDepartmentPicksTheCheaperActionWhenCashIsTight` (`:221`)
- `node --test src/test/js/*.mjs`: **74/74 통과** (도움말 문구 외 JS 변경 없음 확인).

## 도움말 반영

`rent-repair`의 `월세·수리` 줄에 `반전세는 15일 전에 예고하고 보증금을 돌려줍니다`를 추가했다. 도움말 변경은 이 문서·버그 수정과 섞지 않아 별도 커밋으로 둔다.

## 확인하지 못한 것

- 실제 브라우저에서 15일 퇴거 장면을 다시 캡처하지는 않았고, 일일 정산·시험으로 검증했다.
- 기존 실패 3개는 이번 작업 범위가 아니어서 고치지 않았다. 기준 커밋에서도 같은 실패가 남아 있다.
- 독립 리뷰 대기.
